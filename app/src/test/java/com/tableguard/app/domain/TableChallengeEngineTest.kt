package com.tableguard.app.domain

import com.tableguard.app.data.prefs.AdminSettings
import com.tableguard.app.data.prefs.TableMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TableChallengeEngineTest {

    @Test
    fun `perfect 10 out of 10 run completes immediately`() {
        var state = TableChallengeEngine.createInitialState(listOf(7))

        assertEquals(RowStatus.ACTIVE, state.rows[0].status)
        assertEquals(RowStatus.PENDING, state.rows[1].status)

        for (multiplier in 1..10) {
            assertFalse(state.isComplete)
            assertEquals(multiplier - 1, state.activeRowIndex)
            state = TableChallengeEngine.submitAnswer(state, 7 * multiplier)
        }

        assertTrue(state.isComplete)
        assertFalse(state.isRetryPass)
        assertTrue(state.rows.all { it.status == RowStatus.CORRECT })
    }

    @Test
    fun `missing two rows triggers retry pass visiting only those rows in order`() {
        var state = TableChallengeEngine.createInitialState(listOf(7))

        // Answer all 10, missing ×3 (index 2) and ×7 (index 6)
        val answers = listOf(7, 14, 22, 28, 35, 42, 48, 56, 63, 70)
        for (ans in answers) {
            state = TableChallengeEngine.submitAnswer(state, ans)
        }

        assertFalse(state.isComplete)
        assertTrue(state.isRetryPass)
        assertEquals(2, state.activeRowIndex) // ×3
        assertEquals(RowStatus.ACTIVE, state.rows[2].status)
        assertNull(state.rows[2].spokenAnswer) // Previous wrong answer cleared
        assertEquals(RowStatus.INCORRECT, state.rows[6].status)
        assertEquals(2, state.remainingMissedCount)

        // Fix ×3 -> should jump straight to ×7 (index 6)
        state = TableChallengeEngine.submitAnswer(state, 21)
        assertFalse(state.isComplete)
        assertTrue(state.isRetryPass)
        assertEquals(RowStatus.CORRECT, state.rows[2].status)
        assertEquals(6, state.activeRowIndex) // ×7
        assertEquals(RowStatus.ACTIVE, state.rows[6].status)
        assertNull(state.rows[6].spokenAnswer)
        assertEquals(1, state.remainingMissedCount)

        // Fix ×7 -> table complete!
        state = TableChallengeEngine.submitAnswer(state, 49)
        assertTrue(state.isComplete)
        assertFalse(state.isRetryPass)
        assertTrue(state.rows.all { it.status == RowStatus.CORRECT })
    }

    @Test
    fun `failing a retry row again loops until all 10 are correct`() {
        var state = TableChallengeEngine.createInitialState(listOf(6))

        // Miss only ×5 (index 4)
        for (m in 1..10) {
            val spoken = if (m == 5) 31 else 6 * m
            state = TableChallengeEngine.submitAnswer(state, spoken)
        }

        assertTrue(state.isRetryPass)
        assertEquals(4, state.activeRowIndex)

        // Miss ×5 a second time -> stays on index 4 in retry mode with cleared spokenAnswer
        state = TableChallengeEngine.submitAnswer(state, 29)
        assertFalse(state.isComplete)
        assertTrue(state.isRetryPass)
        assertEquals(4, state.activeRowIndex)
        assertEquals(RowStatus.ACTIVE, state.rows[4].status)
        assertNull(state.rows[4].spokenAnswer)

        // Finally answer 30 -> completes
        state = TableChallengeEngine.submitAnswer(state, 30)
        assertTrue(state.isComplete)
        assertTrue(state.rows.all { it.status == RowStatus.CORRECT })
    }

    @Test
    fun `multi-table queue advances cleanly and completes only after final table`() {
        var state = TableChallengeEngine.createInitialState(listOf(4, 8, 5), timeLimitSeconds = 45)

        // Complete Table 1 (4)
        for (m in 1..10) {
            state = TableChallengeEngine.submitAnswer(state, 4 * m, timeLimitSeconds = 45)
        }
        assertFalse(state.isComplete)
        assertEquals(1, state.currentTableIndex)
        assertEquals(8, state.currentTable)
        assertEquals(0, state.activeRowIndex)
        assertFalse(state.isRetryPass)
        assertEquals(45, state.remainingSeconds)

        // Complete Table 2 (8) with one miss on ×2
        for (m in 1..10) {
            val spoken = if (m == 2) 15 else 8 * m
            state = TableChallengeEngine.submitAnswer(state, spoken, timeLimitSeconds = 45)
        }
        assertTrue(state.isRetryPass)
        assertEquals(1, state.activeRowIndex)
        state = TableChallengeEngine.submitAnswer(state, 16, timeLimitSeconds = 45)

        // Should advance to Table 3 (5)
        assertFalse(state.isComplete)
        assertEquals(2, state.currentTableIndex)
        assertEquals(5, state.currentTable)
        assertFalse(state.isRetryPass)

        // Complete Table 3 (5)
        for (m in 1..10) {
            state = TableChallengeEngine.submitAnswer(state, 5 * m, timeLimitSeconds = 45)
        }
        assertTrue(state.isComplete)
    }

    @Test
    fun `queue builder handles manual sorted tables and random without replacement`() {
        val manual = TableChallengeEngine.buildTableQueue(
            mode = TableMode.MANUAL,
            manualTables = setOf(9, 4, 7),
            randomTableCount = 2
        )
        assertEquals(listOf(4, 7, 9), manual)

        val randomQueue = TableChallengeEngine.buildTableQueue(
            mode = TableMode.RANDOM,
            manualTables = setOf(3),
            randomTableCount = 5,
            random = Random(42)
        )
        assertEquals(5, randomQueue.size)
        assertEquals(5, randomQueue.toSet().size) // No duplicates
        assertTrue(randomQueue.all { it in AdminSettings.ALLOWED_TABLES })

        val fullRandom = TableChallengeEngine.buildTableQueue(
            mode = TableMode.RANDOM,
            manualTables = setOf(3),
            randomTableCount = 99, // Clamps to 7
            random = Random(7)
        )
        assertEquals(7, fullRandom.size)
        assertEquals(AdminSettings.ALLOWED_TABLES.toSet(), fullRandom.toSet())
    }

    @Test
    fun `resetCurrentTable resets rows while preserving currentTableIndex`() {
        var state = TableChallengeEngine.createInitialState(listOf(3, 9), timeLimitSeconds = 30)

        // Complete table 3 -> moves to index 1 (table 9)
        for (m in 1..10) {
            state = TableChallengeEngine.submitAnswer(state, 3 * m, timeLimitSeconds = 30)
        }
        assertEquals(1, state.currentTableIndex)

        // Progress partway through table 9
        state = TableChallengeEngine.submitAnswer(state, 9, timeLimitSeconds = 30)
        state = TableChallengeEngine.submitAnswer(state, 19, timeLimitSeconds = 30) // Wrong
        state = state.copy(remainingSeconds = 0, liveTranscript = "nineteen")

        // Reset current table
        val reset = TableChallengeEngine.resetCurrentTable(state, timeLimitSeconds = 30)
        assertEquals(1, reset.currentTableIndex)
        assertEquals(9, reset.currentTable)
        assertEquals(0, reset.activeRowIndex)
        assertFalse(reset.isRetryPass)
        assertEquals(30, reset.remainingSeconds)
        assertEquals("", reset.liveTranscript)
        assertEquals(RowStatus.ACTIVE, reset.rows[0].status)
        assertTrue(reset.rows.drop(1).all { it.status == RowStatus.PENDING && it.spokenAnswer == null })
    }
}
