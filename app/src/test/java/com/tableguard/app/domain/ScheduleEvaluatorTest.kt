package com.tableguard.app.domain

import com.tableguard.app.data.db.ScheduleSlotEntity
import com.tableguard.app.data.db.UnlockSessionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneOffset

class ScheduleEvaluatorTest {

    private val utc = ZoneOffset.UTC

    private val weekdayEveningSlot = ScheduleSlotEntity(
        id = 1L,
        label = "Evening Study",
        daysBitmask = ScheduleEvaluator.WEEKDAYS_MASK, // Mon-Fri
        startMinuteOfDay = 16 * 60, // 16:00
        endMinuteOfDay = 19 * 60,   // 19:00
        isEnabled = true
    )

    @Test
    fun `weekday bitmask matches Mon-Fri and excludes Sat-Sun`() {
        // 2026-12-07 is Monday
        val monday = LocalDateTime.of(2026, 12, 7, 17, 0)
        val friday = LocalDateTime.of(2026, 12, 11, 17, 0)
        val saturday = LocalDateTime.of(2026, 12, 12, 17, 0)
        val sunday = LocalDateTime.of(2026, 12, 13, 17, 0)

        assertEquals(DayOfWeek.MONDAY, monday.dayOfWeek)
        assertTrue(ScheduleEvaluator.isSlotActive(weekdayEveningSlot, monday))
        assertTrue(ScheduleEvaluator.isSlotActive(weekdayEveningSlot, friday))
        assertFalse(ScheduleEvaluator.isSlotActive(weekdayEveningSlot, saturday))
        assertFalse(ScheduleEvaluator.isSlotActive(weekdayEveningSlot, sunday))
    }

    @Test
    fun `boundary minutes treat start as inclusive and end as exclusive`() {
        val beforeStart = LocalDateTime.of(2026, 12, 7, 15, 59, 59)
        val exactStart = LocalDateTime.of(2026, 12, 7, 16, 0, 0)
        val lastMoment = LocalDateTime.of(2026, 12, 7, 18, 59, 59)
        val exactEnd = LocalDateTime.of(2026, 12, 7, 19, 0, 0)

        assertFalse(ScheduleEvaluator.isSlotActive(weekdayEveningSlot, beforeStart))
        assertTrue(ScheduleEvaluator.isSlotActive(weekdayEveningSlot, exactStart))
        assertTrue(ScheduleEvaluator.isSlotActive(weekdayEveningSlot, lastMoment))
        assertFalse(ScheduleEvaluator.isSlotActive(weekdayEveningSlot, exactEnd))

        val active = ScheduleEvaluator.getActiveSlot(listOf(weekdayEveningSlot), exactStart, utc)
        assertNotNull(active)
        val expectedEndMs = LocalDateTime.of(2026, 12, 7, 19, 0, 0)
            .atZone(utc).toInstant().toEpochMilli()
        assertEquals(expectedEndMs, active!!.slotEndEpochMs)
    }

    @Test
    fun `disabled slot is never active`() {
        val disabled = weekdayEveningSlot.copy(isEnabled = false)
        val mondayEvening = LocalDateTime.of(2026, 12, 7, 17, 30)

        assertFalse(ScheduleEvaluator.isSlotActive(disabled, mondayEvening))
        assertNull(ScheduleEvaluator.getActiveSlot(listOf(disabled), mondayEvening, utc))
    }

    @Test
    fun `overnight slot spans midnight using previous day bitmask`() {
        val overnightWeekday = ScheduleSlotEntity(
            id = 2L,
            label = "Night Bedtime",
            daysBitmask = ScheduleEvaluator.WEEKDAYS_MASK, // Mon-Fri nights
            startMinuteOfDay = 22 * 60, // 22:00
            endMinuteOfDay = 6 * 60,    // 06:00 next day
            isEnabled = true
        )

        // Friday 22:00 -> active, ends Saturday 06:00
        val fridayNight = LocalDateTime.of(2026, 12, 11, 22, 0)
        val fridayActive = ScheduleEvaluator.getActiveSlot(listOf(overnightWeekday), fridayNight, utc)
        assertNotNull(fridayActive)
        val expectedSatEnd = LocalDateTime.of(2026, 12, 12, 6, 0).atZone(utc).toInstant().toEpochMilli()
        assertEquals(expectedSatEnd, fridayActive!!.slotEndEpochMs)

        // Saturday 03:00 -> active (carried over from Friday night!), ends Saturday 06:00
        val saturdayEarly = LocalDateTime.of(2026, 12, 12, 3, 0)
        val satActive = ScheduleEvaluator.getActiveSlot(listOf(overnightWeekday), saturdayEarly, utc)
        assertNotNull(satActive)
        assertEquals(expectedSatEnd, satActive!!.slotEndEpochMs)

        // Saturday 06:00 -> inactive (end exclusive)
        assertFalse(ScheduleEvaluator.isSlotActive(overnightWeekday, LocalDateTime.of(2026, 12, 12, 6, 0)))

        // Monday 03:00 -> inactive because Sunday is NOT in WEEKDAYS_MASK
        assertFalse(ScheduleEvaluator.isSlotActive(overnightWeekday, LocalDateTime.of(2026, 12, 7, 3, 0)))
    }

    @Test
    fun `overlapping active slots choose the one ending latest`() {
        val shortSlot = weekdayEveningSlot.copy(id = 1L, startMinuteOfDay = 16 * 60, endMinuteOfDay = 18 * 60)
        val longSlot = weekdayEveningSlot.copy(id = 2L, startMinuteOfDay = 17 * 60, endMinuteOfDay = 20 * 60)

        val now = LocalDateTime.of(2026, 12, 7, 17, 30)
        val active = ScheduleEvaluator.getActiveSlot(listOf(shortSlot, longSlot), now, utc)

        assertNotNull(active)
        assertEquals(2L, active!!.slot.id)
        val expectedEnd = LocalDateTime.of(2026, 12, 7, 20, 0).atZone(utc).toInstant().toEpochMilli()
        assertEquals(expectedEnd, active.slotEndEpochMs)
    }

    @Test
    fun `getNextUpcomingSlot finds soonest future slot across days`() {
        val weekendMorning = ScheduleSlotEntity(
            id = 3L,
            label = "Weekend Study",
            daysBitmask = ScheduleEvaluator.WEEKENDS_MASK,
            startMinuteOfDay = 10 * 60,
            endMinuteOfDay = 13 * 60,
            isEnabled = true
        )

        // Friday 20:00 -> next slot is Saturday 10:00
        val fridayLate = LocalDateTime.of(2026, 12, 11, 20, 0)
        val next = ScheduleEvaluator.getNextUpcomingSlot(
            listOf(weekdayEveningSlot, weekendMorning),
            fridayLate,
            utc
        )
        assertNotNull(next)
        assertEquals(3L, next!!.slot.id)
        val expectedSatStart = LocalDateTime.of(2026, 12, 12, 10, 0).atZone(utc).toInstant().toEpochMilli()
        assertEquals(expectedSatStart, next.startEpochMs)
    }

    @Test
    fun `unlock session validity respects unlimited-for-slot and timed caps`() {
        val slotEnd = 10_000L
        val unlimitedSession = UnlockSessionEntity(
            packageName = "com.android.chrome",
            unlockedUntilMs = UnlockSessionEntity.UNLOCKED_FOR_SLOT,
            slotEndEpochMs = slotEnd
        )
        assertTrue(ScheduleEvaluator.isUnlockSessionValid(unlimitedSession, 9_999L))
        assertFalse(ScheduleEvaluator.isUnlockSessionValid(unlimitedSession, 10_000L))

        val timedSession = UnlockSessionEntity(
            packageName = "com.android.chrome",
            unlockedUntilMs = 5_000L,
            slotEndEpochMs = slotEnd
        )
        assertTrue(ScheduleEvaluator.isUnlockSessionValid(timedSession, 4_999L))
        assertFalse(ScheduleEvaluator.isUnlockSessionValid(timedSession, 5_000L))
        assertFalse(ScheduleEvaluator.isUnlockSessionValid(null, 1_000L))
    }
}
