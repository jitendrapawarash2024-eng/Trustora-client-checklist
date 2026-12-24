package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreTime
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.EmployeeEntity
import com.example.data.db.OrderEntity
import com.example.data.db.OrderHistoryEntity
import com.example.data.model.AgencyCatalogs
import com.example.data.model.OrderStatus
import com.example.data.util.DateUtils
import com.example.data.util.ListJsonCodec
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonoIdBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.TrustoraSearchBar
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalTrustoraColors

@Composable
fun OrdersScreen(
    selectedStatus: OrderStatus,
    onSelectStatus: (OrderStatus) -> Unit,
    orders: List<OrderEntity>,
    employees: List<EmployeeEntity>,
    allHistory: List<OrderHistoryEntity>,
    currentTimeMillis: Long,
    onCreateOrder: () -> Unit,
    onEditOrder: (OrderEntity) -> Unit,
    onDuplicateOrder: (OrderEntity) -> Unit,
    onCompleteOrder: (String, String) -> Unit,
    onCancelOrder: (String, String) -> Unit,
    onExtendOrder: (String, Int, Boolean, String) -> Unit,
    onReopenOrder: (String, Int) -> Unit,
    onRefreshExpiry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalTrustoraColors.current
    val activePalette = semantic.forStatus(selectedStatus)

    var searchQuery by remember { mutableStateOf("") }
    var completeTarget by remember { mutableStateOf<OrderEntity?>(null) }
    var cancelTarget by remember { mutableStateOf<OrderEntity?>(null) }
    var extendTarget by remember { mutableStateOf<OrderEntity?>(null) }
    var reopenTarget by remember { mutableStateOf<OrderEntity?>(null) }
    var detailTarget by remember { mutableStateOf<OrderEntity?>(null) }

    val empLookup = remember(employees) { employees.associateBy { it.employeeId } }

    val countByStatus = remember(orders) {
        OrderStatus.entries.associateWith { st -> orders.count { it.status == st.name } }
    }

    val filteredOrders = remember(orders, selectedStatus, searchQuery) {
        val q = searchQuery.trim().lowercase()
        orders.filter { o ->
            o.status == selectedStatus.name && (
                q.isEmpty() ||
                    o.orderId.lowercase().contains(q) ||
                    o.clientNameSnapshot.lowercase().contains(q) ||
                    o.requiredCategoriesJson.lowercase().contains(q) ||
                    o.assignedEmployeeIdsJson.lowercase().contains(q) ||
                    o.notes.lowercase().contains(q)
                )
        }
    }

    val pageDescription = when (selectedStatus) {
        OrderStatus.NOW -> "Active service orders & live remaining time"
        OrderStatus.COMPLETE -> "Successfully completed orders & archive"
        OrderStatus.CANCELLED -> "Cancelled orders with recorded reasons"
        OrderStatus.UNCOMPLETE -> "Expired orders ready to extend or finalize"
    }

    val pageIcon = when (selectedStatus) {
        OrderStatus.NOW -> Icons.Outlined.PlayCircleOutline
        OrderStatus.COMPLETE -> Icons.Outlined.CheckCircle
        OrderStatus.CANCELLED -> Icons.Outlined.Cancel
        OrderStatus.UNCOMPLETE -> Icons.Outlined.ErrorOutline
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateOrder,
                containerColor = activePalette.color,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_order_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Create Order")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            // Color-coded dedicated header for each of the 4 Order Pages
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = activePalette.color,
                contentColor = Color.White
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(pageIcon, contentDescription = null, modifier = Modifier.size(26.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "${selectedStatus.label} Orders",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                                Text(
                                    text = pageDescription,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (selectedStatus == OrderStatus.NOW) {
                            IconButton(onClick = onRefreshExpiry) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Check expired orders",
                                    tint = Color.White
                                )
                            }
                        }
                    }

                    // 4 Distinct Status Page Switcher Pills
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OrderStatus.entries.forEach { st ->
                            val isSelected = st == selectedStatus
                            val stColor = semantic.forStatus(st).color
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onSelectStatus(st) }
                                    .testTag("order_tab_${st.name.lowercase()}"),
                                shape = RoundedCornerShape(50),
                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.16f),
                                border = if (isSelected) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = st.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) stColor else Color.White
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(if (isSelected) stColor.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.2f))
                                            .padding(horizontal = 6.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = (countByStatus[st] ?: 0).toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (isSelected) stColor else Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                TrustoraSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search order ID, client, category, staff ID",
                    testTag = "order_search_input"
                )
            }

            if (filteredOrders.isEmpty()) {
                BoxEmptyWrapper {
                    EmptyStateCard(
                        icon = pageIcon,
                        title = "No ${selectedStatus.label} orders",
                        message = when (selectedStatus) {
                            OrderStatus.NOW -> "Active service orders will appear here with live countdown timers."
                            OrderStatus.COMPLETE -> "Orders you mark as COMPLETE will stay archived here permanently."
                            OrderStatus.CANCELLED -> "Cancelled orders and their recorded reasons appear here."
                            OrderStatus.UNCOMPLETE -> "Expired active orders automatically move here so you can extend or complete them."
                        },
                        accentColor = activePalette.color,
                        actionLabel = if (selectedStatus == OrderStatus.NOW) "Create Order" else null,
                        onAction = if (selectedStatus == OrderStatus.NOW) onCreateOrder else null
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("orders_list_${selectedStatus.name.lowercase()}"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredOrders, key = { it.orderId }) { order ->
                        OrderCard(
                            order = order,
                            empLookup = empLookup,
                            currentTimeMillis = currentTimeMillis,
                            onCardClick = { detailTarget = order },
                            onEditClick = { onEditOrder(order) },
                            onDuplicateClick = { onDuplicateOrder(order) },
                            onCompleteClick = { completeTarget = order },
                            onCancelClick = { cancelTarget = order },
                            onExtendClick = { extendTarget = order },
                            onReopenClick = { reopenTarget = order }
                        )
                    }
                }
            }
        }
    }

    // Complete Order Dialog
    completeTarget?.let { order ->
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { completeTarget = null },
            title = { Text("Complete ${order.orderId}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Mark the order for ${order.clientNameSnapshot} as COMPLETE?")
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Completion note (optional)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCompleteOrder(order.orderId, note)
                        completeTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.complete.color),
                    modifier = Modifier.testTag("confirm_complete_order")
                ) { Text("Complete") }
            },
            dismissButton = {
                TextButton(onClick = { completeTarget = null }) { Text("Cancel") }
            }
        )
    }

    // Cancel Order Dialog (requires/records reason)
    cancelTarget?.let { order ->
        var reason by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            title = { Text("Cancel ${order.orderId}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Order for ${order.clientNameSnapshot} will move to CANCELLED (never deleted).")
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it; err = null },
                        label = { Text("Cancellation Reason *") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("cancel_reason_input")
                    )
                    if (err != null) {
                        Text(err!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (reason.trim().isEmpty()) {
                            err = "Please enter a cancellation reason."
                        } else {
                            onCancelOrder(order.orderId, reason)
                            cancelTarget = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.cancelled.color),
                    modifier = Modifier.testTag("confirm_cancel_order")
                ) { Text("Cancel Order") }
            },
            dismissButton = {
                TextButton(onClick = { cancelTarget = null }) { Text("Keep") }
            }
        )
    }

    // Extend Uncompleted Order Dialog
    extendTarget?.let { order ->
        var addDays by remember { mutableIntStateOf(7) }
        var addDaysInput by remember { mutableStateOf("7") }
        var extendFromNow by remember { mutableStateOf(true) }
        var note by remember { mutableStateOf("") }
        val base = if (extendFromNow) maxOf(currentTimeMillis, order.expiryTimeMillis) else order.expiryTimeMillis
        val previewExpiry = base + addDays.toLong() * DateUtils.MILLIS_PER_DAY

        AlertDialog(
            onDismissRequest = { extendTarget = null },
            title = { Text("Extend ${order.orderId}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Current expiry: ${DateUtils.formatDateTime(order.expiryTimeMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = addDaysInput,
                        onValueChange = { raw ->
                            val d = raw.filter { it.isDigit() }.take(3)
                            addDaysInput = d
                            d.toIntOrNull()?.takeIf { it >= 1 }?.let { addDays = it }
                        },
                        label = { Text("Additional Days") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().testTag("extend_days_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 3, 7, 14).forEach { d ->
                            FilterChip(
                                selected = addDays == d,
                                onClick = { addDays = d; addDaysInput = d.toString() },
                                label = { Text("+$d d") }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Count from today", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = extendFromNow, onCheckedChange = { extendFromNow = it })
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.now.container,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "New Expiry: ${DateUtils.formatDateTime(previewExpiry)}",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                            color = semantic.now.onContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Extension note (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onExtendOrder(order.orderId, addDays.coerceAtLeast(1), extendFromNow, note)
                        extendTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.now.color),
                    modifier = Modifier.testTag("confirm_extend_order")
                ) { Text("Extend & Move to NOW") }
            },
            dismissButton = {
                TextButton(onClick = { extendTarget = null }) { Text("Cancel") }
            }
        )
    }

    // Reopen Cancelled Order Dialog
    reopenTarget?.let { order ->
        ConfirmActionDialog(
            title = "Reopen ${order.orderId}?",
            message = "This will restart the order for ${order.clientNameSnapshot} in NOW for ${order.durationDays} day(s) starting now.",
            confirmLabel = "Reopen",
            confirmColor = semantic.now.color,
            onConfirm = { onReopenOrder(order.orderId, order.durationDays) },
            onDismiss = { reopenTarget = null }
        )
    }

    // Order Details & Timeline History Dialog
    detailTarget?.let { order ->
        val historyEntries = allHistory.filter { it.orderId == order.orderId }.sortedByDescending { it.timestamp }
        val cats = ListJsonCodec.decode(order.requiredCategoriesJson)
        val empIds = ListJsonCodec.decode(order.assignedEmployeeIdsJson)
        AlertDialog(
            onDismissRequest = { detailTarget = null },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(order.orderId, style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono))
                    StatusPill(status = order.statusEnum())
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(order.clientNameSnapshot, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${order.clientTypeSnapshot} • ${order.clientContactSnapshot} (${order.clientMobileSnapshot})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (order.clientLocationSnapshot.isNotBlank()) {
                        Text(order.clientLocationSnapshot, style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Categories: ${cats.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                    Text("Required Quantity: ${order.requiredQuantity}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Assigned Staff (${empIds.size}): " + if (empIds.isEmpty()) "None" else empIds.joinToString(", ") { id ->
                            val n = empLookup[id]?.name
                            if (n != null) "$id ($n)" else id
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text("Start: ${DateUtils.formatDateTime(order.startTimeMillis)}", style = MaterialTheme.typography.bodySmall)
                    Text("Duration: ${order.durationDays} day(s)", style = MaterialTheme.typography.bodySmall)
                    Text("Expiry: ${DateUtils.formatDateTime(order.expiryTimeMillis)}", style = MaterialTheme.typography.bodySmall)
                    if (!order.cancellationReason.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = semantic.cancelled.container,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Reason: ${order.cancellationReason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.cancelled.onContainer,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    if (order.notes.isNotBlank()) {
                        Text("Notes: ${order.notes}", style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Status History (${historyEntries.size})", style = MaterialTheme.typography.titleSmall)
                    if (historyEntries.isEmpty()) {
                        Text("No history events recorded.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        historyEntries.forEach { h ->
                            Column(modifier = Modifier.padding(vertical = 3.dp)) {
                                Text(
                                    text = "${h.fromStatus ?: "CREATED"} -> ${h.toStatus}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(h.note, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    DateUtils.formatDateTime(h.timestamp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { detailTarget = null }) { Text("Close") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderCard(
    order: OrderEntity,
    empLookup: Map<String, EmployeeEntity>,
    currentTimeMillis: Long,
    onCardClick: () -> Unit,
    onEditClick: () -> Unit,
    onDuplicateClick: () -> Unit,
    onCompleteClick: () -> Unit,
    onCancelClick: () -> Unit,
    onExtendClick: () -> Unit,
    onReopenClick: () -> Unit
) {
    val semantic = LocalTrustoraColors.current
    val status = order.statusEnum()
    val palette = semantic.forStatus(status)
    val categories = remember(order.requiredCategoriesJson) { ListJsonCodec.decode(order.requiredCategoriesJson) }
    val empIds = remember(order.assignedEmployeeIdsJson) { ListJsonCodec.decode(order.assignedEmployeeIdsJson) }
    val expiringSoon = status == OrderStatus.NOW && DateUtils.isExpiringSoon(order.expiryTimeMillis, currentTimeMillis)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onCardClick)
            .testTag("order_card_${order.orderId}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, palette.color.copy(alpha = 0.28f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Subtle colored top accent bar for instant status recognition
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(palette.color)
            )
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MonoIdBadge(
                            id = order.orderId,
                            containerColor = palette.container,
                            contentColor = palette.onContainer
                        )
                        StatusPill(status = status)
                    }
                    if (status == OrderStatus.NOW || status == OrderStatus.UNCOMPLETE) {
                        val remainingText = DateUtils.formatRemainingTime(order.expiryTimeMillis, currentTimeMillis)
                        val badgeBg = when {
                            status == OrderStatus.UNCOMPLETE -> semantic.uncomplete.container
                            expiringSoon -> semantic.warning.container
                            else -> semantic.now.container
                        }
                        val badgeFg = when {
                            status == OrderStatus.UNCOMPLETE -> semantic.uncomplete.onContainer
                            expiringSoon -> semantic.warning.onContainer
                            else -> semantic.now.onContainer
                        }
                        Surface(shape = RoundedCornerShape(50), color = badgeBg) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Outlined.Schedule,
                                    contentDescription = null,
                                    tint = badgeFg,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = remainingText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = badgeFg
                                )
                            }
                        }
                    }
                }

                Column {
                    Text(
                        text = order.clientNameSnapshot,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${order.clientTypeSnapshot} • ${order.clientLocationSnapshot}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Categories & Qty
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    categories.forEach { cat ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "Staff: ${empIds.size}/${order.requiredQuantity}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                if (empIds.isNotEmpty()) {
                    Text(
                        text = "Assigned: " + empIds.joinToString(", ") { id ->
                            val empName = empLookup[id]?.name
                            if (empName != null) "$id ($empName)" else id
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (status == OrderStatus.NOW) {
                    val elapsed = DateUtils.elapsedFraction(order.startTimeMillis, order.expiryTimeMillis, currentTimeMillis)
                    LinearProgressIndicator(
                        progress = { elapsed },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50)),
                        color = if (expiringSoon) semantic.warning.color else semantic.now.color,
                        trackColor = palette.container
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Start: ${DateUtils.formatDate(order.startTimeMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${order.durationDays}d • Exp: ${DateUtils.formatDateTime(order.expiryTimeMillis)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (status == OrderStatus.CANCELLED && !order.cancellationReason.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.cancelled.container,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Reason: ${order.cancellationReason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.cancelled.onContainer,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                if (status == OrderStatus.COMPLETE && order.completedAt != null) {
                    Text(
                        text = "Completed: ${DateUtils.formatDateTime(order.completedAt)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = semantic.complete.color
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Contextual Status Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when (status) {
                        OrderStatus.NOW -> {
                            Button(
                                onClick = onCompleteClick,
                                colors = ButtonDefaults.buttonColors(containerColor = semantic.complete.color),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f).testTag("complete_btn_${order.orderId}")
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Complete", style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                onClick = onCancelClick,
                                border = BorderStroke(1.dp, semantic.cancelled.color),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f).testTag("cancel_btn_${order.orderId}")
                            ) {
                                Icon(
                                    Icons.Outlined.Cancel,
                                    contentDescription = null,
                                    tint = semantic.cancelled.color,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    "Cancel",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = semantic.cancelled.color
                                )
                            }
                            IconButton(onClick = onEditClick) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit order")
                            }
                        }

                        OrderStatus.UNCOMPLETE -> {
                            Button(
                                onClick = onExtendClick,
                                colors = ButtonDefaults.buttonColors(containerColor = semantic.now.color),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f).testTag("extend_btn_${order.orderId}")
                            ) {
                                Icon(Icons.Outlined.MoreTime, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Extend", style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                onClick = onCompleteClick,
                                border = BorderStroke(1.dp, semantic.complete.color),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    "Complete",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = semantic.complete.color
                                )
                            }
                            IconButton(onClick = onCancelClick) {
                                Icon(
                                    Icons.Outlined.Cancel,
                                    contentDescription = "Cancel order",
                                    tint = semantic.cancelled.color
                                )
                            }
                        }

                        OrderStatus.COMPLETE -> {
                            OutlinedButton(
                                onClick = onDuplicateClick,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reorder")
                            }
                            TextButton(onClick = onCardClick) {
                                Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("History")
                            }
                        }

                        OrderStatus.CANCELLED -> {
                            OutlinedButton(
                                onClick = onReopenClick,
                                border = BorderStroke(1.dp, semantic.now.color),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Reopen to NOW", color = semantic.now.color)
                            }
                            TextButton(onClick = onCardClick) {
                                Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("History")
                            }
                        }
                    }
                }
            }
        }
    }
}
