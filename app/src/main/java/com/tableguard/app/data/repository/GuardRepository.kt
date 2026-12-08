package com.tableguard.app.data.repository

import com.tableguard.app.data.db.AppDatabase
import com.tableguard.app.data.db.BlockedAppEntity
import com.tableguard.app.data.db.ScheduleSlotEntity
import com.tableguard.app.data.db.UnlockSessionEntity
import com.tableguard.app.data.prefs.AdminSettings
import com.tableguard.app.data.prefs.AdminSettingsStore
import com.tableguard.app.data.prefs.TableMode
import com.tableguard.app.domain.SecurityHasher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

interface GuardRepository {
    val blockedApps: StateFlow<List<BlockedAppEntity>>
    val blockedPackages: StateFlow<Set<String>>
    val scheduleSlots: StateFlow<List<ScheduleSlotEntity>>
    val unlockSessions: StateFlow<Map<String, UnlockSessionEntity>>
    val adminSettings: StateFlow<AdminSettings>

    suspend fun setAppBlocked(packageName: String, appName: String, isBlocked: Boolean)
    suspend fun saveScheduleSlot(slot: ScheduleSlotEntity): Long
    suspend fun setScheduleEnabled(id: Long, isEnabled: Boolean)
    suspend fun deleteScheduleSlot(id: Long)

    suspend fun grantUnlockSession(
        packageName: String,
        slotEndEpochMs: Long,
        durationMinutesOverride: Int? = null,
        nowMs: Long = System.currentTimeMillis()
    )

    suspend fun clearExpiredUnlockSessions(nowMs: Long = System.currentTimeMillis())

    suspend fun setBrotherPass(plainPassword: String)
    fun verifyBrotherPass(candidate: String): Boolean

    suspend fun updateTableMode(mode: TableMode)
    suspend fun updateManualTables(tables: Set<Int>)
    suspend fun updateRandomTableCount(count: Int)
    suspend fun updateTimeLimit(enabled: Boolean, seconds: Int)
    suspend fun updateUnblockDurationMinutes(minutes: Int)
    suspend fun updateSettingsGuardEnabled(enabled: Boolean)
    suspend fun grantTamperBypass(
        graceDurationMs: Long = DEFAULT_TAMPER_BYPASS_MS,
        nowMs: Long = System.currentTimeMillis()
    )

    companion object {
        const val DEFAULT_TAMPER_BYPASS_MS: Long = 120_000L
    }
}

class DefaultGuardRepository(
    database: AppDatabase,
    private val settingsStore: AdminSettingsStore,
    externalScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) : GuardRepository {

    private val blockedAppDao = database.blockedAppDao()
    private val scheduleSlotDao = database.scheduleSlotDao()
    private val unlockSessionDao = database.unlockSessionDao()

    override val blockedApps: StateFlow<List<BlockedAppEntity>> = blockedAppDao
        .observeAll()
        .stateIn(externalScope, SharingStarted.Eagerly, emptyList())

    override val blockedPackages: StateFlow<Set<String>> = blockedApps
        .map { apps -> apps.asSequence().filter { it.isBlocked }.map { it.packageName }.toSet() }
        .stateIn(externalScope, SharingStarted.Eagerly, emptySet())

    override val scheduleSlots: StateFlow<List<ScheduleSlotEntity>> = scheduleSlotDao
        .observeAll()
        .stateIn(externalScope, SharingStarted.Eagerly, emptyList())

    override val unlockSessions: StateFlow<Map<String, UnlockSessionEntity>> = unlockSessionDao
        .observeAll()
        .map { list -> list.associateBy { it.packageName } }
        .stateIn(externalScope, SharingStarted.Eagerly, emptyMap())

    override val adminSettings: StateFlow<AdminSettings> = settingsStore
        .settingsFlow
        .stateIn(externalScope, SharingStarted.Eagerly, AdminSettings())

    override suspend fun setAppBlocked(packageName: String, appName: String, isBlocked: Boolean) {
        blockedAppDao.upsert(
            BlockedAppEntity(
                packageName = packageName,
                appName = appName,
                isBlocked = isBlocked
            )
        )
        if (isBlocked) {
            // Re-blocking clears any stale unlock session so protection takes effect immediately.
            unlockSessionDao.deleteByPackage(packageName)
        }
    }

    override suspend fun saveScheduleSlot(slot: ScheduleSlotEntity): Long =
        scheduleSlotDao.upsert(slot)

    override suspend fun setScheduleEnabled(id: Long, isEnabled: Boolean) =
        scheduleSlotDao.setEnabled(id, isEnabled)

    override suspend fun deleteScheduleSlot(id: Long) =
        scheduleSlotDao.deleteById(id)

    override suspend fun grantUnlockSession(
        packageName: String,
        slotEndEpochMs: Long,
        durationMinutesOverride: Int?,
        nowMs: Long
    ) {
        val durationMinutes = durationMinutesOverride ?: adminSettings.value.unblockDurationMinutes
        val unlockedUntilMs = if (durationMinutes <= 0) {
            UnlockSessionEntity.UNLOCKED_FOR_SLOT
        } else {
            nowMs + durationMinutes * 60_000L
        }
        val effectiveSlotEnd = if (slotEndEpochMs > nowMs) {
            slotEndEpochMs
        } else if (unlockedUntilMs > nowMs) {
            unlockedUntilMs
        } else {
            nowMs + 60_000L
        }
        unlockSessionDao.upsert(
            UnlockSessionEntity(
                packageName = packageName,
                unlockedUntilMs = unlockedUntilMs,
                slotEndEpochMs = effectiveSlotEnd
            )
        )
    }

    override suspend fun clearExpiredUnlockSessions(nowMs: Long) {
        unlockSessionDao.deleteExpired(nowMs)
    }

    override suspend fun setBrotherPass(plainPassword: String) {
        val hashed = SecurityHasher.hashPassword(plainPassword)
        settingsStore.setPasswordHash(hashed.hash, hashed.salt)
    }

    override fun verifyBrotherPass(candidate: String): Boolean {
        val settings = adminSettings.value
        return SecurityHasher.verifyPassword(
            candidate = candidate,
            storedHash = settings.passwordHash,
            storedSalt = settings.passwordSalt
        )
    }

    override suspend fun updateTableMode(mode: TableMode) =
        settingsStore.setTableSelectionMode(mode)

    override suspend fun updateManualTables(tables: Set<Int>) =
        settingsStore.setManualTables(tables)

    override suspend fun updateRandomTableCount(count: Int) =
        settingsStore.setRandomTableCount(count)

    override suspend fun updateTimeLimit(enabled: Boolean, seconds: Int) =
        settingsStore.setTimeLimit(enabled, seconds)

    override suspend fun updateUnblockDurationMinutes(minutes: Int) =
        settingsStore.setUnblockDurationMinutes(minutes)

    override suspend fun updateSettingsGuardEnabled(enabled: Boolean) =
        settingsStore.setSettingsGuardEnabled(enabled)

    override suspend fun grantTamperBypass(graceDurationMs: Long, nowMs: Long) =
        settingsStore.setLastTamperBypassUntilMs(nowMs + graceDurationMs)
}
