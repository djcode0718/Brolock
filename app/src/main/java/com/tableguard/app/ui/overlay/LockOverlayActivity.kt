package com.tableguard.app.ui.overlay

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

class LockOverlayActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            )
        }
    }

    companion object {
        const val EXTRA_MODE = "extra_overlay_mode"
        const val EXTRA_TARGET_PACKAGE = "extra_target_package"
        const val EXTRA_SLOT_END_MS = "extra_slot_end_ms"

        const val MODE_APP_LOCK = "APP_LOCK"
        const val MODE_TAMPER_GUARD = "TAMPER_GUARD"
    }
}
