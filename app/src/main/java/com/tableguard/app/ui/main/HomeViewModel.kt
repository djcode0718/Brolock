package com.tableguard.app.ui.main

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tableguard.app.data.db.ScheduleSlotEntity
import com.tableguard.app.data.repository.GuardRepository
import com.tableguard.app.domain.ScheduleEvaluator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class HomeTab {
    APPS,
    SCHEDULES
}

@Immutable
data class AppRowUi(
    val packageName: String,
    val appName: String,
    val isBlocked: Boolean
)

@Immutable
data class ScheduleSlotRowUi(
    val slot: ScheduleSlotEntity,
    val isCurrentlyActive: Boolean
)

sealed interface ProtectedAction {
    data object OpenBrotherOnly : ProtectedAction
    data class UnblockApp(val packageName: String, val appName: String) : ProtectedAction
    data class DisableActiveSlot(val slot: ScheduleSlotEntity) : ProtectedAction
    data class EditActiveSlot(val slot: ScheduleSlotEntity) : ProtectedAction
    data class DeleteActiveSlot(val slot: ScheduleSlotEntity) : ProtectedAction
}

@Immutable
data class HomeUiState(
    val selectedTab: HomeTab = HomeTab.APPS,
    val searchQuery: String = "",
    val apps: List<AppRowUi> = emptyList(),
    val schedules: List<ScheduleSlotRowUi> = emptyList(),
    val isAnySlotActive: Boolean = false,
    val activeSlotHeadline: String? = null,
    val nextSlotHeadline: String? = null,
    val pendingProtectedAction: ProtectedAction? = null,
    val editingSlot: ScheduleSlotEntity? = null,
    val isCreatingNewSlot: Boolean = false,
    val navigateToBrotherOnly: Boolean = false
)

class HomeViewModel(
    private val repository: GuardRepository,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    startTicker: Boolean = true
) : ViewModel() {

    private val installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val selectedTab = MutableStateFlow(HomeTab.APPS)
    private val searchQuery = MutableStateFlow("")
    private val tickEpochMs = MutableStateFlow(clockMs())

    private val pendingProtectedAction = MutableStateFlow<ProtectedAction?>(null)
    private val editingSlot = MutableStateFlow<ScheduleSlotEntity?>(null)
    private val isCreatingNewSlot = MutableStateFlow(false)
    private val navigateToBrotherOnly = MutableStateFlow(false)

    private val baseDataFlow = combine(
        installedApps,
        repository.blockedPackages,
        repository.scheduleSlots,
        tickEpochMs
    ) { installed, blockedPkgs, slots, nowMs ->
        BaseSnapshot(
            installed = installed,
            blockedPkgs = blockedPkgs,
            slots = slots,
            nowMs = nowMs
        )
    }

    private val dialogStateFlow = combine(
        pendingProtectedAction,
        editingSlot,
        isCreatingNewSlot,
        navigateToBrotherOnly
    ) { pending, editing, creating, navBrother ->
        DialogSnapshot(
            pending = pending,
            editing = editing,
            creating = creating,
            navBrother = navBrother
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        baseDataFlow,
        selectedTab,
        searchQuery,
        dialogStateFlow
    ) { base, tab, query, dialogs ->
        val nowLocal = Instant.ofEpochMilli(base.nowMs).atZone(zoneId).toLocalDateTime()
        val activeSlotInfo = ScheduleEvaluator.getActiveSlot(base.slots, nowLocal, zoneId)
        val nextSlotInfo = if (activeSlotInfo == null) {
            ScheduleEvaluator.getNextUpcomingSlot(base.slots, nowLocal, zoneId)
        } else {
            null
        }

        val trimmedQuery = query.trim().lowercase()
        val appRows = base.installed
            .asSequence()
            .filter { app ->
                trimmedQuery.isEmpty() ||
                    app.appName.lowercase().contains(trimmedQuery) ||
                    app.packageName.lowercase().contains(trimmedQuery)
            }
            .map { app ->
                AppRowUi(
                    packageName = app.packageName,
                    appName = app.appName,
                    isBlocked = app.packageName in base.blockedPkgs
                )
            }
            .sortedWith(compareByDescending<AppRowUi> { it.isBlocked }.thenBy { it.appName.lowercase() })
            .toList()

        val scheduleRows = base.slots.map { slot ->
            ScheduleSlotRowUi(
                slot = slot,
                isCurrentlyActive = ScheduleEvaluator.isSlotActive(slot, nowLocal)
            )
        }

        val activeHeadline = activeSlotInfo?.let { info ->
            val endTime = Instant.ofEpochMilli(info.slotEndEpochMs)
                .atZone(zoneId)
                .toLocalDateTime()
                .format(TIME_FORMATTER)
            val name = info.slot.label.ifBlank { "Scheduled Lock" }
            "$name • Ends at $endTime"
        }

        val nextHeadline = nextSlotInfo?.let { info ->
            val startLocal = Instant.ofEpochMilli(info.startEpochMs)
                .atZone(zoneId)
                .toLocalDateTime()
            val name = info.slot.label.ifBlank { "Scheduled Lock" }
            "Next: $name • ${startLocal.format(NEXT_SLOT_FORMATTER)}"
        }

        HomeUiState(
            selectedTab = tab,
            searchQuery = query,
            apps = appRows,
            schedules = scheduleRows,
            isAnySlotActive = activeSlotInfo != null,
            activeSlotHeadline = activeHeadline,
            nextSlotHeadline = nextHeadline,
            pendingProtectedAction = dialogs.pending,
            editingSlot = dialogs.editing,
            isCreatingNewSlot = dialogs.creating,
            navigateToBrotherOnly = dialogs.navBrother
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState()
    )

    init {
        if (startTicker) {
            viewModelScope.launch {
                while (isActive) {
                    delay(15_000L)
                    tickEpochMs.value = clockMs()
                }
            }
        }
    }

    fun refreshClock() {
        tickEpochMs.value = clockMs()
    }

    fun setInstalledApps(apps: List<InstalledAppInfo>) {
        installedApps.value = apps
    }

    fun selectTab(tab: HomeTab) {
        selectedTab.value = tab
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun requestOpenBrotherOnly() {
        pendingProtectedAction.value = ProtectedAction.OpenBrotherOnly
    }

    fun consumeBrotherOnlyNavigation() {
        navigateToBrotherOnly.value = false
    }

    fun onToggleAppBlocked(packageName: String, appName: String, targetBlocked: Boolean) {
        if (targetBlocked) {
            // Toggling an app ON is always allowed immediately.
            viewModelScope.launch {
                repository.setAppBlocked(packageName, appName, true)
            }
        } else {
            // Toggling an app OFF during an active schedule slot requires Brother Pass.
            if (isAnyScheduleActiveNow()) {
                pendingProtectedAction.value = ProtectedAction.UnblockApp(packageName, appName)
            } else {
                viewModelScope.launch {
                    repository.setAppBlocked(packageName, appName, false)
                }
            }
        }
    }

    fun onAddScheduleClicked() {
        editingSlot.value = null
        isCreatingNewSlot.value = true
    }

    fun onToggleScheduleEnabled(slot: ScheduleSlotEntity, targetEnabled: Boolean) {
        if (targetEnabled) {
            // Turning a schedule ON is always allowed immediately.
            viewModelScope.launch {
                repository.setScheduleEnabled(slot.id, true)
                refreshClock()
            }
        } else {
            // Disabling an actively running schedule requires Brother Pass.
            if (isSlotActiveNow(slot)) {
                pendingProtectedAction.value = ProtectedAction.DisableActiveSlot(slot)
            } else {
                viewModelScope.launch {
                    repository.setScheduleEnabled(slot.id, false)
                    refreshClock()
                }
            }
        }
    }

    fun onEditScheduleClicked(slot: ScheduleSlotEntity) {
        if (isSlotActiveNow(slot)) {
            pendingProtectedAction.value = ProtectedAction.EditActiveSlot(slot)
        } else {
            isCreatingNewSlot.value = false
            editingSlot.value = slot
        }
    }

    fun onDeleteScheduleClicked(slot: ScheduleSlotEntity) {
        if (isSlotActiveNow(slot)) {
            pendingProtectedAction.value = ProtectedAction.DeleteActiveSlot(slot)
        } else {
            viewModelScope.launch {
                repository.deleteScheduleSlot(slot.id)
                refreshClock()
            }
        }
    }

    fun saveScheduleSlot(slot: ScheduleSlotEntity) {
        viewModelScope.launch {
            repository.saveScheduleSlot(slot)
            editingSlot.value = null
            isCreatingNewSlot.value = false
            refreshClock()
        }
    }

    fun dismissScheduleEditor() {
        editingSlot.value = null
        isCreatingNewSlot.value = false
    }

    fun verifyBrotherPass(candidate: String): Boolean = repository.verifyBrotherPass(candidate)

    fun onProtectedActionAuthorized() {
        val action = pendingProtectedAction.value ?: return
        pendingProtectedAction.value = null

        when (action) {
            ProtectedAction.OpenBrotherOnly -> {
                navigateToBrotherOnly.value = true
            }
            is ProtectedAction.UnblockApp -> {
                viewModelScope.launch {
                    repository.setAppBlocked(action.packageName, action.appName, false)
                }
            }
            is ProtectedAction.DisableActiveSlot -> {
                viewModelScope.launch {
                    repository.setScheduleEnabled(action.slot.id, false)
                    refreshClock()
                }
            }
            is ProtectedAction.EditActiveSlot -> {
                isCreatingNewSlot.value = false
                editingSlot.value = action.slot
            }
            is ProtectedAction.DeleteActiveSlot -> {
                viewModelScope.launch {
                    repository.deleteScheduleSlot(action.slot.id)
                    refreshClock()
                }
            }
        }
    }

    fun dismissProtectedAction() {
        pendingProtectedAction.value = null
    }

    private fun isAnyScheduleActiveNow(): Boolean {
        val now = currentLocalDateTime()
        return ScheduleEvaluator.getActiveSlot(repository.scheduleSlots.value, now, zoneId) != null
    }

    private fun isSlotActiveNow(slot: ScheduleSlotEntity): Boolean {
        return ScheduleEvaluator.isSlotActive(slot, currentLocalDateTime())
    }

    private fun currentLocalDateTime(): LocalDateTime =
        Instant.ofEpochMilli(clockMs()).atZone(zoneId).toLocalDateTime()

    private data class BaseSnapshot(
        val installed: List<InstalledAppInfo>,
        val blockedPkgs: Set<String>,
        val slots: List<ScheduleSlotEntity>,
        val nowMs: Long
    )

    private data class DialogSnapshot(
        val pending: ProtectedAction?,
        val editing: ScheduleSlotEntity?,
        val creating: Boolean,
        val navBrother: Boolean
    )

    companion object {
        private val TIME_FORMATTER = DateTimeFormatter.ofPattern("hh:mm a", Locale.US)
        private val NEXT_SLOT_FORMATTER = DateTimeFormatter.ofPattern("EEE hh:mm a", Locale.US)

        fun formatMinutesOfDay(minutesOfDay: Int): String {
            val safe = minutesOfDay.coerceIn(0, 1439)
            val hour24 = safe / 60
            val minute = safe % 60
            val amPm = if (hour24 < 12) "AM" else "PM"
            val hour12 = when {
                hour24 == 0 -> 12
                hour24 > 12 -> hour24 - 12
                else -> hour24
            }
            return String.format(Locale.US, "%02d:%02d %s", hour12, minute, amPm)
        }
    }
}
