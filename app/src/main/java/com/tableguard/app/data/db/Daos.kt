package com.tableguard.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockedAppDao {
    @Query("SELECT * FROM blocked_apps ORDER BY appName COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<BlockedAppEntity>>

    @Query("SELECT * FROM blocked_apps WHERE isBlocked = 1 ORDER BY appName COLLATE NOCASE ASC")
    fun observeBlocked(): Flow<List<BlockedAppEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BlockedAppEntity)

    @Query("UPDATE blocked_apps SET isBlocked = :isBlocked WHERE packageName = :packageName")
    suspend fun setBlocked(packageName: String, isBlocked: Boolean)

    @Query("DELETE FROM blocked_apps WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)
}

@Dao
interface ScheduleSlotDao {
    @Query("SELECT * FROM schedule_slots ORDER BY startMinuteOfDay ASC, id ASC")
    fun observeAll(): Flow<List<ScheduleSlotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(slot: ScheduleSlotEntity): Long

    @Query("UPDATE schedule_slots SET isEnabled = :isEnabled WHERE id = :id")
    suspend fun setEnabled(id: Long, isEnabled: Boolean)

    @Query("DELETE FROM schedule_slots WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface UnlockSessionDao {
    @Query("SELECT * FROM unlock_sessions")
    fun observeAll(): Flow<List<UnlockSessionEntity>>

    @Query("SELECT * FROM unlock_sessions WHERE packageName = :packageName LIMIT 1")
    suspend fun getByPackage(packageName: String): UnlockSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: UnlockSessionEntity)

    @Query("DELETE FROM unlock_sessions WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)

    @Query(
        "DELETE FROM unlock_sessions " +
            "WHERE slotEndEpochMs <= :nowMs " +
            "OR (unlockedUntilMs != -1 AND unlockedUntilMs <= :nowMs)"
    )
    suspend fun deleteExpired(nowMs: Long)
}
