package com.tableguard.app.ui.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.tableguard.app.domain.RowStatus
import com.tableguard.app.domain.TableRowState
import com.tableguard.app.ui.theme.BgTrueBlack
import com.tableguard.app.ui.theme.BorderActive
import com.tableguard.app.ui.theme.BorderPending
import com.tableguard.app.ui.theme.StatusCorrect
import com.tableguard.app.ui.theme.StatusCorrectBg
import com.tableguard.app.ui.theme.StatusCorrectBorder
import com.tableguard.app.ui.theme.StatusIncorrect
import com.tableguard.app.ui.theme.StatusIncorrectBg
import com.tableguard.app.ui.theme.StatusIncorrectBorder
import com.tableguard.app.ui.theme.Surface2
import com.tableguard.app.ui.theme.TableGuardTextStyles
import com.tableguard.app.ui.theme.TextDimmed
import com.tableguard.app.ui.theme.TextPrimary
import com.tableguard.app.ui.theme.TextSecondary

/**
 * Zero-scroll adaptive fill-in-the-blanks multiplication table grid (DESIGN.md Section 4.3).
 *
 * - Portrait (maxHeight >= 560dp): 1 column × 10 rows (centered maxWidth 520dp).
 * - Compact landscape (maxHeight < 560dp): 2 columns × 5 rows (×1..×5 left, ×6..×10 right)
 *   so all 10 rows stay large, legible, and scroll-free on Realme Pad landscape.
 */
@Composable
fun TableGridView(
    tableNumber: Int,
    rows: List<TableRowState>,
    isListening: Boolean,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val useTwoColumns = maxHeight < 640.dp && maxWidth > maxHeight
        if (useTwoColumns && rows.size == 10) {
            val leftColumn = rows.subList(0, 5)
            val rightColumn = rows.subList(5, 10)
            Row(
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    leftColumn.forEach { row ->
                        MultiplicationRowCard(
                            tableNumber = tableNumber,
                            row = row,
                            isListening = isListening,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rightColumn.forEach { row ->
                        MultiplicationRowCard(
                            tableNumber = tableNumber,
                            row = row,
                            isListening = isListening,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                rows.forEach { row ->
                    MultiplicationRowCard(
                        tableNumber = tableNumber,
                        row = row,
                        isListening = isListening,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun MultiplicationRowCard(
    tableNumber: Int,
    row: TableRowState,
    isListening: Boolean,
    modifier: Modifier = Modifier
) {
    val targetBg = when (row.status) {
        RowStatus.ACTIVE -> Surface2
        RowStatus.PENDING -> BgTrueBlack
        RowStatus.CORRECT -> StatusCorrectBg
        RowStatus.INCORRECT -> StatusIncorrectBg
    }
    val targetBorder = when (row.status) {
        RowStatus.ACTIVE -> BorderActive
        RowStatus.PENDING -> BorderPending
        RowStatus.CORRECT -> StatusCorrectBorder
        RowStatus.INCORRECT -> StatusIncorrectBorder
    }
    val targetText = when (row.status) {
        RowStatus.ACTIVE -> TextPrimary
        RowStatus.PENDING -> TextDimmed
        RowStatus.CORRECT -> StatusCorrect
        RowStatus.INCORRECT -> StatusIncorrect
    }

    val backgroundColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = 150),
        label = "rowBg"
    )
    val borderColor by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = tween(durationMillis = 150),
        label = "rowBorder"
    )
    val textColor by animateColorAsState(
        targetValue = targetText,
        animationSpec = tween(durationMillis = 150),
        label = "rowText"
    )

    val borderWidth = if (row.status == RowStatus.ACTIVE) 1.5.dp else 1.dp
    val textStyle = if (row.status == RowStatus.ACTIVE) {
        TableGuardTextStyles.DisplayRow
    } else {
        TableGuardTextStyles.TableRow
    }

    val answerDisplay = when (row.status) {
        RowStatus.CORRECT, RowStatus.INCORRECT -> row.spokenAnswer?.toString() ?: "___"
        RowStatus.ACTIVE, RowStatus.PENDING -> "___"
    }
    val multiplierPadded = row.multiplier.toString().padStart(2, ' ')

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = backgroundColor,
        border = BorderStroke(borderWidth, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$tableNumber  ×  $multiplierPadded  =  $answerDisplay",
                style = textStyle,
                color = textColor,
                maxLines = 1
            )

            when (row.status) {
                RowStatus.ACTIVE -> {
                    ActiveListeningIndicator(isListening = isListening)
                }
                RowStatus.CORRECT -> {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Correct",
                        tint = StatusCorrect,
                        modifier = Modifier.size(22.dp)
                    )
                }
                RowStatus.INCORRECT -> {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Incorrect",
                        tint = StatusIncorrect,
                        modifier = Modifier.size(22.dp)
                    )
                }
                RowStatus.PENDING -> Unit
            }
        }
    }
}

@Composable
private fun ActiveListeningIndicator(isListening: Boolean) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val dotAlpha by transition.animateFloat(
        initialValue = if (isListening) 0.35f else 0.4f,
        targetValue = if (isListening) 1.0f else 0.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .alpha(dotAlpha)
                .clip(CircleShape)
                .background(TextPrimary)
        )
        Text(
            text = if (isListening) "Listening..." else "Speak",
            style = TableGuardTextStyles.BodyMuted,
            color = TextSecondary
        )
    }
}
