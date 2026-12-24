package com.example.data.export

import android.content.Context
import com.example.BuildConfig
import com.example.data.db.AppSettingEntity
import com.example.data.db.ClientEntity
import com.example.data.db.EmployeeEntity
import com.example.data.db.OrderEntity
import com.example.data.db.OrderHistoryEntity
import com.example.data.model.BackupPayload
import com.example.data.model.EmployeeRating
import com.example.data.model.ExportedFileInfo
import com.example.data.model.OrderStatus
import com.example.data.util.DateUtils
import com.example.data.util.ListJsonCodec
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object BackupZipManager {
    const val CURRENT_BACKUP_VERSION = 1
    const val BACKUP_JSON_ENTRY = "trustora_backup.json"
    const val MANIFEST_JSON_ENTRY = "manifest.json"
    const val MIME_ZIP = "application/zip"
    private const val MAX_ENTRY_BYTES = 50 * 1024 * 1024L // 50 MB safety cap against zip bombs
    private const val APP_IDENTIFIER = "TRUSTORA_SERVICE_AGENCY"

    fun buildBackupFileName(nowMillis: Long = System.currentTimeMillis()): String {
        return "TRUSTORA_Backup_${DateUtils.formatFileTimestamp(nowMillis)}.zip"
    }

    fun exportToCacheZip(
        context: Context,
        employees: List<EmployeeEntity>,
        clients: List<ClientEntity>,
        orders: List<OrderEntity>,
        history: List<OrderHistoryEntity>,
        settings: List<AppSettingEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): ExportedFileInfo {
        val dir = FileShareHelper.getExportsDir(context)
        val fileName = buildBackupFileName(nowMillis)
        val file = File(dir, fileName)
        file.outputStream().use { out ->
            writeBackupZip(out, employees, clients, orders, history, settings, nowMillis)
        }
        return ExportedFileInfo(
            fileName = fileName,
            displayPath = "Backup Archive (.zip)",
            sizeBytes = file.length(),
            mimeType = MIME_ZIP,
            createdAtMillis = file.lastModified(),
            cacheFilePath = file.absolutePath
        )
    }

    fun writeSafetyBackup(
        context: Context,
        employees: List<EmployeeEntity>,
        clients: List<ClientEntity>,
        orders: List<OrderEntity>,
        history: List<OrderHistoryEntity>,
        settings: List<AppSettingEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): File {
        val dir = File(context.filesDir, "backups").apply { mkdirs() }
        val file = File(dir, "TRUSTORA_Safety_Before_Replace.zip")
        file.outputStream().use { out ->
            writeBackupZip(out, employees, clients, orders, history, settings, nowMillis)
        }
        return file
    }

    fun writeBackupZip(
        outputStream: OutputStream,
        employees: List<EmployeeEntity>,
        clients: List<ClientEntity>,
        orders: List<OrderEntity>,
        history: List<OrderHistoryEntity>,
        settings: List<AppSettingEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val backupJsonString = serializeBackupJson(
            employees = employees,
            clients = clients,
            orders = orders,
            history = history,
            settings = settings,
            nowMillis = nowMillis
        )
        val backupBytes = backupJsonString.toByteArray(Charsets.UTF_8)
        val sha256 = sha256Hex(backupBytes)

        val manifestJson = JSONObject().apply {
            put("appId", APP_IDENTIFIER)
            put("backupVersion", CURRENT_BACKUP_VERSION)
            put("appVersion", BuildConfig.VERSION_NAME)
            put("appVersionCode", BuildConfig.VERSION_CODE)
            put("createdAtMillis", nowMillis)
            put("createdAtIso", DateUtils.formatIsoUtc(nowMillis))
            put("payloadFile", BACKUP_JSON_ENTRY)
            put("checksumSha256", sha256)
            put("counts", JSONObject().apply {
                put("employees", employees.size)
                put("clients", clients.size)
                put("orders", orders.size)
                put("nowOrders", orders.count { it.status == OrderStatus.NOW.name })
                put("completeOrders", orders.count { it.status == OrderStatus.COMPLETE.name })
                put("cancelledOrders", orders.count { it.status == OrderStatus.CANCELLED.name })
                put("uncompleteOrders", orders.count { it.status == OrderStatus.UNCOMPLETE.name })
                put("orderHistory", history.size)
                put("settings", settings.size)
            })
        }
        val manifestBytes = manifestJson.toString(2).toByteArray(Charsets.UTF_8)

        ZipOutputStream(outputStream.buffered()).use { zos ->
            zos.putNextEntry(ZipEntry(BACKUP_JSON_ENTRY))
            zos.write(backupBytes)
            zos.closeEntry()

            zos.putNextEntry(ZipEntry(MANIFEST_JSON_ENTRY))
            zos.write(manifestBytes)
            zos.closeEntry()
            zos.finish()
        }
    }

    fun serializeBackupJson(
        employees: List<EmployeeEntity>,
        clients: List<ClientEntity>,
        orders: List<OrderEntity>,
        history: List<OrderHistoryEntity>,
        settings: List<AppSettingEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject().apply {
            put("appId", APP_IDENTIFIER)
            put("backupVersion", CURRENT_BACKUP_VERSION)
            put("appVersion", BuildConfig.VERSION_NAME)
            put("appVersionCode", BuildConfig.VERSION_CODE)
            put("createdAtMillis", nowMillis)
            put("createdAtIso", DateUtils.formatIsoUtc(nowMillis))

            put("employees", JSONArray().apply {
                employees.forEach { e ->
                    put(JSONObject().apply {
                        put("employeeId", e.employeeId)
                        put("name", e.name)
                        put("age", e.age)
                        put("gender", e.gender)
                        put("mobile", e.mobile)
                        put("rating", e.rating)
                        put("isAvailable", e.isAvailable)
                        put("createdAt", e.createdAt)
                        put("updatedAt", e.updatedAt)
                    })
                }
            })

            put("clients", JSONArray().apply {
                clients.forEach { c ->
                    put(JSONObject().apply {
                        put("clientId", c.clientId)
                        put("name", c.name)
                        put("clientType", c.clientType)
                        put("location", c.location)
                        put("contactPerson", c.contactPerson)
                        put("mobile", c.mobile)
                        put("createdAt", c.createdAt)
                        put("updatedAt", c.updatedAt)
                    })
                }
            })

            put("orders", JSONArray().apply {
                orders.forEach { o ->
                    put(JSONObject().apply {
                        put("orderId", o.orderId)
                        put("clientId", o.clientId)
                        put("clientNameSnapshot", o.clientNameSnapshot)
                        put("clientTypeSnapshot", o.clientTypeSnapshot)
                        put("clientLocationSnapshot", o.clientLocationSnapshot)
                        put("clientContactSnapshot", o.clientContactSnapshot)
                        put("clientMobileSnapshot", o.clientMobileSnapshot)
                        put("requiredCategories", JSONArray(ListJsonCodec.decode(o.requiredCategoriesJson)))
                        put("requiredQuantity", o.requiredQuantity)
                        put("assignedEmployeeIds", JSONArray(ListJsonCodec.decode(o.assignedEmployeeIdsJson)))
                        put("startTimeMillis", o.startTimeMillis)
                        put("durationDays", o.durationDays)
                        put("expiryTimeMillis", o.expiryTimeMillis)
                        put("status", o.status)
                        put("cancellationReason", o.cancellationReason ?: JSONObject.NULL)
                        put("notes", o.notes)
                        put("statusChangedAt", o.statusChangedAt)
                        put("completedAt", o.completedAt ?: JSONObject.NULL)
                        put("cancelledAt", o.cancelledAt ?: JSONObject.NULL)
                        put("createdAt", o.createdAt)
                        put("updatedAt", o.updatedAt)
                    })
                }
            })

            put("orderHistory", JSONArray().apply {
                history.forEach { h ->
                    put(JSONObject().apply {
                        put("historyId", h.historyId)
                        put("orderId", h.orderId)
                        put("fromStatus", h.fromStatus ?: JSONObject.NULL)
                        put("toStatus", h.toStatus)
                        put("note", h.note)
                        put("timestamp", h.timestamp)
                    })
                }
            })

            put("settings", JSONArray().apply {
                settings.forEach { s ->
                    put(JSONObject().apply {
                        put("key", s.key)
                        put("value", s.value)
                    })
                }
            })
        }
        return root.toString(2)
    }

    /**
     * Reads and validates either a ZIP+JSON backup (primary) or standalone JSON backup (legacy compatibility).
     */
    fun parseAndValidateBackup(inputStream: InputStream, sourceFileName: String): Result<BackupPayload> {
        return runCatching {
            val rawBytes = readBoundedBytes(inputStream, MAX_ENTRY_BYTES)
            require(rawBytes.isNotEmpty()) { "Selected file is empty." }

            val isZip = rawBytes.size >= 4 &&
                rawBytes[0] == 0x50.toByte() &&
                rawBytes[1] == 0x4B.toByte() &&
                (rawBytes[2] == 0x03.toByte() || rawBytes[2] == 0x05.toByte() || rawBytes[2] == 0x07.toByte())

            val warnings = mutableListOf<String>()
            val payloadBytes: ByteArray
            var expectedChecksum: String? = null
            var format = "ZIP + JSON"

            if (isZip) {
                var foundPayload: ByteArray? = null
                var foundManifest: ByteArray? = null
                var fallbackJson: ByteArray? = null

                ZipInputStream(rawBytes.inputStream()).use { zis ->
                    var entry = zis.nextEntry
                    var entryCount = 0
                    while (entry != null) {
                        entryCount++
                        require(entryCount <= 100) { "Backup ZIP contains too many entries." }
                        val name = entry.name
                        // Zip-slip path traversal check
                        require(!name.contains("..") && !name.startsWith("/") && !name.startsWith("\\")) {
                            "Invalid file path inside ZIP backup: $name"
                        }
                        if (!entry.isDirectory) {
                            val normalized = name.substringAfterLast('/')
                            when {
                                normalized.equals(BACKUP_JSON_ENTRY, ignoreCase = true) -> {
                                    foundPayload = readBoundedBytes(zis, MAX_ENTRY_BYTES)
                                }
                                normalized.equals(MANIFEST_JSON_ENTRY, ignoreCase = true) -> {
                                    foundManifest = readBoundedBytes(zis, 1024 * 1024L)
                                }
                                normalized.endsWith(".json", ignoreCase = true) && fallbackJson == null -> {
                                    fallbackJson = readBoundedBytes(zis, MAX_ENTRY_BYTES)
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }

                payloadBytes = foundPayload ?: fallbackJson
                    ?: error("This ZIP file is not a TRUSTORA backup (missing $BACKUP_JSON_ENTRY). Please choose the ZIP file exported from 'Export Full Backup', not an Excel/PDF file.")

                if (foundPayload == null && fallbackJson != null) {
                    warnings.add("Loaded fallback JSON file inside ZIP archive.")
                }

                if (foundManifest != null) {
                    val manifestText = String(foundManifest, Charsets.UTF_8).removePrefix("\uFEFF").trim()
                    val manifestObj = JSONObject(manifestText)
                    expectedChecksum = manifestObj.optString("checksumSha256").takeIf { it.isNotBlank() }
                } else {
                    warnings.add("Manifest file missing; integrity checksum could not be verified.")
                }
            } else {
                format = "JSON"
                payloadBytes = rawBytes
                warnings.add("Standalone JSON backup imported (ZIP + JSON is recommended).")
            }

            val actualSha = sha256Hex(payloadBytes)
            val checksumVerified = if (expectedChecksum != null) {
                if (!expectedChecksum.equals(actualSha, ignoreCase = true)) {
                    error("Backup integrity check failed (SHA-256 mismatch). The file may be corrupted or modified.")
                }
                true
            } else {
                false
            }

            val jsonText = String(payloadBytes, Charsets.UTF_8).removePrefix("\uFEFF").trim()
            require(jsonText.startsWith("{")) {
                "Selected file is not a valid TRUSTORA backup (.zip or .json). PDF and Excel files cannot be used to restore data."
            }
            val root = JSONObject(jsonText)

            val appId = root.optString("appId")
            if (appId.isNotBlank() && appId != APP_IDENTIFIER) {
                error("This file is not a valid TRUSTORA backup (unexpected app identifier).")
            }

            val hasKnownSection = root.has("employees") || root.has("clients") || root.has("orders")
            require(hasKnownSection) { "Backup JSON is missing TRUSTORA data tables (employees, clients, orders)." }

            val backupVersion = root.optInt("backupVersion", 1)
            if (backupVersion > CURRENT_BACKUP_VERSION) {
                warnings.add("Backup version v$backupVersion is newer than supported v$CURRENT_BACKUP_VERSION. Compatible fields will be imported.")
            }

            val appVersion = root.optString("appVersion", "1.0")
            val appVersionCode = root.optInt("appVersionCode", 1)
            val createdAtMillis = root.optLong("createdAtMillis", System.currentTimeMillis())
            val createdAtIso = root.optString("createdAtIso", DateUtils.formatIsoUtc(createdAtMillis))

            val employees = parseEmployees(root.optJSONArray("employees"), warnings)
            val clients = parseClients(root.optJSONArray("clients"), warnings)
            val orders = parseOrders(root.optJSONArray("orders"), warnings)
            val history = parseHistory(root.optJSONArray("orderHistory"), warnings)
            val settings = parseSettings(root.optJSONArray("settings"))

            BackupPayload(
                backupVersion = backupVersion,
                appVersion = appVersion,
                appVersionCode = appVersionCode,
                createdAtMillis = createdAtMillis,
                createdAtIso = createdAtIso,
                format = format,
                checksumSha256 = actualSha,
                checksumVerified = checksumVerified,
                sourceFileName = sourceFileName,
                warnings = warnings,
                employees = employees,
                clients = clients,
                orders = orders,
                orderHistory = history,
                settings = settings
            )
        }
    }

    private fun parseEmployees(array: JSONArray?, warnings: MutableList<String>): List<EmployeeEntity> {
        if (array == null) return emptyList()
        val seen = HashSet<String>()
        val result = mutableListOf<EmployeeEntity>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("employeeId").trim()
            val name = obj.optString("name").trim()
            if (id.isEmpty() || name.isEmpty()) {
                warnings.add("Skipped invalid employee record at index $i.")
                continue
            }
            if (!seen.add(id)) {
                warnings.add("Skipped duplicate employee ID $id inside backup.")
                continue
            }
            val now = System.currentTimeMillis()
            result.add(
                EmployeeEntity(
                    employeeId = id,
                    name = name,
                    age = obj.optInt("age", 25).coerceIn(16, 85),
                    gender = obj.optString("gender", "Other").ifBlank { "Other" },
                    mobile = obj.optString("mobile", ""),
                    rating = EmployeeRating.fromString(obj.optString("rating")).name,
                    isAvailable = obj.optBoolean("isAvailable", true),
                    createdAt = obj.optLong("createdAt", now),
                    updatedAt = obj.optLong("updatedAt", now)
                )
            )
        }
        return result
    }

    private fun parseClients(array: JSONArray?, warnings: MutableList<String>): List<ClientEntity> {
        if (array == null) return emptyList()
        val seen = HashSet<String>()
        val result = mutableListOf<ClientEntity>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("clientId").trim()
            val name = obj.optString("name").trim()
            if (id.isEmpty() || name.isEmpty()) {
                warnings.add("Skipped invalid client record at index $i.")
                continue
            }
            if (!seen.add(id)) {
                warnings.add("Skipped duplicate client ID $id inside backup.")
                continue
            }
            val now = System.currentTimeMillis()
            result.add(
                ClientEntity(
                    clientId = id,
                    name = name,
                    clientType = obj.optString("clientType", "Hotel").ifBlank { "Hotel" },
                    location = obj.optString("location", ""),
                    contactPerson = obj.optString("contactPerson", ""),
                    mobile = obj.optString("mobile", ""),
                    createdAt = obj.optLong("createdAt", now),
                    updatedAt = obj.optLong("updatedAt", now)
                )
            )
        }
        return result
    }

    private fun parseOrders(array: JSONArray?, warnings: MutableList<String>): List<OrderEntity> {
        if (array == null) return emptyList()
        val seen = HashSet<String>()
        val result = mutableListOf<OrderEntity>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("orderId").trim()
            val clientId = obj.optString("clientId").trim()
            if (id.isEmpty() || clientId.isEmpty()) {
                warnings.add("Skipped invalid order record at index $i.")
                continue
            }
            if (!seen.add(id)) {
                warnings.add("Skipped duplicate order ID $id inside backup.")
                continue
            }
            val now = System.currentTimeMillis()
            val startMillis = obj.optLong("startTimeMillis", now)
            val duration = obj.optInt("durationDays", 7).coerceAtLeast(1)
            val expiry = obj.optLong("expiryTimeMillis", DateUtils.calculateExpiry(startMillis, duration))
            val status = OrderStatus.fromString(obj.optString("status")) ?: OrderStatus.NOW
            val categories = readStringList(obj, "requiredCategories", "requiredCategoriesJson")
            val empIds = readStringList(obj, "assignedEmployeeIds", "assignedEmployeeIdsJson")
            val reason = if (obj.isNull("cancellationReason")) null else obj.optString("cancellationReason").takeIf { it.isNotBlank() }
            val completedAt = if (obj.has("completedAt") && !obj.isNull("completedAt")) obj.optLong("completedAt") else null
            val cancelledAt = if (obj.has("cancelledAt") && !obj.isNull("cancelledAt")) obj.optLong("cancelledAt") else null

            result.add(
                OrderEntity(
                    orderId = id,
                    clientId = clientId,
                    clientNameSnapshot = obj.optString("clientNameSnapshot", "Client $clientId"),
                    clientTypeSnapshot = obj.optString("clientTypeSnapshot", "Other"),
                    clientLocationSnapshot = obj.optString("clientLocationSnapshot", ""),
                    clientContactSnapshot = obj.optString("clientContactSnapshot", ""),
                    clientMobileSnapshot = obj.optString("clientMobileSnapshot", ""),
                    requiredCategoriesJson = ListJsonCodec.encode(categories),
                    requiredQuantity = obj.optInt("requiredQuantity", 1).coerceAtLeast(1),
                    assignedEmployeeIdsJson = ListJsonCodec.encode(empIds),
                    startTimeMillis = startMillis,
                    durationDays = duration,
                    expiryTimeMillis = expiry,
                    status = status.name,
                    cancellationReason = reason,
                    notes = obj.optString("notes", ""),
                    statusChangedAt = obj.optLong("statusChangedAt", now),
                    completedAt = completedAt,
                    cancelledAt = cancelledAt,
                    createdAt = obj.optLong("createdAt", startMillis),
                    updatedAt = obj.optLong("updatedAt", now)
                )
            )
        }
        return result
    }

    private fun parseHistory(array: JSONArray?, warnings: MutableList<String>): List<OrderHistoryEntity> {
        if (array == null) return emptyList()
        val seen = HashSet<String>()
        val result = mutableListOf<OrderHistoryEntity>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val orderId = obj.optString("orderId").trim()
            val toStatus = obj.optString("toStatus").trim()
            if (orderId.isEmpty() || toStatus.isEmpty()) {
                warnings.add("Skipped invalid history entry at index $i.")
                continue
            }
            val historyId = obj.optString("historyId").trim().ifBlank { UUID.randomUUID().toString() }
            if (!seen.add(historyId)) continue
            val fromStatus = if (obj.isNull("fromStatus")) null else obj.optString("fromStatus").takeIf { it.isNotBlank() }
            result.add(
                OrderHistoryEntity(
                    historyId = historyId,
                    orderId = orderId,
                    fromStatus = fromStatus,
                    toStatus = toStatus,
                    note = obj.optString("note", ""),
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                )
            )
        }
        return result
    }

    private fun parseSettings(array: JSONArray?): List<AppSettingEntity> {
        if (array == null) return emptyList()
        val result = mutableListOf<AppSettingEntity>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val key = obj.optString("key").trim()
            if (key.isNotEmpty()) {
                result.add(AppSettingEntity(key, obj.optString("value", "")))
            }
        }
        return result
    }

    private fun readStringList(obj: JSONObject, arrayKey: String, jsonKey: String): List<String> {
        val arr = obj.optJSONArray(arrayKey)
        if (arr != null) {
            return buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i).trim()
                    if (v.isNotEmpty()) add(v)
                }
            }
        }
        return ListJsonCodec.decode(obj.optString(jsonKey))
    }

    private fun readBoundedBytes(input: InputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            require(total <= maxBytes) { "Backup file exceeds safe size limit (${maxBytes / (1024 * 1024)} MB)." }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
