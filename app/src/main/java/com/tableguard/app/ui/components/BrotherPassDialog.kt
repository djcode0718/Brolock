package com.tableguard.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tableguard.app.ui.theme.BgTrueBlack
import com.tableguard.app.ui.theme.BorderModal
import com.tableguard.app.ui.theme.BorderSubtle
import com.tableguard.app.ui.theme.StatusIncorrect
import com.tableguard.app.ui.theme.Surface2
import com.tableguard.app.ui.theme.Surface3
import com.tableguard.app.ui.theme.SwitchInactiveTrack
import com.tableguard.app.ui.theme.TableGuardTextStyles
import com.tableguard.app.ui.theme.TextPrimary
import com.tableguard.app.ui.theme.TextSecondary

/**
 * Reusable true-black Brother Pass verification modal (DESIGN.md Section 4.4).
 * Displays inline error feedback without dismissing on wrong input.
 */
@Composable
fun BrotherPassDialog(
    title: String = "Brother Pass Required",
    subtitle: String = "Enter Brother Pass to continue.",
    confirmLabel: String = "Verify",
    onVerify: (String) -> Boolean,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit,
    dismissible: Boolean = true,
    extraContent: (@Composable () -> Unit)? = null
) {
    var input by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    fun attemptVerify() {
        if (input.isBlank()) {
            errorText = "Enter Brother Pass"
            return
        }
        if (onVerify(input)) {
            errorText = null
            onSuccess()
        } else {
            errorText = "Incorrect Brother Pass"
            input = ""
        }
    }

    Dialog(
        onDismissRequest = { if (dismissible) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = dismissible,
            dismissOnClickOutside = dismissible,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = Surface2,
            border = BorderStroke(1.dp, BorderModal),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = title,
                    style = TableGuardTextStyles.CardTitle,
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    style = TableGuardTextStyles.BodyMuted,
                    color = TextSecondary
                )

                extraContent?.invoke()

                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        if (errorText != null) errorText = null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = "PIN or password",
                            style = TableGuardTextStyles.BodyMuted,
                            color = TextSecondary
                        )
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    isError = errorText != null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { attemptVerify() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = BgTrueBlack,
                        unfocusedContainerColor = BgTrueBlack,
                        errorContainerColor = BgTrueBlack,
                        focusedBorderColor = TextPrimary,
                        unfocusedBorderColor = BorderSubtle,
                        errorBorderColor = StatusIncorrect,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = TextPrimary
                    )
                )

                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = TableGuardTextStyles.BodyMuted,
                        color = StatusIncorrect
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dismissible) {
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = "Cancel",
                                style = TableGuardTextStyles.BodyMuted,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Button(
                        onClick = { attemptVerify() },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TextPrimary,
                            contentColor = BgTrueBlack
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
                    ) {
                        Text(
                            text = confirmLabel,
                            style = TableGuardTextStyles.BodyMuted,
                            color = BgTrueBlack
                        )
                    }
                }
            }
        }
    }
}

/**
 * Minimalist true-black toggle switch: white thumb on active, #2A2A2A track on inactive.
 * Zero shadows or heavy Material elevation layers.
 */
@Composable
fun MinimalSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val trackColor = if (checked) Surface3 else SwitchInactiveTrack
    val borderColor = if (checked) TextPrimary else BorderModal
    val thumbColor = if (checked) TextPrimary else TextSecondary

    Box(
        modifier = modifier
            .size(width = 46.dp, height = 26.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(thumbColor)
        )
    }
}
