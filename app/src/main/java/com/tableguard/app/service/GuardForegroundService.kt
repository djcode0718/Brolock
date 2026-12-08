package com.tableguard.app.service

import android.app.Service
import android.content.Intent
import android.os.IBinder

class GuardForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}
