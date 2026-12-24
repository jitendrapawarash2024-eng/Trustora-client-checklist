package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.db.ClientEntity
import com.example.data.db.EmployeeEntity
import com.example.data.db.OrderEntity
import com.example.data.model.AgencyCatalogs
import com.example.data.model.OrderStatus
import com.example.data.util.DateUtils
import com.example.data.util.ListJsonCodec
import com.example.ui.components.AvailabilityBadge
import com.example.ui.components.MonoIdBadge
import com.example.ui.components.RatingPill
import com.example.ui.components.TrustoraSearchBar
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalTrustoraColors
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OrderEditorScreen(
    editingOrder: OrderEntity?,
    duplicateFromOrder: OrderEntity?,
    clients: List<ClientEntity>,
    employees: List<EmployeeEntity>,
    allOrders: List<OrderEntity>,
    defaultDurationDays: Int,
    onQuickAddClient: (String, String, String, String, String, (ClientEntity) -> Unit) -> Unit,
    onSaveOrder: (
        existingOrderId: String?,
        client: ClientEntity,
        categories: List<String>,
        requiredQuantity: Int,
        assignedEmployeeIds: List<String>,
        startTimeMillis: Long,
        durationDays: Int,
        notes: String
    ) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val seedOrder = editingOrder ?: duplicateFromOrder
    val isEditing = editingOrder != null

    var selectedClientId by remember { mutableStateOf(seedOrder?.clientId) }
    val selectedClient = clients.firstOrNull { it.clientId == selectedClientId }

    var selectedCategories by remember {
        mutableStateOf(
            if (seedOrder != null) ListJsonCodec.decode(seedOrder.requiredCategoriesJson).toSet()
            else emptySet()
        )
    }
    var customCategoryText by remember { mutableStateOf("") }
    var customCategories by remember {
        val extras = if (seedOrder != null) {
            ListJsonCodec.decode(seedOrder.requiredCategoriesJson)
                .filterNot { AgencyCatalogs.defaultCategories.contains(it) }
        } else emptyList()
        mutableStateOf(extras)
    }

    var requiredQuantity by remember { mutableIntStateOf(seedOrder?.requiredQuantity ?: 1) }
    var selectedEmployeeIds by remember {
        mutableStateOf(
            if (seedOrder != null) ListJsonCodec.decode(seedOrder.assignedEmployeeIdsJson).toSet()
            else emptySet()
        )
    }

    var startTimeMillis by remember {
        mutableLongStateOf(
            if (isEditing && editingOrder != null) editingOrder.startTimeMillis
            else System.currentTimeMillis()
        )
    }
    var durationDays by remember {
        mutableIntStateOf(seedOrder?.durationDays ?: defaultDurationDays.coerceAtLeast(1))
    }
    var durationInput by remember { mutableStateOf(durationDays.toString()) }
    var notes by remember { mutableStateOf(seedOrder?.notes ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    var showClientPicker by remember { mutableStateOf(false) }
    var showQuickAddClient by remember { mutableStateOf(false) }
    var showEmployeePicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val calculatedExpiry = remember(startTimeMillis, durationDays) {
        DateUtils.calculateExpiry(startTimeMillis, durationDays)
    }

    val activeAssignmentsByEmp = remember(allOrders, editingOrder) {
        val map = mutableMapOf<String, MutableList<String>>()
        allOrders.filter {
            it.status == OrderStatus.NOW.name && it.orderId != editingOrder?.orderId
        }.forEach { o ->
            ListJsonCodec.decode(o.assignedEmployeeIdsJson).forEach { id ->
                map.getOrPut(id) { mutableListOf() }.add(o.orderId)
            }
        }
        map
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isEditing) "Edit ${editingOrder?.orderId}" else "New Service Order",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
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
                .padding(top = innerPadding.calculateTopPadding(), bottom = innerPadding.calculateBottomPadding()),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Client Selection
            item {
                FormCard(title = "1. Client / Hotel Details") {
                    if (selectedClient != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MonoIdBadge(id = selectedClient.clientId)
                                    Text(
                                        selectedClient.clientType,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(selectedClient.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${selectedClient.contactPerson} • ${selectedClient.mobile}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (selectedClient.location.isNotBlank()) {
                                    Text(
                                        selectedClient.location,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else if (seedOrder != null && isEditing) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = LocalTrustoraColors.current.warning.container,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Original client record was removed. Snapshot: ${seedOrder.clientNameSnapshot}. Please select a client to save.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LocalTrustoraColors.current.warning.onContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showClientPicker = true },
                            modifier = Modifier.weight(1f).testTag("pick_client_button")
                        ) {
                            Icon(Icons.Outlined.Business, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (selectedClient == null) "Select Client" else "Change Client")
                        }
                        OutlinedButton(
                            onClick = { showQuickAddClient = true },
                            modifier = Modifier.testTag("quick_add_client_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("New")
                        }
                    }
                }
            }

            // Categories & Quantity
            item {
                FormCard(title = "2. Required Staff & Categories") {
                    val allCategories = AgencyCatalogs.defaultCategories + customCategories
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        allCategories.forEach { cat ->
                            val selected = selectedCategories.contains(cat)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedCategories = if (selected) selectedCategories - cat else selectedCategories + cat
                                    validationError = null
                                },
                                label = { Text(cat) },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customCategoryText,
                            onValueChange = { customCategoryText = it },
                            label = { Text("Custom Category") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                val cleaned = customCategoryText.trim()
                                if (cleaned.isNotEmpty()) {
                                    if (!allCategories.any { it.equals(cleaned, ignoreCase = true) }) {
                                        customCategories = customCategories + cleaned
                                    }
                                    selectedCategories = selectedCategories + cleaned
                                    customCategoryText = ""
                                }
                            }
                        ) {
                            Text("Add")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Required Quantity", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Total staff needed for this order",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (requiredQuantity > 1) requiredQuantity-- }
                            ) {
                                Icon(Icons.Outlined.Remove, contentDescription = "Decrease quantity")
                            }
                            Text(
                                text = requiredQuantity.toString(),
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                            IconButton(
                                onClick = { if (requiredQuantity < 99) requiredQuantity++ }
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = "Increase quantity")
                            }
                        }
                    }
                }
            }

            // Assign Employees
            item {
                FormCard(title = "3. Assign Employees (${selectedEmployeeIds.size} / $requiredQuantity)") {
                    if (selectedEmployeeIds.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            selectedEmployeeIds.sorted().forEach { empId ->
                                val emp = employees.firstOrNull { it.employeeId == empId }
                                FilterChip(
                                    selected = true,
                                    onClick = { selectedEmployeeIds = selectedEmployeeIds - empId },
                                    label = {
                                        Text(
                                            text = if (emp != null) "$empId • ${emp.name}" else empId,
                                            maxLines = 1
                                        )
                                    }
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "No employees selected yet. You can assign staff now or update later.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedButton(
                        onClick = { showEmployeePicker = true },
                        modifier = Modifier.fillMaxWidth().testTag("pick_employees_button")
                    ) {
                        Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Select Employees by ID")
                    }
                }
            }

            // Start Date/Time, Duration, Auto Expiry
            item {
                FormCard(title = "4. Schedule & Expiry (Auto-Calculated)") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(DateUtils.formatDate(startTimeMillis))
                        }
                        OutlinedButton(
                            onClick = { showTimePicker = true },
                            modifier = Modifier.weight(0.85f)
                        ) {
                            Icon(Icons.Outlined.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(DateUtils.formatTime(startTimeMillis))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = durationInput,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(3)
                                durationInput = digits
                                digits.toIntOrNull()?.takeIf { it >= 1 }?.let { durationDays = it }
                            },
                            label = { Text("Working Duration (Days)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).testTag("order_duration_input")
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    if (durationDays > 1) {
                                        durationDays--
                                        durationInput = durationDays.toString()
                                    }
                                }
                            ) {
                                Icon(Icons.Outlined.Remove, contentDescription = "Decrease days")
                            }
                            IconButton(
                                onClick = {
                                    if (durationDays < 365) {
                                        durationDays++
                                        durationInput = durationDays.toString()
                                    }
                                }
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = "Increase days")
                            }
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AgencyCatalogs.quickDurationDays.forEach { d ->
                            FilterChip(
                                selected = durationDays == d,
                                onClick = {
                                    durationDays = d
                                    durationInput = d.toString()
                                },
                                label = { Text("${d}d") }
                            )
                        }
                    }

                    val expiryInPast = calculatedExpiry <= System.currentTimeMillis()
                    val statusColors = LocalTrustoraColors.current
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (expiryInPast) statusColors.uncomplete.container else statusColors.now.container,
                        border = BorderStroke(
                            1.dp,
                            (if (expiryInPast) statusColors.uncomplete.color else statusColors.now.color).copy(alpha = 0.25f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (expiryInPast) Icons.Outlined.WarningAmber else Icons.Outlined.EventAvailable,
                                contentDescription = null,
                                tint = if (expiryInPast) statusColors.uncomplete.color else statusColors.now.color
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "AUTO-CALCULATED EXPIRY",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (expiryInPast) statusColors.uncomplete.onContainer else statusColors.now.onContainer
                                )
                                Text(
                                    text = DateUtils.formatDateTime(calculatedExpiry),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                    color = if (expiryInPast) statusColors.uncomplete.onContainer else statusColors.now.onContainer
                                )
                                if (expiryInPast) {
                                    Text(
                                        text = "Note: Expiry is in the past; order will be saved under UNCOMPLETE.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColors.uncomplete.onContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Notes
            item {
                FormCard(title = "5. Notes & Instructions") {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Special instructions, shift timings, uniform, etc.") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth().testTag("order_notes_input")
                    )
                }
            }

            if (validationError != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = LocalTrustoraColors.current.cancelled.container,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = validationError!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LocalTrustoraColors.current.cancelled.onContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        when {
                            selectedClient == null -> validationError = "Please select or add a client first."
                            selectedCategories.isEmpty() -> validationError = "Select at least one required employee category."
                            durationDays < 1 -> validationError = "Duration must be at least 1 day."
                            else -> onSaveOrder(
                                editingOrder?.orderId,
                                selectedClient,
                                selectedCategories.toList(),
                                requiredQuantity,
                                selectedEmployeeIds.toList(),
                                startTimeMillis,
                                durationDays,
                                notes
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_order_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = if (isEditing) "Save Order Changes" else "Create Service Order",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // Client Picker Dialog
    if (showClientPicker) {
        var q by remember { mutableStateOf("") }
        val filteredClients = clients.filter {
            val lq = q.trim().lowercase()
            lq.isEmpty() || it.name.lowercase().contains(lq) || it.clientId.lowercase().contains(lq) ||
                it.location.lowercase().contains(lq)
        }
        AlertDialog(
            onDismissRequest = { showClientPicker = false },
            title = { Text("Select Client / Hotel") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TrustoraSearchBar(
                        query = q,
                        onQueryChange = { q = it },
                        placeholder = "Search client...",
                        testTag = "picker_client_search"
                    )
                    if (filteredClients.isEmpty()) {
                        Text(
                            text = if (clients.isEmpty()) "No clients yet. Tap 'New' to add one." else "No matching clients.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            filteredClients.forEach { c ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedClientId = c.clientId
                                            validationError = null
                                            showClientPicker = false
                                        },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (c.clientId == selectedClientId) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    }
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            MonoIdBadge(id = c.clientId)
                                            Text(c.clientType, style = MaterialTheme.typography.labelSmall)
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(c.name, style = MaterialTheme.typography.titleSmall)
                                        Text(c.location, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showClientPicker = false }) { Text("Close") }
            }
        )
    }

    if (showQuickAddClient) {
        ClientEditorDialog(
            initial = null,
            onDismiss = { showQuickAddClient = false },
            onSave = { name, type, location, contact, mobile ->
                onQuickAddClient(name, type, location, contact, mobile) { created ->
                    selectedClientId = created.clientId
                    validationError = null
                }
                showQuickAddClient = false
            }
        )
    }

    // Employee Picker Dialog
    if (showEmployeePicker) {
        var q by remember { mutableStateOf("") }
        val filteredEmps = employees.filter {
            val lq = q.trim().lowercase()
            lq.isEmpty() || it.employeeId.lowercase().contains(lq) || it.name.lowercase().contains(lq)
        }
        AlertDialog(
            onDismissRequest = { showEmployeePicker = false },
            title = { Text("Select Employees (${selectedEmployeeIds.size} selected)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TrustoraSearchBar(
                        query = q,
                        onQueryChange = { q = it },
                        placeholder = "Search Employee ID or Name",
                        testTag = "picker_employee_search"
                    )
                    if (filteredEmps.isEmpty()) {
                        Text(
                            text = if (employees.isEmpty()) "No employees added yet." else "No matching employees.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .heightIn(max = 340.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            filteredEmps.forEach { emp ->
                                val checked = selectedEmployeeIds.contains(emp.employeeId)
                                val activeOrders = activeAssignmentsByEmp[emp.employeeId].orEmpty()
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedEmployeeIds = if (checked) {
                                                selectedEmployeeIds - emp.employeeId
                                            } else {
                                                selectedEmployeeIds + emp.employeeId
                                            }
                                        },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = { isChecked ->
                                                selectedEmployeeIds = if (isChecked) {
                                                    selectedEmployeeIds + emp.employeeId
                                                } else {
                                                    selectedEmployeeIds - emp.employeeId
                                                }
                                            }
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                MonoIdBadge(id = emp.employeeId)
                                                RatingPill(rating = emp.ratingEnum())
                                            }
                                            Text(emp.name, style = MaterialTheme.typography.titleSmall)
                                            AvailabilityBadge(isAvailable = emp.isAvailable)
                                            if (activeOrders.isNotEmpty()) {
                                                Text(
                                                    "Active on: ${activeOrders.joinToString(", ")}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = LocalTrustoraColors.current.warning.color
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showEmployeePicker = false }) { Text("Done") }
            }
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.localMillisToUtcPickerDate(startTimeMillis)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val pickedUtc = datePickerState.selectedDateMillis
                    if (pickedUtc != null) {
                        val cal = Calendar.getInstance().apply { timeInMillis = startTimeMillis }
                        startTimeMillis = DateUtils.combineDateAndTime(
                            pickedUtc,
                            cal.get(Calendar.HOUR_OF_DAY),
                            cal.get(Calendar.MINUTE)
                        )
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val cal = Calendar.getInstance().apply { timeInMillis = startTimeMillis }
        val timePickerState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE)
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select Start Time") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(onClick = {
                    val updated = Calendar.getInstance().apply {
                        timeInMillis = startTimeMillis
                        set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                        set(Calendar.MINUTE, timePickerState.minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    startTimeMillis = updated.timeInMillis
                    showTimePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun FormCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalTrustoraColors.current.border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}
