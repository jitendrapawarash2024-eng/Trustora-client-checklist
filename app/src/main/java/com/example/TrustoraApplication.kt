package com.example

import android.app.Application
import com.example.data.db.TrustoraDatabase
import com.example.data.repository.TrustoraRepository

class TrustoraApplication : Application() {
    lateinit var database: TrustoraDatabase
        private set

    lateinit var repository: TrustoraRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = TrustoraDatabase.getInstance(this)
        repository = TrustoraRepository(database)
    }
}
