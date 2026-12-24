package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.ClientEntity
import com.example.data.db.EmployeeEntity
import com.example.data.db.OrderEntity
import com.example.data.db.OrderHistoryEntity
import com.example.data.export.BackupZipManager
import com.example.data.export.FileShareHelper
import com.example.data.export.PdfReportExporter
import com.example.data.export.XlsxExporter
import com.example.data.model.AgencySettings
import com.example.data.model.BackupPayload
import com.example.data.model.DashboardStats
import com.example.data.model.EmployeeRating
import com.example.data.model.ExportedFileInfo
import com.example.data.model.ImportMode
import com.example.data.model.ImportResult
import com.example.data.model.PeriodReport
import com.example.data.model.ReportPeriod
import com.example.data.repository.TrustoraRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiMessage(
    val text: String,
    val isError: Boolean = false
)

data class ExportState(
    val isWorking: Boolean = false,
    val label: String = "",
    val lastExportedFile: ExportedFileInfo? = null,
    val pendingSaveFile: ExportedFileInfo? = null
)

class TrustoraViewModel(
    application: Application,
    private val repository: TrustoraRepository
) : AndroidViewModel(application) {

    val employees: StateFlow<List<EmployeeEntity>> = repository.employeesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val clients: StateFlow<List<ClientEntity>> = repository.clientsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val orders: StateFlow<List<OrderEntity>> = repository.ordersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val orderHistory: StateFlow<List<OrderHistoryEntity>> = repository.orderHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val agencySettings: StateFlow<AgencySettings> = repository.agencySettingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AgencySettings())

    private val _currentTimeMillis = MutableStateFlow(System.currentTimeMillis())
    val currentTimeMillis: StateFlow<Long> = _currentTimeMillis.asStateFlow()

    val dashboardStats: StateFlow<DashboardStats> = combine(
        orders, employees, clients, _currentTimeMillis
    ) { ord, emp, cli, now ->
        repository.computeDashboardStats(ord, emp, cli, now)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardStats())

    private val _uiMessages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 8)
    val uiMessages = _uiMessages.asSharedFlow()

    private val _exportState = MutableStateFlow(ExportState())
    val exportState: StateFlow<ExportState> = _exportState.asStateFlow()

    private val _backupPreview = MutableStateFlow<BackupPayload?>(null)
    val backupPreview: StateFlow<BackupPayload?> = _backupPreview.asStateFlow()

    private val _lastImportResult = MutableStateFlow<ImportResult?>(null)
    val lastImportResult: StateFlow<ImportResult?> = _lastImportResult.asStateFlow()

    private val _savedFiles = MutableStateFlow<List<ExportedFileInfo>>(emptyList())
    val savedFiles: StateFlow<List<ExportedFileInfo>> = _savedFiles.asStateFlow()

    private val _pendingIncomingImportUri = MutableStateFlow<Uri?>(null)
    val pendingIncomingImportUri: StateFlow<Uri?> = _pendingIncomingImportUri.asStateFlow()

    init {
        refreshSavedFiles()
        // Immediate expiry check on startup + periodic live countdown & auto-expiry ticker
        viewModelScope.launch {
            checkAndExpireOrders(notify = false)
            while (isActive) {
                delay(30_000L)
                _currentTimeMillis.value = System.currentTimeMillis()
                checkAndExpireOrders(notify = true)
            }
        }
    }

    fun refreshSavedFiles() {
        viewModelScope.launch {
            val files = withContext(Dispatchers.IO) {
                FileShareHelper.listSavedFiles(getApplication())
            }
            _savedFiles.value = files
        }
    }

    fun checkAndExpireOrders(notify: Boolean = false) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            _currentTimeMillis.value = now
            val count = runCatching { repository.processExpiredOrders(now) }.getOrDefault(0)
            if (notify && count > 0) {
                emitMessage("$count expired order${if (count == 1) "" else "s"} moved to UNCOMPLETE.")
            }
        }
    }

    fun emitMessage(text: String, isError: Boolean = false) {
        _uiMessages.tryEmit(UiMessage(text, isError))
    }

    // --- Employees ---
    fun addEmployee(
        name: String,
        age: Int,
        gender: String,
        mobile: String,
        rating: EmployeeRating,
        isAvailable: Boolean,
        onDone: (EmployeeEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val created = repository.addEmployee(name, age, gender, mobile, rating, isAvailable)
            emitMessage("Added employee ${created.employeeId} (${created.name}).")
            onDone(created)
        }
    }

    fun updateEmployee(employee: EmployeeEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateEmployee(employee)
            emitMessage("Updated ${employee.employeeId}.")
            onDone()
        }
    }

    fun updateEmployeeRating(employeeId: String, rating: EmployeeRating) {
        viewModelScope.launch {
            repository.updateEmployeeRating(employeeId, rating)
            emitMessage("$employeeId rating set to ${rating.label}.")
        }
    }

    fun updateEmployeeAvailability(employeeId: String, available: Boolean) {
        viewModelScope.launch {
            repository.updateEmployeeAvailability(employeeId, available)
        }
    }

    fun deleteEmployee(employeeId: String) {
        viewModelScope.launch {
            repository.deleteEmployee(employeeId)
            emitMessage("Deleted employee $employeeId.")
        }
    }

    // --- Clients ---
    fun addClient(
        name: String,
        clientType: String,
        location: String,
        contactPerson: String,
        mobile: String,
        onDone: (ClientEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val created = repository.addClient(name, clientType, location, contactPerson, mobile)
            emitMessage("Added client ${created.clientId} (${created.name}).")
            onDone(created)
        }
    }

    fun updateClient(client: ClientEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateClient(client)
            emitMessage("Updated ${client.clientId}.")
            onDone()
        }
    }

    fun deleteClient(clientId: String) {
        viewModelScope.launch {
            repository.deleteClient(clientId)
            emitMessage("Deleted client $clientId.")
        }
    }

    // --- Orders ---
    fun createOrder(
        client: ClientEntity,
        categories: List<String>,
        requiredQuantity: Int,
        assignedEmployeeIds: List<String>,
        startTimeMillis: Long,
        durationDays: Int,
        notes: String,
        onDone: (OrderEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val created = repository.createOrder(
                client = client,
                categories = categories,
                requiredQuantity = requiredQuantity,
                assignedEmployeeIds = assignedEmployeeIds,
                startTimeMillis = startTimeMillis,
                durationDays = durationDays,
                notes = notes
            )
            emitMessage("Order ${created.orderId} created (${created.status}).")
            onDone(created)
        }
    }

    fun updateOrder(
        orderId: String,
        client: ClientEntity,
        categories: List<String>,
        requiredQuantity: Int,
        assignedEmployeeIds: List<String>,
        startTimeMillis: Long,
        durationDays: Int,
        notes: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateOrderDetails(
                orderId = orderId,
                client = client,
                categories = categories,
                requiredQuantity = requiredQuantity,
                assignedEmployeeIds = assignedEmployeeIds,
                startTimeMillis = startTimeMillis,
                durationDays = durationDays,
                notes = notes
            )
            emitMessage("Updated order $orderId.")
            onDone()
        }
    }

    fun completeOrder(orderId: String, note: String = "") {
        viewModelScope.launch {
            repository.completeOrder(orderId, note)
            emitMessage("Order $orderId marked COMPLETE.")
        }
    }

    fun cancelOrder(orderId: String, reason: String) {
        viewModelScope.launch {
            repository.cancelOrder(orderId, reason)
            emitMessage("Order $orderId moved to CANCELLED.")
        }
    }

    fun extendUncompleteOrder(orderId: String, addDays: Int, extendFromNow: Boolean, note: String) {
        viewModelScope.launch {
            repository.extendUncompleteOrder(orderId, addDays, extendFromNow, note)
            emitMessage("Order $orderId extended by +$addDays day${if (addDays == 1) "" else "s"}.")
        }
    }

    fun reopenCancelledOrder(orderId: String, durationDays: Int) {
        viewModelScope.launch {
            repository.reopenCancelledOrder(orderId, durationDays)
            emitMessage("Order $orderId reopened to NOW.")
        }
    }

    // --- Settings ---
    fun saveSettings(settings: AgencySettings) {
        viewModelScope.launch {
            repository.updateAgencySettings(settings)
            emitMessage("Agency settings saved offline.")
        }
    }

    // --- Reports ---
    fun computeReport(
        period: ReportPeriod,
        customStart: Long? = null,
        customEnd: Long? = null
    ): PeriodReport {
        return repository.computePeriodReport(
            period = period,
            orders = orders.value,
            employees = employees.value,
            clients = clients.value,
            customStartMillis = customStart,
            customEndMillis = customEnd,
            nowMillis = _currentTimeMillis.value
        )
    }

    // --- Exports (ZIP Backup, XLSX Excel, PDF Reports) ---
    fun createAndHandleFullBackup(shareDirectly: Boolean, preferWhatsApp: Boolean = false, onSaveReady: (ExportedFileInfo) -> Unit = {}) {
        viewModelScope.launch {
            _exportState.value = _exportState.value.copy(isWorking = true, label = "Creating ZIP backup...")
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val emps = repository.getAllEmployees()
                    val clis = repository.getAllClients()
                    val ords = repository.getAllOrders()
                    val hist = repository.getAllOrderHistory()
                    val sets = repository.getAllSettings()
                    BackupZipManager.exportToCacheZip(getApplication(), emps, clis, ords, hist, sets)
                }
            }
            result.onSuccess { exported ->
                repository.recordBackupExport("ZIP + JSON", exported.createdAtMillis)
                refreshSavedFiles()
                _exportState.value = ExportState(
                    isWorking = false,
                    lastExportedFile = exported,
                    pendingSaveFile = if (!shareDirectly) exported else null
                )
                if (shareDirectly) {
                    val ok = FileShareHelper.shareFile(
                        context = getApplication(),
                        exported = exported,
                        shareTitle = "Share TRUSTORA Backup ZIP",
                        messageText = "TRUSTORA Backup ZIP (${exported.fileName}). Open TRUSTORA -> Data & Backup -> Import Backup to restore.",
                        preferWhatsApp = preferWhatsApp
                    )
                    if (!ok) {
                        emitMessage("Could not launch share sheet. File ready to save.", isError = true)
                    } else {
                        emitMessage("Backup ZIP ready to share.")
                    }
                } else {
                    onSaveReady(exported)
                }
            }.onFailure { err ->
                _exportState.value = _exportState.value.copy(isWorking = false)
                emitMessage("Backup failed: ${err.message}", isError = true)
            }
        }
    }

    fun exportXlsx(
        kind: XlsxExportKind,
        report: PeriodReport? = null,
        shareDirectly: Boolean,
        onSaveReady: (ExportedFileInfo) -> Unit = {}
    ) {
        viewModelScope.launch {
            _exportState.value = _exportState.value.copy(isWorking = true, label = "Generating Excel (.xlsx)...")
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val ctx = getApplication<Application>()
                    val emps = repository.getAllEmployees()
                    val clis = repository.getAllClients()
                    val ords = repository.getAllOrders()
                    val hist = repository.getAllOrderHistory()
                    when (kind) {
                        XlsxExportKind.EMPLOYEES -> XlsxExporter.exportEmployees(ctx, emps)
                        XlsxExportKind.CLIENTS -> XlsxExporter.exportClients(ctx, clis, ords)
                        XlsxExportKind.ORDERS -> XlsxExporter.exportOrders(ctx, ords, emps)
                        XlsxExportKind.REPORT -> {
                            val r = report ?: repository.computePeriodReport(ReportPeriod.MONTHLY, ords, emps, clis)
                            XlsxExporter.exportReport(ctx, r, emps)
                        }
                        XlsxExportKind.COMPLETE_WORKBOOK -> XlsxExporter.exportCompleteWorkbook(ctx, emps, clis, ords, hist)
                    }
                }
            }
            result.onSuccess { exported ->
                refreshSavedFiles()
                _exportState.value = ExportState(
                    isWorking = false,
                    lastExportedFile = exported,
                    pendingSaveFile = if (!shareDirectly) exported else null
                )
                if (shareDirectly) {
                    FileShareHelper.shareFile(
                        context = getApplication(),
                        exported = exported,
                        shareTitle = "Share Excel Export"
                    )
                    emitMessage("Excel file created: ${exported.fileName}")
                } else {
                    onSaveReady(exported)
                }
            }.onFailure { err ->
                _exportState.value = _exportState.value.copy(isWorking = false)
                emitMessage("Excel export failed: ${err.message}", isError = true)
            }
        }
    }

    fun exportPdf(
        report: PeriodReport,
        includeDirectory: Boolean = false,
        shareDirectly: Boolean,
        onSaveReady: (ExportedFileInfo) -> Unit = {}
    ) {
        viewModelScope.launch {
            _exportState.value = _exportState.value.copy(isWorking = true, label = "Generating PDF report...")
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val ctx = getApplication<Application>()
                    val emps = repository.getAllEmployees()
                    val clis = repository.getAllClients()
                    PdfReportExporter.exportReportPdf(
                        context = ctx,
                        report = report,
                        employees = emps,
                        clients = clis,
                        settings = agencySettings.value,
                        includeDirectory = includeDirectory
                    )
                }
            }
            result.onSuccess { exported ->
                refreshSavedFiles()
                _exportState.value = ExportState(
                    isWorking = false,
                    lastExportedFile = exported,
                    pendingSaveFile = if (!shareDirectly) exported else null
                )
                if (shareDirectly) {
                    FileShareHelper.shareFile(
                        context = getApplication(),
                        exported = exported,
                        shareTitle = "Share PDF Report"
                    )
                    emitMessage("PDF report created: ${exported.fileName}")
                } else {
                    onSaveReady(exported)
                }
            }.onFailure { err ->
                _exportState.value = _exportState.value.copy(isWorking = false)
                emitMessage("PDF export failed: ${err.message}", isError = true)
            }
        }
    }

    fun savePendingFileToUri(uri: Uri) {
        val pending = _exportState.value.pendingSaveFile ?: _exportState.value.lastExportedFile ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                FileShareHelper.copyCacheFileToUri(getApplication(), pending.cacheFilePath, uri)
            }
            result.onSuccess {
                _exportState.value = _exportState.value.copy(pendingSaveFile = null)
                emitMessage("Saved ${pending.fileName} to your device.")
            }.onFailure { err ->
                emitMessage("Failed to save file: ${err.message}", isError = true)
            }
        }
    }

    fun clearPendingSave() {
        _exportState.value = _exportState.value.copy(pendingSaveFile = null)
    }

    fun shareLastExported(preferWhatsApp: Boolean = false) {
        val file = _exportState.value.lastExportedFile ?: return
        shareExistingFile(file, preferWhatsApp)
    }

    fun prepareSaveExistingFile(file: ExportedFileInfo, onSaveReady: (ExportedFileInfo) -> Unit) {
        _exportState.value = _exportState.value.copy(
            lastExportedFile = file,
            pendingSaveFile = file
        )
        onSaveReady(file)
    }

    fun shareExistingFile(file: ExportedFileInfo, preferWhatsApp: Boolean = false) {
        val msg = if (file.fileName.endsWith(".zip", ignoreCase = true)) {
            "TRUSTORA Backup ZIP (${file.fileName}). Open TRUSTORA -> Data & Backup -> Import Backup to restore."
        } else null
        val ok = FileShareHelper.shareFile(
            context = getApplication(),
            exported = file,
            shareTitle = "Share ${file.fileName}",
            messageText = msg,
            preferWhatsApp = preferWhatsApp
        )
        if (!ok) emitMessage("Could not share file.", isError = true)
    }

    fun openExistingFile(file: ExportedFileInfo) {
        val ok = FileShareHelper.openFile(getApplication(), file)
        if (!ok) {
            emitMessage("No app found to open this file type. Use Export / Save or Share.", isError = true)
        }
    }

    fun deleteExistingFile(file: ExportedFileInfo) {
        viewModelScope.launch {
            val deleted = withContext(Dispatchers.IO) {
                FileShareHelper.deleteSavedFile(getApplication(), file.cacheFilePath)
            }
            if (deleted) {
                if (_exportState.value.lastExportedFile?.cacheFilePath == file.cacheFilePath) {
                    _exportState.value = _exportState.value.copy(lastExportedFile = null)
                }
                if (_exportState.value.pendingSaveFile?.cacheFilePath == file.cacheFilePath) {
                    _exportState.value = _exportState.value.copy(pendingSaveFile = null)
                }
                refreshSavedFiles()
                emitMessage("Deleted ${file.fileName}.")
            } else {
                emitMessage("Could not delete ${file.fileName}.", isError = true)
            }
        }
    }

    // --- Import Backup ---
    fun queueIncomingBackupUri(uri: Uri) {
        _pendingIncomingImportUri.value = uri
    }

    fun consumeIncomingBackupUri() {
        _pendingIncomingImportUri.value = null
    }

    fun inspectBackupFile(file: ExportedFileInfo) {
        viewModelScope.launch {
            _exportState.value = _exportState.value.copy(isWorking = true, label = "Validating backup file...")
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val f = java.io.File(file.cacheFilePath)
                    require(f.exists()) { "Backup file no longer exists." }
                    f.inputStream().use { BackupZipManager.parseAndValidateBackup(it, file.fileName).getOrThrow() }
                }
            }
            _exportState.value = _exportState.value.copy(isWorking = false)
            result.onSuccess { payload ->
                _backupPreview.value = payload
            }.onFailure { err ->
                emitMessage("Invalid backup: ${err.message}", isError = true)
            }
        }
    }

    fun inspectBackupUri(uri: Uri) {
        viewModelScope.launch {
            _exportState.value = _exportState.value.copy(isWorking = true, label = "Validating backup file...")
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val ctx = getApplication<Application>()
                    val name = FileShareHelper.queryDisplayName(ctx, uri)
                    val stream = ctx.contentResolver.openInputStream(uri)
                        ?: error("Unable to open the selected file. Try downloading it to your phone first and selecting again.")
                    stream.use { BackupZipManager.parseAndValidateBackup(it, name).getOrThrow() }
                }
            }
            _exportState.value = _exportState.value.copy(isWorking = false)
            result.onSuccess { payload ->
                _backupPreview.value = payload
            }.onFailure { err ->
                emitMessage("Invalid backup: ${err.message}", isError = true)
            }
        }
    }

    fun dismissBackupPreview() {
        _backupPreview.value = null
    }

    fun confirmImport(mode: ImportMode, updateExistingIfNewer: Boolean) {
        val payload = _backupPreview.value ?: return
        viewModelScope.launch {
            _exportState.value = _exportState.value.copy(
                isWorking = true,
                label = if (mode == ImportMode.REPLACE_ALL) "Protecting data & restoring..." else "Merging records..."
            )
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    var safetyFileName: String? = null
                    if (mode == ImportMode.REPLACE_ALL) {
                        val existing = repository.getAllOrders().isNotEmpty() ||
                            repository.getAllEmployees().isNotEmpty() ||
                            repository.getAllClients().isNotEmpty()
                        if (existing) {
                            val safety = BackupZipManager.writeSafetyBackup(
                                context = getApplication(),
                                employees = repository.getAllEmployees(),
                                clients = repository.getAllClients(),
                                orders = repository.getAllOrders(),
                                history = repository.getAllOrderHistory(),
                                settings = repository.getAllSettings()
                            )
                            safetyFileName = safety.name
                        }
                    }
                    repository.applyBackup(
                        payload = payload,
                        mode = mode,
                        updateExistingIfNewer = updateExistingIfNewer,
                        safetyBackupFile = safetyFileName
                    )
                }
            }
            _exportState.value = _exportState.value.copy(isWorking = false)
            _backupPreview.value = null
            refreshSavedFiles()
            result.onSuccess { importResult ->
                _lastImportResult.value = importResult
                val totalAdded = importResult.employeesAdded + importResult.clientsAdded + importResult.ordersAdded
                emitMessage(
                    if (mode == ImportMode.REPLACE_ALL) {
                        "Restore complete: ${importResult.ordersAdded} orders, ${importResult.employeesAdded} staff, ${importResult.clientsAdded} clients."
                    } else {
                        "Merge complete: +$totalAdded new records imported (duplicates prevented)."
                    }
                )
            }.onFailure { err ->
                emitMessage("Restore failed safely (existing data unchanged): ${err.message}", isError = true)
            }
        }
    }

    fun dismissImportResult() {
        _lastImportResult.value = null
    }
}

enum class XlsxExportKind {
    EMPLOYEES,
    CLIENTS,
    ORDERS,
    REPORT,
    COMPLETE_WORKBOOK
}
