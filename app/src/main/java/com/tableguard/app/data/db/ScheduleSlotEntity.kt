package com.tableguard.app.data.db

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Recurring weekly blocking schedule slot.
 *
 * [daysBitmask]: Bit 0 = Monday .. Bit 6 = Sunday (e.g., 0b0011111 = Mon-Fri).
 * [startMinuteOfDay] and [endMinuteOfDay]: 0..1439 (minutes since midnight).
 */
@Immutable
@Entity(tableName = "schedule_slots")
data class ScheduleSlotEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val label: String,
    val daysBitmask: Int,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val isEnabled: Boolean = true
)
