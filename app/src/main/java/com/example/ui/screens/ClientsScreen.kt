package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Person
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
import com.example.data.db.ClientEntity
import com.example.data.db.OrderEntity
import com.example.data.model.AgencyCatalogs
import com.example.data.util.DateUtils
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonoIdBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.TrustoraSearchBar
import com.example.ui.theme.LocalTrustoraColors

@Composable
fun ClientsScreen(
    clients: List<ClientEntity>,
    orders: List<OrderEntity>,
    openAddImmediately: Boolean = false,
    onConsumeOpenAdd: () -> Unit = {},
    onAddClient: (String, String, String, String, String) -> Unit,
    onUpdateClient: (ClientEntity) -> Unit,
    onDeleteClient: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf<String?>(null) }

    var showEditor by remember { mutableStateOf(false) }
    var editingClient by remember { mutableStateOf<ClientEntity?>(null) }
    var deletingClient by remember { mutableStateOf<ClientEntity?>(null) }
    var historyTarget by remember { mutableStateOf<ClientEntity?>(null) }

    LaunchedEffect(openAddImmediately) {
        if (openAddImmediately) {
            editingClient = null
            showEditor = true
            onConsumeOpenAdd()
        }
    }

    val orderCountByClient = remember(orders) {
        orders.groupingBy { it.clientId }.eachCount()
    }

    val filtered = remember(clients, searchQuery, selectedType) {
        clients.filter { c ->
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                c.clientId.lowercase().contains(q) ||
                c.name.lowercase().contains(q) ||
                c.clientType.lowercase().contains(q) ||
                c.location.lowercase().contains(q) ||
                c.contactPerson.lowercase().contains(q) ||
                c.mobile.lowercase().contains(q)
            val matchesType = selectedType == null || c.clientType.equals(selectedType, ignoreCase = true)
            matchesQuery && matchesType
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingClient = null
                    showEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("add_client_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add Client")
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
                Column {
                    Text(
                        text = "Clients",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${clients.size} registered client${if (clients.size == 1) "" else "s"} / hotels",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                TrustoraSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search client, hotel, location, contact",
                    testTag = "client_search_input"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedType == null,
                        onClick = { selectedType = null },
                        label = { Text("All") }
                    )
                    AgencyCatalogs.clientTypes.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = if (selectedType == t) null else t },
                            label = { Text(t) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                BoxEmptyWrapper {
                    EmptyStateCard(
                        icon = Icons.Outlined.Business,
                        title = if (clients.isEmpty()) "No clients added yet" else "No matching clients",
                        message = if (clients.isEmpty()) {
                            "Add hotels, restaurants, offices, or residences to quickly create service orders."
                        } else {
                            "Try clearing your search or selecting a different client type."
                        },
                        actionLabel = if (clients.isEmpty()) "Add Client" else null,
                        onAction = if (clients.isEmpty()) {
                            {
                                editingClient = null
                                showEditor = true
                            }
                        } else null
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("clients_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.clientId }) { client ->
                        ClientCard(
                            client = client,
                            orderCount = orderCountByClient[client.clientId] ?: 0,
                            onHistoryClick = { historyTarget = client },
                            onEditClick = {
                                editingClient = client
                                showEditor = true
                            },
                            onDeleteClick = { deletingClient = client }
                        )
                    }
                }
            }
        }
    }

    if (showEditor) {
        ClientEditorDialog(
            initial = editingClient,
            onDismiss = { showEditor = false },
            onSave = { name, type, location, contact, mobile ->
                val cur = editingClient
                if (cur == null) {
                    onAddClient(name, type, location, contact, mobile)
                } else {
                    onUpdateClient(
                        cur.copy(
                            name = name,
                            clientType = type,
                            location = location,
                            contactPerson = contact,
                            mobile = mobile
                        )
                    )
                }
                showEditor = false
            }
        )
    }

    historyTarget?.let { target ->
        val clientOrders = orders.filter { it.clientId == target.clientId }
        AlertDialog(
            onDismissRequest = { historyTarget = null },
            title = { Text("Orders — ${target.name}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${target.clientId} • ${clientOrders.size} order${if (clientOrders.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (clientOrders.isEmpty()) {
                        Text("No service orders for this client yet.")
                    } else {
                        clientOrders.forEach { o ->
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
                                    Text(
                                        "Started: ${DateUtils.formatDate(o.startTimeMillis)} • ${o.durationDays}d",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        "Expiry: ${DateUtils.formatDateTime(o.expiryTimeMillis)}",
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

    deletingClient?.let { target ->
        val count = orderCountByClient[target.clientId] ?: 0
        ConfirmActionDialog(
            title = "Delete Client?",
            message = "Delete ${target.name} (${target.clientId})?" +
                if (count > 0) " Existing $count order(s) will keep a snapshot of the client details." else "",
            confirmLabel = "Delete",
            confirmColor = LocalTrustoraColors.current.cancelled.color,
            onConfirm = { onDeleteClient(target.clientId) },
            onDismiss = { deletingClient = null }
        )
    }
}

@Composable
private fun ClientCard(
    client: ClientEntity,
    orderCount: Int,
    onHistoryClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("client_card_${client.clientId}"),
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
                    MonoIdBadge(id = client.clientId)
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = client.clientType,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = "$orderCount order${if (orderCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = client.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            if (client.location.isNotBlank()) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp).padding(top = 1.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = client.location,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (client.contactPerson.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = client.contactPerson,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (client.mobile.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Phone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = client.mobile,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onHistoryClick) {
                    Icon(Icons.Outlined.History, contentDescription = "History", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("History")
                }
                IconButton(onClick = onEditClick) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Edit client",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDeleteClick) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete client",
                        tint = LocalTrustoraColors.current.cancelled.color
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClientEditorDialog(
    initial: ClientEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var type by remember { mutableStateOf(initial?.clientType ?: AgencyCatalogs.clientTypes.first()) }
    var location by remember { mutableStateOf(initial?.location ?: "") }
    var contact by remember { mutableStateOf(initial?.contactPerson ?: "") }
    var mobile by remember { mutableStateOf(initial?.mobile ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "Add Client / Hotel" else "Edit ${initial.clientId}",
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
                    label = { Text("Client / Hotel Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("client_name_input")
                )
                Text("Client Type", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AgencyCatalogs.clientTypes.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t) }
                        )
                    }
                }
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it; errorMsg = null },
                    label = { Text("Location / Address *") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("client_location_input")
                )
                OutlinedTextField(
                    value = contact,
                    onValueChange = { contact = it; errorMsg = null },
                    label = { Text("Contact Person *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("client_contact_input")
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it.take(15); errorMsg = null },
                    label = { Text("Mobile Number *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth().testTag("client_mobile_input")
                )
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
                    when {
                        name.trim().isEmpty() -> errorMsg = "Enter client or hotel name."
                        location.trim().isEmpty() -> errorMsg = "Enter location or address."
                        contact.trim().isEmpty() -> errorMsg = "Enter contact person name."
                        mobile.trim().length < 7 -> errorMsg = "Enter a valid mobile number."
                        else -> onSave(name.trim(), type, location.trim(), contact.trim(), mobile.trim())
                    }
                },
                modifier = Modifier.testTag("save_client_button")
            ) {
                Text(if (initial == null) "Add" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
