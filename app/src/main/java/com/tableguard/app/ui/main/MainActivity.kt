package com.tableguard.app.ui.main

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tableguard.app.TableGuardApp
import com.tableguard.app.service.GuardDeviceAdminReceiver
import com.tableguard.app.service.GuardForegroundService
import com.tableguard.app.ui.components.OnboardingScreen
import com.tableguard.app.ui.components.PermissionChecker
import com.tableguard.app.ui.components.PermissionStatusSnapshot
import com.tableguard.app.ui.theme.TableGuardTheme
import kotlinx.coroutines.launch

private enum class MainDestination {
    HOME,
    BROTHER_ONLY
}

class MainActivity : ComponentActivity() {

    private lateinit var homeViewModel: HomeViewModel
    private lateinit var brotherOnlyViewModel: BrotherOnlyViewModel
    private lateinit var appsLoader: InstalledAppsLoader

    private var permissionSnapshotState = mutableStateOf(PermissionStatusSnapshot())

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        refreshPermissionStatus()
    }

    private val deviceAdminLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        refreshPermissionStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )

        val repository = (application as TableGuardApp).repository
        appsLoader = InstalledAppsLoader(applicationContext)

        homeViewModel = ViewModelProvider(
            this,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HomeViewModel(repository) as T
                }
            }
        )[HomeViewModel::class.java]

        brotherOnlyViewModel = ViewModelProvider(
            this,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return BrotherOnlyViewModel(repository) as T
                }
            }
        )[BrotherOnlyViewModel::class.java]

        refreshPermissionStatus()

        setContent {
            TableGuardTheme {
                val adminSettings by repository.adminSettings.collectAsStateWithLifecycle()
                val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
                val permissionStatus by permissionSnapshotState
                val scope = rememberCoroutineScope()
                var destination by remember { mutableStateOf(MainDestination.HOME) }

                LaunchedEffect(Unit) {
                    val apps = appsLoader.loadLaunchableApps()
                    homeViewModel.setInstalledApps(apps)
                }

                LaunchedEffect(homeState.navigateToBrotherOnly) {
                    if (homeState.navigateToBrotherOnly) {
                        destination = MainDestination.BROTHER_ONLY
                        homeViewModel.consumeBrotherOnlyNavigation()
                    }
                }

                if (!adminSettings.isPasswordSet) {
                    OnboardingScreen(
                        permissionStatus = permissionStatus,
                        onCreateBrotherPass = { pass ->
                            scope.launch {
                                repository.setBrotherPass(pass)
                                GuardForegroundService.start(this@MainActivity)
                            }
                        },
                        onOpenAccessibility = { PermissionChecker.openAccessibilitySettings(this) },
                        onOpenOverlay = { PermissionChecker.openOverlaySettings(this) },
                        onOpenBattery = { PermissionChecker.openBatteryOptimizationSettings(this) },
                        onRequestMicrophone = {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        onEnableDeviceAdmin = {
                            deviceAdminLauncher.launch(PermissionChecker.buildDeviceAdminIntent(this))
                        }
                    )
                } else {
                    when (destination) {
                        MainDestination.HOME -> {
                            HomeScreen(
                                uiState = homeState,
                                permissionStatus = permissionStatus,
                                appsLoader = appsLoader,
                                onSelectTab = homeViewModel::selectTab,
                                onSearchChange = homeViewModel::updateSearchQuery,
                                onToggleApp = homeViewModel::onToggleAppBlocked,
                                onAddSchedule = homeViewModel::onAddScheduleClicked,
                                onToggleSchedule = homeViewModel::onToggleScheduleEnabled,
                                onEditSchedule = homeViewModel::onEditScheduleClicked,
                                onDeleteSchedule = homeViewModel::onDeleteScheduleClicked,
                                onSaveSchedule = homeViewModel::saveScheduleSlot,
                                onDismissScheduleEditor = homeViewModel::dismissScheduleEditor,
                                onOpenBrotherOnly = homeViewModel::requestOpenBrotherOnly,
                                onVerifyBrotherPass = homeViewModel::verifyBrotherPass,
                                onProtectedAuthorized = homeViewModel::onProtectedActionAuthorized,
                                onDismissProtectedDialog = homeViewModel::dismissProtectedAction,
                                onOpenAccessibility = { PermissionChecker.openAccessibilitySettings(this) },
                                onOpenOverlay = { PermissionChecker.openOverlaySettings(this) },
                                onOpenBattery = { PermissionChecker.openBatteryOptimizationSettings(this) },
                                onRequestMicrophone = {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            )
                        }

                        MainDestination.BROTHER_ONLY -> {
                            BackHandler {
                                destination = MainDestination.HOME
                            }
                            BrotherOnlyScreen(
                                settings = adminSettings,
                                isDeviceAdminActive = permissionStatus.deviceAdminActive,
                                onBack = { destination = MainDestination.HOME },
                                onSelectTableMode = brotherOnlyViewModel::setTableMode,
                                onToggleManualTable = brotherOnlyViewModel::toggleManualTable,
                                onIncrementRandomCount = brotherOnlyViewModel::incrementRandomTableCount,
                                onDecrementRandomCount = brotherOnlyViewModel::decrementRandomTableCount,
                                onToggleTimeLimit = brotherOnlyViewModel::setTimeLimitEnabled,
                                onSelectTimeLimitSeconds = brotherOnlyViewModel::setTimeLimitSeconds,
                                onSelectUnblockDurationMinutes = brotherOnlyViewModel::setUnblockDurationMinutes,
                                onToggleSettingsGuard = brotherOnlyViewModel::setSettingsGuardEnabled,
                                onToggleDeviceAdmin = { enable ->
                                    if (enable) {
                                        deviceAdminLauncher.launch(
                                            PermissionChecker.buildDeviceAdminIntent(this)
                                        )
                                    } else {
                                        val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE)
                                            as? DevicePolicyManager
                                        dpm?.removeActiveAdmin(
                                            GuardDeviceAdminReceiver.componentName(this)
                                        )
                                        refreshPermissionStatus()
                                    }
                                },
                                onChangeBrotherPass = brotherOnlyViewModel::changeBrotherPass
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionStatus()
        homeViewModel.refreshClock()
        val repo = (application as TableGuardApp).repository
        if (repo.adminSettings.value.isPasswordSet && permissionSnapshotState.value.accessibilityEnabled) {
            GuardForegroundService.start(this)
        }
    }

    private fun refreshPermissionStatus() {
        permissionSnapshotState.value = PermissionChecker.readSnapshot(this)
    }
}
