package com.tableguard.app.ui.main

import com.tableguard.app.data.prefs.AdminSettings
import com.tableguard.app.data.prefs.TableMode
import com.tableguard.app.testutil.FakeGuardRepository
import com.tableguard.app.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BrotherOnlyViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `manual table selection enforces at least one selected table within 3 to 9`() = runTest {
        val repo = FakeGuardRepository(
            initialSettings = AdminSettings(manualTables = setOf(3))
        )
        val vm = BrotherOnlyViewModel(repo)

        // Trying to deselect the only selected table (3) must be ignored
        vm.toggleManualTable(3)
        advanceUntilIdle()
        assertEquals(setOf(3), repo.adminSettings.value.manualTables)

        // Adding 7 and 9 works
        vm.toggleManualTable(7)
        vm.toggleManualTable(9)
        advanceUntilIdle()
        assertEquals(setOf(3, 7, 9), repo.adminSettings.value.manualTables)

        // Removing 3 now succeeds because 7 and 9 remain
        vm.toggleManualTable(3)
        advanceUntilIdle()
        assertEquals(setOf(7, 9), repo.adminSettings.value.manualTables)

        // Out-of-range table numbers are ignored
        vm.toggleManualTable(2)
        vm.toggleManualTable(10)
        advanceUntilIdle()
        assertEquals(setOf(7, 9), repo.adminSettings.value.manualTables)
    }

    @Test
    fun `random table count clamps strictly between 1 and 7`() = runTest {
        val repo = FakeGuardRepository()
        val vm = BrotherOnlyViewModel(repo)

        vm.setTableMode(TableMode.RANDOM)
        vm.setRandomTableCount(0)
        advanceUntilIdle()
        assertEquals(TableMode.RANDOM, repo.adminSettings.value.tableSelectionMode)
        assertEquals(1, repo.adminSettings.value.randomTableCount)

        vm.setRandomTableCount(99)
        advanceUntilIdle()
        assertEquals(7, repo.adminSettings.value.randomTableCount)

        vm.decrementRandomTableCount()
        advanceUntilIdle()
        assertEquals(6, repo.adminSettings.value.randomTableCount)
    }

    @Test
    fun `changing brother pass validates current pass length and match then updates hash`() = runTest {
        val repo = FakeGuardRepository()
        repo.setBrotherPass("1234")
        val vm = BrotherOnlyViewModel(repo)

        // Wrong current pass
        val wrongCurrent = vm.changeBrotherPass("0000", "5678", "5678")
        assertTrue(wrongCurrent is PasswordChangeResult.Error)
        assertTrue(repo.verifyBrotherPass("1234"))

        // Too short new pass
        val tooShort = vm.changeBrotherPass("1234", "12", "12")
        assertTrue(tooShort is PasswordChangeResult.Error)

        // Mismatch confirm pass
        val mismatch = vm.changeBrotherPass("1234", "5678", "5679")
        assertTrue(mismatch is PasswordChangeResult.Error)

        // Valid change updates salted hash
        val success = vm.changeBrotherPass("1234", "7788", "7788")
        assertEquals(PasswordChangeResult.Success, success)
        assertFalse(repo.verifyBrotherPass("1234"))
        assertTrue(repo.verifyBrotherPass("7788"))
    }
}
