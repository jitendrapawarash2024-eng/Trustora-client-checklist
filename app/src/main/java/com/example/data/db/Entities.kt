package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.EmployeeRating
import com.example.data.model.OrderStatus

@Entity(tableName = "employees")
data class EmployeeEntity(
    @PrimaryKey val employeeId: String,
    val name: String,
    val age: Int,
    val gender: String,
    val mobile: String,
    val rating: String = EmployeeRating.GOOD.name,
    val isAvailable: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun ratingEnum(): EmployeeRating = EmployeeRating.fromString(rating)
}

@Entity(tableName = "clients")
data class ClientEntity(
    @PrimaryKey val clientId: String,
    val name: String,
    val clientType: String,
    val location: String,
    val contactPerson: String,
    val mobile: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey val orderId: String,
    val clientId: String,
    val clientNameSnapshot: String,
    val clientTypeSnapshot: String,
    val clientLocationSnapshot: String,
    val clientContactSnapshot: String,
    val clientMobileSnapshot: String,
    val requiredCategoriesJson: String,
    val requiredQuantity: Int,
    val assignedEmployeeIdsJson: String,
    val startTimeMillis: Long,
    val durationDays: Int = 7,
    val expiryTimeMillis: Long,
    val status: String = OrderStatus.NOW.name,
    val cancellationReason: String? = null,
    val notes: String = "",
    val statusChangedAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    val cancelledAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun statusEnum(): OrderStatus = OrderStatus.fromString(status) ?: OrderStatus.NOW
}

@Entity(tableName = "order_history")
data class OrderHistoryEntity(
    @PrimaryKey val historyId: String,
    val orderId: String,
    val fromStatus: String?,
    val toStatus: String,
    val note: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "app_settings")
data class AppSettingEntity(
    @PrimaryKey val key: String,
    val value: String
)
