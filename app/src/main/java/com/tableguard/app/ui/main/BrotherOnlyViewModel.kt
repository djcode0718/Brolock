package com.tableguard.app.ui.main

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tableguard.app.data.prefs.AdminSettings
import com.tableguard.app.data.prefs.TableMode
import com.tableguard.app.data.repository.GuardRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@Immutable
sealed interface PasswordChangeResult {
    data object Success : PasswordChangeResult
    data class Error(val message: String) : PasswordChangeResult
}

class BrotherOnlyViewModel(
    private val repository: GuardRepository
) : ViewModel() {

    val settings: StateFlow<AdminSettings> = repository.adminSettings

    fun setTableMode(mode: TableMode) {
        viewModelScope.launch {
            repository.updateTableMode(mode)
        }
    }

    /**
     * Toggles [table] (3..9) in manual selection while enforcing at least 1 selected table.
     * Reads latest state inside the coroutine so rapid consecutive taps never race.
     */
    fun toggleManualTable(table: Int) {
        if (table !in AdminSettings.ALLOWED_TABLES) return
        viewModelScope.launch {
            val current = settings.value.manualTables
            val updated = if (table in current) {
                if (current.size <= 1) return@launch // Enforce minimum 1 selected table
                current - table
            } else {
                current + table
            }
            repository.updateManualTables(updated)
        }
    }

    fun setRandomTableCount(count: Int) {
        val clamped = count.coerceIn(AdminSettings.ALLOWED_RANDOM_COUNT)
        viewModelScope.launch {
            repository.updateRandomTableCount(clamped)
        }
    }

    fun incrementRandomTableCount() {
        viewModelScope.launch {
            val next = (settings.value.randomTableCount + 1)
                .coerceIn(AdminSettings.ALLOWED_RANDOM_COUNT)
            repository.updateRandomTableCount(next)
        }
    }

    fun decrementRandomTableCount() {
        viewModelScope.launch {
            val next = (settings.value.randomTableCount - 1)
                .coerceIn(AdminSettings.ALLOWED_RANDOM_COUNT)
            repository.updateRandomTableCount(next)
        }
    }

    fun setTimeLimitEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val seconds = settings.value.timeLimitSeconds
            repository.updateTimeLimit(enabled = enabled, seconds = seconds)
        }
    }

    fun setTimeLimitSeconds(seconds: Int) {
        viewModelScope.launch {
            repository.updateTimeLimit(enabled = true, seconds = seconds)
        }
    }

    fun setUnblockDurationMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.updateUnblockDurationMinutes(minutes.coerceAtLeast(0))
        }
    }

    fun setSettingsGuardEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettingsGuardEnabled(enabled)
        }
    }

    suspend fun changeBrotherPass(
        currentPass: String,
        newPass: String,
        confirmPass: String
    ): PasswordChangeResult {
        if (!repository.verifyBrotherPass(currentPass)) {
            return PasswordChangeResult.Error("Current Brother Pass is incorrect.")
        }
        val trimmedNew = newPass.trim()
        if (trimmedNew.length < 4) {
            return PasswordChangeResult.Error("New Brother Pass must be at least 4 characters.")
        }
        if (trimmedNew != confirmPass.trim()) {
            return PasswordChangeResult.Error("New passes do not match.")
        }
        repository.setBrotherPass(trimmedNew)
        return PasswordChangeResult.Success
    }
}
