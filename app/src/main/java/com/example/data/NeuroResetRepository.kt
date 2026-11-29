package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class RootCausePatchInfo(
    val tag: String,
    val checklistPatchTitle: String,
    val checklistPatchAction: String
)

object NeuroscienceConstants {
    const val ROUTINE_SUMMARY_DISCLAIMER_TEXT =
        "This summary reflects only the check-ins you record. It does not measure brain activity or diagnose sleep conditions."

    const val PROGRAM_21_DAY_NOTE_TEXT =
        "21 days is a guided starting period. Individual experiences and progress can vary."

    const val OPTIONAL_CONTEXT_SECTION_LABEL =
        "What might have affected your routine? (Optional)"

    const val OPTIONAL_CONTEXT_NOTE_TEXT =
        "These are personal observations, not verified causes."

    const val SUPPORT_DISCLAIMER_TEXT =
        "NeuroReset is a personal routine and self-tracking companion. It does not diagnose or treat medical or sleep conditions, measure brain changes, or guarantee a particular outcome. If sleep-related experiences happen repeatedly, cause distress, or disrupt sleep, consider discussing them with a trusted adult and a qualified healthcare professional."

    val OPTIONAL_CONTEXT_TAGS = listOf(
        "Late phone use",
        "Stress or worries",
        "Bedtime changed",
        "Woke during the night",
        "Not sure / Other"
    )

    // Backward-compatible alias for UI / tests referencing ROOT_CAUSE_TAGS
    val ROOT_CAUSE_TAGS: List<String> = OPTIONAL_CONTEXT_TAGS

    private val LEGACY_UNSAFE_TAGS = setOf(
        "Loose Clothes / No Friction",
        "Kam Physical Thakan"
    )

    private val LEGACY_SAFE_TAG_ALIASES = mapOf(
        "Late Mobile Use" to "Late phone use",
        "High Stress" to "Stress or worries",
        "Late Sleep" to "Bedtime changed"
    )

    val PATCH_MAP: Map<String, RootCausePatchInfo> = mapOf(
        "Late phone use" to RootCausePatchInfo(
            tag = "Late phone use",
            checklistPatchTitle = "Optional reminder for tonight",
            checklistPatchAction = "Try keeping the phone aside before bedtime."
        ),
        "Stress or worries" to RootCausePatchInfo(
            tag = "Stress or worries",
            checklistPatchTitle = "Optional reminder for tonight",
            checklistPatchAction = "Try a calm, quiet wind-down activity."
        ),
        "Bedtime changed" to RootCausePatchInfo(
            tag = "Bedtime changed",
            checklistPatchTitle = "Optional reminder for tonight",
            checklistPatchAction = "Choose a realistic bedtime for tonight."
        ),
        "Woke during the night" to RootCausePatchInfo(
            tag = "Woke during the night",
            checklistPatchTitle = "Optional reminder for tonight",
            checklistPatchAction = "Record the experience without judging yourself. Notice whether it happens repeatedly."
        )
    )

    /**
     * Returns true if a historical stored tag refers to removed unsafe physical-restriction
     * or forced-exhaustion recommendations.
     */
    fun isUnsafeLegacyContextTag(rawTag: String): Boolean {
        val trimmed = rawTag.trim()
        if (trimmed.isEmpty()) return false
        if (LEGACY_UNSAFE_TAGS.any { it.equals(trimmed, ignoreCase = true) }) return true
        val lower = trimmed.lowercase()
        return lower.contains("loose clothes") ||
            lower.contains("friction") ||
            lower.contains("thakan") ||
            lower.contains("drawstring") ||
            lower.contains("nada") ||
            lower.contains("squat")
    }

    /**
     * Normalizes a stored context tag for safe display, mapping legacy safe tags to the new
     * neutral labels and filtering out any legacy unsafe physical-restriction tags.
     */
    fun normalizeContextTag(rawTag: String): String? {
        val trimmed = rawTag.trim()
        if (trimmed.isEmpty()) return null
        if (isUnsafeLegacyContextTag(trimmed)) return null
        LEGACY_SAFE_TAG_ALIASES.entries.firstOrNull { it.key.equals(trimmed, ignoreCase = true) }?.let {
            return it.value
        }
        OPTIONAL_CONTEXT_TAGS.firstOrNull { it.equals(trimmed, ignoreCase = true) }?.let {
            return it
        }
        return trimmed
    }

    /**
     * Looks up a neutral optional reminder for a stored or selected context tag.
     * - Returns null for "Not sure / Other" (never invents a personalized explanation).
     * - Returns null for any legacy unsafe physical-restriction tag.
     */
    fun getReminderForContextTag(rawTag: String): RootCausePatchInfo? {
        val normalized = normalizeContextTag(rawTag) ?: return null
        if (normalized.equals("Not sure / Other", ignoreCase = true)) {
            return null
        }
        return PATCH_MAP[normalized]
    }

    /**
     * Sanitizes a comma-separated stored tag string from a daily log entity so historical
     * unsafe physical-restriction tags are never displayed.
     */
    fun sanitizeStoredContextCsvForDisplay(rawCsv: String): String {
        if (rawCsv.isBlank()) return ""
        return rawCsv.split(",")
            .mapNotNull { normalizeContextTag(it) }
            .distinct()
            .joinToString(", ")
    }

    val DEFAULT_CHECKLIST_ITEMS = listOf(
        "Keep a realistic and consistent bedtime",
        "Choose a quiet, relaxing wind-down activity",
        "Put the phone aside before bedtime if it helps reduce distractions",
        "Make sure the sleeping environment is comfortable and safe"
    )

    val REHEARSAL_PARAGRAPHS = listOf(
        "मैं अब आराम और शांति से सोने की तैयारी कर रहा हूँ।",
        "अगर रात में मेरी नींद खुलती है, तो मैं पहले धीरे से समझूँगा कि मैं कहाँ हूँ और कैसा महसूस कर रहा हूँ।",
        "मुझे जल्दबाज़ी करने या खुद को दोष देने की ज़रूरत नहीं है।",
        "मैं अपने आसपास के वातावरण को पहचान सकता हूँ और सहज साँस ले सकता हूँ।",
        "अगर मैं पूरी तरह जागा हुआ महसूस करूँ, तो आराम से बैठ सकता हूँ और ज़रूरत हो तो थोड़ा पानी पी सकता हूँ।",
        "अगर मुझे उलझन या परेशानी महसूस होती है, तो मैं सुरक्षित तरीके से मदद ले सकता हूँ।",
        "जब मैं सहज महसूस करूँ, तब आराम से वापस लेट सकता हूँ।",
        "हर रात अलग हो सकती है। मैं धैर्य के साथ अपनी नींद और सेहत का ध्यान रखूँगा।"
    )
}

data class UserPreferencesState(
    val bedtimeHour: Int = 22, // 10:30 PM default
    val bedtimeMinute: Int = 30,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val inAppAlarmEnabled: Boolean = true,
    val pinCode: String = "", // Empty if PIN lock is disabled
    val checkedChecklistIndices: Set<Int> = emptySet(),
    val dynamicPatchChecked: Boolean = false,
    val checklistSchemaVersion: Int = NeuroResetRepository.CURRENT_CHECKLIST_PREFS_VERSION
)

class NeuroResetRepository(
    private val dailyLogDao: DailyLogDao,
    context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("neuroreset_21_prefs", Context.MODE_PRIVATE)

    val allLogs: Flow<List<DailyLogEntity>> = dailyLogDao.getAllLogs()

    private val _prefsState: MutableStateFlow<UserPreferencesState>
    val prefsState: StateFlow<UserPreferencesState>

    init {
        migrateObsoleteChecklistSelectionsIfNeeded(prefs)
        _prefsState = MutableStateFlow(loadPrefs())
        prefsState = _prefsState.asStateFlow()
    }

    private fun loadPrefs(): UserPreferencesState {
        val checkedStr = prefs.getString("checked_indices", "") ?: ""
        val validRange = NeuroscienceConstants.DEFAULT_CHECKLIST_ITEMS.indices
        val indices = checkedStr.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in validRange }
            .toSet()
        return UserPreferencesState(
            bedtimeHour = prefs.getInt("bedtime_hour", 22),
            bedtimeMinute = prefs.getInt("bedtime_minute", 30),
            soundEnabled = prefs.getBoolean("sound_enabled", true),
            vibrationEnabled = prefs.getBoolean("vibration_enabled", true),
            inAppAlarmEnabled = prefs.getBoolean("in_app_alarm_enabled", true),
            pinCode = prefs.getString("pin_code", "") ?: "",
            checkedChecklistIndices = indices,
            dynamicPatchChecked = prefs.getBoolean("dynamic_patch_checked", false),
            checklistSchemaVersion = prefs.getInt(
                CHECKLIST_PREFS_VERSION_KEY,
                CURRENT_CHECKLIST_PREFS_VERSION
            )
        )
    }

    fun updateBedtime(hour: Int, minute: Int) {
        prefs.edit()
            .putInt("bedtime_hour", hour)
            .putInt("bedtime_minute", minute)
            .apply()
        _prefsState.value = loadPrefs()
    }

    fun setSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("sound_enabled", enabled).apply()
        _prefsState.value = loadPrefs()
    }

    fun setVibrationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("vibration_enabled", enabled).apply()
        _prefsState.value = loadPrefs()
    }

    fun setInAppAlarmEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("in_app_alarm_enabled", enabled).apply()
        _prefsState.value = loadPrefs()
    }

    fun setPinCode(pin: String) {
        prefs.edit().putString("pin_code", pin).apply()
        _prefsState.value = loadPrefs()
    }

    fun toggleChecklistItem(index: Int) {
        val current = _prefsState.value.checkedChecklistIndices.toMutableSet()
        if (current.contains(index)) {
            current.remove(index)
        } else {
            current.add(index)
        }
        prefs.edit().putString("checked_indices", current.joinToString(",")).apply()
        _prefsState.value = loadPrefs()
    }

    fun toggleDynamicPatchChecked() {
        val next = !_prefsState.value.dynamicPatchChecked
        prefs.edit().putBoolean("dynamic_patch_checked", next).apply()
        _prefsState.value = loadPrefs()
    }

    fun resetTonightChecklist() {
        prefs.edit()
            .putString("checked_indices", "")
            .putBoolean("dynamic_patch_checked", false)
            .apply()
        _prefsState.value = loadPrefs()
    }

    suspend fun upsertDailyLog(log: DailyLogEntity) {
        dailyLogDao.upsertLog(log)
    }

    suspend fun deleteLogForDay(dayNumber: Int) {
        dailyLogDao.deleteLogForDay(dayNumber)
    }

    suspend fun resetAllData() {
        dailyLogDao.clearAllLogs()
        prefs.edit()
            .putString("checked_indices", "")
            .putBoolean("dynamic_patch_checked", false)
            .apply()
        _prefsState.value = loadPrefs()
    }

    companion object {
        const val CHECKLIST_PREFS_VERSION_KEY = "checklist_schema_version"
        const val CURRENT_CHECKLIST_PREFS_VERSION = 2

        /**
         * Resets only the obsolete checklist selections once when upgrading from version 1 to version 2,
         * while preserving bedtime, PIN, sound, and vibration preferences.
         */
        internal fun migrateObsoleteChecklistSelectionsIfNeeded(prefs: SharedPreferences) {
            val savedVersion = prefs.getInt(CHECKLIST_PREFS_VERSION_KEY, 1)
            if (savedVersion < CURRENT_CHECKLIST_PREFS_VERSION) {
                prefs.edit()
                    .putString("checked_indices", "")
                    .putBoolean("dynamic_patch_checked", false)
                    .putInt(CHECKLIST_PREFS_VERSION_KEY, CURRENT_CHECKLIST_PREFS_VERSION)
                    .apply()
            }
        }

        /**
         * Pure helper for unit testing the one-time checklist selection migration without Android SharedPreferences.
         */
        internal fun migrateUserPreferencesStateIfNeeded(
            state: UserPreferencesState,
            savedSchemaVersion: Int
        ): UserPreferencesState {
            return if (savedSchemaVersion < CURRENT_CHECKLIST_PREFS_VERSION) {
                state.copy(
                    checkedChecklistIndices = emptySet(),
                    dynamicPatchChecked = false,
                    checklistSchemaVersion = CURRENT_CHECKLIST_PREFS_VERSION
                )
            } else {
                state.copy(checklistSchemaVersion = savedSchemaVersion)
            }
        }
    }
}
