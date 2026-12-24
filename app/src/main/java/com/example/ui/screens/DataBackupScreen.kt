package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.export.FileShareHelper
import com.example.data.model.AgencySettings
import com.example.data.model.BackupPayload
import com.example.data.model.ExportedFileInfo
import com.example.data.model.ImportMode
import com.example.data.model.ImportResult
import com.example.data.model.ReportPeriod
import com.example.data.util.DateUtils
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalTrustoraColors
import com.example.ui.viewmodel.ExportState
import com.example.ui.viewmodel.XlsxExportKind

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataBackupScreen(
    settings: AgencySettings,
    employeeCount: Int,
    clientCount: Int,
    orderCount: Int,
    historyCount: Int,
    exportState: ExportState,
    savedFiles: List<ExportedFileInfo>,
    backupPreview: BackupPayload?,
    lastImportResult: ImportResult?,
    onExportZipSave: () -> Unit,
    onShareZipWhatsApp: () -> Unit,
    onShareZipAny: () -> Unit,
    onPickBackupFile: () -> Unit,
    onBrowseBackupAlt: () -> Unit,
    onConfirmImport: (ImportMode, Boolean) -> Unit,
    onDismissBackupPreview: () -> Unit,
    onDismissImportResult: () -> Unit,
    onExportXlsx: (XlsxExportKind, Boolean) -> Unit,
    onExportPdf: (ReportPeriod, Boolean, Boolean) -> Unit,
    onRefreshSavedFiles: () -> Unit,
    onExportSavedFile: (ExportedFileInfo) -> Unit,
    onShareSavedFile: (ExportedFileInfo) -> Unit,
    onOpenSavedFile: (ExportedFileInfo) -> Unit,
    onRestoreSavedFile: (ExportedFileInfo) -> Unit,
    onDeleteSavedFile: (ExportedFileInfo) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val whatsAppInstalled = remember { FileShareHelper.isWhatsAppInstalled(context) != null }
    val semantic = LocalTrustoraColors.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Data & Backup", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding(), bottom = innerPadding.calculateBottomPadding())
                .testTag("data_backup_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (exportState.isWorking) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = semantic.now.container,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                                color = semantic.now.color
                            )
                            Text(
                                text = exportState.label.ifBlank { "Processing..." },
                                style = MaterialTheme.typography.titleSmall,
                                color = semantic.now.onContainer
                            )
                        }
                    }
                }
            }

            // Current Local Database Summary
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Security, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Local Offline Database", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                "ZIP + JSON",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color(0xFF90CAF9)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            DbCountTile("Orders", orderCount)
                            DbCountTile("Staff", employeeCount)
                            DbCountTile("Clients", clientCount)
                            DbCountTile("History", historyCount)
                        }
                        Text(
                            text = if (settings.lastBackupAt != null) {
                                "Last Backup: ${DateUtils.formatDateTime(settings.lastBackupAt)} (${settings.lastBackupFormat ?: "ZIP"})"
                            } else {
                                "No backup exported yet. Create one regularly to protect your data."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD6EA)
                        )
                    }
                }
            }

            // Primary Full Backup & WhatsApp Transfer
            item {
                BackupSectionCard(
                    title = "Full Backup & WhatsApp Transfer",
                    subtitle = "Primary restore format: ZIP containing complete JSON database + SHA-256 integrity manifest.",
                    icon = Icons.Outlined.FolderZip,
                    accent = semantic.now.color
                ) {
                    Button(
                        onClick = onShareZipWhatsApp,
                        enabled = !exportState.isWorking,
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.complete.color),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("share_whatsapp_backup_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (whatsAppInstalled) "Share Backup ZIP via WhatsApp"
                            else "Share Backup ZIP (WhatsApp / Apps)"
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onExportZipSave,
                            enabled = !exportState.isWorking,
                            modifier = Modifier.weight(1f).testTag("save_zip_backup_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save ZIP")
                        }
                        OutlinedButton(
                            onClick = onShareZipAny,
                            enabled = !exportState.isWorking,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share Other")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Button(
                        onClick = onPickBackupFile,
                        enabled = !exportState.isWorking,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("import_backup_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Import Backup (.zip or .json)")
                    }

                    OutlinedButton(
                        onClick = onBrowseBackupAlt,
                        enabled = !exportState.isWorking,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("browse_backup_alt_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Browse via File Manager / WhatsApp")
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.now.container.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "Phone 1 → Phone 2 Transfer Steps",
                                style = MaterialTheme.typography.labelLarge,
                                color = semantic.now.onContainer
                            )
                            Text(
                                text = "1. On old phone: Tap 'Share Backup ZIP via WhatsApp'.\n2. On new phone: Tap the received ZIP in WhatsApp and choose 'Open with Trustora' (or share it to Trustora).\n3. Choose Merge (no duplicates) or Replace All.",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.now.onContainer.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }

            // All Generated App Files — Export to Phone, Share, Open, Restore, Delete
            item {
                SavedAppFilesCard(
                    savedFiles = savedFiles,
                    onRefresh = onRefreshSavedFiles,
                    onExportSave = onExportSavedFile,
                    onShare = onShareSavedFile,
                    onOpen = onOpenSavedFile,
                    onRestore = onRestoreSavedFile,
                    onDelete = onDeleteSavedFile
                )
            }

            // Excel (.xlsx) Export Section
            item {
                BackupSectionCard(
                    title = "Excel Export (.xlsx)",
                    subtitle = "For viewing, spreadsheet analysis, and record keeping. Opens in Excel & Google Sheets.",
                    icon = Icons.Outlined.TableChart,
                    accent = semantic.complete.color
                ) {
                    ExportRow("Employees Directory", "All staff IDs, ratings & availability",
                        onSave = { onExportXlsx(XlsxExportKind.EMPLOYEES, false) },
                        onShare = { onExportXlsx(XlsxExportKind.EMPLOYEES, true) },
                        enabled = !exportState.isWorking
                    )
                    ExportRow("Clients Directory", "Hotels, contacts, addresses & order counts",
                        onSave = { onExportXlsx(XlsxExportKind.CLIENTS, false) },
                        onShare = { onExportXlsx(XlsxExportKind.CLIENTS, true) },
                        enabled = !exportState.isWorking
                    )
                    ExportRow("Orders Workbook", "All + separate NOW, COMPLETE, CANCELLED, UNCOMPLETE tabs",
                        onSave = { onExportXlsx(XlsxExportKind.ORDERS, false) },
                        onShare = { onExportXlsx(XlsxExportKind.ORDERS, true) },
                        enabled = !exportState.isWorking
                    )
                    ExportRow("Monthly Report Sheet", "Summary KPIs, client & employee breakdown",
                        onSave = { onExportXlsx(XlsxExportKind.REPORT, false) },
                        onShare = { onExportXlsx(XlsxExportKind.REPORT, true) },
                        enabled = !exportState.isWorking
                    )
                    ExportRow("Complete Business Workbook", "All tables + full order history in one .xlsx",
                        onSave = { onExportXlsx(XlsxExportKind.COMPLETE_WORKBOOK, false) },
                        onShare = { onExportXlsx(XlsxExportKind.COMPLETE_WORKBOOK, true) },
                        enabled = !exportState.isWorking
                    )
                }
            }

            // PDF Export Section
            item {
                BackupSectionCard(
                    title = "PDF Reports (.pdf)",
                    subtitle = "Printable A4 business reports for sharing & archiving.",
                    icon = Icons.Outlined.PictureAsPdf,
                    accent = semantic.cancelled.color
                ) {
                    ExportRow("Daily Report PDF", "Today's orders and status breakdown",
                        onSave = { onExportPdf(ReportPeriod.DAILY, false, false) },
                        onShare = { onExportPdf(ReportPeriod.DAILY, false, true) },
                        enabled = !exportState.isWorking
                    )
                    ExportRow("Weekly Report PDF", "This week's orders & completion rate",
                        onSave = { onExportPdf(ReportPeriod.WEEKLY, false, false) },
                        onShare = { onExportPdf(ReportPeriod.WEEKLY, false, true) },
                        enabled = !exportState.isWorking
                    )
                    ExportRow("Monthly Report PDF", "Monthly summary, clients & staff stats",
                        onSave = { onExportPdf(ReportPeriod.MONTHLY, false, false) },
                        onShare = { onExportPdf(ReportPeriod.MONTHLY, false, true) },
                        enabled = !exportState.isWorking
                    )
                    ExportRow("Complete Business Records PDF", "All orders + staff & client directories",
                        onSave = { onExportPdf(ReportPeriod.ALL, true, false) },
                        onShare = { onExportPdf(ReportPeriod.ALL, true, true) },
                        enabled = !exportState.isWorking
                    )
                }
            }

            // Format Safety Notice
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "ZIP + JSON is the primary full-backup and restore format. Excel (.xlsx) and PDF (.pdf) exports are for viewing and reporting only — never use PDF or Excel to restore the database.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    // Validated Backup Preview & Import Mode Dialog
    backupPreview?.let { payload ->
        BackupPreviewDialog(
            payload = payload,
            onDismiss = onDismissBackupPreview,
            onConfirm = onConfirmImport
        )
    }

    // Import Result Summary Dialog
    lastImportResult?.let { result ->
        AlertDialog(
            onDismissRequest = onDismissImportResult,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = semantic.complete.color)
                    Text(if (result.mode == ImportMode.REPLACE_ALL) "Restore Complete" else "Merge Complete")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Employees: +${result.employeesAdded} added, ${result.employeesUpdated} updated, ${result.employeesSkipped} skipped",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "Clients: +${result.clientsAdded} added, ${result.clientsUpdated} updated, ${result.clientsSkipped} skipped",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "Orders: +${result.ordersAdded} added, ${result.ordersUpdated} updated, ${result.ordersSkipped} skipped",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "History events added: ${result.historyAdded}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (result.expiredAutoMoved > 0) {
                        Text(
                            "Auto-expired orders moved to UNCOMPLETE: ${result.expiredAutoMoved}",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.uncomplete.color
                        )
                    }
                    if (!result.safetyBackupFile.isNullOrBlank()) {
                        Text(
                            "Safety snapshot saved internally before replacement.",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.complete.color
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = onDismissImportResult) { Text("Done") }
            }
        )
    }
}

@Composable
private fun BackupPreviewDialog(
    payload: BackupPayload,
    onDismiss: () -> Unit,
    onConfirm: (ImportMode, Boolean) -> Unit
) {
    val semantic = LocalTrustoraColors.current
    var mode by remember { mutableStateOf(ImportMode.MERGE) }
    var updateNewer by remember { mutableStateOf(false) }
    var confirmReplaceStep by remember { mutableStateOf(false) }

    if (confirmReplaceStep) {
        AlertDialog(
            onDismissRequest = { confirmReplaceStep = false },
            title = { Text("Confirm Replace All Data?") },
            text = {
                Text(
                    "This will replace your current local database with the contents of ${payload.sourceFileName}. An internal safety backup of your existing data will be created automatically before replacement."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmReplaceStep = false
                        onConfirm(ImportMode.REPLACE_ALL, false)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.cancelled.color),
                    modifier = Modifier.testTag("confirm_replace_all_btn")
                ) { Text("Replace All") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReplaceStep = false }) { Text("Back") }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Backup Verified — Ready to Import") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (payload.checksumVerified) semantic.complete.container else semantic.warning.container,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (payload.checksumVerified) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = if (payload.checksumVerified) semantic.complete.color else semantic.warning.color,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (payload.checksumVerified) {
                                "SHA-256 checksum verified • ${payload.format}"
                            } else {
                                "Valid structure (${payload.format}) • No checksum"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (payload.checksumVerified) semantic.complete.onContainer else semantic.warning.onContainer
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("File: ${payload.sourceFileName}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Created: ${DateUtils.formatDateTime(payload.createdAtMillis)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "Backup v${payload.backupVersion} • App v${payload.appVersion}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Backup Contents", style = MaterialTheme.typography.labelLarge)
                        Text("Employees: ${payload.employees.size}   •   Clients: ${payload.clients.size}", style = MaterialTheme.typography.bodySmall)
                        Text("Orders: ${payload.orders.size} (NOW ${payload.activeCount}, Done ${payload.completedCount}, Canc. ${payload.cancelledCount}, Uncmp. ${payload.uncompletedCount})", style = MaterialTheme.typography.bodySmall)
                        Text("History Events: ${payload.orderHistory.size}   •   Settings: ${payload.settings.size}", style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (payload.warnings.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        payload.warnings.take(3).forEach { w ->
                            Text("• $w", style = MaterialTheme.typography.labelSmall, color = semantic.warning.color)
                        }
                    }
                }

                Text("Choose Import Mode", style = MaterialTheme.typography.labelLarge)

                ImportModeOption(
                    title = "Merge Data (Recommended)",
                    subtitle = "Adds missing records and prevents duplicates by unique ID. Keeps existing data safe.",
                    selected = mode == ImportMode.MERGE,
                    accent = semantic.complete.color,
                    onClick = { mode = ImportMode.MERGE }
                )

                if (mode == ImportMode.MERGE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Update existing if backup is newer",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = updateNewer, onCheckedChange = { updateNewer = it })
                    }
                }

                ImportModeOption(
                    title = "Replace All Data",
                    subtitle = "Replaces local database completely with this backup (auto-saves safety snapshot first).",
                    selected = mode == ImportMode.REPLACE_ALL,
                    accent = semantic.cancelled.color,
                    onClick = { mode = ImportMode.REPLACE_ALL }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (mode == ImportMode.REPLACE_ALL) {
                        confirmReplaceStep = true
                    } else {
                        onConfirm(ImportMode.MERGE, updateNewer)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (mode == ImportMode.REPLACE_ALL) semantic.cancelled.color else semantic.complete.color
                ),
                modifier = Modifier.testTag("apply_import_btn")
            ) {
                Text(if (mode == ImportMode.REPLACE_ALL) "Continue to Replace" else "Merge Safely")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ImportModeOption(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accent else LocalTrustoraColors.current.border)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (selected) Icons.Outlined.RadioButtonChecked else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun BackupSectionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalTrustoraColors.current.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            content()
        }
    }
}

@Composable
private fun ExportRow(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onSave: () -> Unit,
    onShare: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onSave, enabled = enabled) {
            Icon(Icons.Outlined.Download, contentDescription = "Save $title", tint = MaterialTheme.colorScheme.primary)
        }
        IconButton(onClick = onShare, enabled = enabled) {
            Icon(Icons.Outlined.Share, contentDescription = "Share $title", tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun DbCountTile(label: String, count: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold
            ),
            color = Color.White
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD6EA))
    }
}
