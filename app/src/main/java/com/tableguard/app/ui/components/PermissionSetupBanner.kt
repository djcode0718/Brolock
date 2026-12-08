package com.tableguard.app.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.tableguard.app.service.GuardAccessibilityService
import com.tableguard.app.service.GuardDeviceAdminReceiver
import com.tableguard.app.ui.theme.BgTrueBlack
import com.tableguard.app.ui.theme.BorderSubtle
import com.tableguard.app.ui.theme.StatusCorrect
import com.tableguard.app.ui.theme.StatusWarning
import com.tableguard.app.ui.theme.Surface1
import com.tableguard.app.ui.theme.Surface2
import com.tableguard.app.ui.theme.TableGuardTextStyles
import com.tableguard.app.ui.theme.TextPrimary
import com.tableguard.app.ui.theme.TextSecondary

@Immutable
data class PermissionStatusSnapshot(
    val accessibilityEnabled: Boolean = false,
    val overlayGranted: Boolean = false,
    val batteryUnrestricted: Boolean = false,
    val microphoneGranted: Boolean = false,
    val deviceAdminActive: Boolean = false
) {
    val allCorePermissionsGranted: Boolean
        get() = accessibilityEnabled && overlayGranted && batteryUnrestricted && microphoneGranted
}

object PermissionChecker {
    fun readSnapshot(context: Context): PermissionStatusSnapshot {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryUnrestricted = powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false
        val micGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        return PermissionStatusSnapshot(
            accessibilityEnabled = GuardAccessibilityService.isEnabledInSettings(context),
            overlayGranted = Settings.canDrawOverlays(context),
            batteryUnrestricted = batteryUnrestricted,
            microphoneGranted = micGranted,
            deviceAdminActive = GuardDeviceAdminReceiver.isAdminActive(context)
        )
    }

    fun openAccessibilitySettings(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun openOverlaySettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    @SuppressLint("BatteryLife")
    fun openBatteryOptimizationSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            context.startActivity(
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun buildDeviceAdminIntent(context: Context): Intent {
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(
                DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                GuardDeviceAdminReceiver.componentName(context)
            )
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Prevents unauthorized uninstallation of TableGuard on this Realme Pad."
            )
        }
    }
}

/**
 * Compact checklist banner shown on HomeScreen whenever one or more core Realme Pad
 * permissions are missing.
 */
@Composable
fun PermissionSetupBanner(
    status: PermissionStatusSnapshot,
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenBattery: () -> Unit,
    onRequestMicrophone: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (status.allCorePermissionsGranted) return

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Surface1,
        border = BorderStroke(1.dp, BorderSubtle),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = StatusWarning,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Setup Required for Blocking",
                    style = TableGuardTextStyles.CardTitle,
                    color = TextPrimary
                )
            }
            Text(
                text = "Grant these offline permissions once so TableGuard works reliably on Realme Pad.",
                style = TableGuardTextStyles.BodyMuted,
                color = TextSecondary
            )

            PermissionActionRow(
                title = "Accessibility Service",
                subtitle = "Detects blocked apps & protects settings",
                granted = status.accessibilityEnabled,
                onClick = onOpenAccessibility
            )
            PermissionActionRow(
                title = "Display Over Other Apps",
                subtitle = "Shows full-screen table lock overlay",
                granted = status.overlayGranted,
                onClick = onOpenOverlay
            )
            PermissionActionRow(
                title = "Unrestricted Battery",
                subtitle = "Prevents Realme UI from stopping blocker",
                granted = status.batteryUnrestricted,
                onClick = onOpenBattery
            )
            PermissionActionRow(
                title = "Microphone (Offline Voice)",
                subtitle = "Listens to spoken multiplication answers",
                granted = status.microphoneGranted,
                onClick = onRequestMicrophone
            )
        }
    }
}

@Composable
fun PermissionActionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = !granted, onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = Surface2,
        border = BorderStroke(1.dp, BorderSubtle),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = TableGuardTextStyles.CardTitle,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = TableGuardTextStyles.BodyMuted,
                    color = TextSecondary
                )
            }
            if (granted) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Granted",
                        tint = StatusCorrect,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "READY",
                        style = TableGuardTextStyles.MonoBadge,
                        color = StatusCorrect
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = TextPrimary,
                    tonalElevation = 0.dp
                ) {
                    Text(
                        text = "ENABLE",
                        style = TableGuardTextStyles.MonoBadge,
                        color = BgTrueBlack,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}
