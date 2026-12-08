package com.tableguard.app.domain

import com.tableguard.app.data.db.ScheduleSlotEntity
import com.tableguard.app.data.db.UnlockSessionEntity
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Pure Kotlin schedule slot evaluator supporting daytime and overnight recurring slots.
 *
 * Bitmask convention: Bit 0 = Monday .. Bit 6 = Sunday.
 * Time interval convention: [startMinuteOfDay, endMinuteOfDay) — start inclusive, end exclusive.
 */
object ScheduleEvaluator {

    const val WEEKDAYS_MASK: Int = 0b0011111
    const val WEEKENDS_MASK: Int = 0b1100000
    const val EVERY_DAY_MASK: Int = 0b1111111

    data class ActiveSlotInfo(
        val slot: ScheduleSlotEntity,
        val slotEndEpochMs: Long
    )

    data class UpcomingSlotInfo(
        val slot: ScheduleSlotEntity,
        val startEpochMs: Long
    )

    fun dayBit(day: DayOfWeek): Int = 1 shl (day.value - 1)

    fun isDaySelected(daysBitmask: Int, day: DayOfWeek): Boolean =
        (daysBitmask and dayBit(day)) != 0

    fun isSlotActive(slot: ScheduleSlotEntity, now: LocalDateTime): Boolean =
        computeActiveSlotEnd(slot, now) != null

    fun isSlotActive(
        slot: ScheduleSlotEntity,
        epochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean = isSlotActive(slot, toLocalDateTime(epochMs, zoneId))

    fun getActiveSlots(
        slots: List<ScheduleSlotEntity>,
        now: LocalDateTime,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<ActiveSlotInfo> {
        return slots.mapNotNull { slot ->
            val endLocal = computeActiveSlotEnd(slot, now) ?: return@mapNotNull null
            ActiveSlotInfo(
                slot = slot,
                slotEndEpochMs = endLocal.atZone(zoneId).toInstant().toEpochMilli()
            )
        }
    }

    /**
     * Returns the currently active slot. If multiple slots overlap, chooses the one that ends latest
     * so full-slot unlocks and active-slot status cover the full active window.
     */
    fun getActiveSlot(
        slots: List<ScheduleSlotEntity>,
        now: LocalDateTime,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ActiveSlotInfo? = getActiveSlots(slots, now, zoneId).maxByOrNull { it.slotEndEpochMs }

    fun getActiveSlot(
        slots: List<ScheduleSlotEntity>,
        epochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ActiveSlotInfo? = getActiveSlot(slots, toLocalDateTime(epochMs, zoneId), zoneId)

    /**
     * Finds the soonest upcoming enabled schedule slot strictly after [now].
     */
    fun getNextUpcomingSlot(
        slots: List<ScheduleSlotEntity>,
        now: LocalDateTime,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): UpcomingSlotInfo? {
        val enabledSlots = slots.filter {
            it.isEnabled && it.daysBitmask != 0 && it.startMinuteOfDay != it.endMinuteOfDay
        }
        if (enabledSlots.isEmpty()) return null

        val today = now.toLocalDate()
        var best: UpcomingSlotInfo? = null

        for (dayOffset in 0L..7L) {
            val candidateDate = today.plusDays(dayOffset)
            val candidateDayOfWeek = candidateDate.dayOfWeek
            for (slot in enabledSlots) {
                if (!isDaySelected(slot.daysBitmask, candidateDayOfWeek)) continue
                val startHour = (slot.startMinuteOfDay / 60).coerceIn(0, 23)
                val startMinute = (slot.startMinuteOfDay % 60).coerceIn(0, 59)
                val startLocal = candidateDate.atTime(startHour, startMinute)
                if (!startLocal.isAfter(now)) continue

                val startEpochMs = startLocal.atZone(zoneId).toInstant().toEpochMilli()
                if (best == null || startEpochMs < best.startEpochMs) {
                    best = UpcomingSlotInfo(slot = slot, startEpochMs = startEpochMs)
                }
            }
            if (best != null && dayOffset > 0L) {
                // Once we find an upcoming slot on an earlier day offset, later days cannot beat it.
                break
            }
        }
        return best
    }

    fun isUnlockSessionValid(session: UnlockSessionEntity?, nowMs: Long): Boolean {
        if (session == null) return false
        if (nowMs >= session.slotEndEpochMs) return false
        return session.unlockedUntilMs == UnlockSessionEntity.UNLOCKED_FOR_SLOT ||
            nowMs < session.unlockedUntilMs
    }

    private fun computeActiveSlotEnd(
        slot: ScheduleSlotEntity,
        now: LocalDateTime
    ): LocalDateTime? {
        if (!slot.isEnabled) return null
        if (slot.daysBitmask == 0) return null
        if (slot.startMinuteOfDay == slot.endMinuteOfDay) return null
        if (slot.startMinuteOfDay !in 0..1439 || slot.endMinuteOfDay !in 0..1439) return null

        val nowMin = now.hour * 60 + now.minute
        val startMin = slot.startMinuteOfDay
        val endMin = slot.endMinuteOfDay
        val endHour = endMin / 60
        val endMinute = endMin % 60

        return if (startMin < endMin) {
            // Standard daytime slot: [startMin, endMin) on the same day.
            if (isDaySelected(slot.daysBitmask, now.dayOfWeek) && nowMin in startMin until endMin) {
                now.toLocalDate().atTime(endHour, endMinute)
            } else {
                null
            }
        } else {
            // Overnight slot: startMin..1439 on day D, continuing 0..endMin-1 on day D+1.
            when {
                isDaySelected(slot.daysBitmask, now.dayOfWeek) && nowMin >= startMin -> {
                    now.toLocalDate().plusDays(1).atTime(endHour, endMinute)
                }
                isDaySelected(slot.daysBitmask, now.dayOfWeek.minus(1)) && nowMin < endMin -> {
                    now.toLocalDate().atTime(endHour, endMinute)
                }
                else -> null
            }
        }
    }

    private fun toLocalDateTime(epochMs: Long, zoneId: ZoneId): LocalDateTime =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDateTime()
}
