package com.example

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.IntentCompat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.db.OrderEntity
import com.example.data.export.BackupZipManager
import com.example.data.export.PdfReportExporter
import com.example.data.export.XlsxExporter
import com.example.data.model.OrderStatus
import com.example.data.model.ReportPeriod
import com.example.data.repository.TrustoraRepository
import com.example.ui.screens.ClientsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DataBackupScreen
import com.example.ui.screens.EmployeesScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.OrderEditorScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.TrustoraTheme
import com.example.ui.viewmodel.TrustoraViewModel

enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("Home", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_home"),
    ORDERS("Orders", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_orders"),
    STAFF("Staff", Icons.Filled.Groups, Icons.Outlined.Groups, "nav_staff"),
    CLIENTS("Clients", Icons.Filled.Business, Icons.Outlined.Business, "nav_clients"),
    MORE("More", Icons.Filled.MoreHoriz, Icons.Outlined.MoreHoriz, "nav_more")
}

sealed interface SubScreen {
    data object None : SubScreen
    data class OrderEditor(
        val editingOrder: OrderEntity? = null,
        val duplicateFrom: OrderEntity? = null
    ) : SubScreen
    data class Reports(val initialPeriod: ReportPeriod = ReportPeriod.MONTHLY) : SubScreen
    data object DataBackup : SubScreen
    data object Settings : SubScreen
}

class TrustoraViewModelFactory(
    private val app: Application,
    private val repo: TrustoraRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TrustoraViewModel::class.java)) {
            return TrustoraViewModel(app, repo) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

class MainActivity : ComponentActivity() {
    private var activeViewModel: TrustoraViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as TrustoraApplication
        val factory = TrustoraViewModelFactory(app, app.repository)
        val initialBackupUri = extractIncomingBackupUri(intent)

        setContent {
            TrustoraTheme {
                val vm: TrustoraViewModel = viewModel(factory = factory)
                LaunchedEffect(vm) {
                    activeViewModel = vm
                    if (initialBackupUri != null) {
                        vm.queueIncomingBackupUri(initialBackupUri)
                    }
                }
                TrustoraAppShell(viewModel = vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractIncomingBackupUri(intent)?.let { uri ->
            activeViewModel?.queueIncomingBackupUri(uri)
        }
    }

    private fun extractIncomingBackupUri(intent: Intent?): Uri? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> {
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            }
            else -> null
        }
    }
}

@Composable
fun TrustoraAppShell(viewModel: TrustoraViewModel) {
    val employees by viewModel.employees.collectAsStateWithLifecycle()
    val clients by viewModel.clients.collectAsStateWithLifecycle()
    val orders by viewModel.orders.collectAsStateWithLifecycle()
    val orderHistory by viewModel.orderHistory.collectAsStateWithLifecycle()
    val settings by viewModel.agencySettings.collectAsStateWithLifecycle()
    val stats by viewModel.dashboardStats.collectAsStateWithLifecycle()
    val nowMillis by viewModel.currentTimeMillis.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val savedFiles by viewModel.savedFiles.collectAsStateWithLifecycle()
    val backupPreview by viewModel.backupPreview.collectAsStateWithLifecycle()
    val lastImportResult by viewModel.lastImportResult.collectAsStateWithLifecycle()
    val pendingIncomingUri by viewModel.pendingIncomingImportUri.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var selectedOrderStatus by remember { mutableStateOf(OrderStatus.NOW) }
    var subScreen by remember { mutableStateOf<SubScreen>(SubScreen.None) }
    var openAddStaffOnEntry by remember { mutableStateOf(false) }
    var openAddClientOnEntry by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    // Automatically re-check expired active orders whenever app resumes
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.checkAndExpireOrders(notify = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.uiMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg.text)
        }
    }

    // SAF Document Launchers (Zero broad storage permissions required!)
    val saveZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(BackupZipManager.MIME_ZIP)
    ) { uri ->
        if (uri != null) viewModel.savePendingFileToUri(uri) else viewModel.clearPendingSave()
    }

    val saveXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(XlsxExporter.MIME_XLSX)
    ) { uri ->
        if (uri != null) viewModel.savePendingFileToUri(uri) else viewModel.clearPendingSave()
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(PdfReportExporter.MIME_PDF)
    ) { uri ->
        if (uri != null) viewModel.savePendingFileToUri(uri) else viewModel.clearPendingSave()
    }

    val saveGenericLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri != null) viewModel.savePendingFileToUri(uri) else viewModel.clearPendingSave()
    }

    LaunchedEffect(pendingIncomingUri) {
        val uri = pendingIncomingUri ?: return@LaunchedEffect
        subScreen = SubScreen.DataBackup
        viewModel.inspectBackupUri(uri)
        viewModel.consumeIncomingBackupUri()
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.inspectBackupUri(uri)
    }

    val getContentBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) viewModel.inspectBackupUri(uri)
    }

    // Back handler on non-home tabs returns to Home cleanly
    BackHandler(enabled = subScreen is SubScreen.None && currentTab != MainTab.HOME) {
        currentTab = MainTab.HOME
    }

    val dailyReport = remember(orders, employees, clients, nowMillis) {
        viewModel.computeReport(ReportPeriod.DAILY)
    }
    val weeklyReport = remember(orders, employees, clients, nowMillis) {
        viewModel.computeReport(ReportPeriod.WEEKLY)
    }
    val monthlyReport = remember(orders, employees, clients, nowMillis) {
        viewModel.computeReport(ReportPeriod.MONTHLY)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(snackbarData = data)
                }
            },
            bottomBar = {
                if (!useRail && subScreen is SubScreen.None) {
                    NavigationBar {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && subScreen is SubScreen.None) {
                    NavigationRail {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (val activeSub = subScreen) {
                        is SubScreen.OrderEditor -> {
                            OrderEditorScreen(
                                editingOrder = activeSub.editingOrder,
                                duplicateFromOrder = activeSub.duplicateFrom,
                                clients = clients,
                                employees = employees,
                                allOrders = orders,
                                defaultDurationDays = settings.defaultDurationDays,
                                onQuickAddClient = { name, type, loc, contact, mobile, onDone ->
                                    viewModel.addClient(name, type, loc, contact, mobile, onDone)
                                },
                                onSaveOrder = { existingId, client, cats, qty, empIds, start, days, notes ->
                                    if (existingId == null) {
                                        viewModel.createOrder(client, cats, qty, empIds, start, days, notes) { created ->
                                            selectedOrderStatus = created.statusEnum()
                                            currentTab = MainTab.ORDERS
                                            subScreen = SubScreen.None
                                        }
                                    } else {
                                        viewModel.updateOrder(existingId, client, cats, qty, empIds, start, days, notes) {
                                            subScreen = SubScreen.None
                                        }
                                    }
                                },
                                onBack = { subScreen = SubScreen.None }
                            )
                        }

                        is SubScreen.Reports -> {
                            ReportsScreen(
                                initialPeriod = activeSub.initialPeriod,
                                computeReport = { period, start, end ->
                                    viewModel.computeReport(period, start, end)
                                },
                                onExportPdf = { report, share ->
                                    viewModel.exportPdf(report, includeDirectory = false, shareDirectly = share) { exported ->
                                        savePdfLauncher.launch(exported.fileName)
                                    }
                                },
                                onExportXlsx = { report, share ->
                                    viewModel.exportXlsx(
                                        kind = com.example.ui.viewmodel.XlsxExportKind.REPORT,
                                        report = report,
                                        shareDirectly = share
                                    ) { exported ->
                                        saveXlsxLauncher.launch(exported.fileName)
                                    }
                                },
                                onBack = { subScreen = SubScreen.None }
                            )
                        }

                        is SubScreen.DataBackup -> {
                            DataBackupScreen(
                                settings = settings,
                                employeeCount = employees.size,
                                clientCount = clients.size,
                                orderCount = orders.size,
                                historyCount = orderHistory.size,
                                exportState = exportState,
                                savedFiles = savedFiles,
                                backupPreview = backupPreview,
                                lastImportResult = lastImportResult,
                                onExportZipSave = {
                                    viewModel.createAndHandleFullBackup(shareDirectly = false) { exported ->
                                        saveZipLauncher.launch(exported.fileName)
                                    }
                                },
                                onShareZipWhatsApp = {
                                    viewModel.createAndHandleFullBackup(shareDirectly = true, preferWhatsApp = true)
                                },
                                onShareZipAny = {
                                    viewModel.createAndHandleFullBackup(shareDirectly = true, preferWhatsApp = false)
                                },
                                onPickBackupFile = {
                                    // Use universal */* filter so .zip/.json files from WhatsApp or Downloads are never greyed out
                                    openBackupLauncher.launch(arrayOf("*/*"))
                                },
                                onBrowseBackupAlt = {
                                    getContentBackupLauncher.launch("*/*")
                                },
                                onConfirmImport = { mode, updateNewer ->
                                    viewModel.confirmImport(mode, updateNewer)
                                },
                                onDismissBackupPreview = { viewModel.dismissBackupPreview() },
                                onDismissImportResult = { viewModel.dismissImportResult() },
                                onExportXlsx = { kind, share ->
                                    viewModel.exportXlsx(
                                        kind = kind,
                                        report = monthlyReport,
                                        shareDirectly = share
                                    ) { exported ->
                                        saveXlsxLauncher.launch(exported.fileName)
                                    }
                                },
                                onExportPdf = { period, includeDir, share ->
                                    val report = viewModel.computeReport(period)
                                    viewModel.exportPdf(report, includeDirectory = includeDir, shareDirectly = share) { exported ->
                                        savePdfLauncher.launch(exported.fileName)
                                    }
                                },
                                onRefreshSavedFiles = { viewModel.refreshSavedFiles() },
                                onExportSavedFile = { file ->
                                    viewModel.prepareSaveExistingFile(file) { ready ->
                                        when {
                                            ready.fileName.endsWith(".zip", ignoreCase = true) -> saveZipLauncher.launch(ready.fileName)
                                            ready.fileName.endsWith(".xlsx", ignoreCase = true) -> saveXlsxLauncher.launch(ready.fileName)
                                            ready.fileName.endsWith(".pdf", ignoreCase = true) -> savePdfLauncher.launch(ready.fileName)
                                            else -> saveGenericLauncher.launch(ready.fileName)
                                        }
                                    }
                                },
                                onShareSavedFile = { file -> viewModel.shareExistingFile(file) },
                                onOpenSavedFile = { file -> viewModel.openExistingFile(file) },
                                onRestoreSavedFile = { file -> viewModel.inspectBackupFile(file) },
                                onDeleteSavedFile = { file -> viewModel.deleteExistingFile(file) },
                                onBack = { subScreen = SubScreen.None }
                            )
                        }

                        is SubScreen.Settings -> {
                            SettingsScreen(
                                settings = settings,
                                onSave = { viewModel.saveSettings(it) },
                                onBack = { subScreen = SubScreen.None }
                            )
                        }

                        SubScreen.None -> {
                            when (currentTab) {
                                MainTab.HOME -> DashboardScreen(
                                    settings = settings,
                                    stats = stats,
                                    dailyReport = dailyReport,
                                    weeklyReport = weeklyReport,
                                    monthlyReport = monthlyReport,
                                    onOpenOrderStatus = { st ->
                                        selectedOrderStatus = st
                                        currentTab = MainTab.ORDERS
                                    },
                                    onCreateOrder = { subScreen = SubScreen.OrderEditor() },
                                    onOpenStaff = { currentTab = MainTab.STAFF },
                                    onAddStaff = {
                                        openAddStaffOnEntry = true
                                        currentTab = MainTab.STAFF
                                    },
                                    onOpenClients = { currentTab = MainTab.CLIENTS },
                                    onAddClient = {
                                        openAddClientOnEntry = true
                                        currentTab = MainTab.CLIENTS
                                    },
                                    onOpenReports = { period -> subScreen = SubScreen.Reports(period) },
                                    onOpenBackup = { subScreen = SubScreen.DataBackup }
                                )

                                MainTab.ORDERS -> OrdersScreen(
                                    selectedStatus = selectedOrderStatus,
                                    onSelectStatus = { selectedOrderStatus = it },
                                    orders = orders,
                                    employees = employees,
                                    allHistory = orderHistory,
                                    currentTimeMillis = nowMillis,
                                    onCreateOrder = { subScreen = SubScreen.OrderEditor() },
                                    onEditOrder = { o -> subScreen = SubScreen.OrderEditor(editingOrder = o) },
                                    onDuplicateOrder = { o -> subScreen = SubScreen.OrderEditor(duplicateFrom = o) },
                                    onCompleteOrder = { id, note -> viewModel.completeOrder(id, note) },
                                    onCancelOrder = { id, reason -> viewModel.cancelOrder(id, reason) },
                                    onExtendOrder = { id, addDays, fromNow, note ->
                                        viewModel.extendUncompleteOrder(id, addDays, fromNow, note)
                                    },
                                    onReopenOrder = { id, days -> viewModel.reopenCancelledOrder(id, days) },
                                    onRefreshExpiry = { viewModel.checkAndExpireOrders(notify = true) }
                                )

                                MainTab.STAFF -> EmployeesScreen(
                                    employees = employees,
                                    orders = orders,
                                    openAddImmediately = openAddStaffOnEntry,
                                    onConsumeOpenAdd = { openAddStaffOnEntry = false },
                                    onAddEmployee = { name, age, gender, mobile, rating, avail ->
                                        viewModel.addEmployee(name, age, gender, mobile, rating, avail)
                                    },
                                    onUpdateEmployee = { viewModel.updateEmployee(it) },
                                    onUpdateRating = { id, rating -> viewModel.updateEmployeeRating(id, rating) },
                                    onUpdateAvailability = { id, avail -> viewModel.updateEmployeeAvailability(id, avail) },
                                    onDeleteEmployee = { id -> viewModel.deleteEmployee(id) }
                                )

                                MainTab.CLIENTS -> ClientsScreen(
                                    clients = clients,
                                    orders = orders,
                                    openAddImmediately = openAddClientOnEntry,
                                    onConsumeOpenAdd = { openAddClientOnEntry = false },
                                    onAddClient = { name, type, loc, contact, mobile ->
                                        viewModel.addClient(name, type, loc, contact, mobile)
                                    },
                                    onUpdateClient = { viewModel.updateClient(it) },
                                    onDeleteClient = { id -> viewModel.deleteClient(id) }
                                )

                                MainTab.MORE -> MoreHubScreen(
                                    settings = settings,
                                    onOpenReports = { subScreen = SubScreen.Reports(ReportPeriod.MONTHLY) },
                                    onOpenDataBackup = { subScreen = SubScreen.DataBackup },
                                    onOpenSettings = { subScreen = SubScreen.Settings }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
