package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        EmployeeEntity::class,
        ClientEntity::class,
        OrderEntity::class,
        OrderHistoryEntity::class,
        AppSettingEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TrustoraDatabase : RoomDatabase() {
    abstract fun employeeDao(): EmployeeDao
    abstract fun clientDao(): ClientDao
    abstract fun orderDao(): OrderDao
    abstract fun orderHistoryDao(): OrderHistoryDao
    abstract fun appSettingDao(): AppSettingDao

    companion object {
        const val DB_NAME = "trustora_agency.db"

        @Volatile
        private var INSTANCE: TrustoraDatabase? = null

        fun getInstance(context: Context): TrustoraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TrustoraDatabase::class.java,
                    DB_NAME
                ).build().also { INSTANCE = it }
            }
        }

        fun createInMemory(context: Context): TrustoraDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                TrustoraDatabase::class.java
            ).allowMainThreadQueries().build()
        }
    }
}
