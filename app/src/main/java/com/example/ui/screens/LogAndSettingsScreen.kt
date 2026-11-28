package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.DailyLogEntity
import com.example.data.DayStatus
import com.example.data.NeuroscienceConstants
import com.example.ui.theme.DarkSlateBorder
import com.example.ui.theme.DarkSlateCard
import com.example.ui.theme.DarkSlateElevated
import com.example.ui.theme.NightTextMuted
import com.example.ui.theme.NightTextPrimary
import com.example.ui.theme.NightTextSecondary
import com.example.ui.theme.OledBackground
import com.example.ui.theme.SoftEmerald
import com.example.ui.theme.SoftEmeraldSurface
import com.example.ui.theme.UltraDimAmberText
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmAmberSurface
import com.example.viewmodel.DashboardUiState
import com.example.viewmodel.NeuroResetViewModel

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LogAndSettingsScreen(
    uiState: DashboardUiState,
    onLogCleanNight: () -> Unit,
    onLogSlipWithPatches: (Set<String>) -> Unit,
    onUpdateBedtime: (Int, Int) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleVibration: (Boolean) -> Unit,
    onSavePinCode: (String) -> Unit,
    onExportJsonSummary: () -> String,
    onResetAllData: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var isSlipExpanded by remember { mutableStateOf(false) }
    var selectedRootCauses by remember { mutableStateOf(setOf("Late Mobile Use")) }

    var showTimePickerDialog by remember { mutableStateOf(false) }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }

    val prefs = uiState.prefs
    val bedtimeFormatted = NeuroResetViewModel.formatTime(prefs.bedtimeHour, prefs.bedtimeMinute)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBackground)
            .testTag("log_and_settings_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. 10-Second Morning Technician Check-In Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("morning_checkin_card"),
                colors = CardDefaults.cardColors(containerColor = DarkSlateCard),
                border = BorderStroke(1.dp, DarkSlateBorder),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "10-SECOND MORNING TECHNICIAN CHECK-IN",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftEmerald,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Day ${uiState.currentDay} Morning Log",
                                style = MaterialTheme.typography.headlineMedium,
                                color = NightTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Surface(
                            color = DarkSlateElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, DarkSlateBorder)
                        ) {
                            Text(
                                text = "Day ${uiState.currentDay}/21",
                                style = MaterialTheme.typography.labelLarge,
                                color = WarmAmber,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Option 1: Clean Night (Synapse Weakened)
                    Button(
                        onClick = {
                            isSlipExpanded = false
                            onLogCleanNight()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("btn_log_clean_night"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SoftEmerald,
                            contentColor = OledBackground
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Clean Night",
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Clean Night (Synapse Weakened)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Option 2: Slip Happened (System Patch)
                    OutlinedButton(
                        onClick = { isSlipExpanded = !isSlipExpanded },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("btn_log_slip_system_patch"),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isSlipExpanded) WarmAmberSurface else DarkSlateElevated,
                            contentColor = WarmAmber
                        ),
                        border = BorderStroke(1.2.dp, WarmAmber),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = "Slip Happened System Patch",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Slip Happened (System Patch)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Expanded Zero-Guilt Message & Multi-Select Root Cause Tags
                    AnimatedVisibility(visible = isSlipExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("zero_guilt_rule_banner"),
                                color = WarmAmberSurface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.6f))
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "ZERO GUILT RULE • CORTISOL SHIELD",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WarmAmber,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Zero Guilt Rule: Guilt se Cortisol badhta hai. Ek slip aapki purani synaptic pruning ko zero nahi karti — bas ek technician ki tarah bug fix karein.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = UltraDimAmberText
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = "Quick-Select Root Cause Tags (Multi-Select):",
                                style = MaterialTheme.typography.labelLarge,
                                color = NightTextPrimary
                            )
                            Text(
                                text = "Saving automatically injects the matching fix into tonight's Night Protocol checklist.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NightTextSecondary
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NeuroscienceConstants.ROOT_CAUSE_TAGS.forEach { tag ->
                                    val isSelected = selectedRootCauses.contains(tag)
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            selectedRootCauses = if (isSelected) {
                                                selectedRootCauses - tag
                                            } else {
                                                selectedRootCauses + tag
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = tag,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = WarmAmberSurface,
                                            selectedLabelColor = WarmAmber,
                                            containerColor = DarkSlateElevated,
                                            labelColor = NightTextSecondary
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = isSelected,
                                            borderColor = DarkSlateBorder,
                                            selectedBorderColor = WarmAmber
                                        ),
                                        modifier = Modifier.testTag("root_cause_chip_$tag")
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Button(
                                onClick = {
                                    onLogSlipWithPatches(selectedRootCauses)
                                    isSlipExpanded = false
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("btn_save_system_patch"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = WarmAmber,
                                    contentColor = OledBackground
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = "Save System Patch & Inject Tonight's Fix",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. History & Insights Card
        item {
            HistoryAndInsightsCard(
                allLogs = uiState.allLogs,
                mostFrequentTrigger = uiState.mostFrequentTrigger,
                triggerCounts = uiState.triggerCounts
            )
        }

        // 3. Settings Card (Edit Bedtime, Sound/Vibration, 4-Digit PIN Lock, Export/Reset Data)
        item {
            SettingsCard(
                bedtimeFormatted = bedtimeFormatted,
                soundEnabled = prefs.soundEnabled,
                vibrationEnabled = prefs.vibrationEnabled,
                hasPinEnabled = prefs.pinCode.isNotEmpty(),
                onEditBedtimeClick = { showTimePickerDialog = true },
                onToggleSound = onToggleSound,
                onToggleVibration = onToggleVibration,
                onConfigurePinClick = { showPinSetupDialog = true },
                onRemovePinClick = { onSavePinCode("") },
                onExportClick = { showExportDialog = true },
                onResetClick = { showResetConfirmDialog = true }
            )
        }
    }

    // Time Picker Dialog
    if (showTimePickerDialog) {
        val pickerState = rememberTimePickerState(
            initialHour = prefs.bedtimeHour,
            initialMinute = prefs.bedtimeMinute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePickerDialog = false },
            containerColor = DarkSlateCard,
            titleContentColor = NightTextPrimary,
            title = {
                Text("Edit Target Bedtime", fontWeight = FontWeight.Bold)
            },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(
                        state = pickerState,
                        colors = TimePickerDefaults.colors(
                            clockDialColor = DarkSlateElevated,
                            clockDialSelectedContentColor = OledBackground,
                            clockDialUnselectedContentColor = NightTextPrimary,
                            selectorColor = WarmAmber,
                            containerColor = DarkSlateCard,
                            periodSelectorBorderColor = DarkSlateBorder,
                            periodSelectorSelectedContainerColor = WarmAmberSurface,
                            periodSelectorSelectedContentColor = WarmAmber,
                            periodSelectorUnselectedContainerColor = DarkSlateElevated,
                            periodSelectorUnselectedContentColor = NightTextSecondary,
                            timeSelectorSelectedContainerColor = WarmAmberSurface,
                            timeSelectorSelectedContentColor = WarmAmber,
                            timeSelectorUnselectedContainerColor = DarkSlateElevated,
                            timeSelectorUnselectedContentColor = NightTextPrimary
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateBedtime(pickerState.hour, pickerState.minute)
                        showTimePickerDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WarmAmber,
                        contentColor = OledBackground
                    )
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePickerDialog = false }) {
                    Text("Cancel", color = NightTextSecondary)
                }
            }
        )
    }

    // 4-Digit Privacy PIN Setup Dialog
    if (showPinSetupDialog) {
        var pinInput by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showPinSetupDialog = false },
            containerColor = DarkSlateCard,
            titleContentColor = NightTextPrimary,
            title = {
                Text("Set 4-Digit Privacy PIN", fontWeight = FontWeight.Bold)
            },
            text = {
                Column {
                    Text(
                        text = "Protects your NeuroReset 21 dashboard with a discreet offline 4-digit PIN lock on launch.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NightTextSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { value ->
                            val digitsOnly = value.filter { it.isDigit() }.take(4)
                            pinInput = digitsOnly
                            pinError = null
                        },
                        label = { Text("Enter 4-Digit PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = WarmAmber,
                            unfocusedBorderColor = DarkSlateBorder,
                            focusedTextColor = NightTextPrimary,
                            unfocusedTextColor = NightTextPrimary,
                            focusedLabelColor = WarmAmber,
                            unfocusedLabelColor = NightTextSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pin_setup_input")
                    )
                    pinError?.let { err ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmAmber
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pinInput.length == 4) {
                            onSavePinCode(pinInput)
                            showPinSetupDialog = false
                        } else {
                            pinError = "Please enter exactly 4 digits."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WarmAmber,
                        contentColor = OledBackground
                    )
                ) {
                    Text("Enable PIN", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinSetupDialog = false }) {
                    Text("Cancel", color = NightTextSecondary)
                }
            }
        )
    }

    // Export JSON Data Dialog
    if (showExportDialog) {
        val exportedJson = remember(uiState) { onExportJsonSummary() }
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            containerColor = DarkSlateCard,
            titleContentColor = NightTextPrimary,
            title = {
                Text("Offline Data Export (JSON)", fontWeight = FontWeight.Bold)
            },
            text = {
                Surface(
                    color = DarkSlateElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, DarkSlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = exportedJson,
                        style = MaterialTheme.typography.labelSmall,
                        color = NightTextPrimary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("NeuroReset 21 Export", exportedJson))
                        onShowMessage("Export JSON copied to clipboard.")
                        showExportDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoftEmerald,
                        contentColor = OledBackground
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.FileCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy JSON", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text("Close", color = NightTextSecondary)
                }
            }
        )
    }

    // Reset Data Confirmation Dialog
    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            containerColor = DarkSlateCard,
            titleContentColor = NightTextPrimary,
            title = {
                Text("Reset 21-Day Cycle Data?", fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "This will clear all logged nights, root cause tags, and tonight's checklist progress from offline storage.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NightTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetAllData()
                        showResetConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WarmAmber,
                        contentColor = OledBackground
                    )
                ) {
                    Text("Confirm Reset", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) {
                    Text("Cancel", color = NightTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun HistoryAndInsightsCard(
    allLogs: List<DailyLogEntity>,
    mostFrequentTrigger: String?,
    triggerCounts: Map<String, Int>
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_insights_card"),
        colors = CardDefaults.cardColors(containerColor = DarkSlateCard),
        border = BorderStroke(1.dp, DarkSlateBorder),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Analytics,
                    contentDescription = null,
                    tint = SoftEmerald,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "History & Pattern Insights",
                    style = MaterialTheme.typography.titleMedium,
                    color = NightTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Most Frequent Trigger Tag Spotlight
            Surface(
                color = if (mostFrequentTrigger != null) WarmAmberSurface else DarkSlateElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    if (mostFrequentTrigger != null) WarmAmber.copy(alpha = 0.5f) else DarkSlateBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "MOST FREQUENT ROOT CAUSE TRIGGER",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (mostFrequentTrigger != null) WarmAmber else NightTextMuted,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    if (mostFrequentTrigger != null) {
                        val count = triggerCounts[mostFrequentTrigger] ?: 1
                        Text(
                            text = "$mostFrequentTrigger ($count time${if (count > 1) "s" else ""})",
                            style = MaterialTheme.typography.titleMedium,
                            color = UltraDimAmberText,
                            fontWeight = FontWeight.Bold
                        )
                        val patch = NeuroscienceConstants.PATCH_MAP[mostFrequentTrigger]
                        patch?.let {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Active Counter-Measure: ${it.checklistPatchAction}",
                                style = MaterialTheme.typography.bodySmall,
                                color = NightTextSecondary
                            )
                        }
                    } else {
                        Text(
                            text = "No slip triggers logged yet — Keep building your clean pathway!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NightTextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "PAST CHECK-IN LOGS (${allLogs.size})",
                style = MaterialTheme.typography.labelSmall,
                color = NightTextMuted
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (allLogs.isEmpty()) {
                Surface(
                    color = DarkSlateElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, DarkSlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Abhi tak koi morning check-in log nahi hai. Upar Clean Night ya System Patch button dabayein.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NightTextSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    allLogs.take(10).forEach { log ->
                        val isClean = log.status == DayStatus.CLEAN_NIGHT.name
                        Surface(
                            color = DarkSlateElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isClean) SoftEmerald.copy(alpha = 0.4f) else WarmAmber.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Day ${log.dayNumber}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = NightTextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = log.dateString,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NightTextMuted
                                        )
                                    }
                                    if (!isClean && log.rootCauseTagsCsv.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Triggers: ${log.rootCauseTagsCsv}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = UltraDimAmberText
                                        )
                                    }
                                }

                                Surface(
                                    color = if (isClean) SoftEmeraldSurface else WarmAmberSurface,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (isClean) "CLEAN NIGHT" else "SYSTEM PATCH",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isClean) SoftEmerald else WarmAmber,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    bedtimeFormatted: String,
    soundEnabled: Boolean,
    vibrationEnabled: Boolean,
    hasPinEnabled: Boolean,
    onEditBedtimeClick: () -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleVibration: (Boolean) -> Unit,
    onConfigurePinClick: () -> Unit,
    onRemovePinClick: () -> Unit,
    onExportClick: () -> Unit,
    onResetClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_card"),
        colors = CardDefaults.cardColors(containerColor = DarkSlateCard),
        border = BorderStroke(1.dp, DarkSlateBorder),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    tint = WarmAmber,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Settings & Privacy Security",
                    style = MaterialTheme.typography.titleMedium,
                    color = NightTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Target Bedtime Setting Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onEditBedtimeClick() }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Target Bedtime",
                        style = MaterialTheme.typography.bodyLarge,
                        color = NightTextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Calculates T-45m screen cutoff & T-15m friction checklist",
                        style = MaterialTheme.typography.bodySmall,
                        color = NightTextSecondary
                    )
                }
                Surface(
                    color = DarkSlateElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessTime,
                            contentDescription = null,
                            tint = WarmAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = bedtimeFormatted,
                            style = MaterialTheme.typography.labelLarge,
                            color = WarmAmber
                        )
                    }
                }
            }

            HorizontalDivider(color = DarkSlateBorder, modifier = Modifier.padding(vertical = 8.dp))

            // Toggle Sound / Soft Chimes & Voice
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Soft Audio Chimes & Hindi Voice Guidance",
                        style = MaterialTheme.typography.bodyLarge,
                        color = NightTextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "432Hz/528Hz gentle tones • Offline availability depends on installed Hindi voice data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NightTextSecondary
                    )
                }
                Switch(
                    checked = soundEnabled,
                    onCheckedChange = onToggleSound,
                    modifier = Modifier.testTag("switch_sound_enabled"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = OledBackground,
                        checkedTrackColor = SoftEmerald,
                        uncheckedThumbColor = NightTextMuted,
                        uncheckedTrackColor = DarkSlateElevated
                    )
                )
            }

            HorizontalDivider(color = DarkSlateBorder, modifier = Modifier.padding(vertical = 8.dp))

            // Toggle Haptic Vibration
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Gentle Haptic Vibration",
                        style = MaterialTheme.typography.bodyLarge,
                        color = NightTextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Synced with Physiological Sigh breathing transitions",
                        style = MaterialTheme.typography.bodySmall,
                        color = NightTextSecondary
                    )
                }
                Switch(
                    checked = vibrationEnabled,
                    onCheckedChange = onToggleVibration,
                    modifier = Modifier.testTag("switch_vibration_enabled"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = OledBackground,
                        checkedTrackColor = SoftEmerald,
                        uncheckedThumbColor = NightTextMuted,
                        uncheckedTrackColor = DarkSlateElevated
                    )
                )
            }

            HorizontalDivider(color = DarkSlateBorder, modifier = Modifier.padding(vertical = 8.dp))

            // 4-Digit Privacy PIN Lock
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "4-Digit Privacy PIN Lock",
                        style = MaterialTheme.typography.bodyLarge,
                        color = NightTextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (hasPinEnabled) "Active • Requires 4-digit PIN on launch" else "Optional discreet lock screen",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasPinEnabled) SoftEmerald else NightTextSecondary
                    )
                }

                if (hasPinEnabled) {
                    OutlinedButton(
                        onClick = onRemovePinClick,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = DarkSlateElevated,
                            contentColor = WarmAmber
                        ),
                        border = BorderStroke(1.dp, WarmAmber),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("btn_remove_pin")
                    ) {
                        Text("Remove PIN", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    OutlinedButton(
                        onClick = onConfigurePinClick,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = DarkSlateElevated,
                            contentColor = SoftEmerald
                        ),
                        border = BorderStroke(1.dp, SoftEmerald.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("btn_set_pin")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Set PIN", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Export & Reset Data Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onExportClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_export_data"),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = DarkSlateElevated,
                        contentColor = NightTextPrimary
                    ),
                    border = BorderStroke(1.dp, DarkSlateBorder),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FileCopy,
                        contentDescription = "Export Data",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export Data", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = onResetClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_reset_data"),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = DarkSlateElevated,
                        contentColor = WarmAmber
                    ),
                    border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteForever,
                        contentDescription = "Reset Data",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reset Data", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
