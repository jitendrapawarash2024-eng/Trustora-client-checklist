package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.db.EmployeeEntity
import com.example.data.db.OrderEntity
import com.example.data.model.AgencyCatalogs
import com.example.data.model.EmployeeRating
import com.example.data.util.DateUtils
import com.example.data.util.ListJsonCodec
import com.example.ui.components.AvailabilityBadge
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonoIdBadge
import com.example.ui.components.RatingPill
import com.example.ui.components.StatusPill
import com.example.ui.components.TrustoraSearchBar
import com.example.ui.theme.LocalTrustoraColors

private enum class AvailabilityFilter(val label: String) {
    ALL("All"),
    AVAILABLE("Available"),
    UNAVAILABLE("Not Available")
}

@Composable
fun EmployeesScreen(
    employees: List<EmployeeEntity>,
    orders: List<OrderEntity>,
    openAddImmediately: Boolean = false,
    onConsumeOpenAdd: () -> Unit = {},
    onAddEmployee: (String, Int, String, String, EmployeeRating, Boolean) -> Unit,
    onUpdateEmployee: (EmployeeEntity) -> Unit,
    onUpdateRating: (String, EmployeeRating) -> Unit,
    onUpdateAvailability: (String, Boolean) -> Unit,
    onDeleteEmployee: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var availabilityFilter by remember { mutableStateOf(AvailabilityFilter.ALL) }
    var ratingFilter by remember { mutableStateOf<EmployeeRating?>(null) }

    var showEditor by remember { mutableStateOf(false) }
    var editingEmployee by remember { mutableStateOf<EmployeeEntity?>(null) }
    var deletingEmployee by remember { mutableStateOf<EmployeeEntity?>(null) }
    var ratingTarget by remember { mutableStateOf<EmployeeEntity?>(null) }
    var historyTarget by remember { mutableStateOf<EmployeeEntity?>(null) }

    LaunchedEffect(openAddImmediately) {
        if (openAddImmediately) {
            editingEmployee = null
            showEditor = true
            onConsumeOpenAdd()
        }
    }

    val assignmentCountByEmp = remember(orders) {
        val map = mutableMapOf<String, Int>()
        orders.forEach { o ->
            ListJsonCodec.decode(o.assignedEmployeeIdsJson).forEach { id ->
                map[id] = (map[id] ?: 0) + 1
            }
        }
        map
    }

    val filtered = remember(employees, searchQuery, availabilityFilter, ratingFilter) {
        employees.filter { emp ->
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                emp.employeeId.lowercase().contains(q) ||
                emp.name.lowercase().contains(q) ||
                emp.mobile.lowercase().contains(q)
            val matchesAvail = when (availabilityFilter) {
                AvailabilityFilter.ALL -> true
                AvailabilityFilter.AVAILABLE -> emp.isAvailable
                AvailabilityFilter.UNAVAILABLE -> !emp.isAvailable
            }
            val matchesRating = ratingFilter == null || emp.ratingEnum() == ratingFilter
            matchesQuery && matchesAvail && matchesRating
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingEmployee = null
                    showEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("add_employee_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add Employee")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Employees",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${employees.size} total • ${employees.count { it.isAvailable }} available",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                TrustoraSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search by Employee ID or Name",
                    testTag = "employee_search_input"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AvailabilityFilter.entries.forEach { f ->
                        FilterChip(
                            selected = availabilityFilter == f,
                            onClick = { availabilityFilter = f },
                            label = { Text(f.label) }
                        )
                    }
                    EmployeeRating.entries.forEach { r ->
                        FilterChip(
                            selected = ratingFilter == r,
                            onClick = { ratingFilter = if (ratingFilter == r) null else r },
                            label = { Text(r.label) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                BoxEmptyWrapper {
                    EmptyStateCard(
                        icon = Icons.Outlined.Groups,
                        title = if (employees.isEmpty()) "No employees added yet" else "No matching employees",
                        message = if (employees.isEmpty()) {
                            "Add your staff to automatically assign Employee IDs, ratings, and availability."
                        } else {
                            "Try clearing your search text or changing the active filters."
                        },
                        actionLabel = if (employees.isEmpty()) "Add Employee" else null,
                        onAction = if (employees.isEmpty()) {
                            {
                                editingEmployee = null
                                showEditor = true
                            }
                        } else null
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("employees_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.employeeId }) { emp ->
                        EmployeeCard(
                            employee = emp,
                            assignmentCount = assignmentCountByEmp[emp.employeeId] ?: 0,
                            onToggleAvailability = { avail -> onUpdateAvailability(emp.employeeId, avail) },
                            onChangeRatingClick = { ratingTarget = emp },
                            onHistoryClick = { historyTarget = emp },
                            onEditClick = {
                                editingEmployee = emp
                                showEditor = true
                            },
                            onDeleteClick = { deletingEmployee = emp }
                        )
                    }
                }
            }
        }
    }

    if (showEditor) {
        EmployeeEditorDialog(
            initial = editingEmployee,
            onDismiss = { showEditor = false },
            onSave = { name, age, gender, mobile, rating, avail ->
                val cur = editingEmployee
                if (cur == null) {
                    onAddEmployee(name, age, gender, mobile, rating, avail)
                } else {
                    onUpdateEmployee(
                        cur.copy(
                            name = name,
                            age = age,
                            gender = gender,
                            mobile = mobile,
                            rating = rating.name,
                            isAvailable = avail
                        )
                    )
                }
                showEditor = false
            }
        )
    }

    ratingTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { ratingTarget = null },
            title = { Text("Change Rating — ${target.employeeId}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = target.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    EmployeeRating.entries.forEach { r ->
                        val selected = target.ratingEnum() == r
                        val color = LocalTrustoraColors.current.forRating(r)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateRating(target.employeeId, r)
                                    ratingTarget = null
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) color.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) color else LocalTrustoraColors.current.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(r.label, style = MaterialTheme.typography.titleSmall, color = color)
                                if (selected) {
                                    Text("Current", style = MaterialTheme.typography.labelSmall, color = color)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { ratingTarget = null }) { Text("Close") }
            }
        )
    }

    historyTarget?.let { target ->
        val empOrders = orders.filter {
            ListJsonCodec.decode(it.assignedEmployeeIdsJson).contains(target.employeeId)
        }
        AlertDialog(
            onDismissRequest = { historyTarget = null },
            title = { Text("Assignments — ${target.employeeId}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${target.name} • ${empOrders.size} order${if (empOrders.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (empOrders.isEmpty()) {
                        Text("No orders assigned to this employee yet.")
                    } else {
                        empOrders.forEach { o ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MonoIdBadge(id = o.orderId)
                                        StatusPill(status = o.statusEnum())
                                    }
                                    Text(o.clientNameSnapshot, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${DateUtils.formatDate(o.startTimeMillis)} • ${o.durationDays}d",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { historyTarget = null }) { Text("Close") }
            }
        )
    }

    deletingEmployee?.let { target ->
        val assignedCount = assignmentCountByEmp[target.employeeId] ?: 0
        ConfirmActionDialog(
            title = "Delete Employee?",
            message = "Delete ${target.name} (${target.employeeId})?" +
                if (assignedCount > 0) " Note: this ID is referenced in $assignedCount historical order(s), which will stay preserved." else "",
            confirmLabel = "Delete",
            confirmColor = LocalTrustoraColors.current.cancelled.color,
            onConfirm = { onDeleteEmployee(target.employeeId) },
            onDismiss = { deletingEmployee = null }
        )
    }
}

@Composable
private fun EmployeeCard(
    employee: EmployeeEntity,
    assignmentCount: Int,
    onToggleAvailability: (Boolean) -> Unit,
    onChangeRatingClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("employee_card_${employee.employeeId}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalTrustoraColors.current.border)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MonoIdBadge(id = employee.employeeId)
                    RatingPill(
                        rating = employee.ratingEnum(),
                        modifier = Modifier.clickable(onClick = onChangeRatingClick)
                    )
                }
                AvailabilityBadge(isAvailable = employee.isAvailable)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = employee.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "${employee.age} yrs • ${employee.gender}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (employee.mobile.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Phone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = employee.mobile,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = employee.isAvailable,
                        onCheckedChange = onToggleAvailability
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (employee.isAvailable) "Available" else "Busy",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onHistoryClick) {
                        Icon(Icons.Outlined.History, contentDescription = "History", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("$assignmentCount")
                    }
                    IconButton(onClick = onEditClick) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit employee",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onDeleteClick) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete employee",
                            tint = LocalTrustoraColors.current.cancelled.color
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmployeeEditorDialog(
    initial: EmployeeEntity?,
    onDismiss: () -> Unit,
    onSave: (String, Int, String, String, EmployeeRating, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var ageText by remember { mutableStateOf(initial?.age?.toString() ?: "") }
    var gender by remember { mutableStateOf(initial?.gender ?: AgencyCatalogs.genderOptions.first()) }
    var mobile by remember { mutableStateOf(initial?.mobile ?: "") }
    var rating by remember { mutableStateOf(initial?.ratingEnum() ?: EmployeeRating.GOOD) }
    var available by remember { mutableStateOf(initial?.isAvailable ?: true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "Add Employee" else "Edit ${initial.employeeId}",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("employee_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { ageText = it.filter { ch -> ch.isDigit() }.take(2); errorMsg = null },
                        label = { Text("Age *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.4f).testTag("employee_age_input")
                    )
                    OutlinedTextField(
                        value = mobile,
                        onValueChange = { mobile = it.take(15); errorMsg = null },
                        label = { Text("Mobile *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(0.6f).testTag("employee_mobile_input")
                    )
                }

                Text("Gender", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AgencyCatalogs.genderOptions.forEach { g ->
                        FilterChip(
                            selected = gender == g,
                            onClick = { gender = g },
                            label = { Text(g) }
                        )
                    }
                }

                Text("Rating", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EmployeeRating.entries.forEach { r ->
                        FilterChip(
                            selected = rating == r,
                            onClick = { rating = r },
                            label = { Text(r.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Available for assignment", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = available, onCheckedChange = { available = it })
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val age = ageText.toIntOrNull()
                    when {
                        name.trim().isEmpty() -> errorMsg = "Please enter employee name."
                        age == null || age !in 16..85 -> errorMsg = "Enter a valid age (16–85)."
                        mobile.trim().length < 7 -> errorMsg = "Enter a valid mobile number."
                        else -> onSave(name.trim(), age, gender, mobile.trim(), rating, available)
                    }
                },
                modifier = Modifier.testTag("save_employee_button")
            ) {
                Text(if (initial == null) "Add" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun BoxEmptyWrapper(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp)
    ) {
        content()
    }
}
