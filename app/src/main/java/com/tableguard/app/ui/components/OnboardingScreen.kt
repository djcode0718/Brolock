package com.tableguard.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.tableguard.app.ui.theme.BgTrueBlack
import com.tableguard.app.ui.theme.BorderSubtle
import com.tableguard.app.ui.theme.StatusIncorrect
import com.tableguard.app.ui.theme.Surface1
import com.tableguard.app.ui.theme.TableGuardTextStyles
import com.tableguard.app.ui.theme.TextPrimary
import com.tableguard.app.ui.theme.TextSecondary

/**
 * First-time Brother Pass setup + guided Realme Pad one-time permissions checklist.
 */
@Composable
fun OnboardingScreen(
    permissionStatus: PermissionStatusSnapshot,
    onCreateBrotherPass: (String) -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenBattery: () -> Unit,
    onRequestMicrophone: () -> Unit,
    onEnableDeviceAdmin: () -> Unit
) {
    var pass by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun submitPass() {
        val trimmed = pass.trim()
        when {
            trimmed.length < 4 -> {
                errorMessage = "Brother Pass must be at least 4 characters."
            }
            trimmed != confirmPass.trim() -> {
                errorMessage = "Passes do not match."
            }
            else -> {
                errorMessage = null
                onCreateBrotherPass(trimmed)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgTrueBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Welcome to TableGuard",
                    style = TableGuardTextStyles.ScreenTitle,
                    color = TextPrimary
                )
                Text(
                    text = "Offline app blocker with voice-verified multiplication tables for Realme Pad.",
                    style = TableGuardTextStyles.BodyMuted,
                    color = TextSecondary
                )
            }

            // Step 1: Brother Pass creation
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = Surface1,
                border = BorderStroke(1.dp, BorderSubtle),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "1. Create Brother Pass",
                        style = TableGuardTextStyles.CardTitle,
                        color = TextPrimary
                    )
                    Text(
                        text = "Protects Brother Only settings, active lock overrides, and tamper guard. Stored locally as a salted PBKDF2 hash.",
                        style = TableGuardTextStyles.BodyMuted,
                        color = TextSecondary
                    )

                    OutlinedTextField(
                        value = pass,
                        onValueChange = {
                            pass = it
                            if (errorMessage != null) errorMessage = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = {
                            Text("Brother Pass (4+ characters)", style = TableGuardTextStyles.BodyMuted)
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Next
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = BgTrueBlack,
                            unfocusedContainerColor = BgTrueBlack,
                            focusedBorderColor = TextPrimary,
                            unfocusedBorderColor = BorderSubtle,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedLabelColor = TextSecondary,
                            unfocusedLabelColor = TextSecondary,
                            cursorColor = TextPrimary
                        )
                    )

                    OutlinedTextField(
                        value = confirmPass,
                        onValueChange = {
                            confirmPass = it
                            if (errorMessage != null) errorMessage = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = {
                            Text("Confirm Brother Pass", style = TableGuardTextStyles.BodyMuted)
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = BgTrueBlack,
                            unfocusedContainerColor = BgTrueBlack,
                            focusedBorderColor = TextPrimary,
                            unfocusedBorderColor = BorderSubtle,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedLabelColor = TextSecondary,
                            unfocusedLabelColor = TextSecondary,
                            cursorColor = TextPrimary
                        )
                    )

                    if (errorMessage != null) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = TableGuardTextStyles.BodyMuted,
                            color = StatusIncorrect
                        )
                    }
                }
            }

            // Step 2: Guided Realme Pad Permissions Checklist
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = Surface1,
                border = BorderStroke(1.dp, BorderSubtle),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "2. One-Time Realme Pad Permissions",
                        style = TableGuardTextStyles.CardTitle,
                        color = TextPrimary
                    )
                    Text(
                        text = "You can grant these now or right after entering the app.",
                        style = TableGuardTextStyles.BodyMuted,
                        color = TextSecondary
                    )

                    PermissionActionRow(
                        title = "Accessibility Service",
                        subtitle = "Enable TableGuard Blocker in Accessibility",
                        granted = permissionStatus.accessibilityEnabled,
                        onClick = onOpenAccessibility
                    )
                    PermissionActionRow(
                        title = "Display Over Other Apps",
                        subtitle = "Allows instant full-screen lock overlay",
                        granted = permissionStatus.overlayGranted,
                        onClick = onOpenOverlay
                    )
                    PermissionActionRow(
                        title = "Unrestricted Battery",
                        subtitle = "Prevents Realme UI background killing",
                        granted = permissionStatus.batteryUnrestricted,
                        onClick = onOpenBattery
                    )
                    PermissionActionRow(
                        title = "Microphone Access",
                        subtitle = "On-device offline speech recognition",
                        granted = permissionStatus.microphoneGranted,
                        onClick = onRequestMicrophone
                    )
                    PermissionActionRow(
                        title = "Uninstall Protection (Optional)",
                        subtitle = "Enable Device Admin to block uninstall",
                        granted = permissionStatus.deviceAdminActive,
                        onClick = onEnableDeviceAdmin
                    )

                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Tip: Download the offline English voice pack in Settings → System → Languages & input → On-device speech recognition.",
                        style = TableGuardTextStyles.BodyMuted,
                        color = TextSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = { submitPass() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TextPrimary,
                        contentColor = BgTrueBlack
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
                ) {
                    Text(
                        text = "Save Brother Pass & Continue",
                        style = TableGuardTextStyles.CardTitle,
                        color = BgTrueBlack
                    )
                }
            }
        }
    }
}
