package com.tableguard.app.ui.overlay

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tableguard.app.TableGuardApp
import com.tableguard.app.data.repository.GuardRepository
import com.tableguard.app.domain.ChallengeUiState
import com.tableguard.app.ui.components.BrotherPassDialog
import com.tableguard.app.ui.main.InstalledAppsLoader
import com.tableguard.app.ui.theme.BgTrueBlack
import com.tableguard.app.ui.theme.BorderSubtle
import com.tableguard.app.ui.theme.StatusIncorrect
import com.tableguard.app.ui.theme.StatusWarning
import com.tableguard.app.ui.theme.Surface1
import com.tableguard.app.ui.theme.Surface2
import com.tableguard.app.ui.theme.Surface3
import com.tableguard.app.ui.theme.TableGuardTextStyles
import com.tableguard.app.ui.theme.TextPrimary
import com.tableguard.app.ui.theme.TextSecondary
import kotlinx.coroutines.launch

/**
 * Full-screen true-black intercept overlay supporting:
 * 1. [MODE_APP_LOCK]: Voice-verified fill-in-the-blanks multiplication table challenge.
 * 2. [MODE_TAMPER_GUARD]: Brother Pass gate protecting Settings / Accessibility / App Info.
 */
class LockOverlayActivity : ComponentActivity() {

    private var overlayMode: String = MODE_APP_LOCK
    private var targetPackage: String = ""
    private var slotEndEpochMs: Long = 0L

    private var challengeViewModel: ChallengeViewModel? = null
    private lateinit var appsLoader: InstalledAppsLoader

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )

        appsLoader = InstalledAppsLoader(applicationContext)
        parseIntentExtras(intent)
        bindContent()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val previousMode = overlayMode
        val previousPkg = targetPackage
        parseIntentExtras(intent)
        if (overlayMode != previousMode || targetPackage != previousPkg) {
            challengeViewModel?.pauseSession()
            challengeViewModel = null
            bindContent()
        }
    }

    override fun onResume() {
        super.onResume()
        if (overlayMode == MODE_APP_LOCK) {
            challengeViewModel?.startSession()
        }
    }

    override fun onPause() {
        challengeViewModel?.pauseSession()
        super.onPause()
    }

    private fun parseIntentExtras(intent: Intent?) {
        overlayMode = intent?.getStringExtra(EXTRA_MODE) ?: MODE_APP_LOCK
        targetPackage = intent?.getStringExtra(EXTRA_TARGET_PACKAGE).orEmpty()
        slotEndEpochMs = intent?.getLongExtra(EXTRA_SLOT_END_MS, 0L) ?: 0L
    }

    private fun bindContent() {
        val repository = (application as TableGuardApp).repository

        if (overlayMode == MODE_TAMPER_GUARD) {
            setContent {
                TableGuardThemeWrapper {
                    TamperGuardScreen(
                        repository = repository,
                        onUnlocked = { finish() },
                        onGoHome = { navigateToHomeLauncher() }
                    )
                }
            }
            return
        }

        val vmKey = "challenge_${targetPackage}_$slotEndEpochMs"
        val viewModel = ViewModelProvider(
            this,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ChallengeViewModel(
                        repository = repository,
                        speechController = AndroidSpeechRecognizerController(applicationContext),
                        targetPackage = targetPackage,
                        slotEndEpochMs = slotEndEpochMs
                    ) as T
                }
            }
        )[vmKey, ChallengeViewModel::class.java]
        challengeViewModel = viewModel

        val appName = appsLoader.resolveAppName(targetPackage)

        setContent {
            TableGuardThemeWrapper {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val micError by viewModel.micErrorMessage.collectAsStateWithLifecycle()
                val unlockDone by viewModel.unlockCompleted.collectAsStateWithLifecycle()
                var appIcon by remember(targetPackage) {
                    mutableStateOf<Bitmap?>(appsLoader.getCachedIcon(targetPackage))
                }
                var showBrotherPass by remember { mutableStateOf(false) }

                LaunchedEffect(targetPackage) {
                    if (appIcon == null && targetPackage.isNotEmpty()) {
                        appIcon = appsLoader.loadIcon(targetPackage)
                    }
                }

                LaunchedEffect(unlockDone) {
                    if (unlockDone) {
                        finish()
                    }
                }

                // Intercept Back so sister cannot dismiss overlay into the blocked app.
                BackHandler(enabled = true) {
                    // Intentionally consumed; pressing Home exits cleanly to launcher.
                }

                AppLockOverlayContent(
                    appName = appName,
                    appIcon = appIcon,
                    state = state,
                    totalTimeLimitSeconds = viewModel.totalTimeLimitSeconds,
                    micError = micError,
                    onReset = { viewModel.resetCurrentTable() },
                    onRetryMic = { viewModel.retryMicrophone() },
                    onOpenBrotherPass = {
                        viewModel.pauseSession()
                        showBrotherPass = true
                    }
                )

                if (showBrotherPass) {
                    var bypassDurationMinutes by remember {
                        mutableStateOf(
                            repository.adminSettings.value.unblockDurationMinutes
                                .let { if (it == 30) 30 else 0 }
                        )
                    }
                    BrotherPassDialog(
                        title = "Brother Pass Bypass",
                        subtitle = "Enter Brother Pass to unlock $appName immediately.",
                        confirmLabel = "Unlock",
                        onVerify = viewModel::verifyBrotherPass,
                        onSuccess = {
                            showBrotherPass = false
                            viewModel.bypassWithBrotherPass(
                                durationMinutesOverride = bypassDurationMinutes
                            )
                        },
                        onDismiss = {
                            showBrotherPass = false
                            viewModel.startSession()
                        },
                        extraContent = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                BypassDurationChip(
                                    label = "Until slot ends",
                                    selected = bypassDurationMinutes == 0,
                                    onClick = { bypassDurationMinutes = 0 },
                                    modifier = Modifier.weight(1f)
                                )
                                BypassDurationChip(
                                    label = "30 mins",
                                    selected = bypassDurationMinutes == 30,
                                    onClick = { bypassDurationMinutes = 30 },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    )
                }
            }
        }
    }

    private fun navigateToHomeLauncher() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(homeIntent)
        finish()
    }

    companion object {
        const val EXTRA_MODE = "extra_overlay_mode"
        const val EXTRA_TARGET_PACKAGE = "extra_target_package"
        const val EXTRA_SLOT_END_MS = "extra_slot_end_ms"

        const val MODE_APP_LOCK = "APP_LOCK"
        const val MODE_TAMPER_GUARD = "TAMPER_GUARD"
    }
}

@Composable
private fun TableGuardThemeWrapper(content: @Composable () -> Unit) {
    com.tableguard.app.ui.theme.TableGuardTheme(content = content)
}

@Composable
private fun BypassDurationChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = if (selected) TextPrimary else BgTrueBlack,
        border = BorderStroke(1.dp, if (selected) TextPrimary else BorderSubtle),
        tonalElevation = 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = TableGuardTextStyles.MonoBadge,
                color = if (selected) BgTrueBlack else TextSecondary
            )
        }
    }
}

@Composable
private fun AppLockOverlayContent(
    appName: String,
    appIcon: Bitmap?,
    state: ChallengeUiState,
    totalTimeLimitSeconds: Int?,
    micError: String?,
    onReset: () -> Unit,
    onRetryMic: () -> Unit,
    onOpenBrotherPass: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgTrueBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (appIcon != null) {
                        Image(
                            bitmap = appIcon.asImageBitmap(),
                            contentDescription = appName,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Surface2),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Column {
                        Text(
                            text = "$appName is locked",
                            style = TableGuardTextStyles.CardTitle,
                            color = TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "Table of ${state.currentTable}",
                            style = TableGuardTextStyles.BodyMuted,
                            color = TextSecondary
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.isRetryPass) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Surface2,
                            border = BorderStroke(1.dp, StatusWarning),
                            tonalElevation = 0.dp
                        ) {
                            Text(
                                text = "RETRY MISSED ROWS (${state.remainingMissedCount} LEFT)",
                                style = TableGuardTextStyles.MonoBadge,
                                color = StatusWarning,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Surface2,
                        border = BorderStroke(1.dp, BorderSubtle),
                        tonalElevation = 0.dp
                    ) {
                        Text(
                            text = "TABLE ${state.currentTableIndex + 1} OF ${state.tableQueue.size}",
                            style = TableGuardTextStyles.MonoBadge,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Optional countdown progress bar
            val remaining = state.remainingSeconds
            if (totalTimeLimitSeconds != null && remaining != null) {
                val fraction = (remaining.toFloat() / totalTimeLimitSeconds.toFloat()).coerceIn(0f, 1f)
                val barColor = if (remaining <= 10) StatusWarning else TextPrimary
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Surface3)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(4.dp)
                                .background(barColor)
                        )
                    }
                    Text(
                        text = "${remaining}s",
                        style = TableGuardTextStyles.MonoBadge,
                        color = barColor
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = BorderSubtle)

            // Zero-scroll 10-row adaptive multiplication grid
            TableGridView(
                tableNumber = state.currentTable,
                rows = state.rows,
                isListening = state.isListening,
                modifier = Modifier.weight(1f)
            )

            HorizontalDivider(thickness = 1.dp, color = BorderSubtle)

            // Footer: Live transcript + Reset + Brother Pass
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (micError != null) {
                        Text(
                            text = "$micError Tap to retry.",
                            style = TableGuardTextStyles.BodyMuted,
                            color = StatusIncorrect,
                            modifier = Modifier.clickable(onClick = onRetryMic)
                        )
                    } else {
                        val preview = if (state.liveTranscript.isBlank()) {
                            "Speak only the answer for the highlighted row"
                        } else {
                            "Heard: \"${state.liveTranscript}\""
                        }
                        Text(
                            text = preview,
                            style = TableGuardTextStyles.BodyMuted,
                            color = TextSecondary,
                            maxLines = 1
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier.clickable(onClick = onReset),
                        shape = RoundedCornerShape(8.dp),
                        color = Surface2,
                        border = BorderStroke(1.dp, BorderSubtle),
                        tonalElevation = 0.dp
                    ) {
                        Text(
                            text = "Reset",
                            style = TableGuardTextStyles.MonoBadge,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }

                    Surface(
                        modifier = Modifier.clickable(onClick = onOpenBrotherPass),
                        shape = RoundedCornerShape(8.dp),
                        color = Surface3,
                        border = BorderStroke(1.dp, BorderSubtle),
                        tonalElevation = 0.dp
                    ) {
                        Text(
                            text = "Brother Pass",
                            style = TableGuardTextStyles.MonoBadge,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TamperGuardScreen(
    repository: GuardRepository,
    onUnlocked: () -> Unit,
    onGoHome: () -> Unit
) {
    var showDialog by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    BackHandler(enabled = true) {
        onGoHome()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgTrueBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = Surface1,
            border = BorderStroke(1.dp, BorderSubtle),
            tonalElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = "Settings Protection Active",
                    style = TableGuardTextStyles.ScreenTitle,
                    color = TextPrimary
                )
                Text(
                    text = "Brother Pass is required to access TableGuard settings or Accessibility.",
                    style = TableGuardTextStyles.BodyMuted,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = { showDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TextPrimary,
                        contentColor = BgTrueBlack
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
                ) {
                    Text(
                        text = "Enter Brother Pass",
                        style = TableGuardTextStyles.CardTitle,
                        color = BgTrueBlack
                    )
                }
                TextButton(onClick = onGoHome) {
                    Text(
                        text = "Return to Home",
                        style = TableGuardTextStyles.BodyMuted,
                        color = TextSecondary
                    )
                }
            }
        }
    }

    if (showDialog) {
        BrotherPassDialog(
            title = "Settings Guard",
            subtitle = "Enter Brother Pass for a 2-minute Settings grace window.",
            confirmLabel = "Unlock Settings",
            onVerify = repository::verifyBrotherPass,
            onSuccess = {
                showDialog = false
                scope.launch {
                    repository.grantTamperBypass()
                    onUnlocked()
                }
            },
            onDismiss = {
                showDialog = false
                onGoHome()
            }
        )
    }
}
