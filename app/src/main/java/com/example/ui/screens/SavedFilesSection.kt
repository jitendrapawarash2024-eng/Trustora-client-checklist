package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ExportedFileInfo
import com.example.data.util.DateUtils
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalTrustoraColors

private enum class FileTypeFilter(val label: String) {
    ALL("All"),
    ZIP("ZIP"),
    XLSX("Excel"),
    PDF("PDF")
}

@Composable
fun SavedAppFilesCard(
    savedFiles: List<ExportedFileInfo>,
    onRefresh: () -> Unit,
    onExportSave: (ExportedFileInfo) -> Unit,
    onShare: (ExportedFileInfo) -> Unit,
    onOpen: (ExportedFileInfo) -> Unit,
    onRestore: (ExportedFileInfo) -> Unit,
    onDelete: (ExportedFileInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalTrustoraColors.current
    var filter by remember { mutableStateOf(FileTypeFilter.ALL) }
    var deleteTarget by remember { mutableStateOf<ExportedFileInfo?>(null) }

    val filtered = remember(savedFiles, filter) {
        savedFiles.filter { f ->
            val lower = f.fileName.lowercase()
            when (filter) {
                FileTypeFilter.ALL -> true
                FileTypeFilter.ZIP -> lower.endsWith(".zip") || lower.endsWith(".json")
                FileTypeFilter.XLSX -> lower.endsWith(".xlsx")
                FileTypeFilter.PDF -> lower.endsWith(".pdf")
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.border),
        modifier = modifier
            .fillMaxWidth()
            .testTag("saved_app_files_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FolderOpen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "App Files (${savedFiles.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Files created in Trustora — export to phone, share, or open anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("refresh_saved_files_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Refresh saved files"
                    )
                }
            }

            if (savedFiles.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FileTypeFilter.entries.forEach { item ->
                        FilterChip(
                            selected = filter == item,
                            onClick = { filter = item },
                            label = { Text(item.label) },
                            modifier = Modifier.testTag("saved_files_filter_${item.name.lowercase()}")
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (savedFiles.isEmpty()) {
                            "No files created yet. Tap Save/Share above to create a ZIP backup, Excel sheet, or PDF report — it will stay listed here for export."
                        } else {
                            "No ${filter.label} files found."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    filtered.forEachIndexed { idx, file ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SavedFileRow(
                            file = file,
                            onExportSave = { onExportSave(file) },
                            onShare = { onShare(file) },
                            onOpen = { onOpen(file) },
                            onRestore = { onRestore(file) },
                            onDelete = { deleteTarget = file }
                        )
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        ConfirmActionDialog(
            title = "Delete Generated File?",
            message = "Remove ${target.fileName} from Trustora's internal files? Your database records will NOT be affected.",
            confirmLabel = "Delete",
            confirmColor = semantic.cancelled.color,
            onConfirm = { onDelete(target) },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun SavedFileRow(
    file: ExportedFileInfo,
    onExportSave: () -> Unit,
    onShare: () -> Unit,
    onOpen: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalTrustoraColors.current
    val lower = file.fileName.lowercase()
    val isRestorableBackup = lower.endsWith(".zip") || lower.endsWith(".json")
    val (icon, accent) = when {
        lower.endsWith(".pdf") -> Icons.Outlined.PictureAsPdf to semantic.cancelled.color
        lower.endsWith(".xlsx") -> Icons.Outlined.TableChart to semantic.complete.color
        lower.contains("safety_before_replace") -> Icons.Outlined.FolderZip to semantic.warning.color
        else -> Icons.Outlined.FolderZip to semantic.now.color
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_file_row_${file.fileName}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.fileName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${file.displayPath} • ${DateUtils.formatBytes(file.sizeBytes)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = DateUtils.formatDateTime(file.createdAtMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilledTonalButton(
                onClick = onExportSave,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("export_saved_file_btn")
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Export", style = MaterialTheme.typography.labelLarge)
            }
            if (isRestorableBackup) {
                FilledTonalButton(
                    onClick = onRestore,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("restore_saved_file_btn")
                ) {
                    Text("Restore", style = MaterialTheme.typography.labelLarge)
                }
            }
            IconButton(onClick = onShare) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = "Share ${file.fileName}",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            if (!isRestorableBackup) {
                IconButton(onClick = onOpen) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInNew,
                        contentDescription = "Open ${file.fileName}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete ${file.fileName}",
                    tint = semantic.cancelled.color
                )
            }
        }
    }
}
