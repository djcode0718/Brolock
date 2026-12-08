package com.tableguard.app.ui.overlay

import android.speech.SpeechRecognizer
import com.tableguard.app.data.db.UnlockSessionEntity
import com.tableguard.app.data.prefs.AdminSettings
import com.tableguard.app.data.prefs.TableMode
import com.tableguard.app.domain.RowStatus
import com.tableguard.app.testutil.FakeGuardRepository
import com.tableguard.app.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChallengeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakeSpeechRecognizerController : SpeechRecognizerController {
        var available: Boolean = true
        var startCount: Int = 0
        var stopCount: Int = 0
        var destroyed: Boolean = false
        var callbacks: SpeechRecognizerCallbacks? = null

        override fun isAvailable(): Boolean = available

        override fun startListening(callbacks: SpeechRecognizerCallbacks) {
            startCount++
            this.callbacks = callbacks
            callbacks.onListeningStateChanged(true)
        }

        override fun stopListening() {
            stopCount++
            callbacks?.onListeningStateChanged(false)
        }

        override fun destroy() {
            destroyed = true
            callbacks = null
        }

        fun emitPartial(text: String) {
            callbacks?.onPartialResult(text)
        }

        fun emitFinal(text: String) {
            callbacks?.onFinalResult(text)
        }

        fun emitError(code: Int) {
            callbacks?.onError(code)
        }
    }

    @Test
    fun `fast-path commits exact match immediately on partial result without waiting 450ms`() = runTest {
        val repo = FakeGuardRepository(
            initialSettings = AdminSettings(
                tableSelectionMode = TableMode.MANUAL,
                manualTables = setOf(7)
            )
        )
        val speech = FakeSpeechRecognizerController()
        var virtualClock = 1_000L

        val vm = ChallengeViewModel(
            repository = repo,
            speechController = speech,
            targetPackage = "com.android.chrome",
            slotEndEpochMs = 500_000L,
            clockMs = { virtualClock }
        )
        vm.startSession()

        // Advance past row 1 and row 2 -> row 3 expects 21 (7 x 3)
        speech.emitPartial("7")
        virtualClock += 300L
        speech.emitPartial("14")
        virtualClock += 300L
        assertEquals(2, vm.uiState.value.activeRowIndex)
        assertEquals(21, vm.uiState.value.currentRow.expectedAnswer)

        // Emit "twenty one" -> commits immediately without advancing time!
        speech.emitPartial("twenty one")
        assertEquals(RowStatus.CORRECT, vm.uiState.value.rows[2].status)
        assertEquals(21, vm.uiState.value.rows[2].spokenAnswer)
        assertEquals(3, vm.uiState.value.activeRowIndex)
    }

    @Test
    fun `multi-digit partial twenty followed 200ms later by twenty one commits 21 green not 20 red`() = runTest {
        val repo = FakeGuardRepository(
            initialSettings = AdminSettings(
                tableSelectionMode = TableMode.MANUAL,
                manualTables = setOf(7)
            )
        )
        val speech = FakeSpeechRecognizerController()
        var virtualClock = 1_000L

        val vm = ChallengeViewModel(
            repository = repo,
            speechController = speech,
            targetPackage = "com.android.chrome",
            slotEndEpochMs = 500_000L,
            clockMs = { virtualClock }
        )
        vm.startSession()

        // Move to row 3 (7 x 3 = 21)
        speech.emitPartial("7")
        virtualClock += 300L
        speech.emitPartial("14")
        virtualClock += 300L
        assertEquals(2, vm.uiState.value.activeRowIndex)

        // Partial 1: "twenty" (20 != 21 -> starts 450ms debounce)
        speech.emitPartial("twenty")
        advanceTimeBy(200L)
        runCurrent()
        virtualClock += 200L

        // Still on row 3, NOT prematurely marked red!
        assertEquals(2, vm.uiState.value.activeRowIndex)
        assertEquals(RowStatus.ACTIVE, vm.uiState.value.rows[2].status)

        // Partial 2: "twenty one" (21 == 21 -> fast-path commits green!)
        speech.emitPartial("twenty one")
        advanceTimeBy(500L)
        runCurrent()

        assertEquals(RowStatus.CORRECT, vm.uiState.value.rows[2].status)
        assertEquals(21, vm.uiState.value.rows[2].spokenAnswer)
        assertEquals(3, vm.uiState.value.activeRowIndex)
    }

    @Test
    fun `wrong partial commits red after 450ms debounce and advances to next row`() = runTest {
        val repo = FakeGuardRepository(
            initialSettings = AdminSettings(
                tableSelectionMode = TableMode.MANUAL,
                manualTables = setOf(7)
            )
        )
        val speech = FakeSpeechRecognizerController()
        var virtualClock = 1_000L

        val vm = ChallengeViewModel(
            repository = repo,
            speechController = speech,
            targetPackage = "com.android.chrome",
            slotEndEpochMs = 500_000L,
            clockMs = { virtualClock }
        )
        vm.startSession()

        // Row 1 expects 7; speak wrong "19"
        speech.emitPartial("19")
        advanceTimeBy(400L)
        runCurrent()
        virtualClock += 400L
        // Before 450ms, still active
        assertEquals(0, vm.uiState.value.activeRowIndex)
        assertEquals(RowStatus.ACTIVE, vm.uiState.value.rows[0].status)

        // Pass 450ms -> commits 19 as INCORRECT and advances to row 2
        advanceTimeBy(60L)
        virtualClock += 60L
        runCurrent()
        assertEquals(RowStatus.INCORRECT, vm.uiState.value.rows[0].status)
        assertEquals(19, vm.uiState.value.rows[0].spokenAnswer)
        assertEquals(1, vm.uiState.value.activeRowIndex)
        assertEquals(RowStatus.ACTIVE, vm.uiState.value.rows[1].status)
    }

    @Test
    fun `250ms post-advance cooldown ignores trailing duplicate token from previous row`() = runTest {
        val repo = FakeGuardRepository(
            initialSettings = AdminSettings(
                tableSelectionMode = TableMode.MANUAL,
                manualTables = setOf(7)
            )
        )
        val speech = FakeSpeechRecognizerController()
        var virtualClock = 1_000L

        val vm = ChallengeViewModel(
            repository = repo,
            speechController = speech,
            targetPackage = "com.android.chrome",
            slotEndEpochMs = 500_000L,
            clockMs = { virtualClock }
        )
        vm.startSession()

        // Move to row 3 (7 x 3 = 21)
        speech.emitPartial("7")
        virtualClock += 300L
        speech.emitPartial("14")
        virtualClock += 300L

        // Commit 21 on partial
        speech.emitPartial("21")
        assertEquals(3, vm.uiState.value.activeRowIndex)

        // 100ms later (< 250ms cooldown), slow onFinalResult arrives with trailing "21"
        virtualClock += 100L
        speech.emitFinal("21")
        advanceTimeBy(500L)
        runCurrent()

        // Must still be on row 4 (index 3) and NOT have polluted row 4 with "21"!
        assertEquals(3, vm.uiState.value.activeRowIndex)
        assertEquals(RowStatus.ACTIVE, vm.uiState.value.rows[3].status)
    }

    @Test
    fun `timer hitting zero resets current table cleanly and restarts timer`() = runTest {
        val repo = FakeGuardRepository(
            initialSettings = AdminSettings(
                tableSelectionMode = TableMode.MANUAL,
                manualTables = setOf(5),
                timeLimitEnabled = true,
                timeLimitSeconds = 3
            )
        )
        val speech = FakeSpeechRecognizerController()
        var virtualClock = 1_000L

        val vm = ChallengeViewModel(
            repository = repo,
            speechController = speech,
            targetPackage = "com.android.chrome",
            slotEndEpochMs = 500_000L,
            clockMs = { virtualClock }
        )
        vm.startSession()

        // Complete first 2 rows
        speech.emitPartial("5")
        virtualClock += 300L
        speech.emitPartial("10")
        assertEquals(2, vm.uiState.value.activeRowIndex)
        assertEquals(3, vm.uiState.value.remainingSeconds)

        // Advance 3 seconds -> hits 0 and resets current table back to row 1 with 3s remaining
        advanceTimeBy(3_000L)
        runCurrent()
        assertEquals(0, vm.uiState.value.activeRowIndex)
        assertEquals(3, vm.uiState.value.remainingSeconds)
        assertEquals(RowStatus.ACTIVE, vm.uiState.value.rows[0].status)
        assertEquals(RowStatus.PENDING, vm.uiState.value.rows[1].status)

        vm.pauseSession()
    }

    @Test
    fun `recoverable speech error restarts listening and brother pass writes unlock session`() = runTest {
        val repo = FakeGuardRepository(
            initialSettings = AdminSettings(
                tableSelectionMode = TableMode.MANUAL,
                manualTables = setOf(3),
                unblockDurationMinutes = 0
            )
        )
        repo.setBrotherPass("8888")
        val speech = FakeSpeechRecognizerController()

        val vm = ChallengeViewModel(
            repository = repo,
            speechController = speech,
            targetPackage = "com.android.chrome",
            slotEndEpochMs = 999_999L,
            clockMs = { 10_000L }
        )
        vm.startSession()
        assertEquals(1, speech.startCount)

        // Recoverable error triggers auto-restart after 150ms
        speech.emitError(SpeechRecognizer.ERROR_NO_MATCH)
        advanceTimeBy(200L)
        runCurrent()
        assertEquals(2, speech.startCount)

        // Brother Pass bypass commits unlock session and emits unlockCompleted
        assertTrue(vm.verifyBrotherPass("8888"))
        assertFalse(vm.verifyBrotherPass("0000"))
        vm.bypassWithBrotherPass()
        advanceUntilIdle()

        assertTrue(vm.unlockCompleted.value)
        val session = repo.unlockSessions.value["com.android.chrome"]
        assertNotNull(session)
        assertEquals(UnlockSessionEntity.UNLOCKED_FOR_SLOT, session!!.unlockedUntilMs)
        assertEquals(999_999L, session.slotEndEpochMs)
    }
}
