package com.tableguard.app.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tableguard.app.data.prefs.AdminSettings
import com.tableguard.app.data.prefs.TableMode
import com.tableguard.app.ui.components.MinimalSwitch
import com.tableguard.app.ui.theme.BgTrueBlack
import com.tableguard.app.ui.theme.BorderModal
import com.tableguard.app.ui.theme.BorderSubtle
import com.tableguard.app.ui.theme.StatusCorrect
import com.tableguard.app.ui.theme.StatusIncorrect
import com.tableguard.app.ui.theme.Surface1
import com.tableguard.app.ui.theme.Surface2
import com.tableguard.app.ui.theme.TableGuardTextStyles
import com.tableguard.app.ui.theme.TextPrimary
import com.tableguard.app.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrotherOnlyScreen(
    settings: AdminSettings,
    isDeviceAdminActive: Boolean,
    onBack: () -> Unit,
    onSelectTableMode: (TableMode) -> Unit,
    onToggleManualTable: (Int) -> Unit,
    onIncrementRandomCount: () -> Unit,
    onDecrementRandomCount: () -> Unit,
    onToggleTimeLimit: (Boolean) -> Unit,
    onSelectTimeLimitSeconds: (Int) -> Unit,
    onSelectUnblockDurationMinutes: (Int) -> Unit,
    onToggleSettingsGuard: (Boolean) -> Unit,
    onToggleDeviceAdmin: (Boolean) -> Unit,
    onChangeBrotherPass: suspend (current: String, newPass: String, confirm: String) -> PasswordChangeResult
) {
    var showChangePassDialog by remember { mutableStateOf(false) }
    var passUpdatedBanner by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgTrueBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top App Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgTrueBlack),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }
                    Text(
                        text = "Brother Only Page",
                        style = TableGuardTextStyles.ScreenTitle,
                        color = TextPrimary
                    )
                }
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Admin Protected",
                    tint = TextSecondary,
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .size(18.dp)
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = BorderSubtle)

        // Centered max-width 560dp vertical settings stack
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (passUpdatedBanner) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = Surface2,
                        border = BorderStroke(1.dp, StatusCorrect),
                        tonalElevation = 0.dp
                    ) {
                        Text(
                            text = "Brother Pass updated.",
                            style = TableGuardTextStyles.BodyMuted,
                            color = StatusCorrect,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                // 1. Multiplication Tables Card
                AdminSectionCard(title = "Multiplication Tables") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Surface2)
                            .border(1.dp, BorderSubtle, RoundedCornerShape(8.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ModeChip(
                            label = "Manual",
                            selected = settings.tableSelectionMode == TableMode.MANUAL,
                            onClick = { onSelectTableMode(TableMode.MANUAL) },
                            modifier = Modifier.weight(1f)
                        )
                        ModeChip(
                            label = "Random",
                            selected = settings.tableSelectionMode == TableMode.RANDOM,
                            onClick = { onSelectTableMode(TableMode.RANDOM) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (settings.tableSelectionMode == TableMode.MANUAL) {
                        Text(
                            text = "Select one or more tables (3–9) to recite in order:",
                            style = TableGuardTextStyles.BodyMuted,
                            color = TextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (table in AdminSettings.ALLOWED_TABLES) {
                                val selected = table in settings.manualTables
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) TextPrimary else Surface2)
                                        .border(
                                            1.dp,
                                            if (selected) TextPrimary else BorderSubtle,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable { onToggleManualTable(table) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = table.toString(),
                                        style = TableGuardTextStyles.CardTitle,
                                        color = if (selected) BgTrueBlack else TextSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Randomly pick unique tables from 3–9 on each unlock:",
                            style = TableGuardTextStyles.BodyMuted,
                            color = TextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Tables per unlock",
                                style = TableGuardTextStyles.CardTitle,
                                color = TextPrimary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                StepperSquareButton(
                                    label = "−",
                                    enabled = settings.randomTableCount > AdminSettings.ALLOWED_RANDOM_COUNT.first,
                                    onClick = onDecrementRandomCount
                                )
                                Text(
                                    text = settings.randomTableCount.toString(),
                                    style = TableGuardTextStyles.DisplayRow,
                                    color = TextPrimary
                                )
                                StepperSquareButton(
                                    label = "+",
                                    enabled = settings.randomTableCount < AdminSettings.ALLOWED_RANDOM_COUNT.last,
                                    onClick = onIncrementRandomCount
                                )
                            }
                        }
                    }
                }

                // 2. Table Time Limit Card
                AdminSectionCard(title = "Table Time Limit") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enforce time limit per table",
                                style = TableGuardTextStyles.CardTitle,
                                color = TextPrimary
                            )
                            Text(
                                text = if (settings.timeLimitEnabled) {
                                    "Table resets to row 1 if not finished in time."
                                } else {
                                    "Off by default — no countdown pressure."
                                },
                                style = TableGuardTextStyles.BodyMuted,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        MinimalSwitch(
                            checked = settings.timeLimitEnabled,
                            onCheckedChange = onToggleTimeLimit
                        )
                    }

                    if (settings.timeLimitEnabled) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (sec in AdminSettings.TIME_LIMIT_PRESETS) {
                                SelectablePill(
                                    label = "${sec}s",
                                    selected = settings.timeLimitSeconds == sec,
                                    onClick = { onSelectTimeLimitSeconds(sec) }
                                )
                            }
                        }
                    }
                }

                // 3. Unblock Duration Card
                AdminSectionCard(title = "Unblock Duration") {
                    Text(
                        text = "How long a blocked app stays unlocked after passing the table challenge:",
                        style = TableGuardTextStyles.BodyMuted,
                        color = TextSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (mins in AdminSettings.UNBLOCK_DURATION_PRESETS) {
                            val label = if (mins == 0) "Unlimited (Slot)" else "${mins}m"
                            SelectablePill(
                                label = label,
                                selected = settings.unblockDurationMinutes == mins,
                                onClick = { onSelectUnblockDurationMinutes(mins) }
                            )
                        }
                    }
                }

                // 4. Protection & Security Card
                AdminSectionCard(title = "Protection & Security") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Settings & App Info Guard",
                                style = TableGuardTextStyles.CardTitle,
                                color = TextPrimary
                            )
                            Text(
                                text = "Requires Brother Pass to open Accessibility or TableGuard App Info.",
                                style = TableGuardTextStyles.BodyMuted,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        MinimalSwitch(
                            checked = settings.settingsGuardEnabled,
                            onCheckedChange = onToggleSettingsGuard
                        )
                    }

                    HorizontalDivider(thickness = 1.dp, color = BorderSubtle)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Prevent Uninstall (Device Admin)",
                                style = TableGuardTextStyles.CardTitle,
                                color = TextPrimary
                            )
                            Text(
                                text = "Disables Android Uninstall button until turned off here.",
                                style = TableGuardTextStyles.BodyMuted,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        MinimalSwitch(
                            checked = isDeviceAdminActive,
                            onCheckedChange = onToggleDeviceAdmin
                        )
                    }

                    HorizontalDivider(thickness = 1.dp, color = BorderSubtle)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                passUpdatedBanner = false
                                showChangePassDialog = true
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Change Brother Pass",
                            style = TableGuardTextStyles.CardTitle,
                            color = TextPrimary
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = TextSecondary
                        )
                    }
                }
            }
        }
    }

    if (showChangePassDialog) {
        ChangeBrotherPassDialog(
            onSubmit = onChangeBrotherPass,
            onSuccess = {
                showChangePassDialog = false
                passUpdatedBanner = true
            },
            onDismiss = { showChangePassDialog = false }
        )
    }
}

@Composable
private fun AdminSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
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
                text = title.uppercase(),
                style = TableGuardTextStyles.MonoBadge,
                color = TextSecondary
            )
            content()
        }
    }
}

@Composable
private fun ModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) TextPrimary else Surface2)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TableGuardTextStyles.CardTitle,
            color = if (selected) BgTrueBlack else TextSecondary
        )
    }
}

@Composable
private fun SelectablePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = if (selected) TextPrimary else Surface2,
        border = BorderStroke(1.dp, if (selected) TextPrimary else BorderSubtle),
        tonalElevation = 0.dp
    ) {
        Text(
            text = label,
            style = TableGuardTextStyles.BodyMuted,
            color = if (selected) BgTrueBlack else TextPrimary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun StepperSquareButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Surface2)
            .border(1.dp, if (enabled) BorderModal else BorderSubtle, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TableGuardTextStyles.TableRow,
            color = if (enabled) TextPrimary else TextSecondary
        )
    }
}

@Composable
private fun ChangeBrotherPassDialog(
    onSubmit: suspend (current: String, newPass: String, confirm: String) -> PasswordChangeResult,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    var currentPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = Surface2,
            border = BorderStroke(1.dp, BorderModal),
            tonalElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Change Brother Pass",
                    style = TableGuardTextStyles.CardTitle,
                    color = TextPrimary
                )

                PassField(
                    value = currentPass,
                    label = "Current Brother Pass",
                    imeAction = ImeAction.Next,
                    onValueChange = {
                        currentPass = it
                        errorText = null
                    }
                )
                PassField(
                    value = newPass,
                    label = "New Brother Pass (4+ chars)",
                    imeAction = ImeAction.Next,
                    onValueChange = {
                        newPass = it
                        errorText = null
                    }
                )
                PassField(
                    value = confirmPass,
                    label = "Confirm New Pass",
                    imeAction = ImeAction.Done,
                    onValueChange = {
                        confirmPass = it
                        errorText = null
                    }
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
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "Cancel",
                            style = TableGuardTextStyles.BodyMuted,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                when (val result = onSubmit(currentPass, newPass, confirmPass)) {
                                    PasswordChangeResult.Success -> onSuccess()
                                    is PasswordChangeResult.Error -> errorText = result.message
                                }
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TextPrimary,
                            contentColor = BgTrueBlack
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
                    ) {
                        Text(
                            text = "Update",
                            style = TableGuardTextStyles.BodyMuted,
                            color = BgTrueBlack
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PassField(
    value: String,
    label: String,
    imeAction: ImeAction,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label, style = TableGuardTextStyles.BodyMuted) },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction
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
}
