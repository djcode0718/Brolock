package com.tableguard.app

import android.app.Application
import com.tableguard.app.data.db.AppDatabase
import com.tableguard.app.data.prefs.AdminSettingsStore
import com.tableguard.app.data.repository.DefaultGuardRepository
import com.tableguard.app.data.repository.GuardRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Application entry point and manual lightweight DI container (zero Hilt/Dagger bloat).
 */
class TableGuardApp : Application() {

    val applicationScope: CoroutineScope by lazy {
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    val database: AppDatabase by lazy {
        AppDatabase.getInstance(this)
    }

    val adminSettingsStore: AdminSettingsStore by lazy {
        AdminSettingsStore(this)
    }

    val repository: GuardRepository by lazy {
        DefaultGuardRepository(
            database = database,
            settingsStore = adminSettingsStore,
            externalScope = applicationScope
        )
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        @Volatile
        lateinit var instance: TableGuardApp
            private set
    }
}
