package com.tableguard.app.service

import com.tableguard.app.data.db.ScheduleSlotEntity
import com.tableguard.app.data.db.UnlockSessionEntity
import com.tableguard.app.domain.ScheduleEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class BlockDecisionEngineTest {

    private val utc = ZoneOffset.UTC

    private val activeSlot = ScheduleSlotEntity(
        id = 1L,
        label = "Evening Study",
        daysBitmask = ScheduleEvaluator.WEEKDAYS_MASK,
        startMinuteOfDay = 16 * 60,
        endMinuteOfDay = 19 * 60,
        isEnabled = true
    )

    // Monday 17:00 UTC -> inside activeSlot (ends Monday 19:00 UTC)
    private val inSlotMs = LocalDateTime.of(2026, 12, 7, 17, 0)
        .atZone(utc).toInstant().toEpochMilli()
    private val slotEndMs = LocalDateTime.of(2026, 12, 7, 19, 0)
        .atZone(utc).toInstant().toEpochMilli()

    // Monday 14:00 UTC -> outside activeSlot
    private val outOfSlotMs = LocalDateTime.of(2026, 12, 7, 14, 0)
        .atZone(utc).toInstant().toEpochMilli()

    @Test
    fun `blocked app in active slot without unlock session returns BlockApp`() {
        val decision = BlockDecisionEngine.evaluate(
            packageName = "com.android.chrome",
            blockedPackages = setOf("com.android.chrome"),
            scheduleSlots = listOf(activeSlot),
            unlockSessions = emptyMap(),
            settingsGuardEnabled = true,
            lastTamperBypassUntilMs = 0L,
            nowMs = inSlotMs,
            zoneId = utc
        )

        assertTrue(decision is BlockDecision.BlockApp)
        val block = decision as BlockDecision.BlockApp
        assertEquals("com.android.chrome", block.packageName)
        assertEquals(slotEndMs, block.slotEndEpochMs)
    }

    @Test
    fun `blocked app outside active slot is allowed`() {
        val decision = BlockDecisionEngine.evaluate(
            packageName = "com.android.chrome",
            blockedPackages = setOf("com.android.chrome"),
            scheduleSlots = listOf(activeSlot),
            unlockSessions = emptyMap(),
            settingsGuardEnabled = true,
            lastTamperBypassUntilMs = 0L,
            nowMs = outOfSlotMs,
            zoneId = utc
        )

        assertEquals(BlockDecision.Allow, decision)
    }

    @Test
    fun `valid unlimited-for-slot unlock session allows app until slot ends`() {
        val session = UnlockSessionEntity(
            packageName = "com.android.chrome",
            unlockedUntilMs = UnlockSessionEntity.UNLOCKED_FOR_SLOT,
            slotEndEpochMs = slotEndMs
        )

        val decision = BlockDecisionEngine.evaluate(
            packageName = "com.android.chrome",
            blockedPackages = setOf("com.android.chrome"),
            scheduleSlots = listOf(activeSlot),
            unlockSessions = mapOf("com.android.chrome" to session),
            settingsGuardEnabled = true,
            lastTamperBypassUntilMs = 0L,
            nowMs = inSlotMs,
            zoneId = utc
        )

        assertEquals(BlockDecision.Allow, decision)
    }

    @Test
    fun `expired timed unlock session blocks app again`() {
        val expiredTimedSession = UnlockSessionEntity(
            packageName = "com.android.chrome",
            unlockedUntilMs = inSlotMs - 1_000L, // expired 1s ago
            slotEndEpochMs = slotEndMs
        )

        val decision = BlockDecisionEngine.evaluate(
            packageName = "com.android.chrome",
            blockedPackages = setOf("com.android.chrome"),
            scheduleSlots = listOf(activeSlot),
            unlockSessions = mapOf("com.android.chrome" to expiredTimedSession),
            settingsGuardEnabled = true,
            lastTamperBypassUntilMs = 0L,
            nowMs = inSlotMs,
            zoneId = utc
        )

        assertTrue(decision is BlockDecision.BlockApp)
    }

    @Test
    fun `expired slot unlock session from previous day does not unlock new slot`() {
        val staleSession = UnlockSessionEntity(
            packageName = "com.android.chrome",
            unlockedUntilMs = UnlockSessionEntity.UNLOCKED_FOR_SLOT,
            slotEndEpochMs = inSlotMs - 60_000L
        )

        val decision = BlockDecisionEngine.evaluate(
            packageName = "com.android.chrome",
            blockedPackages = setOf("com.android.chrome"),
            scheduleSlots = listOf(activeSlot),
            unlockSessions = mapOf("com.android.chrome" to staleSession),
            settingsGuardEnabled = true,
            lastTamperBypassUntilMs = 0L,
            nowMs = inSlotMs,
            zoneId = utc
        )

        assertTrue(decision is BlockDecision.BlockApp)
    }

    @Test
    fun `ignores self, systemui, and default launcher`() {
        val blocked = setOf(
            BlockDecisionEngine.DEFAULT_SELF_PACKAGE,
            "com.android.systemui",
            "com.android.launcher"
        )

        for (pkg in blocked) {
            val decision = BlockDecisionEngine.evaluate(
                packageName = pkg,
                launcherPackageName = "com.android.launcher",
                blockedPackages = blocked,
                scheduleSlots = listOf(activeSlot),
                unlockSessions = emptyMap(),
                settingsGuardEnabled = true,
                lastTamperBypassUntilMs = 0L,
                nowMs = inSlotMs,
                zoneId = utc
            )
            assertEquals("Expected Allow for $pkg", BlockDecision.Allow, decision)
        }
    }

    @Test
    fun `tamper guard intercepts TableGuard App Info and Accessibility in Settings`() {
        val accessibilityDecision = BlockDecisionEngine.evaluate(
            packageName = "com.android.settings",
            className = "com.android.settings.SubSettings",
            windowTextHints = listOf("Accessibility", "Downloaded apps"),
            blockedPackages = emptySet(),
            scheduleSlots = emptyList(),
            unlockSessions = emptyMap(),
            settingsGuardEnabled = true,
            lastTamperBypassUntilMs = 0L,
            nowMs = inSlotMs,
            zoneId = utc
        )
        assertEquals(BlockDecision.TamperGuard, accessibilityDecision)

        val realmeAppInfoDecision = BlockDecisionEngine.evaluate(
            packageName = "com.oplus.settings",
            className = "com.android.settings.applications.InstalledAppDetailsTop",
            windowTextHints = listOf("App info", "TableGuard", "Force stop"),
            blockedPackages = emptySet(),
            scheduleSlots = emptyList(),
            unlockSessions = emptyMap(),
            settingsGuardEnabled = true,
            lastTamperBypassUntilMs = 0L,
            nowMs = inSlotMs,
            zoneId = utc
        )
        assertEquals(BlockDecision.TamperGuard, realmeAppInfoDecision)

        // Normal Wi-Fi screen in Settings should still be allowed
        val wifiSettingsDecision = BlockDecisionEngine.evaluate(
            packageName = "com.android.settings",
            className = "com.android.settings.Settings\$WifiSettingsActivity",
            windowTextHints = listOf("Wi-Fi", "Home Network"),
            blockedPackages = emptySet(),
            scheduleSlots = emptyList(),
            unlockSessions = emptyMap(),
            settingsGuardEnabled = true,
            lastTamperBypassUntilMs = 0L,
            nowMs = inSlotMs,
            zoneId = utc
        )
        assertEquals(BlockDecision.Allow, wifiSettingsDecision)
    }

    @Test
    fun `tamper guard respects 2-minute Brother Pass bypass window and disabled toggle`() {
        val withinGrace = BlockDecisionEngine.evaluate(
            packageName = "com.android.settings",
            className = "com.android.settings.SubSettings",
            windowTextHints = listOf("TableGuard", "App info"),
            blockedPackages = emptySet(),
            scheduleSlots = emptyList(),
            unlockSessions = emptyMap(),
            settingsGuardEnabled = true,
            lastTamperBypassUntilMs = inSlotMs + 120_000L,
            nowMs = inSlotMs,
            zoneId = utc
        )
        assertEquals(BlockDecision.Allow, withinGrace)

        val guardDisabled = BlockDecisionEngine.evaluate(
            packageName = "com.android.settings",
            className = "com.android.settings.SubSettings",
            windowTextHints = listOf("TableGuard", "App info"),
            blockedPackages = emptySet(),
            scheduleSlots = emptyList(),
            unlockSessions = emptyMap(),
            settingsGuardEnabled = false,
            lastTamperBypassUntilMs = 0L,
            nowMs = inSlotMs,
            zoneId = utc
        )
        assertEquals(BlockDecision.Allow, guardDisabled)
    }
}
