package com.example.data.model

import com.example.data.db.AppSettingEntity
import com.example.data.db.ClientEntity
import com.example.data.db.EmployeeEntity
import com.example.data.db.OrderEntity
import com.example.data.db.OrderHistoryEntity

data class AgencySettings(
    val agencyName: String = "TRUSTORA",
    val adminName: String = "Admin",
    val agencyPhone: String = "",
    val agencyAddress: String = "",
    val defaultDurationDays: Int = 7,
    val lastBackupAt: Long? = null,
    val lastBackupFormat: String? = null
)

data class DashboardStats(
    val totalOrders: Int = 0,
    val activeOrders: Int = 0,
    val completedOrders: Int = 0,
    val cancelledOrders: Int = 0,
    val uncompletedOrders: Int = 0,
    val totalEmployees: Int = 0,
    val availableEmployees: Int = 0,
    val totalClients: Int = 0,
    val expiringSoonCount: Int = 0,
    val completionPercent: Float = 0f
)

enum class ReportPeriod(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    CUSTOM("Custom"),
    ALL("All Time")
}

data class ClientReportRow(
    val clientId: String,
    val clientName: String,
    val clientType: String,
    val totalOrders: Int,
    val nowCount: Int,
    val completedCount: Int,
    val cancelledCount: Int,
    val uncompletedCount: Int
)

data class EmployeeReportRow(
    val employeeId: String,
    val employeeName: String,
    val rating: EmployeeRating,
    val isAvailable: Boolean,
    val totalAssignments: Int,
    val nowCount: Int,
    val completedCount: Int,
    val cancelledCount: Int,
    val uncompletedCount: Int
)

data class PeriodReport(
    val period: ReportPeriod,
    val title: String,
    val startMillis: Long?,
    val endMillis: Long?,
    val totalOrders: Int,
    val nowCount: Int,
    val completedCount: Int,
    val cancelledCount: Int,
    val uncompletedCount: Int,
    val completionPercent: Float,
    val finalizedCompletionPercent: Float,
    val filteredOrders: List<OrderEntity>,
    val clientRows: List<ClientReportRow>,
    val employeeRows: List<EmployeeReportRow>
)

data class BackupPayload(
    val backupVersion: Int,
    val appVersion: String,
    val appVersionCode: Int,
    val createdAtMillis: Long,
    val createdAtIso: String,
    val format: String,
    val checksumSha256: String?,
    val checksumVerified: Boolean,
    val sourceFileName: String,
    val warnings: List<String>,
    val employees: List<EmployeeEntity>,
    val clients: List<ClientEntity>,
    val orders: List<OrderEntity>,
    val orderHistory: List<OrderHistoryEntity>,
    val settings: List<AppSettingEntity>
) {
    val activeCount: Int get() = orders.count { it.status == OrderStatus.NOW.name }
    val completedCount: Int get() = orders.count { it.status == OrderStatus.COMPLETE.name }
    val cancelledCount: Int get() = orders.count { it.status == OrderStatus.CANCELLED.name }
    val uncompletedCount: Int get() = orders.count { it.status == OrderStatus.UNCOMPLETE.name }
}

enum class ImportMode {
    MERGE,
    REPLACE_ALL
}

data class ImportResult(
    val mode: ImportMode,
    val employeesAdded: Int,
    val employeesUpdated: Int,
    val employeesSkipped: Int,
    val clientsAdded: Int,
    val clientsUpdated: Int,
    val clientsSkipped: Int,
    val ordersAdded: Int,
    val ordersUpdated: Int,
    val ordersSkipped: Int,
    val historyAdded: Int,
    val settingsApplied: Int,
    val expiredAutoMoved: Int,
    val safetyBackupFile: String? = null
)

data class ExportedFileInfo(
    val fileName: String,
    val displayPath: String,
    val sizeBytes: Long,
    val mimeType: String,
    val createdAtMillis: Long,
    val cacheFilePath: String
)
