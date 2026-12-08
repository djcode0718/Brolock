package com.tableguard.app.ui.overlay

import android.speech.SpeechRecognizer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tableguard.app.data.repository.GuardRepository
import com.tableguard.app.domain.ChallengeUiState
import com.tableguard.app.domain.SpeechNumberParser
import com.tableguard.app.domain.TableChallengeEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * Coordinates [TableChallengeEngine], [SpeechNumberParser], [SpeechRecognizerController],
 * 450ms multi-digit debounce with instant exact-match fast-path, 250ms post-advance cooldown,
 * optional per-table countdown timer, and Room unlock session commits.
 */
class ChallengeViewModel(
    private val repository: GuardRepository,
    private val speechController: SpeechRecognizerController,
    private val targetPackage: String,
    private val slotEndEpochMs: Long,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    random: Random = Random.Default
) : ViewModel() {

    private val initialSettings = repository.adminSettings.value
    private val configuredTimeLimitSeconds: Int? =
        if (initialSettings.timeLimitEnabled) initialSettings.timeLimitSeconds else null

    private val _uiState = MutableStateFlow(
        TableChallengeEngine.createInitialState(
            tableQueue = TableChallengeEngine.buildTableQueue(
                mode = initialSettings.tableSelectionMode,
                manualTables = initialSettings.manualTables,
                randomTableCount = initialSettings.randomTableCount,
                random = random
            ),
            timeLimitSeconds = configuredTimeLimitSeconds
        )
    )
    val uiState: StateFlow<ChallengeUiState> = _uiState.asStateFlow()

    private val _micErrorMessage = MutableStateFlow<String?>(null)
    val micErrorMessage: StateFlow<String?> = _micErrorMessage.asStateFlow()

    private val _unlockCompleted = MutableStateFlow(false)
    val unlockCompleted: StateFlow<Boolean> = _unlockCompleted.asStateFlow()

    private var debounceJob: Job? = null
    private var restartListeningJob: Job? = null
    private var timerJob: Job? = null

    private var isSessionActive: Boolean = false
    private var lastAdvanceClockMs: Long = Long.MIN_VALUE / 4

    private val callbacks = object : SpeechRecognizerCallbacks {
        override fun onListeningStateChanged(listening: Boolean) {
            _uiState.update { it.copy(isListening = listening) }
        }

        override fun onPartialResult(text: String) {
            handlePartialResult(text)
        }

        override fun onFinalResult(text: String) {
            handleFinalResult(text)
        }

        override fun onError(errorCode: Int) {
            handleRecognitionError(errorCode)
        }
    }

    val totalTimeLimitSeconds: Int?
        get() = configuredTimeLimitSeconds

    fun startSession() {
        if (_uiState.value.isComplete || _unlockCompleted.value) return
        isSessionActive = true
        _micErrorMessage.value = null
        startCountdownIfEnabled()
        startListeningNow()
    }

    fun pauseSession() {
        isSessionActive = false
        debounceJob?.cancel()
        restartListeningJob?.cancel()
        timerJob?.cancel()
        speechController.stopListening()
    }

    fun resetCurrentTable() {
        debounceJob?.cancel()
        lastAdvanceClockMs = clockMs()
        _uiState.update { state ->
            TableChallengeEngine.resetCurrentTable(state, configuredTimeLimitSeconds)
        }
        startCountdownIfEnabled()
        if (isSessionActive) {
            speechController.stopListening()
            scheduleListeningRestart(ERROR_RESTART_DELAY_MS)
        }
    }

    fun verifyBrotherPass(candidate: String): Boolean = repository.verifyBrotherPass(candidate)

    fun bypassWithBrotherPass(durationMinutesOverride: Int? = null) {
        pauseSession()
        viewModelScope.launch {
            repository.grantUnlockSession(
                packageName = targetPackage,
                slotEndEpochMs = slotEndEpochMs,
                durationMinutesOverride = durationMinutesOverride,
                nowMs = clockMs()
            )
            _unlockCompleted.value = true
        }
    }

    fun retryMicrophone() {
        _micErrorMessage.value = null
        isSessionActive = true
        startListeningNow()
    }

    internal fun handlePartialResult(text: String) {
        val state = _uiState.value
        if (state.isComplete) return

        _uiState.update { it.copy(liveTranscript = text) }

        if (isWithinPostAdvanceCooldown()) return

        val candidate = SpeechNumberParser.parseLastNumber(text) ?: return

        // Fast Path: exact match commits immediately with zero delay.
        if (candidate == state.currentRow.expectedAnswer) {
            debounceJob?.cancel()
            commitAnswer(candidate)
            return
        }

        // Safe Path: wait 450ms for multi-digit compound speech ("twenty" -> "twenty one").
        debounceJob?.cancel()
        debounceJob = viewModelScope.launch {
            delay(DEBOUNCE_MS)
            if (!_uiState.value.isComplete && !isWithinPostAdvanceCooldown()) {
                commitAnswer(candidate)
            }
        }
    }

    internal fun handleFinalResult(text: String) {
        debounceJob?.cancel()
        val state = _uiState.value
        if (state.isComplete) return

        if (text.isNotBlank()) {
            _uiState.update { it.copy(liveTranscript = text) }
        }

        if (!isWithinPostAdvanceCooldown()) {
            val candidate = SpeechNumberParser.parseLastNumber(text)
            if (candidate != null) {
                commitAnswer(candidate)
            }
        }

        if (!_uiState.value.isComplete && isSessionActive) {
            startListeningNow()
        }
    }

    internal fun handleRecognitionError(errorCode: Int) {
        debounceJob?.cancel()
        if (_uiState.value.isComplete || !isSessionActive) return

        when (errorCode) {
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                _micErrorMessage.value = "Microphone permission is required for voice verification."
            }
            SpeechRecognizer.ERROR_AUDIO -> {
                _micErrorMessage.value = "Microphone or offline speech engine is unavailable."
            }
            else -> {
                // Recoverable errors (NO_MATCH, SPEECH_TIMEOUT, CLIENT, RECOGNIZER_BUSY, etc.)
                scheduleListeningRestart(ERROR_RESTART_DELAY_MS)
            }
        }
    }

    private fun commitAnswer(spokenInt: Int) {
        val before = _uiState.value
        if (before.isComplete) return

        val after = TableChallengeEngine.submitAnswer(
            state = before,
            spokenInt = spokenInt,
            timeLimitSeconds = configuredTimeLimitSeconds
        )
        lastAdvanceClockMs = clockMs()
        _uiState.value = after

        if (after.isComplete) {
            completeChallengeAndUnlock()
        } else if (after.currentTableIndex != before.currentTableIndex) {
            // Advanced to next table in queue -> restart timer for the new table.
            startCountdownIfEnabled()
        }
    }

    private fun completeChallengeAndUnlock() {
        isSessionActive = false
        debounceJob?.cancel()
        restartListeningJob?.cancel()
        timerJob?.cancel()
        speechController.stopListening()

        viewModelScope.launch {
            repository.grantUnlockSession(
                packageName = targetPackage,
                slotEndEpochMs = slotEndEpochMs,
                nowMs = clockMs()
            )
            _unlockCompleted.value = true
        }
    }

    private fun startCountdownIfEnabled() {
        timerJob?.cancel()
        val limit = configuredTimeLimitSeconds ?: return
        timerJob = viewModelScope.launch {
            while (isActive && !_uiState.value.isComplete) {
                delay(1_000L)
                val current = _uiState.value
                if (current.isComplete) break
                val remaining = current.remainingSeconds ?: limit
                val nextRemaining = remaining - 1
                if (nextRemaining <= 0) {
                    debounceJob?.cancel()
                    lastAdvanceClockMs = clockMs()
                    _uiState.value = TableChallengeEngine.resetCurrentTable(current, limit)
                } else {
                    _uiState.value = current.copy(remainingSeconds = nextRemaining)
                }
            }
        }
    }

    private fun startListeningNow() {
        restartListeningJob?.cancel()
        if (!speechController.isAvailable()) {
            _micErrorMessage.value = "On-device speech recognition is unavailable."
            return
        }
        speechController.startListening(callbacks)
    }

    private fun scheduleListeningRestart(delayMs: Long) {
        restartListeningJob?.cancel()
        restartListeningJob = viewModelScope.launch {
            delay(delayMs)
            if (isSessionActive && !_uiState.value.isComplete) {
                startListeningNow()
            }
        }
    }

    private fun isWithinPostAdvanceCooldown(): Boolean =
        (clockMs() - lastAdvanceClockMs) < POST_ADVANCE_COOLDOWN_MS

    override fun onCleared() {
        pauseSession()
        speechController.destroy()
        super.onCleared()
    }

    companion object {
        const val DEBOUNCE_MS: Long = 450L
        const val POST_ADVANCE_COOLDOWN_MS: Long = 250L
        const val ERROR_RESTART_DELAY_MS: Long = 150L
    }
}
