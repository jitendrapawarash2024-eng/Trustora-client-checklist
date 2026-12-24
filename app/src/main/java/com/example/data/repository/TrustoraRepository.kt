package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.db.AppSettingEntity
import com.example.data.db.ClientEntity
import com.example.data.db.EmployeeEntity
import com.example.data.db.OrderEntity
import com.example.data.db.OrderHistoryEntity
import com.example.data.db.TrustoraDatabase
import com.example.data.model.AgencySettings
import com.example.data.model.BackupPayload
import com.example.data.model.ClientReportRow
import com.example.data.model.DashboardStats
import com.example.data.model.EmployeeRating
import com.example.data.model.EmployeeReportRow
import com.example.data.model.ImportMode
import com.example.data.model.ImportResult
import com.example.data.model.OrderStatus
import com.example.data.model.PeriodReport
import com.example.data.model.ReportPeriod
import com.example.data.util.DateUtils
import com.example.data.util.ListJsonCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale
import java.util.UUID

class TrustoraRepository(private val db: TrustoraDatabase) {

    companion object {
        const val KEY_AGENCY_NAME = "agency_name"
        const val KEY_ADMIN_NAME = "admin_name"
        const val KEY_AGENCY_PHONE = "agency_phone"
        const val KEY_AGENCY_ADDRESS = "agency_address"
        const val KEY_DEFAULT_DURATION = "default_duration_days"
        const val KEY_LAST_BACKUP_AT = "last_backup_at"
        const val KEY_LAST_BACKUP_FORMAT = "last_backup_format"
        const val KEY_SEQ_EMPLOYEE = "seq_employee"
        const val KEY_SEQ_CLIENT = "seq_client"
        const val KEY_SEQ_ORDER = "seq_order"
    }

    val employeesFlow: Flow<List<EmployeeEntity>> = db.employeeDao().observeAll()
    val clientsFlow: Flow<List<ClientEntity>> = db.clientDao().observeAll()
    val ordersFlow: Flow<List<OrderEntity>> = db.orderDao().observeAll()
    val orderHistoryFlow: Flow<List<OrderHistoryEntity>> = db.orderHistoryDao().observeAll()
    val settingsMapFlow: Flow<Map<String, String>> = db.appSettingDao().observeAll().map { list ->
        list.associate { it.key to it.value }
    }
    val agencySettingsFlow: Flow<AgencySettings> = settingsMapFlow.map { map ->
        AgencySettings(
            agencyName = map[KEY_AGENCY_NAME]?.takeIf { it.isNotBlank() } ?: "TRUSTORA",
            adminName = map[KEY_ADMIN_NAME]?.takeIf { it.isNotBlank() } ?: "Admin",
            agencyPhone = map[KEY_AGENCY_PHONE] ?: "",
            agencyAddress = map[KEY_AGENCY_ADDRESS] ?: "",
            defaultDurationDays = map[KEY_DEFAULT_DURATION]?.toIntOrNull()?.coerceIn(1, 365) ?: 7,
            lastBackupAt = map[KEY_LAST_BACKUP_AT]?.toLongOrNull(),
            lastBackupFormat = map[KEY_LAST_BACKUP_FORMAT]
        )
    }

    // --- Sequence ID generators (safe across deletions and backup merges) ---
    private suspend fun nextSequenceId(prefix: String, seqKey: String, existingIds: List<String>): String {
        val stored = db.appSettingDao().getValue(seqKey)?.toIntOrNull() ?: 0
        val maxExisting = existingIds.mapNotNull { extractSuffix(it, prefix) }.maxOrNull() ?: 0
        val next = maxOf(stored, maxExisting) + 1
        db.appSettingDao().upsert(AppSettingEntity(seqKey, next.toString()))
        return String.format(Locale.US, "%s-%04d", prefix, next)
    }

    private fun extractSuffix(id: String, prefix: String): Int? {
        val regex = Regex("^${Regex.escape(prefix)}-(\\d+)$", RegexOption.IGNORE_CASE)
        return regex.find(id.trim())?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    private suspend fun syncSequenceCounters() {
        val maxEmp = db.employeeDao().getAllIds().mapNotNull { extractSuffix(it, "EMP") }.maxOrNull() ?: 0
        val maxCli = db.clientDao().getAllIds().mapNotNull { extractSuffix(it, "CLI") }.maxOrNull() ?: 0
        val maxOrd = db.orderDao().getAllIds().mapNotNull { extractSuffix(it, "ORD") }.maxOrNull() ?: 0
        val curEmp = db.appSettingDao().getValue(KEY_SEQ_EMPLOYEE)?.toIntOrNull() ?: 0
        val curCli = db.appSettingDao().getValue(KEY_SEQ_CLIENT)?.toIntOrNull() ?: 0
        val curOrd = db.appSettingDao().getValue(KEY_SEQ_ORDER)?.toIntOrNull() ?: 0
        db.appSettingDao().upsertAll(
            listOf(
                AppSettingEntity(KEY_SEQ_EMPLOYEE, maxOf(maxEmp, curEmp).toString()),
                AppSettingEntity(KEY_SEQ_CLIENT, maxOf(maxCli, curCli).toString()),
                AppSettingEntity(KEY_SEQ_ORDER, maxOf(maxOrd, curOrd).toString())
            )
        )
    }

    // --- Settings ---
    suspend fun updateAgencySettings(settings: AgencySettings) {
        val list = mutableListOf(
            AppSettingEntity(KEY_AGENCY_NAME, settings.agencyName.trim().ifBlank { "TRUSTORA" }),
            AppSettingEntity(KEY_ADMIN_NAME, settings.adminName.trim().ifBlank { "Admin" }),
            AppSettingEntity(KEY_AGENCY_PHONE, settings.agencyPhone.trim()),
            AppSettingEntity(KEY_AGENCY_ADDRESS, settings.agencyAddress.trim()),
            AppSettingEntity(KEY_DEFAULT_DURATION, settings.defaultDurationDays.coerceIn(1, 365).toString())
        )
        db.appSettingDao().upsertAll(list)
    }

    suspend fun recordBackupExport(format: String, timestamp: Long = System.currentTimeMillis()) {
        db.appSettingDao().upsertAll(
            listOf(
                AppSettingEntity(KEY_LAST_BACKUP_AT, timestamp.toString()),
                AppSettingEntity(KEY_LAST_BACKUP_FORMAT, format)
            )
        )
    }

    // --- Employees ---
    suspend fun addEmployee(
        name: String,
        age: Int,
        gender: String,
        mobile: String,
        rating: EmployeeRating,
        isAvailable: Boolean
    ): EmployeeEntity = db.withTransaction {
        val id = nextSequenceId("EMP", KEY_SEQ_EMPLOYEE, db.employeeDao().getAllIds())
        val now = System.currentTimeMillis()
        val entity = EmployeeEntity(
            employeeId = id,
            name = name.trim(),
            age = age.coerceIn(16, 85),
            gender = gender.trim(),
            mobile = mobile.trim(),
            rating = rating.name,
            isAvailable = isAvailable,
            createdAt = now,
            updatedAt = now
        )
        db.employeeDao().upsert(entity)
        entity
    }

    suspend fun updateEmployee(employee: EmployeeEntity) {
        db.employeeDao().upsert(employee.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateEmployeeRating(employeeId: String, rating: EmployeeRating) {
        val existing = db.employeeDao().getById(employeeId) ?: return
        db.employeeDao().upsert(existing.copy(rating = rating.name, updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateEmployeeAvailability(employeeId: String, available: Boolean) {
        val existing = db.employeeDao().getById(employeeId) ?: return
        db.employeeDao().upsert(existing.copy(isAvailable = available, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteEmployee(employeeId: String) {
        db.employeeDao().deleteById(employeeId)
    }

    // --- Clients ---
    suspend fun addClient(
        name: String,
        clientType: String,
        location: String,
        contactPerson: String,
        mobile: String
    ): ClientEntity = db.withTransaction {
        val id = nextSequenceId("CLI", KEY_SEQ_CLIENT, db.clientDao().getAllIds())
        val now = System.currentTimeMillis()
        val entity = ClientEntity(
            clientId = id,
            name = name.trim(),
            clientType = clientType.trim(),
            location = location.trim(),
            contactPerson = contactPerson.trim(),
            mobile = mobile.trim(),
            createdAt = now,
            updatedAt = now
        )
        db.clientDao().upsert(entity)
        entity
    }

    suspend fun updateClient(client: ClientEntity) {
        db.clientDao().upsert(client.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteClient(clientId: String) {
        db.clientDao().deleteById(clientId)
    }

    // --- Orders ---
    suspend fun createOrder(
        client: ClientEntity,
        categories: List<String>,
        requiredQuantity: Int,
        assignedEmployeeIds: List<String>,
        startTimeMillis: Long,
        durationDays: Int,
        notes: String,
        nowMillis: Long = System.currentTimeMillis()
    ): OrderEntity = db.withTransaction {
        val id = nextSequenceId("ORD", KEY_SEQ_ORDER, db.orderDao().getAllIds())
        val safeDays = durationDays.coerceAtLeast(1)
        val expiry = DateUtils.calculateExpiry(startTimeMillis, safeDays)
        val initialStatus = if (expiry <= nowMillis) OrderStatus.UNCOMPLETE else OrderStatus.NOW
        val entity = OrderEntity(
            orderId = id,
            clientId = client.clientId,
            clientNameSnapshot = client.name,
            clientTypeSnapshot = client.clientType,
            clientLocationSnapshot = client.location,
            clientContactSnapshot = client.contactPerson,
            clientMobileSnapshot = client.mobile,
            requiredCategoriesJson = ListJsonCodec.encode(categories),
            requiredQuantity = requiredQuantity.coerceAtLeast(1),
            assignedEmployeeIdsJson = ListJsonCodec.encode(assignedEmployeeIds),
            startTimeMillis = startTimeMillis,
            durationDays = safeDays,
            expiryTimeMillis = expiry,
            status = initialStatus.name,
            notes = notes.trim(),
            statusChangedAt = nowMillis,
            createdAt = nowMillis,
            updatedAt = nowMillis
        )
        db.orderDao().upsert(entity)
        val creationNote = if (initialStatus == OrderStatus.UNCOMPLETE) {
            "Order created with past expiry — placed in UNCOMPLETE"
        } else {
            "Order created for ${client.name} ($safeDays day${if (safeDays == 1) "" else "s"})"
        }
        db.orderHistoryDao().upsert(
            OrderHistoryEntity(
                historyId = UUID.randomUUID().toString(),
                orderId = id,
                fromStatus = null,
                toStatus = initialStatus.name,
                note = creationNote,
                timestamp = nowMillis
            )
        )
        entity
    }

    suspend fun updateOrderDetails(
        orderId: String,
        client: ClientEntity,
        categories: List<String>,
        requiredQuantity: Int,
        assignedEmployeeIds: List<String>,
        startTimeMillis: Long,
        durationDays: Int,
        notes: String,
        nowMillis: Long = System.currentTimeMillis()
    ) = db.withTransaction {
        val existing = db.orderDao().getById(orderId) ?: return@withTransaction
        val safeDays = durationDays.coerceAtLeast(1)
        val expiry = DateUtils.calculateExpiry(startTimeMillis, safeDays)
        val currentStatus = existing.statusEnum()
        val updatedStatus = if (currentStatus == OrderStatus.NOW && expiry <= nowMillis) {
            OrderStatus.UNCOMPLETE
        } else {
            currentStatus
        }
        val updated = existing.copy(
            clientId = client.clientId,
            clientNameSnapshot = client.name,
            clientTypeSnapshot = client.clientType,
            clientLocationSnapshot = client.location,
            clientContactSnapshot = client.contactPerson,
            clientMobileSnapshot = client.mobile,
            requiredCategoriesJson = ListJsonCodec.encode(categories),
            requiredQuantity = requiredQuantity.coerceAtLeast(1),
            assignedEmployeeIdsJson = ListJsonCodec.encode(assignedEmployeeIds),
            startTimeMillis = startTimeMillis,
            durationDays = safeDays,
            expiryTimeMillis = expiry,
            status = updatedStatus.name,
            notes = notes.trim(),
            statusChangedAt = if (updatedStatus != currentStatus) nowMillis else existing.statusChangedAt,
            updatedAt = nowMillis
        )
        db.orderDao().upsert(updated)
        db.orderHistoryDao().upsert(
            OrderHistoryEntity(
                historyId = UUID.randomUUID().toString(),
                orderId = orderId,
                fromStatus = currentStatus.name,
                toStatus = updatedStatus.name,
                note = if (updatedStatus != currentStatus) {
                    "Order updated; new expiry already passed so moved to UNCOMPLETE"
                } else {
                    "Order details updated ($safeDays day${if (safeDays == 1) "" else "s"}, ${assignedEmployeeIds.size} staff)"
                },
                timestamp = nowMillis
            )
        )
    }

    suspend fun completeOrder(
        orderId: String,
        completionNote: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ) = db.withTransaction {
        val existing = db.orderDao().getById(orderId) ?: return@withTransaction
        if (existing.status == OrderStatus.COMPLETE.name) return@withTransaction
        val combinedNotes = if (completionNote.isNotBlank()) {
            if (existing.notes.isBlank()) completionNote.trim()
            else "${existing.notes}\n[Completed]: ${completionNote.trim()}"
        } else existing.notes

        db.orderDao().upsert(
            existing.copy(
                status = OrderStatus.COMPLETE.name,
                notes = combinedNotes,
                completedAt = nowMillis,
                statusChangedAt = nowMillis,
                updatedAt = nowMillis
            )
        )
        db.orderHistoryDao().upsert(
            OrderHistoryEntity(
                historyId = UUID.randomUUID().toString(),
                orderId = orderId,
                fromStatus = existing.status,
                toStatus = OrderStatus.COMPLETE.name,
                note = completionNote.trim().ifBlank { "Order marked as completed" },
                timestamp = nowMillis
            )
        )
    }

    suspend fun cancelOrder(
        orderId: String,
        reason: String,
        nowMillis: Long = System.currentTimeMillis()
    ) = db.withTransaction {
        val existing = db.orderDao().getById(orderId) ?: return@withTransaction
        if (existing.status == OrderStatus.CANCELLED.name) return@withTransaction
        val cleanReason = reason.trim().ifBlank { "Cancelled by Admin" }
        db.orderDao().upsert(
            existing.copy(
                status = OrderStatus.CANCELLED.name,
                cancellationReason = cleanReason,
                cancelledAt = nowMillis,
                statusChangedAt = nowMillis,
                updatedAt = nowMillis
            )
        )
        db.orderHistoryDao().upsert(
            OrderHistoryEntity(
                historyId = UUID.randomUUID().toString(),
                orderId = orderId,
                fromStatus = existing.status,
                toStatus = OrderStatus.CANCELLED.name,
                note = "Cancelled: $cleanReason",
                timestamp = nowMillis
            )
        )
    }

    suspend fun extendUncompleteOrder(
        orderId: String,
        additionalDays: Int,
        extendFromNow: Boolean = true,
        extensionNote: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ) = db.withTransaction {
        val existing = db.orderDao().getById(orderId) ?: return@withTransaction
        val safeAdd = additionalDays.coerceAtLeast(1)
        val baseTime = if (extendFromNow) maxOf(nowMillis, existing.expiryTimeMillis) else existing.expiryTimeMillis
        val newExpiry = baseTime + safeAdd.toLong() * DateUtils.MILLIS_PER_DAY
        val newDurationDays = (((newExpiry - existing.startTimeMillis) + DateUtils.MILLIS_PER_DAY - 1) / DateUtils.MILLIS_PER_DAY)
            .toInt().coerceAtLeast(existing.durationDays + safeAdd)
        val targetStatus = if (newExpiry > nowMillis) OrderStatus.NOW else OrderStatus.UNCOMPLETE

        db.orderDao().upsert(
            existing.copy(
                durationDays = newDurationDays,
                expiryTimeMillis = newExpiry,
                status = targetStatus.name,
                statusChangedAt = nowMillis,
                updatedAt = nowMillis
            )
        )
        val noteMsg = buildString {
            append("Extended by +$safeAdd day${if (safeAdd == 1) "" else "s"} ")
            append("(new expiry: ${DateUtils.formatDateTime(newExpiry)})")
            if (extensionNote.isNotBlank()) append(" — ${extensionNote.trim()}")
        }
        db.orderHistoryDao().upsert(
            OrderHistoryEntity(
                historyId = UUID.randomUUID().toString(),
                orderId = orderId,
                fromStatus = existing.status,
                toStatus = targetStatus.name,
                note = noteMsg,
                timestamp = nowMillis
            )
        )
    }

    suspend fun reopenCancelledOrder(
        orderId: String,
        durationDays: Int,
        nowMillis: Long = System.currentTimeMillis()
    ) = db.withTransaction {
        val existing = db.orderDao().getById(orderId) ?: return@withTransaction
        val safeDays = durationDays.coerceAtLeast(1)
        val newExpiry = DateUtils.calculateExpiry(nowMillis, safeDays)
        db.orderDao().upsert(
            existing.copy(
                startTimeMillis = nowMillis,
                durationDays = safeDays,
                expiryTimeMillis = newExpiry,
                status = OrderStatus.NOW.name,
                cancellationReason = null,
                cancelledAt = null,
                statusChangedAt = nowMillis,
                updatedAt = nowMillis
            )
        )
        db.orderHistoryDao().upsert(
            OrderHistoryEntity(
                historyId = UUID.randomUUID().toString(),
                orderId = orderId,
                fromStatus = existing.status,
                toStatus = OrderStatus.NOW.name,
                note = "Reopened to NOW for $safeDays day${if (safeDays == 1) "" else "s"}",
                timestamp = nowMillis
            )
        )
    }

    /**
     * Automatically moves expired NOW orders to UNCOMPLETE without deleting any order.
     */
    suspend fun processExpiredOrders(nowMillis: Long = System.currentTimeMillis()): Int {
        return db.withTransaction {
            val expired = db.orderDao().getExpiredActiveOrders(nowMillis)
            if (expired.isEmpty()) return@withTransaction 0
            expired.forEach { order ->
                db.orderDao().upsert(
                    order.copy(
                        status = OrderStatus.UNCOMPLETE.name,
                        statusChangedAt = nowMillis,
                        updatedAt = nowMillis
                    )
                )
                db.orderHistoryDao().upsert(
                    OrderHistoryEntity(
                        historyId = UUID.randomUUID().toString(),
                        orderId = order.orderId,
                        fromStatus = OrderStatus.NOW.name,
                        toStatus = OrderStatus.UNCOMPLETE.name,
                        note = "Auto-expired after working duration ended (${DateUtils.formatDateTime(order.expiryTimeMillis)})",
                        timestamp = nowMillis
                    )
                )
            }
            expired.size
        }
    }

    // --- Backup Snapshot & Safe Restore ---
    suspend fun getAllEmployees(): List<EmployeeEntity> = db.employeeDao().getAll()
    suspend fun getAllClients(): List<ClientEntity> = db.clientDao().getAll()
    suspend fun getAllOrders(): List<OrderEntity> = db.orderDao().getAll()
    suspend fun getAllOrderHistory(): List<OrderHistoryEntity> = db.orderHistoryDao().getAll()
    suspend fun getAllSettings(): List<AppSettingEntity> = db.appSettingDao().getAll()

    suspend fun applyBackup(
        payload: BackupPayload,
        mode: ImportMode,
        updateExistingIfNewer: Boolean = false,
        safetyBackupFile: String? = null
    ): ImportResult = db.withTransaction {
        var empAdded = 0
        var empUpdated = 0
        var empSkipped = 0
        var cliAdded = 0
        var cliUpdated = 0
        var cliSkipped = 0
        var ordAdded = 0
        var ordUpdated = 0
        var ordSkipped = 0
        var histAdded = 0
        var settingsApplied = 0

        if (mode == ImportMode.REPLACE_ALL) {
            db.orderHistoryDao().deleteAll()
            db.orderDao().deleteAll()
            db.clientDao().deleteAll()
            db.employeeDao().deleteAll()
            db.appSettingDao().deleteAll()

            if (payload.employees.isNotEmpty()) db.employeeDao().upsertAll(payload.employees)
            if (payload.clients.isNotEmpty()) db.clientDao().upsertAll(payload.clients)
            if (payload.orders.isNotEmpty()) db.orderDao().upsertAll(payload.orders)
            if (payload.orderHistory.isNotEmpty()) db.orderHistoryDao().upsertAll(payload.orderHistory)
            if (payload.settings.isNotEmpty()) db.appSettingDao().upsertAll(payload.settings)

            empAdded = payload.employees.size
            cliAdded = payload.clients.size
            ordAdded = payload.orders.size
            histAdded = payload.orderHistory.size
            settingsApplied = payload.settings.size
        } else {
            // MERGE: strictly prevent duplicate IDs, protect existing data
            val existingEmps = db.employeeDao().getAll().associateBy { it.employeeId }
            payload.employees.forEach { incoming ->
                val cur = existingEmps[incoming.employeeId]
                when {
                    cur == null -> {
                        db.employeeDao().upsert(incoming)
                        empAdded++
                    }
                    updateExistingIfNewer && incoming.updatedAt > cur.updatedAt -> {
                        db.employeeDao().upsert(incoming)
                        empUpdated++
                    }
                    else -> empSkipped++
                }
            }

            val existingClis = db.clientDao().getAll().associateBy { it.clientId }
            payload.clients.forEach { incoming ->
                val cur = existingClis[incoming.clientId]
                when {
                    cur == null -> {
                        db.clientDao().upsert(incoming)
                        cliAdded++
                    }
                    updateExistingIfNewer && incoming.updatedAt > cur.updatedAt -> {
                        db.clientDao().upsert(incoming)
                        cliUpdated++
                    }
                    else -> cliSkipped++
                }
            }

            val existingOrds = db.orderDao().getAll().associateBy { it.orderId }
            payload.orders.forEach { incoming ->
                val cur = existingOrds[incoming.orderId]
                when {
                    cur == null -> {
                        db.orderDao().upsert(incoming)
                        ordAdded++
                    }
                    updateExistingIfNewer && incoming.updatedAt > cur.updatedAt -> {
                        db.orderDao().upsert(incoming)
                        ordUpdated++
                    }
                    else -> ordSkipped++
                }
            }

            val existingHistIds = db.orderHistoryDao().getAll().map { it.historyId }.toHashSet()
            val newHistory = payload.orderHistory.filter { existingHistIds.add(it.historyId) }
            if (newHistory.isNotEmpty()) {
                db.orderHistoryDao().upsertAll(newHistory)
                histAdded = newHistory.size
            }

            // Only import missing settings keys during Merge to preserve user's local preferences
            val existingSettingsKeys = db.appSettingDao().getAll().map { it.key }.toHashSet()
            val missingSettings = payload.settings.filter { !existingSettingsKeys.contains(it.key) }
            if (missingSettings.isNotEmpty()) {
                db.appSettingDao().upsertAll(missingSettings)
                settingsApplied = missingSettings.size
            }
        }

        syncSequenceCounters()
        val autoExpired = processExpiredOrders(System.currentTimeMillis())

        ImportResult(
            mode = mode,
            employeesAdded = empAdded,
            employeesUpdated = empUpdated,
            employeesSkipped = empSkipped,
            clientsAdded = cliAdded,
            clientsUpdated = cliUpdated,
            clientsSkipped = cliSkipped,
            ordersAdded = ordAdded,
            ordersUpdated = ordUpdated,
            ordersSkipped = ordSkipped,
            historyAdded = histAdded,
            settingsApplied = settingsApplied,
            expiredAutoMoved = autoExpired,
            safetyBackupFile = safetyBackupFile
        )
    }

    // --- Pure Analytics Calculators ---
    fun computeDashboardStats(
        orders: List<OrderEntity>,
        employees: List<EmployeeEntity>,
        clients: List<ClientEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): DashboardStats {
        val active = orders.count { it.status == OrderStatus.NOW.name }
        val completed = orders.count { it.status == OrderStatus.COMPLETE.name }
        val cancelled = orders.count { it.status == OrderStatus.CANCELLED.name }
        val uncompleted = orders.count { it.status == OrderStatus.UNCOMPLETE.name }
        val expiringSoon = orders.count {
            it.status == OrderStatus.NOW.name && DateUtils.isExpiringSoon(it.expiryTimeMillis, nowMillis)
        }
        val pct = if (orders.isEmpty()) 0f else (completed.toFloat() / orders.size.toFloat()) * 100f
        return DashboardStats(
            totalOrders = orders.size,
            activeOrders = active,
            completedOrders = completed,
            cancelledOrders = cancelled,
            uncompletedOrders = uncompleted,
            totalEmployees = employees.size,
            availableEmployees = employees.count { it.isAvailable },
            totalClients = clients.size,
            expiringSoonCount = expiringSoon,
            completionPercent = pct
        )
    }

    fun computePeriodReport(
        period: ReportPeriod,
        orders: List<OrderEntity>,
        employees: List<EmployeeEntity>,
        clients: List<ClientEntity>,
        customStartMillis: Long? = null,
        customEndMillis: Long? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): PeriodReport {
        val (start, end, title) = when (period) {
            ReportPeriod.DAILY -> {
                val s = DateUtils.startOfDay(nowMillis)
                val e = DateUtils.endOfDay(nowMillis)
                Triple(s, e, "Daily Report (${DateUtils.formatDate(nowMillis)})")
            }
            ReportPeriod.WEEKLY -> {
                val s = DateUtils.startOfWeek(nowMillis)
                val e = DateUtils.endOfDay(nowMillis)
                Triple(s, e, "Weekly Report (${DateUtils.formatDate(s)} - ${DateUtils.formatDate(e)})")
            }
            ReportPeriod.MONTHLY -> {
                val s = DateUtils.startOfMonth(nowMillis)
                val e = DateUtils.endOfDay(nowMillis)
                Triple(s, e, "Monthly Report (${DateUtils.formatDate(s)} - ${DateUtils.formatDate(e)})")
            }
            ReportPeriod.CUSTOM -> {
                val s = customStartMillis?.let { DateUtils.startOfDay(it) } ?: DateUtils.startOfMonth(nowMillis)
                val e = customEndMillis?.let { DateUtils.endOfDay(it) } ?: DateUtils.endOfDay(nowMillis)
                val safeStart = minOf(s, e)
                val safeEnd = maxOf(s, e)
                Triple(safeStart, safeEnd, "Custom Report (${DateUtils.formatDate(safeStart)} - ${DateUtils.formatDate(safeEnd)})")
            }
            ReportPeriod.ALL -> Triple(null, null, "Complete Business Records")
        }

        val filtered = if (start != null && end != null) {
            orders.filter { it.startTimeMillis in start..end || it.createdAt in start..end }
        } else orders

        val nowCount = filtered.count { it.status == OrderStatus.NOW.name }
        val completedCount = filtered.count { it.status == OrderStatus.COMPLETE.name }
        val cancelledCount = filtered.count { it.status == OrderStatus.CANCELLED.name }
        val uncompletedCount = filtered.count { it.status == OrderStatus.UNCOMPLETE.name }
        val total = filtered.size
        val finalized = completedCount + cancelledCount + uncompletedCount

        val completionPct = if (total == 0) 0f else (completedCount.toFloat() / total.toFloat()) * 100f
        val finalizedPct = if (finalized == 0) 0f else (completedCount.toFloat() / finalized.toFloat()) * 100f

        val clientLookup = clients.associateBy { it.clientId }
        val clientRows = filtered.groupBy { it.clientId }.map { (clientId, cOrders) ->
            val client = clientLookup[clientId]
            ClientReportRow(
                clientId = clientId,
                clientName = client?.name ?: cOrders.first().clientNameSnapshot,
                clientType = client?.clientType ?: cOrders.first().clientTypeSnapshot,
                totalOrders = cOrders.size,
                nowCount = cOrders.count { it.status == OrderStatus.NOW.name },
                completedCount = cOrders.count { it.status == OrderStatus.COMPLETE.name },
                cancelledCount = cOrders.count { it.status == OrderStatus.CANCELLED.name },
                uncompletedCount = cOrders.count { it.status == OrderStatus.UNCOMPLETE.name }
            )
        }.sortedByDescending { it.totalOrders }

        val empStatsMap = mutableMapOf<String, MutableList<OrderEntity>>()
        filtered.forEach { order ->
            ListJsonCodec.decode(order.assignedEmployeeIdsJson).forEach { empId ->
                empStatsMap.getOrPut(empId) { mutableListOf() }.add(order)
            }
        }
        val employeeLookup = employees.associateBy { it.employeeId }
        val empRows = empStatsMap.map { (empId, eOrders) ->
            val emp = employeeLookup[empId]
            EmployeeReportRow(
                employeeId = empId,
                employeeName = emp?.name ?: "Removed Employee",
                rating = emp?.ratingEnum() ?: EmployeeRating.NORMAL,
                isAvailable = emp?.isAvailable ?: false,
                totalAssignments = eOrders.size,
                nowCount = eOrders.count { it.status == OrderStatus.NOW.name },
                completedCount = eOrders.count { it.status == OrderStatus.COMPLETE.name },
                cancelledCount = eOrders.count { it.status == OrderStatus.CANCELLED.name },
                uncompletedCount = eOrders.count { it.status == OrderStatus.UNCOMPLETE.name }
            )
        }.sortedByDescending { it.totalAssignments }

        return PeriodReport(
            period = period,
            title = title,
            startMillis = start,
            endMillis = end,
            totalOrders = total,
            nowCount = nowCount,
            completedCount = completedCount,
            cancelledCount = cancelledCount,
            uncompletedCount = uncompletedCount,
            completionPercent = completionPct,
            finalizedCompletionPercent = finalizedPct,
            filteredOrders = filtered,
            clientRows = clientRows,
            employeeRows = empRows
        )
    }
}
