package com.tableguard.app.testutil

import com.tableguard.app.data.db.BlockedAppEntity
import com.tableguard.app.data.db.ScheduleSlotEntity
import com.tableguard.app.data.db.UnlockSessionEntity
import com.tableguard.app.data.prefs.AdminSettings
import com.tableguard.app.data.prefs.TableMode
import com.tableguard.app.data.repository.GuardRepository
import com.tableguard.app.domain.SecurityHasher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FakeGuardRepository(
    initialSettings: AdminSettings = AdminSettings(),
    initialApps: List<BlockedAppEntity> = emptyList(),
    initialSlots: List<ScheduleSlotEntity> = emptyList()
) : GuardRepository {

    private val _blockedApps = MutableStateFlow(initialApps)
    override val blockedApps: StateFlow<List<BlockedAppEntity>> = _blockedApps.asStateFlow()

    private val _blockedPackages = MutableStateFlow(
        initialApps.filter { it.isBlocked }.map { it.packageName }.toSet()
    )
    override val blockedPackages: StateFlow<Set<String>> = _blockedPackages.asStateFlow()

    private val _scheduleSlots = MutableStateFlow(initialSlots)
    override val scheduleSlots: StateFlow<List<ScheduleSlotEntity>> = _scheduleSlots.asStateFlow()

    private val _unlockSessions = MutableStateFlow<Map<String, UnlockSessionEntity>>(emptyMap())
    override val unlockSessions: StateFlow<Map<String, UnlockSessionEntity>> =
        _unlockSessions.asStateFlow()

    private val _adminSettings = MutableStateFlow(initialSettings)
    override val adminSettings: StateFlow<AdminSettings> = _adminSettings.asStateFlow()

    private var nextSlotId: Long = (initialSlots.maxOfOrNull { it.id } ?: 0L) + 1L

    override suspend fun setAppBlocked(packageName: String, appName: String, isBlocked: Boolean) {
        val current = _blockedApps.value.filterNot { it.packageName == packageName }
        val updated = current + BlockedAppEntity(packageName, appName, isBlocked)
        _blockedApps.value = updated
        _blockedPackages.value = updated.filter { it.isBlocked }.map { it.packageName }.toSet()
    }

    override suspend fun saveScheduleSlot(slot: ScheduleSlotEntity): Long {
        val assignedId = if (slot.id == 0L) nextSlotId++ else slot.id
        val saved = slot.copy(id = assignedId)
        _scheduleSlots.value = _scheduleSlots.value.filterNot { it.id == assignedId } + saved
        return assignedId
    }

    override suspend fun setScheduleEnabled(id: Long, isEnabled: Boolean) {
        _scheduleSlots.value = _scheduleSlots.value.map { slot ->
            if (slot.id == id) slot.copy(isEnabled = isEnabled) else slot
        }
    }

    override suspend fun deleteScheduleSlot(id: Long) {
        _scheduleSlots.value = _scheduleSlots.value.filterNot { it.id == id }
    }

    override suspend fun grantUnlockSession(
        packageName: String,
        slotEndEpochMs: Long,
        durationMinutesOverride: Int?,
        nowMs: Long
    ) {
        val duration = durationMinutesOverride ?: _adminSettings.value.unblockDurationMinutes
        val unlockedUntilMs = if (duration <= 0) {
            UnlockSessionEntity.UNLOCKED_FOR_SLOT
        } else {
            nowMs + duration * 60_000L
        }
        val effectiveSlotEnd = if (slotEndEpochMs > nowMs) slotEndEpochMs else nowMs + 60_000L
        _unlockSessions.value = _unlockSessions.value + (
            packageName to UnlockSessionEntity(
                packageName = packageName,
                unlockedUntilMs = unlockedUntilMs,
                slotEndEpochMs = effectiveSlotEnd
            )
            )
    }

    override suspend fun clearExpiredUnlockSessions(nowMs: Long) {
        _unlockSessions.value = _unlockSessions.value.filterValues { session ->
            session.slotEndEpochMs > nowMs &&
                (session.unlockedUntilMs == UnlockSessionEntity.UNLOCKED_FOR_SLOT ||
                    session.unlockedUntilMs > nowMs)
        }
    }

    override suspend fun setBrotherPass(plainPassword: String) {
        val hashed = SecurityHasher.hashPassword(plainPassword)
        _adminSettings.value = _adminSettings.value.copy(
            passwordHash = hashed.hash,
            passwordSalt = hashed.salt
        )
    }

    override fun verifyBrotherPass(candidate: String): Boolean {
        val settings = _adminSettings.value
        return SecurityHasher.verifyPassword(candidate, settings.passwordHash, settings.passwordSalt)
    }

    override suspend fun updateTableMode(mode: TableMode) {
        _adminSettings.value = _adminSettings.value.copy(tableSelectionMode = mode)
    }

    override suspend fun updateManualTables(tables: Set<Int>) {
        val valid = tables.filter { it in AdminSettings.ALLOWED_TABLES }.toSet()
        if (valid.isEmpty()) return
        _adminSettings.value = _adminSettings.value.copy(manualTables = valid)
    }

    override suspend fun updateRandomTableCount(count: Int) {
        _adminSettings.value = _adminSettings.value.copy(
            randomTableCount = count.coerceIn(AdminSettings.ALLOWED_RANDOM_COUNT)
        )
    }

    override suspend fun updateTimeLimit(enabled: Boolean, seconds: Int) {
        _adminSettings.value = _adminSettings.value.copy(
            timeLimitEnabled = enabled,
            timeLimitSeconds = seconds.coerceIn(10, 300)
        )
    }

    override suspend fun updateUnblockDurationMinutes(minutes: Int) {
        _adminSettings.value = _adminSettings.value.copy(
            unblockDurationMinutes = minutes.coerceAtLeast(0)
        )
    }

    override suspend fun updateSettingsGuardEnabled(enabled: Boolean) {
        _adminSettings.value = _adminSettings.value.copy(settingsGuardEnabled = enabled)
    }

    override suspend fun grantTamperBypass(graceDurationMs: Long, nowMs: Long) {
        _adminSettings.value = _adminSettings.value.copy(
            lastTamperBypassUntilMs = nowMs + graceDurationMs
        )
    }
}
