package com.example.data.export

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.data.model.ExportedFileInfo
import java.io.File

object FileShareHelper {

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
