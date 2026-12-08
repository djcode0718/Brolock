package com.tableguard.app.domain

import androidx.compose.runtime.Immutable
import com.tableguard.app.data.prefs.AdminSettings
import com.tableguard.app.data.prefs.TableMode
import kotlin.random.Random

enum class RowStatus {
    PENDING,
    ACTIVE,
    CORRECT,
    INCORRECT
}

@Immutable
data class TableRowState(
    val multiplier: Int,          // 1..10
    val expectedAnswer: Int,      // table * multiplier
    val spokenAnswer: Int? = null,
    val status: RowStatus = RowStatus.PENDING
)

@Immutable
data class ChallengeUiState(
    val tableQueue: List<Int>,
    val currentTableIndex: Int = 0,
    val rows: List<TableRowState>,
    val activeRowIndex: Int = 0,
    val isRetryPass: Boolean = false,
    val remainingSeconds: Int? = null,
    val isListening: Boolean = false,
    val liveTranscript: String = "",
    val isComplete: Boolean = false
) {
    val currentTable: Int
        get() = tableQueue[currentTableIndex]

    val currentRow: TableRowState
        get() = rows[activeRowIndex]

    val remainingMissedCount: Int
        get() = if (!isRetryPass) {
            rows.count { it.status == RowStatus.INCORRECT }
        } else {
            rows.count { it.status == RowStatus.INCORRECT || it.status == RowStatus.ACTIVE }
        }
}

/**
 * Pure, deterministic state machine for the fill-in-the-blanks multiplication challenge
 * with retry-missed-rows looping and multi-table queue progression.
 */
object TableChallengeEngine {

    private const val ROWS_PER_TABLE = 10

    fun buildTableQueue(
        mode: TableMode,
        manualTables: Set<Int>,
        randomTableCount: Int,
        random: Random = Random.Default
    ): List<Int> {
        return when (mode) {
            TableMode.MANUAL -> {
                manualTables
                    .filter { it in AdminSettings.ALLOWED_TABLES }
                    .sorted()
                    .ifEmpty { listOf(3) }
            }
            TableMode.RANDOM -> {
                val count = randomTableCount.coerceIn(AdminSettings.ALLOWED_RANDOM_COUNT)
                AdminSettings.ALLOWED_TABLES.toList().shuffled(random).take(count)
            }
        }
    }

    fun createRowsForTable(table: Int): List<TableRowState> {
        return (1..ROWS_PER_TABLE).map { multiplier ->
            TableRowState(
                multiplier = multiplier,
                expectedAnswer = table * multiplier,
                spokenAnswer = null,
                status = if (multiplier == 1) RowStatus.ACTIVE else RowStatus.PENDING
            )
        }
    }

    fun createInitialState(
        tableQueue: List<Int>,
        timeLimitSeconds: Int? = null
    ): ChallengeUiState {
        val safeQueue = tableQueue.filter { it in AdminSettings.ALLOWED_TABLES }.ifEmpty { listOf(3) }
        return ChallengeUiState(
            tableQueue = safeQueue,
            currentTableIndex = 0,
            rows = createRowsForTable(safeQueue.first()),
            activeRowIndex = 0,
            isRetryPass = false,
            remainingSeconds = timeLimitSeconds,
            isListening = false,
            liveTranscript = "",
            isComplete = false
        )
    }

    fun submitAnswer(
        state: ChallengeUiState,
        spokenInt: Int,
        timeLimitSeconds: Int? = null
    ): ChallengeUiState {
        if (state.isComplete) return state

        val currentIdx = state.activeRowIndex
        val currentRow = state.rows[currentIdx]
        val isCorrect = spokenInt == currentRow.expectedAnswer

        val updatedRows = state.rows.toMutableList()
        updatedRows[currentIdx] = currentRow.copy(
            spokenAnswer = spokenInt,
            status = if (isCorrect) RowStatus.CORRECT else RowStatus.INCORRECT
        )

        val nextRowIndex: Int?
        val nextIsRetryPass: Boolean

        if (!state.isRetryPass) {
            if (currentIdx < ROWS_PER_TABLE - 1) {
                nextRowIndex = currentIdx + 1
                nextIsRetryPass = false
            } else {
                val firstIncorrect = updatedRows.indexOfFirst { it.status == RowStatus.INCORRECT }
                if (firstIncorrect == -1) {
                    nextRowIndex = null
                    nextIsRetryPass = false
                } else {
                    nextRowIndex = firstIncorrect
                    nextIsRetryPass = true
                }
            }
        } else {
            val nextAfterCurrent = ((currentIdx + 1) until ROWS_PER_TABLE)
                .firstOrNull { updatedRows[it].status == RowStatus.INCORRECT }
            val wrapAround = if (nextAfterCurrent == null) {
                (0..currentIdx).firstOrNull { updatedRows[it].status == RowStatus.INCORRECT }
            } else {
                null
            }
            nextRowIndex = nextAfterCurrent ?: wrapAround
            nextIsRetryPass = nextRowIndex != null
        }

        if (nextRowIndex != null) {
            val targetRow = updatedRows[nextRowIndex]
            updatedRows[nextRowIndex] = targetRow.copy(
                spokenAnswer = null,
                status = RowStatus.ACTIVE
            )
            return state.copy(
                rows = updatedRows,
                activeRowIndex = nextRowIndex,
                isRetryPass = nextIsRetryPass
            )
        }

        // Current table reached 10/10 CORRECT!
        val nextTableIndex = state.currentTableIndex + 1
        return if (nextTableIndex < state.tableQueue.size) {
            val nextTable = state.tableQueue[nextTableIndex]
            state.copy(
                currentTableIndex = nextTableIndex,
                rows = createRowsForTable(nextTable),
                activeRowIndex = 0,
                isRetryPass = false,
                remainingSeconds = timeLimitSeconds,
                liveTranscript = ""
            )
        } else {
            state.copy(
                rows = updatedRows,
                isRetryPass = false,
                isListening = false,
                isComplete = true
            )
        }
    }

    /**
     * Resets only the current table back to row 1 while preserving earlier completed tables.
     */
    fun resetCurrentTable(
        state: ChallengeUiState,
        timeLimitSeconds: Int? = null
    ): ChallengeUiState {
        return state.copy(
            rows = createRowsForTable(state.currentTable),
            activeRowIndex = 0,
            isRetryPass = false,
            remainingSeconds = timeLimitSeconds,
            liveTranscript = "",
            isComplete = false
        )
    }
}
