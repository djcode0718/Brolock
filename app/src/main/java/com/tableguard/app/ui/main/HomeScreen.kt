package com.tableguard.app.ui.main

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tableguard.app.data.db.ScheduleSlotEntity
import com.tableguard.app.domain.ScheduleEvaluator
import com.tableguard.app.ui.components.BrotherPassDialog
import com.tableguard.app.ui.components.MinimalSwitch
import com.tableguard.app.ui.components.PermissionSetupBanner
import com.tableguard.app.ui.components.PermissionStatusSnapshot
import com.tableguard.app.ui.theme.BgTrueBlack
import com.tableguard.app.ui.theme.BorderModal
import com.tableguard.app.ui.theme.BorderSubtle
import com.tableguard.app.ui.theme.StatusCorrect
import com.tableguard.app.ui.theme.StatusIncorrect
import com.tableguard.app.ui.theme.StatusWarning
import com.tableguard.app.ui.theme.Surface1
import com.tableguard.app.ui.theme.Surface2
import com.tableguard.app.ui.theme.Surface3
import com.tableguard.app.ui.theme.TableGuardTextStyles
import com.tableguard.app.ui.theme.TextDimmed
import com.tableguard.app.ui.theme.TextPrimary
import com.tableguard.app.ui.theme.TextSecondary

private val DAY_LABELS = listOf("M", "T", "W", "T", "F", "S", "S")

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    permissionStatus: PermissionStatusSnapshot,
    appsLoader: InstalledAppsLoader,
    onSelectTab: (HomeTab) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleApp: (packageName: String, appName: String, blocked: Boolean) -> Unit,
    onAddSchedule: () -> Unit,
    onToggleSchedule: (ScheduleSlotEntity, Boolean) -> Unit,
    onEditSchedule: (ScheduleSlotEntity) -> Unit,
    onDeleteSchedule: (ScheduleSlotEntity) -> Unit,
    onSaveSchedule: (ScheduleSlotEntity) -> Unit,
    onDismissScheduleEditor: () -> Unit,
    onOpenBrotherOnly: () -> Unit,
    onVerifyBrotherPass: (String) -> Boolean,
    onProtectedAuthorized: () -> Unit,
    onDismissProtectedDialog: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenBattery: () -> Unit,
    onRequestMicrophone: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgTrueBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top App Bar (#000000 + 1dp bottom border #222222)
            HomeTopBar(
                isActive = uiState.isAnySlotActive,
                onOpenBrotherOnly = onOpenBrotherOnly
            )
            HorizontalDivider(thickness = 1.dp, color = BorderSubtle)

            // Centered max-width 560dp column for Realme Pad portrait & landscape
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatusBannerCard(
                        isActive = uiState.isAnySlotActive,
                        activeHeadline = uiState.activeSlotHeadline,
                        nextHeadline = uiState.nextSlotHeadline
                    )

                    PermissionSetupBanner(
                        status = permissionStatus,
                        onOpenAccessibility = onOpenAccessibility,
                        onOpenOverlay = onOpenOverlay,
                        onOpenBattery = onOpenBattery,
                        onRequestMicrophone = onRequestMicrophone
                    )

                    HomeSegmentedControl(
                        selectedTab = uiState.selectedTab,
                        onSelectTab = onSelectTab
                    )

                    when (uiState.selectedTab) {
                        HomeTab.APPS -> {
                            AppsTabContent(
                                searchQuery = uiState.searchQuery,
                                apps = uiState.apps,
                                appsLoader = appsLoader,
                                onSearchChange = onSearchChange,
                                onToggleApp = onToggleApp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        HomeTab.SCHEDULES -> {
                            SchedulesTabContent(
                                schedules = uiState.schedules,
                                onToggleSchedule = onToggleSchedule,
                                onEditSchedule = onEditSchedule,
                                onDeleteSchedule = onDeleteSchedule,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Pure-white + FAB on Schedules tab
        if (uiState.selectedTab == HomeTab.SCHEDULES) {
            FloatingActionButton(
                onClick = onAddSchedule,
                shape = CircleShape,
                containerColor = TextPrimary,
                contentColor = BgTrueBlack,
                elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Add schedule slot",
                    tint = BgTrueBlack
                )
            }
        }
    }

    // Brother Pass dialog for protected actions
    val pending = uiState.pendingProtectedAction
    if (pending != null) {
        val (title, subtitle) = when (pending) {
            ProtectedAction.OpenBrotherOnly ->
                "Brother Only Page" to "Enter Brother Pass to open admin settings."
            is ProtectedAction.UnblockApp ->
                "Active Schedule Lock" to "Enter Brother Pass to unblock ${pending.appName} during an active slot."
            is ProtectedAction.DisableActiveSlot ->
                "Active Schedule Lock" to "Enter Brother Pass to disable this currently active schedule."
            is ProtectedAction.EditActiveSlot ->
                "Active Schedule Lock" to "Enter Brother Pass to edit this currently active schedule."
            is ProtectedAction.DeleteActiveSlot ->
                "Active Schedule Lock" to "Enter Brother Pass to delete this currently active schedule."
        }
        BrotherPassDialog(
            title = title,
            subtitle = subtitle,
            onVerify = onVerifyBrotherPass,
            onSuccess = onProtectedAuthorized,
            onDismiss = onDismissProtectedDialog
        )
    }

    // Schedule Add/Edit Modal
    if (uiState.isCreatingNewSlot || uiState.editingSlot != null) {
        ScheduleEditorDialog(
            initialSlot = uiState.editingSlot,
            onSave = onSaveSchedule,
            onDismiss = onDismissScheduleEditor
        )
    }
}

@Composable
private fun HomeTopBar(
    isActive: Boolean,
    onOpenBrotherOnly: () -> Unit
) {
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
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "TableGuard",
                    style = TableGuardTextStyles.ScreenTitle,
                    color = TextPrimary
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Surface2,
                    border = BorderStroke(1.dp, BorderSubtle),
                    tonalElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isActive) StatusWarning else TextSecondary)
                        )
                        Text(
                            text = if (isActive) "ACTIVE" else "IDLE",
                            style = TableGuardTextStyles.MonoBadge,
                            color = if (isActive) StatusWarning else TextSecondary
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier.clickable(onClick = onOpenBrotherOnly),
                shape = RoundedCornerShape(8.dp),
                color = Surface2,
                border = BorderStroke(1.dp, BorderSubtle),
                tonalElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Brother Only",
                        style = TableGuardTextStyles.MonoBadge,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusBannerCard(
    isActive: Boolean,
    activeHeadline: String?,
    nextHeadline: String?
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
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isActive && activeHeadline != null) {
                Text(
                    text = activeHeadline,
                    style = TableGuardTextStyles.CardTitle,
                    color = TextPrimary
                )
                Text(
                    text = "Active slot: removing apps or disabling slots requires Brother Pass.",
                    style = TableGuardTextStyles.BodyMuted,
                    color = StatusWarning
                )
            } else if (nextHeadline != null) {
                Text(
                    text = "Blocking Idle",
                    style = TableGuardTextStyles.CardTitle,
                    color = TextPrimary
                )
                Text(
                    text = nextHeadline,
                    style = TableGuardTextStyles.BodyMuted,
                    color = TextSecondary
                )
            } else {
                Text(
                    text = "No Active Schedules",
                    style = TableGuardTextStyles.CardTitle,
                    color = TextPrimary
                )
                Text(
                    text = "Select apps to block and add a study schedule slot.",
                    style = TableGuardTextStyles.BodyMuted,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun HomeSegmentedControl(
    selectedTab: HomeTab,
    onSelectTab: (HomeTab) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = Surface2,
        border = BorderStroke(1.dp, BorderSubtle),
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SegmentTabButton(
                label = "Apps",
                selected = selectedTab == HomeTab.APPS,
                onClick = { onSelectTab(HomeTab.APPS) },
                modifier = Modifier.weight(1f)
            )
            SegmentTabButton(
                label = "Schedules",
                selected = selectedTab == HomeTab.SCHEDULES,
                onClick = { onSelectTab(HomeTab.SCHEDULES) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SegmentTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(7.dp),
        color = if (selected) TextPrimary else Surface2,
        tonalElevation = 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = TableGuardTextStyles.CardTitle,
                color = if (selected) BgTrueBlack else TextSecondary
            )
        }
    }
}

@Composable
private fun AppsTabContent(
    searchQuery: String,
    apps: List<AppRowUi>,
    appsLoader: InstalledAppsLoader,
    onSearchChange: (String) -> Unit,
    onToggleApp: (packageName: String, appName: String, blocked: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            },
            placeholder = {
                Text(
                    text = "Search installed apps",
                    style = TableGuardTextStyles.BodyMuted,
                    color = TextSecondary
                )
            },
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Surface2,
                unfocusedContainerColor = Surface2,
                focusedBorderColor = BorderModal,
                unfocusedBorderColor = BorderSubtle,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                cursorColor = TextPrimary
            )
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(
                items = apps,
                key = { it.packageName }
            ) { app ->
                AppListRow(
                    app = app,
                    appsLoader = appsLoader,
                    onToggle = { targetBlocked ->
                        onToggleApp(app.packageName, app.appName, targetBlocked)
                    }
                )
            }
        }
    }
}

@Composable
private fun AppListRow(
    app: AppRowUi,
    appsLoader: InstalledAppsLoader,
    onToggle: (Boolean) -> Unit
) {
    var iconBitmap by remember(app.packageName) {
        mutableStateOf<Bitmap?>(appsLoader.getCachedIcon(app.packageName))
    }

    LaunchedEffect(app.packageName) {
        if (iconBitmap == null) {
            iconBitmap = appsLoader.loadIcon(app.packageName)
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = Surface1,
        border = BorderStroke(1.dp, BorderSubtle),
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val bitmap = iconBitmap
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = app.appName,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Surface2)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(8.dp))
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = TableGuardTextStyles.CardTitle,
                    color = TextPrimary,
                    maxLines = 1
                )
                if (app.isBlocked) {
                    Text(
                        text = "Blocked during active slots",
                        style = TableGuardTextStyles.BodyMuted,
                        color = TextSecondary
                    )
                }
            }

            MinimalSwitch(
                checked = app.isBlocked,
                onCheckedChange = onToggle
            )
        }
    }
}

@Composable
private fun SchedulesTabContent(
    schedules: List<ScheduleSlotRowUi>,
    onToggleSchedule: (ScheduleSlotEntity, Boolean) -> Unit,
    onEditSchedule: (ScheduleSlotEntity) -> Unit,
    onDeleteSchedule: (ScheduleSlotEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    if (schedules.isEmpty()) {
        Box(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Tap + to add your first study schedule.",
                style = TableGuardTextStyles.BodyMuted,
                color = TextSecondary
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        items(
            items = schedules,
            key = { it.slot.id }
        ) { row ->
            ScheduleCard(
                row = row,
                onToggle = { enabled -> onToggleSchedule(row.slot, enabled) },
                onEdit = { onEditSchedule(row.slot) },
                onDelete = { onDeleteSchedule(row.slot) }
            )
        }
    }
}

@Composable
private fun ScheduleCard(
    row: ScheduleSlotRowUi,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val slot = row.slot
    val timeRange = "${HomeViewModel.formatMinutesOfDay(slot.startMinuteOfDay)} — " +
        HomeViewModel.formatMinutesOfDay(slot.endMinuteOfDay)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Surface1,
        border = BorderStroke(1.dp, if (row.isCurrentlyActive) TextPrimary else BorderSubtle),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = timeRange,
                            style = TableGuardTextStyles.CardTitle,
                            color = if (slot.isEnabled) TextPrimary else TextSecondary
                        )
                        if (row.isCurrentlyActive) {
                            Text(
                                text = "ACTIVE",
                                style = TableGuardTextStyles.MonoBadge,
                                color = StatusCorrect
                            )
                        }
                    }
                    if (slot.label.isNotBlank()) {
                        Text(
                            text = slot.label,
                            style = TableGuardTextStyles.BodyMuted,
                            color = TextSecondary
                        )
                    }
                }

                MinimalSwitch(
                    checked = slot.isEnabled,
                    onCheckedChange = onToggle
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DAY_LABELS.forEachIndexed { index, dayLetter ->
                        val active = (slot.daysBitmask and (1 shl index)) != 0
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) Surface3 else BgTrueBlack)
                                .border(
                                    1.dp,
                                    if (active) BorderModal else BorderSubtle,
                                    RoundedCornerShape(6.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = dayLetter,
                                style = TableGuardTextStyles.MonoBadge,
                                color = if (active) TextPrimary else TextDimmed
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit schedule",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Delete schedule",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleEditorDialog(
    initialSlot: ScheduleSlotEntity?,
    onSave: (ScheduleSlotEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var label by remember(initialSlot) { mutableStateOf(initialSlot?.label ?: "") }
    var daysMask by remember(initialSlot) {
        mutableIntStateOf(initialSlot?.daysBitmask ?: ScheduleEvaluator.WEEKDAYS_MASK)
    }
    var startMin by remember(initialSlot) {
        mutableIntStateOf(initialSlot?.startMinuteOfDay ?: (16 * 60))
    }
    var endMin by remember(initialSlot) {
        mutableIntStateOf(initialSlot?.endMinuteOfDay ?: (19 * 60))
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 460.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = Surface2,
            border = BorderStroke(1.dp, BorderModal),
            tonalElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = if (initialSlot == null) "New Schedule Slot" else "Edit Schedule Slot",
                    style = TableGuardTextStyles.CardTitle,
                    color = TextPrimary
                )

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = "Optional label (e.g., Evening Study)",
                            style = TableGuardTextStyles.BodyMuted,
                            color = TextSecondary
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = BgTrueBlack,
                        unfocusedContainerColor = BgTrueBlack,
                        focusedBorderColor = TextPrimary,
                        unfocusedBorderColor = BorderSubtle,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = TextPrimary
                    )
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Days of Week",
                        style = TableGuardTextStyles.BodyMuted,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DAY_LABELS.forEachIndexed { index, letter ->
                            val bit = 1 shl index
                            val selected = (daysMask and bit) != 0
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) TextPrimary else BgTrueBlack)
                                    .border(
                                        1.dp,
                                        if (selected) TextPrimary else BorderSubtle,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        daysMask = daysMask xor bit
                                        errorText = null
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = letter,
                                    style = TableGuardTextStyles.MonoBadge,
                                    color = if (selected) BgTrueBlack else TextSecondary
                                )
                            }
                        }
                    }
                }

                TimeStepperRow(
                    label = "Start Time",
                    minutesOfDay = startMin,
                    onChange = {
                        startMin = it
                        errorText = null
                    }
                )

                TimeStepperRow(
                    label = "End Time",
                    minutesOfDay = endMin,
                    onChange = {
                        endMin = it
                        errorText = null
                    }
                )

                if (startMin > endMin) {
                    Text(
                        text = "Overnight slot: ends the next morning.",
                        style = TableGuardTextStyles.BodyMuted,
                        color = TextSecondary
                    )
                }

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
                            when {
                                daysMask == 0 -> errorText = "Select at least one day."
                                startMin == endMin -> errorText = "Start and end time must differ."
                                else -> {
                                    onSave(
                                        ScheduleSlotEntity(
                                            id = initialSlot?.id ?: 0L,
                                            label = label.trim(),
                                            daysBitmask = daysMask,
                                            startMinuteOfDay = startMin,
                                            endMinuteOfDay = endMin,
                                            isEnabled = initialSlot?.isEnabled ?: true
                                        )
                                    )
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
                            text = "Save",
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
private fun TimeStepperRow(
    label: String,
    minutesOfDay: Int,
    onChange: (Int) -> Unit
) {
    fun adjust(deltaMinutes: Int) {
        val wrapped = ((minutesOfDay + deltaMinutes) % 1440 + 1440) % 1440
        onChange(wrapped)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = TableGuardTextStyles.BodyMuted,
            color = TextSecondary
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SmallStepButton("-1h") { adjust(-60) }
            SmallStepButton("-15m") { adjust(-15) }
            Text(
                text = HomeViewModel.formatMinutesOfDay(minutesOfDay),
                style = TableGuardTextStyles.CardTitle,
                color = TextPrimary,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            SmallStepButton("+15m") { adjust(15) }
            SmallStepButton("+1h") { adjust(60) }
        }
    }
}

@Composable
private fun SmallStepButton(
    text: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(6.dp),
        color = BgTrueBlack,
        border = BorderStroke(1.dp, BorderSubtle),
        tonalElevation = 0.dp
    ) {
        Text(
            text = text,
            style = TableGuardTextStyles.MonoBadge,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}
