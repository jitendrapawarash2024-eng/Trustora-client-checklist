package com.example.data.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.data.model.ExportedFileInfo
import java.io.File
import java.util.Locale

object FileShareHelper {

    fun getExportsDir(context: Context): File {
        return File(context.filesDir, "exports").apply { mkdirs() }
    }

    fun getBackupsDir(context: Context): File {
        return File(context.filesDir, "backups").apply { mkdirs() }
    }

    fun mimeTypeForFileName(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase(Locale.US)) {
            "zip" -> BackupZipManager.MIME_ZIP
            "xlsx" -> XlsxExporter.MIME_XLSX
            "pdf" -> PdfReportExporter.MIME_PDF
            "json" -> "application/json"
            else -> "application/octet-stream"
        }
    }

    fun displayTypeForFileName(fileName: String, isSafetyBackup: Boolean = false): String {
        if (isSafetyBackup) return "Safety Backup (.zip)"
        return when (fileName.substringAfterLast('.', "").lowercase(Locale.US)) {
            "zip" -> "Backup Archive (.zip)"
            "xlsx" -> "Excel Workbook (.xlsx)"
            "pdf" -> "PDF Report (.pdf)"
            "json" -> "Backup JSON (.json)"
            else -> "Generated File"
        }
    }

    /**
     * Lists all generated files stored inside the app (ZIP backups, XLSX Excel files, PDF reports,
     * and automatic safety snapshots) sorted newest first.
     */
    fun listSavedFiles(context: Context): List<ExportedFileInfo> {
        val dirs = listOf(
            getExportsDir(context) to false,
            getBackupsDir(context) to true,
            File(context.cacheDir, "exports") to false
        )
        val seenPaths = HashSet<String>()
        val results = mutableListOf<ExportedFileInfo>()
        for ((dir, isSafetyDir) in dirs) {
            if (!dir.exists() || !dir.isDirectory) continue
            val children = dir.listFiles() ?: continue
            for (file in children) {
                if (!file.isFile || file.length() <= 0L) continue
                val canonical = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                if (!seenPaths.add(canonical)) continue
                val isSafety = isSafetyDir || file.name.contains("Safety_Before_Replace", ignoreCase = true)
                results.add(
                    ExportedFileInfo(
                        fileName = file.name,
                        displayPath = displayTypeForFileName(file.name, isSafety),
                        sizeBytes = file.length(),
                        mimeType = mimeTypeForFileName(file.name),
                        createdAtMillis = file.lastModified(),
                        cacheFilePath = file.absolutePath
                    )
                )
            }
        }
        return results.sortedByDescending { it.createdAtMillis }
    }

    /**
     * Safely deletes a generated file only if it resides inside the app's own export/backup folders.
     */
    fun deleteSavedFile(context: Context, filePath: String): Boolean {
        return runCatching {
            val target = File(filePath).canonicalFile
            val allowedRoots = listOf(
                getExportsDir(context).canonicalFile,
                getBackupsDir(context).canonicalFile,
                File(context.cacheDir, "exports").canonicalFile
            )
            val isInsideAllowed = allowedRoots.any { root ->
                target.path.startsWith(root.path + File.separator)
            }
            isInsideAllowed && target.exists() && target.delete()
        }.getOrDefault(false)
    }

    fun getShareUri(context: Context, filePath: String): Uri {
        val file = File(filePath)
        val authority = "${context.packageName}.fileprovider"
        return FileProvider.getUriForFile(context, authority, file)
    }

    fun isWhatsAppInstalled(context: Context): String? {
        val candidates = listOf("com.whatsapp", "com.whatsapp.w4b")
        return candidates.firstOrNull { pkg ->
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    context.packageManager.getPackageInfo(pkg, 0)
                }
                true
            }.getOrDefault(false)
        }
    }

    fun openFile(context: Context, exported: ExportedFileInfo): Boolean {
        val file = File(exported.cacheFilePath)
        if (!file.exists()) return false
        return runCatching {
            val uri = getShareUri(context, exported.cacheFilePath)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, exported.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun shareFile(
        context: Context,
        exported: ExportedFileInfo,
        shareTitle: String = "Share ${exported.fileName}",
        messageText: String? = null,
        preferWhatsApp: Boolean = false
    ): Boolean {
        val file = File(exported.cacheFilePath)
        if (!file.exists()) return false
        val uri = getShareUri(context, exported.cacheFilePath)

        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = exported.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, exported.fileName)
            clipData = ClipData.newRawUri(exported.fileName, uri)
            if (!messageText.isNullOrBlank()) {
                putExtra(Intent.EXTRA_TEXT, messageText)
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val targetPackage = if (preferWhatsApp) isWhatsAppInstalled(context) else null
        return runCatching {
            if (targetPackage != null) {
                baseIntent.setPackage(targetPackage)
                baseIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(baseIntent)
            } else {
                val chooser = Intent.createChooser(baseIntent, shareTitle).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
            true
        }.getOrElse {
            // Fallback to general share chooser if direct WhatsApp launch failed
            runCatching {
                baseIntent.setPackage(null)
                val chooser = Intent.createChooser(baseIntent, shareTitle).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                true
            }.getOrDefault(false)
        }
    }

    fun copyCacheFileToUri(context: Context, cacheFilePath: String, destinationUri: Uri): Result<Unit> {
        return runCatching {
            val source = File(cacheFilePath)
            require(source.exists()) { "Generated file could not be found." }
            val out = context.contentResolver.openOutputStream(destinationUri)
                ?: error("Unable to open destination file for writing.")
            out.use { output ->
                source.inputStream().use { input ->
                    input.copyTo(output)
                }
            }
        }
    }

    fun queryDisplayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = c.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "backup_file"
    }
}
