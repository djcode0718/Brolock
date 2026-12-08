package com.tableguard.app.service

import com.tableguard.app.data.db.ScheduleSlotEntity
import com.tableguard.app.data.db.UnlockSessionEntity
import com.tableguard.app.domain.ScheduleEvaluator
import java.time.ZoneId

sealed interface BlockDecision {
    data object Allow : BlockDecision
    data class BlockApp(
        val packageName: String,
        val slotEndEpochMs: Long
    ) : BlockDecision

    data object TamperGuard : BlockDecision
}

/**
 * Pure Kotlin decision engine invoked by [GuardAccessibilityService] on every foreground window change.
 * Performs zero I/O so interception runs well under 200ms.
 */
object BlockDecisionEngine {

    const val DEFAULT_SELF_PACKAGE = "com.tableguard.app"
    private const val SYSTEM_UI_PACKAGE = "com.android.systemui"

    val SETTINGS_PACKAGES: Set<String> = setOf(
        "com.android.settings",
        "com.oplus.settings",
        "com.coloros.settings",
        "com.realme.settings",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.oplus.appdetail"
    )

    private val SENSITIVE_CLASS_KEYWORDS = listOf(
        "accessibility",
        "deviceadmin",
        "installedappdetails",
        "uninstalleractivity"
    )

    private val SENSITIVE_TEXT_KEYWORDS = listOf(
        "tableguard",
        "com.tableguard.app",
        "accessibility",
        "app info",
        "device admin"
    )

    fun evaluate(
        packageName: String,
        className: String = "",
        windowTextHints: List<String> = emptyList(),
        selfPackageName: String = DEFAULT_SELF_PACKAGE,
        launcherPackageName: String? = null,
        blockedPackages: Set<String>,
        scheduleSlots: List<ScheduleSlotEntity>,
        unlockSessions: Map<String, UnlockSessionEntity>,
        settingsGuardEnabled: Boolean,
        lastTamperBypassUntilMs: Long,
        nowMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): BlockDecision {
        if (packageName.isBlank()) return BlockDecision.Allow
        if (packageName == selfPackageName || packageName == SYSTEM_UI_PACKAGE) {
            return BlockDecision.Allow
        }
        if (launcherPackageName != null && packageName == launcherPackageName) {
            return BlockDecision.Allow
        }

        // 1. Tamper protection check (Android / Realme Settings & Package Installer)
        if (settingsGuardEnabled &&
            nowMs >= lastTamperBypassUntilMs &&
            packageName in SETTINGS_PACKAGES
        ) {
            if (isTamperSensitiveScreen(className, windowTextHints)) {
                return BlockDecision.TamperGuard
            }
            return BlockDecision.Allow
        }

        // 2. App blocking check
        if (packageName !in blockedPackages) {
            return BlockDecision.Allow
        }

        val activeSlot = ScheduleEvaluator.getActiveSlot(scheduleSlots, nowMs, zoneId)
            ?: return BlockDecision.Allow

        val session = unlockSessions[packageName]
        if (ScheduleEvaluator.isUnlockSessionValid(session, nowMs)) {
            return BlockDecision.Allow
        }

        return BlockDecision.BlockApp(
            packageName = packageName,
            slotEndEpochMs = activeSlot.slotEndEpochMs
        )
    }

    fun isTamperSensitiveScreen(
        className: String,
        windowTextHints: List<String>
    ): Boolean {
        val lowerClass = className.lowercase()
        if (SENSITIVE_CLASS_KEYWORDS.any { lowerClass.contains(it) }) {
            return true
        }
        for (hint in windowTextHints) {
            val lowerHint = hint.lowercase()
            if (SENSITIVE_TEXT_KEYWORDS.any { lowerHint.contains(it) }) {
                return true
            }
        }
        return false
    }
}
