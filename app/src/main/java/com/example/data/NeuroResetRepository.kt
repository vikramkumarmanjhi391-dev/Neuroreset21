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
    val ROOT_CAUSE_TAGS = listOf(
        "Late Mobile Use",
        "Loose Clothes / No Friction",
        "Kam Physical Thakan",
        "High Stress",
        "Late Sleep"
    )

    val PATCH_MAP: Map<String, RootCausePatchInfo> = mapOf(
        "Late Mobile Use" to RootCausePatchInfo(
            tag = "Late Mobile Use",
            checklistPatchTitle = "SYSTEM PATCH: Late Mobile Cutoff",
            checklistPatchAction = "T-45 mins par phone ko bistar se kam se kam 6 feet door table par rakhein — charging bed ke paas bilkul nahi."
        ),
        "Loose Clothes / No Friction" to RootCausePatchInfo(
            tag = "Loose Clothes / No Friction",
            checklistPatchTitle = "SYSTEM PATCH: High Physical Friction Lock",
            checklistPatchAction = "Snug fitting innerwear + lower/pajama ka nada double-knot mein dhang se bandhein taaki ardhnidra mein haath turant ruke."
        ),
        "Kam Physical Thakan" to RootCausePatchInfo(
            tag = "Kam Physical Thakan",
            checklistPatchTitle = "SYSTEM PATCH: Somatic Energy Discharge",
            checklistPatchAction = "Sone se 20 min pehle 15 slow squats ya 2-min calf stretch karein taaki body deep slow-wave sleep mein jaldi utre."
        ),
        "High Stress" to RootCausePatchInfo(
            tag = "High Stress",
            checklistPatchTitle = "SYSTEM PATCH: Cortisol Downshift",
            checklistPatchAction = "Bistar par letne se pehle 3 Physiological Sigh cycles karein aur thande paani se haath-pair dho kar vagus nerve calm karein."
        ),
        "Late Sleep" to RootCausePatchInfo(
            tag = "Late Sleep",
            checklistPatchTitle = "SYSTEM PATCH: Sleep Window Anchor",
            checklistPatchAction = "Target bedtime se 15 min pehle kamre ki main light band karein; melatonin spike miss hone se autopilot loop active hota hai."
        )
    )

    val DEFAULT_CHECKLIST_ITEMS = listOf(
        "Haath, pair aur chehra thande/normal paani se dhoya & washroom done",
        "Physical Friction: Snug underwear + pajama/lower ka nada dhang se bandha",
        "Paani ki bottle bistar ke paas rakhi",
        "Phone bistar se door table par & fixed hand posture ready"
    )

    val REHEARSAL_PARAGRAPHS = listOf(
        "Main ab gehri aur shant neend mein jaa raha hoon.",
        "Agar aaj raat ardhnidra mein meri neend khulti hai aur mujhe purani urge ya bechaini mehsoos hoti hai, toh mera sharir turant ruk jaata hai.",
        "Mujhe apne kapdon ka friction mehsoos hota hai aur mera logical dimaag poori tarah jaag jaata hai.",
        "Main bina jaldbazi ke naak se ek lambi saans aur uske turant baad ek chhoti saans andar kheenchta hoon, aur munh se dheere-dheere bahar chhodta hoon.",
        "Do baar aur aisa karte hi mera sharir aur dil shant ho raha hai.",
        "Main apne dono haath wapas upar takiye par rakhta hoon aur dusri taraf karwat badal leta hoon.",
        "Agar urge abhi bhi bachi hai, toh main bina soche uthkar baith jaata hoon, do ghoont paani peeta hoon aur phir shanti se let jaata hoon.",
        "Urge ek lehar ki tarah aayi aur bina kuch kiye guzar gayi. Main poori tarah control mein hoon aur wapas gehri neend mein so raha hoon."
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
    val dynamicPatchChecked: Boolean = false
)

class NeuroResetRepository(
    private val dailyLogDao: DailyLogDao,
    context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("neuroreset_21_prefs", Context.MODE_PRIVATE)

    val allLogs: Flow<List<DailyLogEntity>> = dailyLogDao.getAllLogs()

    private val _prefsState = MutableStateFlow(loadPrefs())
    val prefsState: StateFlow<UserPreferencesState> = _prefsState.asStateFlow()

    private fun loadPrefs(): UserPreferencesState {
        val checkedStr = prefs.getString("checked_indices", "") ?: ""
        val indices = checkedStr.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()
        return UserPreferencesState(
            bedtimeHour = prefs.getInt("bedtime_hour", 22),
            bedtimeMinute = prefs.getInt("bedtime_minute", 30),
            soundEnabled = prefs.getBoolean("sound_enabled", true),
            vibrationEnabled = prefs.getBoolean("vibration_enabled", true),
            inAppAlarmEnabled = prefs.getBoolean("in_app_alarm_enabled", true),
            pinCode = prefs.getString("pin_code", "") ?: "",
            checkedChecklistIndices = indices,
            dynamicPatchChecked = prefs.getBoolean("dynamic_patch_checked", false)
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
}
