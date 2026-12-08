package com.tableguard.app.ui.main

import com.tableguard.app.data.db.BlockedAppEntity
import com.tableguard.app.data.db.ScheduleSlotEntity
import com.tableguard.app.domain.ScheduleEvaluator
import com.tableguard.app.testutil.FakeGuardRepository
import com.tableguard.app.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val utc = ZoneOffset.UTC

    private val activeSlot = ScheduleSlotEntity(
        id = 1L,
        label = "Evening Study",
        daysBitmask = ScheduleEvaluator.WEEKDAYS_MASK,
        startMinuteOfDay = 16 * 60,
        endMinuteOfDay = 19 * 60,
        isEnabled = true
    )

    private val inactiveSlot = ScheduleSlotEntity(
        id = 2L,
        label = "Weekend Study",
        daysBitmask = ScheduleEvaluator.WEEKENDS_MASK,
        startMinuteOfDay = 10 * 60,
        endMinuteOfDay = 13 * 60,
        isEnabled = true
    )

    // Monday 17:00 UTC -> activeSlot is active, inactiveSlot is NOT active
    private val activeTimeMs = LocalDateTime.of(2026, 12, 7, 17, 0)
        .atZone(utc).toInstant().toEpochMilli()

    // Monday 12:00 UTC -> no slot is active
    private val idleTimeMs = LocalDateTime.of(2026, 12, 7, 12, 0)
        .atZone(utc).toInstant().toEpochMilli()

    @Test
    fun `active slot blocks removing an app without Brother Pass while allowing adding apps`() = runTest {
        val repo = FakeGuardRepository(
            initialApps = listOf(BlockedAppEntity("com.android.chrome", "Chrome", true)),
            initialSlots = listOf(activeSlot)
        )
        repo.setBrotherPass("4321")

        val vm = HomeViewModel(repo, clockMs = { activeTimeMs }, zoneId = utc, startTicker = false)
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect()
        }
        advanceUntilIdle()

        // Adding a new app during active slot succeeds immediately
        vm.onToggleAppBlocked("com.google.android.youtube", "YouTube", true)
        advanceUntilIdle()
        assertTrue("com.google.android.youtube" in repo.blockedPackages.value)
        assertNull(vm.uiState.value.pendingProtectedAction)

        // Removing Chrome during active slot requires Brother Pass
        vm.onToggleAppBlocked("com.android.chrome", "Chrome", false)
        advanceUntilIdle()
        assertTrue("com.android.chrome" in repo.blockedPackages.value)
        assertTrue(vm.uiState.value.pendingProtectedAction is ProtectedAction.UnblockApp)

        // Authorizing executes the unblock
        assertTrue(vm.verifyBrotherPass("4321"))
        vm.onProtectedActionAuthorized()
        advanceUntilIdle()
        assertFalse("com.android.chrome" in repo.blockedPackages.value)
        assertNull(vm.uiState.value.pendingProtectedAction)

        collector.cancel()
    }

    @Test
    fun `removing an app when no schedule is active executes immediately`() = runTest {
        val repo = FakeGuardRepository(
            initialApps = listOf(BlockedAppEntity("com.android.chrome", "Chrome", true)),
            initialSlots = listOf(activeSlot)
        )
        val vm = HomeViewModel(repo, clockMs = { idleTimeMs }, zoneId = utc, startTicker = false)
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect()
        }
        advanceUntilIdle()

        vm.onToggleAppBlocked("com.android.chrome", "Chrome", false)
        advanceUntilIdle()
        assertFalse("com.android.chrome" in repo.blockedPackages.value)
        assertNull(vm.uiState.value.pendingProtectedAction)

        collector.cancel()
    }

    @Test
    fun `disabling editing or deleting an active schedule requires Brother Pass while inactive slot does not`() = runTest {
        val repo = FakeGuardRepository(
            initialSlots = listOf(activeSlot, inactiveSlot)
        )
        repo.setBrotherPass("9999")

        val vm = HomeViewModel(repo, clockMs = { activeTimeMs }, zoneId = utc, startTicker = false)
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect()
        }
        advanceUntilIdle()

        // Disabling active slot triggers Brother Pass gate
        vm.onToggleScheduleEnabled(activeSlot, false)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.pendingProtectedAction is ProtectedAction.DisableActiveSlot)
        assertTrue(repo.scheduleSlots.value.first { it.id == activeSlot.id }.isEnabled)

        // Dismiss keeps it enabled
        vm.dismissProtectedAction()
        advanceUntilIdle()
        assertNull(vm.uiState.value.pendingProtectedAction)

        // Editing active slot triggers Brother Pass gate
        vm.onEditScheduleClicked(activeSlot)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.pendingProtectedAction is ProtectedAction.EditActiveSlot)
        assertNull(vm.uiState.value.editingSlot)

        // Authorizing opens the editor
        vm.onProtectedActionAuthorized()
        advanceUntilIdle()
        assertEquals(activeSlot, vm.uiState.value.editingSlot)
        vm.dismissScheduleEditor()

        // Deleting active slot triggers Brother Pass gate
        vm.onDeleteScheduleClicked(activeSlot)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.pendingProtectedAction is ProtectedAction.DeleteActiveSlot)
        vm.onProtectedActionAuthorized()
        advanceUntilIdle()
        assertTrue(repo.scheduleSlots.value.none { it.id == activeSlot.id })

        // Disabling inactive slot works immediately without Brother Pass
        vm.onToggleScheduleEnabled(inactiveSlot, false)
        advanceUntilIdle()
        assertNull(vm.uiState.value.pendingProtectedAction)
        assertFalse(repo.scheduleSlots.value.first { it.id == inactiveSlot.id }.isEnabled)

        collector.cancel()
    }
}
