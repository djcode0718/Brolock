package com.tableguard.app

import android.app.Application

/**
 * Application entry point and manual lightweight DI container (zero Hilt/Dagger bloat).
 */
class TableGuardApp : Application() {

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
