package com.tableguard.app.data.db

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Active unlock session for a previously blocked app.
 *
 * [unlockedUntilMs]: [UNLOCKED_FOR_SLOT] (-1L) means valid until the active slot ends;
 * positive epoch millis represent a fixed timed cap.
 * [slotEndEpochMs]: computed end timestamp of the active slot when unlocked.
 */
@Immutable
@Entity(tableName = "unlock_sessions")
data class UnlockSessionEntity(
    @PrimaryKey
    val packageName: String,
    val unlockedUntilMs: Long,
    val slotEndEpochMs: Long
) {
    companion object {
        const val UNLOCKED_FOR_SLOT = -1L
    }
}
