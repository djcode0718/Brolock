package com.tableguard.app.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.tableguard.app.TableGuardApp
import com.tableguard.app.data.db.ScheduleSlotEntity
import com.tableguard.app.data.db.UnlockSessionEntity
import com.tableguard.app.data.prefs.AdminSettings
import com.tableguard.app.ui.overlay.LockOverlayActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Event-driven foreground app monitor and Settings tamper guard.
 * Maintains lightweight in-memory snapshots via StateFlow collectors (zero DB I/O on callback thread).
 */
class GuardAccessibilityService : AccessibilityService() {

    private var serviceScope: CoroutineScope? = null

    @Volatile
    private var blockedPackagesSnapshot: Set<String> = emptySet()

    @Volatile
    private var scheduleSlotsSnapshot: List<ScheduleSlotEntity> = emptyList()

    @Volatile
    private var unlockSessionsSnapshot: Map<String, UnlockSessionEntity> = emptyMap()

    @Volatile
    private var adminSettingsSnapshot: AdminSettings = AdminSettings()

    @Volatile
    private var launcherPackage: String? = null

    private var lastLaunchKey: String = ""
    private var lastLaunchElapsedMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        isServiceRunning = true
        launcherPackage = resolveDefaultLauncherPackage()
        GuardForegroundService.start(this)

        serviceScope?.cancel()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        serviceScope = scope

        val repository = (application as TableGuardApp).repository
        scope.launch {
            repository.blockedPackages.collect { blockedPackagesSnapshot = it }
        }
        scope.launch {
            repository.scheduleSlots.collect { scheduleSlotsSnapshot = it }
        }
        scope.launch {
            repository.unlockSessions.collect { unlockSessionsSnapshot = it }
        }
        scope.launch {
            repository.adminSettings.collect { adminSettingsSnapshot = it }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return
        }
        val pkgName = event.packageName?.toString() ?: return
        val className = event.className?.toString().orEmpty()
        val settings = adminSettingsSnapshot
        val nowMs = System.currentTimeMillis()

        val windowHints = if (settings.settingsGuardEnabled &&
            nowMs >= settings.lastTamperBypassUntilMs &&
            pkgName in BlockDecisionEngine.SETTINGS_PACKAGES
        ) {
            collectWindowTextHints(event)
        } else {
            emptyList()
        }

        val decision = BlockDecisionEngine.evaluate(
            packageName = pkgName,
            className = className,
            windowTextHints = windowHints,
            selfPackageName = packageName,
            launcherPackageName = launcherPackage,
            blockedPackages = blockedPackagesSnapshot,
            scheduleSlots = scheduleSlotsSnapshot,
            unlockSessions = unlockSessionsSnapshot,
            settingsGuardEnabled = settings.settingsGuardEnabled,
            lastTamperBypassUntilMs = settings.lastTamperBypassUntilMs,
            nowMs = nowMs
        )

        when (decision) {
            BlockDecision.Allow -> Unit
            is BlockDecision.BlockApp -> {
                if (shouldLaunchOverlay("app:${decision.packageName}")) {
                    launchLockOverlay(
                        mode = LockOverlayActivity.MODE_APP_LOCK,
                        targetPackage = decision.packageName,
                        slotEndEpochMs = decision.slotEndEpochMs
                    )
                }
            }
            BlockDecision.TamperGuard -> {
                if (shouldLaunchOverlay("tamper:$pkgName")) {
                    launchLockOverlay(
                        mode = LockOverlayActivity.MODE_TAMPER_GUARD,
                        targetPackage = pkgName,
                        slotEndEpochMs = 0L
                    )
                }
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        isServiceRunning = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        isServiceRunning = false
        serviceScope?.cancel()
        serviceScope = null
        super.onDestroy()
    }

    private fun shouldLaunchOverlay(key: String): Boolean {
        val nowElapsed = SystemClock.elapsedRealtime()
        if (key == lastLaunchKey && (nowElapsed - lastLaunchElapsedMs) < LAUNCH_DEBOUNCE_MS) {
            return false
        }
        lastLaunchKey = key
        lastLaunchElapsedMs = nowElapsed
        return true
    }

    private fun launchLockOverlay(
        mode: String,
        targetPackage: String,
        slotEndEpochMs: Long
    ) {
        val intent = Intent(this, LockOverlayActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            putExtra(LockOverlayActivity.EXTRA_MODE, mode)
            putExtra(LockOverlayActivity.EXTRA_TARGET_PACKAGE, targetPackage)
            putExtra(LockOverlayActivity.EXTRA_SLOT_END_MS, slotEndEpochMs)
        }
        startActivity(intent)
    }

    private fun collectWindowTextHints(event: AccessibilityEvent): List<String> {
        val hints = ArrayList<String>(16)
        for (text in event.text) {
            if (!text.isNullOrBlank()) hints.add(text.toString())
        }
        event.contentDescription?.takeIf { it.isNotBlank() }?.let { hints.add(it.toString()) }

        val root = try {
            rootInActiveWindow
        } catch (_: Exception) {
            null
        } ?: return hints

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        while (queue.isNotEmpty() && visited < MAX_INSPECTED_NODES) {
            val node = queue.removeFirst()
            visited++
            node.text?.takeIf { it.isNotBlank() }?.let { hints.add(it.toString()) }
            node.contentDescription?.takeIf { it.isNotBlank() }?.let { hints.add(it.toString()) }

            val childCount = node.childCount
            for (i in 0 until childCount) {
                if (visited + queue.size >= MAX_INSPECTED_NODES) break
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return hints
    }

    private fun resolveDefaultLauncherPackage(): String? {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolveInfo = packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        return resolveInfo?.activityInfo?.packageName
    }

    companion object {
        private const val LAUNCH_DEBOUNCE_MS = 300L
        private const val MAX_INSPECTED_NODES = 40

        @Volatile
        var isServiceRunning: Boolean = false
            private set

        fun isEnabledInSettings(context: Context): Boolean {
            if (isServiceRunning) return true
            val expectedComponent = ComponentName(
                context.applicationContext,
                GuardAccessibilityService::class.java
            ).flattenToString()
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabledServices.split(':').any { entry ->
                entry.equals(expectedComponent, ignoreCase = true) ||
                    entry.endsWith("/${GuardAccessibilityService::class.java.name}", ignoreCase = true) ||
                    entry.endsWith("/.service.GuardAccessibilityService", ignoreCase = true)
            }
        }
    }
}
