package com.example.viewmodel

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundAndSpeechEngine
import com.example.data.DailyLogEntity
import com.example.data.DayStatus
import com.example.data.NeuroResetRepository
import com.example.data.NeuroscienceConstants
import com.example.data.RootCausePatchInfo
import com.example.data.UserPreferencesState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AppTab {
    HOME,
    NIGHT_PROTOCOL,
    RESET,
    LOG_SETTINGS
}

data class DayCellModel(
    val dayNumber: Int, // 1..21
    val status: DayStatus,
    val log: DailyLogEntity? = null
)

data class PhaseInfo(
    val phaseNumber: Int, // 1, 2, or 3
    val title: String,
    val focusSubtitle: String,
    val extinctionBadge: String? = null
)

data class DashboardUiState(
    val currentDay: Int = 1,
    val cleanNightCount: Int = 0,
    val slipCount: Int = 0,
    val oldPathwayTrafficPercent: Int = 92,
    val newCalmPathwayPercent: Int = 8,
    val phaseInfo: PhaseInfo = getPhaseInfoForDay(1),
    val daysGrid: List<DayCellModel> = (1..21).map { DayCellModel(it, DayStatus.UPCOMING) },
    val allLogs: List<DailyLogEntity> = emptyList(),
    val mostFrequentTrigger: String? = null,
    val triggerCounts: Map<String, Int> = emptyMap(),
    val activeDynamicPatches: List<RootCausePatchInfo> = emptyList(),
    val prefs: UserPreferencesState = UserPreferencesState()
)

fun getPhaseInfoForDay(day: Int): PhaseInfo {
    return when (day) {
        in 1..7 -> PhaseInfo(
            phaseNumber = 1,
            title = "Phase 1 (Days 1–7): Autopilot Todna",
            focusSubtitle = "Focus: Zero-miss physical friction & 2-Minute Sit-Up Rule.",
            extinctionBadge = null
        )
        in 8..14 -> PhaseInfo(
            phaseNumber = 2,
            title = "Phase 2 (Days 8–14): Extinction Burst Shield",
            focusSubtitle = "Focus: Holding the line while the old neural loop fires its last spike.",
            extinctionBadge = "Tez urge aana normal hai — yeh purane synapse ke kamzor padne ka saboot hai."
        )
        else -> PhaseInfo(
            phaseNumber = 3,
            title = "Phase 3 (Days 15–21): Naya Pathway Lock",
            focusSubtitle = "Focus: Reinforcing calm deep sleep & synaptic pruning.",
            extinctionBadge = null
        )
    }
}

class NeuroResetViewModel(
    private val repository: NeuroResetRepository,
    val soundEngine: SoundAndSpeechEngine
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _selectedDayForLog = MutableStateFlow<Int?>(null)
    val selectedDayForLog: StateFlow<Int?> = _selectedDayForLog.asStateFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    // Rehearsal Player States
    private val _isRehearsalPlaying = MutableStateFlow(false)
    val isRehearsalPlaying: StateFlow<Boolean> = _isRehearsalPlaying.asStateFlow()

    private val _isPreviewPlaying = MutableStateFlow(false)
    val isPreviewPlaying: StateFlow<Boolean> = _isPreviewPlaying.asStateFlow()

    private val _currentRehearsalParagraph = MutableStateFlow(0)
    val currentRehearsalParagraph: StateFlow<Int> = _currentRehearsalParagraph.asStateFlow()

    private val _rehearsalProgress = MutableStateFlow(0f)
    val rehearsalProgress: StateFlow<Float> = _rehearsalProgress.asStateFlow()

    private val _isDimScreenMode = MutableStateFlow(false)
    val isDimScreenMode: StateFlow<Boolean> = _isDimScreenMode.asStateFlow()

    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()

    val uiState: StateFlow<DashboardUiState> = combine(
        repository.allLogs,
        repository.prefsState
    ) { logs, prefs ->
        val logsByDay = logs.associateBy { it.dayNumber }
        val cleanCount = logs.count { it.status == DayStatus.CLEAN_NIGHT.name }
        val slipCount = logs.count { it.status == DayStatus.SYSTEM_PATCH_SLIP.name }

        // Current day is the next unlogged day (or max logged day + 1, clamped 1..21)
        val maxLoggedDay = logs.maxOfOrNull { it.dayNumber } ?: 0
        val currentDay = (maxLoggedDay + 1).coerceIn(1, 21)

        // Calculate Old Pathway Traffic & New Calm Pathway percentages
        // Each clean night prunes old pathway by ~4.2%, while slips keep progress non-zero (Zero-Guilt rule)
        val rawProgress = ((cleanCount * 100f) / 21f).toInt().coerceIn(5, 100)
        val newCalmPercent = if (cleanCount == 0 && slipCount == 0) 8 else rawProgress
        val oldTrafficPercent = (100 - newCalmPercent).coerceIn(0, 95)

        val grid = (1..21).map { dayNum ->
            val entity = logsByDay[dayNum]
            val status = when (entity?.status) {
                DayStatus.CLEAN_NIGHT.name -> DayStatus.CLEAN_NIGHT
                DayStatus.SYSTEM_PATCH_SLIP.name -> DayStatus.SYSTEM_PATCH_SLIP
                else -> DayStatus.UPCOMING
            }
            DayCellModel(dayNumber = dayNum, status = status, log = entity)
        }

        // Compute root cause trigger frequencies
        val tagCounts = mutableMapOf<String, Int>()
        logs.forEach { log ->
            if (log.rootCauseTagsCsv.isNotBlank()) {
                log.rootCauseTagsCsv.split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .forEach { tag ->
                        tagCounts[tag] = (tagCounts[tag] ?: 0) + 1
                    }
            }
        }
        val mostFrequent = tagCounts.maxByOrNull { it.value }?.key

        // Dynamic Patch Feature: inspect the latest slip log's root cause tags (or most recent log if it was a slip)
        val latestSlipLog = logs
            .filter { it.status == DayStatus.SYSTEM_PATCH_SLIP.name && it.rootCauseTagsCsv.isNotBlank() }
            .maxByOrNull { it.timestamp }

        val activePatches = latestSlipLog?.rootCauseTagsCsv
            ?.split(",")
            ?.map { it.trim() }
            ?.mapNotNull { NeuroscienceConstants.PATCH_MAP[it] }
            ?: emptyList()

        DashboardUiState(
            currentDay = currentDay,
            cleanNightCount = cleanCount,
            slipCount = slipCount,
            oldPathwayTrafficPercent = oldTrafficPercent,
            newCalmPathwayPercent = newCalmPercent,
            phaseInfo = getPhaseInfoForDay(currentDay),
            daysGrid = grid,
            allLogs = logs.sortedByDescending { it.dayNumber },
            mostFrequentTrigger = mostFrequent,
            triggerCounts = tagCounts,
            activeDynamicPatches = activePatches,
            prefs = prefs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState()
    )

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun selectDayForQuickEdit(dayNumber: Int) {
        _selectedDayForLog.value = dayNumber
    }

    fun clearSelectedDayForLog() {
        _selectedDayForLog.value = null
    }

    fun unlockWithPin(enteredPin: String): Boolean {
        val savedPin = uiState.value.prefs.pinCode
        return if (savedPin.isEmpty() || enteredPin == savedPin) {
            _isUnlocked.value = true
            true
        } else {
            soundEngine.triggerGentleHaptic(140L, uiState.value.prefs.vibrationEnabled)
            false
        }
    }

    fun logCleanNight(targetDay: Int? = null) {
        val dayToLog = (targetDay ?: _selectedDayForLog.value ?: uiState.value.currentDay).coerceIn(1, 21)
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
        viewModelScope.launch {
            repository.upsertDailyLog(
                DailyLogEntity(
                    dayNumber = dayToLog,
                    status = DayStatus.CLEAN_NIGHT.name,
                    dateString = dateStr,
                    rootCauseTagsCsv = ""
                )
            )
            _selectedDayForLog.value = null
            soundEngine.playSoftChime(528.0, 700, uiState.value.prefs.soundEnabled)
            soundEngine.triggerGentleHaptic(60L, uiState.value.prefs.vibrationEnabled)
            showBanner("Day $dayToLog logged: Clean Night — Synapse Weakened!")
        }
    }

    fun logSlipWithPatches(selectedTags: Set<String>, targetDay: Int? = null) {
        val dayToLog = (targetDay ?: _selectedDayForLog.value ?: uiState.value.currentDay).coerceIn(1, 21)
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
        val tagsCsv = if (selectedTags.isEmpty()) "Late Mobile Use" else selectedTags.joinToString(",")
        viewModelScope.launch {
            repository.upsertDailyLog(
                DailyLogEntity(
                    dayNumber = dayToLog,
                    status = DayStatus.SYSTEM_PATCH_SLIP.name,
                    dateString = dateStr,
                    rootCauseTagsCsv = tagsCsv
                )
            )
            _selectedDayForLog.value = null
            soundEngine.playSoftChime(396.0, 650, uiState.value.prefs.soundEnabled)
            soundEngine.triggerGentleHaptic(80L, uiState.value.prefs.vibrationEnabled)
            showBanner("Day $dayToLog System Patch saved — Tonight's Night Protocol checklist updated.")
        }
    }

    fun clearDayLog(dayNumber: Int) {
        viewModelScope.launch {
            repository.deleteLogForDay(dayNumber)
            _selectedDayForLog.value = null
            showBanner("Day $dayNumber reset to Upcoming.")
        }
    }

    fun updateBedtime(hour: Int, minute: Int) {
        repository.updateBedtime(hour, minute)
        showBanner("Target Bedtime updated to ${formatTime(hour, minute)}")
    }

    fun toggleChecklistItem(index: Int) {
        repository.toggleChecklistItem(index)
        soundEngine.triggerGentleHaptic(45L, uiState.value.prefs.vibrationEnabled)
    }

    fun toggleDynamicPatchChecked() {
        repository.toggleDynamicPatchChecked()
        soundEngine.triggerGentleHaptic(55L, uiState.value.prefs.vibrationEnabled)
    }

    fun resetTonightChecklist() {
        repository.resetTonightChecklist()
        showBanner("Tonight's checklist reset.")
    }

    val hindiTtsState = soundEngine.hindiTtsState
    private var activeUiPlaybackToken = 0L

    fun toggleRehearsalPlayback() {
        if (_isRehearsalPlaying.value) {
            stopRehearsalPlayback()
        } else {
            startRehearsalPlayback()
        }
    }

    fun startRehearsalPlayback(enableDimMode: Boolean = false) {
        val token = ++activeUiPlaybackToken
        _isPreviewPlaying.value = false
        if (enableDimMode) {
            _isDimScreenMode.value = true
        }
        _isRehearsalPlaying.value = true
        _currentRehearsalParagraph.value = 0
        _rehearsalProgress.value = 0f

        soundEngine.startGuidedRehearsal(
            paragraphs = NeuroscienceConstants.REHEARSAL_PARAGRAPHS,
            soundEnabled = uiState.value.prefs.soundEnabled,
            onParagraphChange = { index ->
                if (activeUiPlaybackToken == token) {
                    _currentRehearsalParagraph.value = index
                }
            },
            onProgressUpdate = { progress ->
                if (activeUiPlaybackToken == token) {
                    _rehearsalProgress.value = progress
                }
            },
            onNotice = { noticeMessage ->
                if (activeUiPlaybackToken == token) {
                    // Informational notice must NOT set _isRehearsalPlaying to false
                    showBanner(noticeMessage)
                }
            },
            onError = { errorMessage ->
                if (activeUiPlaybackToken == token) {
                    _isRehearsalPlaying.value = false
                    _currentRehearsalParagraph.value = 0
                    _rehearsalProgress.value = 0f
                    showBanner(errorMessage)
                }
            },
            onCancelled = {
                if (activeUiPlaybackToken == token) {
                    _isRehearsalPlaying.value = false
                    _currentRehearsalParagraph.value = 0
                    _rehearsalProgress.value = 0f
                }
            },
            onComplete = {
                if (activeUiPlaybackToken == token) {
                    _isRehearsalPlaying.value = false
                    _rehearsalProgress.value = 1f
                }
            }
        )
    }

    fun stopRehearsalPlayback() {
        ++activeUiPlaybackToken
        soundEngine.stopGuidedRehearsal()
        _isRehearsalPlaying.value = false
        _isPreviewPlaying.value = false
        _currentRehearsalParagraph.value = 0
        _rehearsalProgress.value = 0f
    }

    fun testHindiVoicePreview() {
        if (_isPreviewPlaying.value) {
            stopRehearsalPlayback()
            showBanner("Hindi voice preview stopped.")
            return
        }
        val token = ++activeUiPlaybackToken
        _isRehearsalPlaying.value = false
        _currentRehearsalParagraph.value = 0
        _rehearsalProgress.value = 0f
        _isPreviewPlaying.value = true

        soundEngine.playHindiVoicePreview(
            soundEnabled = uiState.value.prefs.soundEnabled,
            onNotice = { noticeMsg ->
                if (activeUiPlaybackToken == token) {
                    // Keep _isPreviewPlaying = true while preview speaks
                    showBanner(noticeMsg)
                }
            },
            onSuccess = { successMsg ->
                if (activeUiPlaybackToken == token) {
                    _isPreviewPlaying.value = false
                    showBanner(successMsg)
                }
            },
            onError = { errorMsg ->
                if (activeUiPlaybackToken == token) {
                    _isPreviewPlaying.value = false
                    showBanner(errorMsg)
                }
            },
            onCancelled = {
                if (activeUiPlaybackToken == token) {
                    _isPreviewPlaying.value = false
                }
            }
        )
    }

    fun setDimScreenMode(enabled: Boolean) {
        _isDimScreenMode.value = enabled
    }

    fun testT45ScreenCutoffAlert() {
        val prefs = uiState.value.prefs
        val (t45H, t45M) = calculateOffsetTime(prefs.bedtimeHour, prefs.bedtimeMinute, -45)
        soundEngine.sendNightProtocolNotification(
            title = "T-45 Mins: Screen Cutoff Alert (${formatTime(t45H, t45M)})",
            message = "Phone ko bistar se door table par rakhने ka waqt ho gaya hai. Melatonin protect karein.",
            soundEnabled = prefs.soundEnabled
        )
        soundEngine.triggerGentleHaptic(90L, prefs.vibrationEnabled)
        showBanner("T-45 Screen Cutoff chime & alert triggered.")
    }

    fun openNativePhoneAlarmAtT45(context: Context) {
        val prefs = uiState.value.prefs
        val (t45H, t45M) = calculateOffsetTime(prefs.bedtimeHour, prefs.bedtimeMinute, -45)
        try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, t45H)
                putExtra(AlarmClock.EXTRA_MINUTES, t45M)
                putExtra(AlarmClock.EXTRA_MESSAGE, "NeuroReset 21: T-45m Screen Cutoff & Night Mode")
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            showBanner("Reminder: Set your phone alarm for ${formatTime(t45H, t45M)} (T-45 mins).")
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        repository.setSoundEnabled(enabled)
        if (enabled) soundEngine.playSoftChime(432.0, 500, true)
    }

    fun setVibrationEnabled(enabled: Boolean) {
        repository.setVibrationEnabled(enabled)
        if (enabled) soundEngine.triggerGentleHaptic(60L, true)
    }

    fun setInAppAlarmEnabled(enabled: Boolean) {
        repository.setInAppAlarmEnabled(enabled)
    }

    fun savePinCode(pin: String) {
        repository.setPinCode(pin)
        _isUnlocked.value = true
        if (pin.isEmpty()) {
            showBanner("4-Digit Privacy PIN removed.")
        } else {
            showBanner("4-Digit Privacy PIN enabled.")
        }
    }

    fun buildExportSummaryJson(): String {
        val state = uiState.value
        val logsJson = state.allLogs.joinToString(",\n") { log ->
            """    {"day": ${log.dayNumber}, "status": "${log.status}", "date": "${log.dateString}", "triggers": "${log.rootCauseTagsCsv}"}"""
        }
        return """
{
  "app": "NeuroReset 21",
  "cleanNights": ${state.cleanNightCount},
  "systemPatches": ${state.slipCount},
  "oldPathwayTrafficPercent": ${state.oldPathwayTrafficPercent},
  "newCalmPathwayPercent": ${state.newCalmPathwayPercent},
  "targetBedtime": "${formatTime(state.prefs.bedtimeHour, state.prefs.bedtimeMinute)}",
  "logs": [
$logsJson
  ]
}
        """.trimIndent()
    }

    fun resetAllData() {
        viewModelScope.launch {
            repository.resetAllData()
            showBanner("All 21-day logs & checklist data reset.")
        }
    }

    fun showBanner(msg: String) {
        _statusBannerMessage.value = msg
    }

    fun dismissBanner() {
        _statusBannerMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        soundEngine.shutdown()
    }

    companion object {
        fun calculateOffsetTime(hour: Int, minute: Int, offsetMinutes: Int): Pair<Int, Int> {
            val totalMinutes = (hour * 60 + minute + offsetMinutes + 1440) % 1440
            return Pair(totalMinutes / 60, totalMinutes % 60)
        }

        fun formatTime(hour24: Int, minute: Int): String {
            val period = if (hour24 >= 12) "PM" else "AM"
            val hour12 = when {
                hour24 == 0 -> 12
                hour24 > 12 -> hour24 - 12
                else -> hour24
            }
            return String.format(Locale.US, "%02d:%02d %s", hour12, minute, period)
        }
    }
}

class NeuroResetViewModelFactory(
    private val repository: NeuroResetRepository,
    private val soundEngine: SoundAndSpeechEngine
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(NeuroResetViewModel::class.java)) {
            return NeuroResetViewModel(repository, soundEngine) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
