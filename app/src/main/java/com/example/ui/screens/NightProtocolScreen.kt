package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AlarmAdd
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.HindiTtsState
import com.example.audio.VoiceNetworkStatus
import com.example.data.NeuroscienceConstants
import com.example.data.RootCausePatchInfo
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
import com.example.ui.theme.WarmAmberDim
import com.example.ui.theme.WarmAmberSurface
import com.example.viewmodel.DashboardUiState
import com.example.viewmodel.NeuroResetViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NightProtocolScreen(
    uiState: DashboardUiState,
    isRehearsalPlaying: Boolean,
    isPreviewPlaying: Boolean = false,
    hindiTtsState: HindiTtsState = HindiTtsState.Initializing,
    currentParagraphIndex: Int,
    rehearsalProgress: Float,
    onUpdateBedtime: (Int, Int) -> Unit,
    onToggleChecklistItem: (Int) -> Unit,
    onToggleDynamicPatch: () -> Unit,
    onResetChecklist: () -> Unit,
    onToggleRehearsalPlayback: () -> Unit,
    onStartRehearsalWithDimMode: () -> Unit,
    onEnableDimScreenOverlay: () -> Unit,
    onTestHindiVoicePreview: () -> Unit = {},
    onTestScreenCutoffAlert: () -> Unit,
    onOpenNativeAlarmAtT45: () -> Unit,
    onToggleInAppAlarm: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val prefs = uiState.prefs
    var showTimePicker by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        onTestScreenCutoffAlert()
    }

    val (t45H, t45M) = NeuroResetViewModel.calculateOffsetTime(prefs.bedtimeHour, prefs.bedtimeMinute, -45)
    val (t15H, t15M) = NeuroResetViewModel.calculateOffsetTime(prefs.bedtimeHour, prefs.bedtimeMinute, -15)

    val t45Formatted = NeuroResetViewModel.formatTime(t45H, t45M)
    val t15Formatted = NeuroResetViewModel.formatTime(t15H, t15M)
    val bedtimeFormatted = NeuroResetViewModel.formatTime(prefs.bedtimeHour, prefs.bedtimeMinute)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBackground)
            .testTag("night_protocol_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Bedtime Setup & 3 Scheduled Stages Timeline Header
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bedtime_setup_card"),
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
                                text = "NIGHT PROTOCOL SCHEDULE",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmAmber,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Target Bedtime: $bedtimeFormatted",
                                style = MaterialTheme.typography.headlineMedium,
                                color = NightTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = { showTimePicker = true },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = DarkSlateElevated,
                                contentColor = WarmAmber
                            ),
                            border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("edit_bedtime_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccessTime,
                                contentDescription = "Change Bedtime",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Edit Time",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // 3 Stage Pills Summary
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ScheduleStagePill(
                            modifier = Modifier.weight(1f),
                            stageLabel = "T-45 MINS",
                            timeText = t45Formatted,
                            subtitle = "Screen Cutoff",
                            accentColor = WarmAmber
                        )
                        ScheduleStagePill(
                            modifier = Modifier.weight(1f),
                            stageLabel = "T-15 MINS",
                            timeText = t15Formatted,
                            subtitle = "Friction Lock",
                            accentColor = SoftEmerald
                        )
                        ScheduleStagePill(
                            modifier = Modifier.weight(1f),
                            stageLabel = "BEDTIME",
                            timeText = bedtimeFormatted,
                            subtitle = "3m Rehearsal",
                            accentColor = WarmAmber
                        )
                    }
                }
            }
        }

        // 2. Stage 1: T-45 Mins (Screen Cutoff Alert & In-App Alarm Scheduler + Failsafe Tip)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stage_1_t45_card"),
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = WarmAmberSurface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = "STAGE 1 • $t45Formatted",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmAmber,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "In-App Alert",
                                style = MaterialTheme.typography.bodySmall,
                                color = NightTextSecondary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Switch(
                                checked = prefs.inAppAlarmEnabled,
                                onCheckedChange = onToggleInAppAlarm,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = OledBackground,
                                    checkedTrackColor = WarmAmber,
                                    uncheckedThumbColor = NightTextMuted,
                                    uncheckedTrackColor = DarkSlateElevated
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "T-45 Mins: Screen Cutoff Alert",
                        style = MaterialTheme.typography.titleMedium,
                        color = NightTextPrimary,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Gentle chime & reminder to keep the phone away from the bed so dopamine & blue light don't trigger the old autopilot loop.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NightTextSecondary
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onTestScreenCutoffAlert()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_t45_chime_btn"),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = DarkSlateElevated,
                                contentColor = WarmAmber
                            ),
                            border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = "Chime Alert",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Test Chime Alert",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        Button(
                            onClick = onOpenNativeAlarmAtT45,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("set_native_alarm_btn"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WarmAmberSurface,
                                contentColor = WarmAmber
                            ),
                            border = BorderStroke(1.dp, WarmAmber),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AlarmAdd,
                                contentDescription = "Set Phone Alarm",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Set Phone Alarm",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        color = DarkSlateElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, DarkSlateBorder)
                    ) {
                        Text(
                            text = "Failsafe Tip: Set a native phone alarm for $t45Formatted (T-45 mins) titled 'Night Mode' so even if your screen is locked, you never miss the screen cutoff.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NightTextSecondary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // 3. Stage 2: T-15 Mins (Physical Friction & Cooldown Checklist + Dynamic Patch Feature)
        item {
            ChecklistStageCard(
                t15Formatted = t15Formatted,
                checkedIndices = prefs.checkedChecklistIndices,
                activeDynamicPatches = uiState.activeDynamicPatches,
                dynamicPatchChecked = prefs.dynamicPatchChecked,
                onToggleChecklistItem = onToggleChecklistItem,
                onToggleDynamicPatch = onToggleDynamicPatch,
                onResetChecklist = onResetChecklist
            )
        }

        // 4. Stage 3: Bedtime (3-Minute Guided Mental Rehearsal Player + Dim Screen Mode)
        item {
            GuidedRehearsalPlayerCard(
                bedtimeFormatted = bedtimeFormatted,
                isPlaying = isRehearsalPlaying,
                isPreviewPlaying = isPreviewPlaying,
                hindiTtsState = hindiTtsState,
                currentParagraphIndex = currentParagraphIndex,
                progress = rehearsalProgress,
                onTogglePlayStop = onToggleRehearsalPlayback,
                onPlayWithDimMode = onStartRehearsalWithDimMode,
                onEnableDimOverlay = onEnableDimScreenOverlay,
                onTestHindiVoice = onTestHindiVoicePreview
            )
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = prefs.bedtimeHour,
            initialMinute = prefs.bedtimeMinute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = DarkSlateCard,
            titleContentColor = NightTextPrimary,
            title = {
                Text(
                    text = "Select Target Bedtime",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(
                        state = timePickerState,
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
                        onUpdateBedtime(timePickerState.hour, timePickerState.minute)
                        showTimePicker = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WarmAmber,
                        contentColor = OledBackground
                    )
                ) {
                    Text("Save Bedtime", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel", color = NightTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ScheduleStagePill(
    modifier: Modifier = Modifier,
    stageLabel: String,
    timeText: String,
    subtitle: String,
    accentColor: androidx.compose.ui.graphics.Color
) {
    Surface(
        modifier = modifier,
        color = DarkSlateElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stageLabel,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelLarge,
                color = NightTextPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = NightTextSecondary
            )
        }
    }
}

@Composable
private fun ChecklistStageCard(
    t15Formatted: String,
    checkedIndices: Set<Int>,
    activeDynamicPatches: List<RootCausePatchInfo>,
    dynamicPatchChecked: Boolean,
    onToggleChecklistItem: (Int) -> Unit,
    onToggleDynamicPatch: () -> Unit,
    onResetChecklist: () -> Unit
) {
    val totalRequired = NeuroscienceConstants.DEFAULT_CHECKLIST_ITEMS.size +
        (if (activeDynamicPatches.isNotEmpty()) 1 else 0)
    val completedCount = checkedIndices.size +
        (if (activeDynamicPatches.isNotEmpty() && dynamicPatchChecked) 1 else 0)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stage_2_checklist_card"),
        colors = CardDefaults.cardColors(containerColor = DarkSlateCard),
        border = BorderStroke(
            1.dp,
            if (completedCount == totalRequired) SoftEmerald.copy(alpha = 0.7f) else DarkSlateBorder
        ),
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
                Surface(
                    color = SoftEmeraldSurface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, SoftEmerald.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "STAGE 2 • $t15Formatted",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftEmerald,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$completedCount / $totalRequired Done",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (completedCount == totalRequired) SoftEmerald else NightTextSecondary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onResetChecklist,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reset Tonight's Checklist",
                            tint = NightTextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "T-15 Mins: Physical Friction & Cooldown Checklist",
                style = MaterialTheme.typography.titleMedium,
                color = NightTextPrimary,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Dynamic Patch Feature: highlighted at the top of tonight's checklist if user logged a root cause after a slip
            if (activeDynamicPatches.isNotEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onToggleDynamicPatch() }
                        .testTag("dynamic_patch_checklist_item"),
                    color = WarmAmberSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, WarmAmber)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = if (dynamicPatchChecked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                            contentDescription = "Dynamic System Patch Checkbox",
                            tint = WarmAmber,
                            modifier = Modifier
                                .size(24.dp)
                                .padding(top = 2.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Build,
                                    contentDescription = null,
                                    tint = WarmAmber,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "DYNAMIC SYSTEM PATCH (FROM MORNING LOG)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmAmber,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            activeDynamicPatches.forEach { patch ->
                                Text(
                                    text = "• ${patch.checklistPatchTitle}: ${patch.checklistPatchAction}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = UltraDimAmberText,
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }

            // 4 Core Physical Friction & Cooldown Checklist Items
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NeuroscienceConstants.DEFAULT_CHECKLIST_ITEMS.forEachIndexed { index, itemText ->
                    val isChecked = checkedIndices.contains(index)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleChecklistItem(index) }
                            .testTag("checklist_item_$index"),
                        color = if (isChecked) SoftEmeraldSurface else DarkSlateElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isChecked) SoftEmerald.copy(alpha = 0.6f) else DarkSlateBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isChecked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                contentDescription = if (isChecked) "Checked" else "Unchecked",
                                tint = if (isChecked) SoftEmerald else NightTextSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = itemText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isChecked) NightTextPrimary else NightTextSecondary,
                                fontWeight = if (isChecked) FontWeight.Medium else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuidedRehearsalPlayerCard(
    bedtimeFormatted: String,
    isPlaying: Boolean,
    isPreviewPlaying: Boolean,
    hindiTtsState: HindiTtsState,
    currentParagraphIndex: Int,
    progress: Float,
    onTogglePlayStop: () -> Unit,
    onPlayWithDimMode: () -> Unit,
    onEnableDimOverlay: () -> Unit,
    onTestHindiVoice: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stage_3_rehearsal_card"),
        colors = CardDefaults.cardColors(containerColor = DarkSlateCard),
        border = BorderStroke(1.dp, if (isPlaying || isPreviewPlaying) WarmAmber else DarkSlateBorder),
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
                Surface(
                    color = WarmAmberSurface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "STAGE 3 • BEDTIME ($bedtimeFormatted)",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmAmber,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.VolumeUp,
                        contentDescription = null,
                        tint = WarmAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Hindi Voice Guidance",
                        style = MaterialTheme.typography.labelSmall,
                        color = NightTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "3-Minute Guided Mental Rehearsal Player",
                style = MaterialTheme.typography.titleMedium,
                color = NightTextPrimary,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Calm Hindi relaxation audio before sleep. Offline availability depends on installed Hindi voice data.",
                style = MaterialTheme.typography.bodySmall,
                color = NightTextSecondary
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Voice Status UI Card: Ready / Unavailable / Initializing + Voice Name + Offline / Network Required / Not Verified
            HindiVoiceStatusPanel(hindiTtsState = hindiTtsState)

            Spacer(modifier = Modifier.height(14.dp))

            // Audio Progress Bar
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = WarmAmber,
                trackColor = DarkSlateElevated
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Primary Playback Controls + Dim Screen Mode
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onTogglePlayStop,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("btn_play_rehearsal"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isPlaying) WarmAmberDim else WarmAmber,
                        contentColor = OledBackground
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Stop Rehearsal" else "Play Rehearsal",
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPlaying) "Stop Audio" else "Play Rehearsal",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = {
                        if (!isPlaying) {
                            onPlayWithDimMode()
                        } else {
                            onEnableDimOverlay()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("btn_dim_screen_mode"),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = DarkSlateElevated,
                        contentColor = UltraDimAmberText
                    ),
                    border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DarkMode,
                        contentDescription = "Dim Screen Mode",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Dim Screen Mode",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Clearly visible Test Hindi Voice button (toggles stop if preview is currently playing)
            OutlinedButton(
                onClick = onTestHindiVoice,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_test_hindi_voice"),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (isPreviewPlaying) WarmAmberSurface else DarkSlateElevated,
                    contentColor = WarmAmber
                ),
                border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = if (isPreviewPlaying) Icons.Default.Stop else Icons.Default.VolumeUp,
                    contentDescription = if (isPreviewPlaying) "Stop Hindi Voice Preview" else "Test Hindi Voice",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isPreviewPlaying) "Stop Hindi Voice Preview" else "Test Hindi Voice",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Full Devanagari Hindi Playable Script Box with live paragraph highlighting
            Surface(
                color = DarkSlateElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, DarkSlateBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "HINDI GUIDED RELAXATION",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmAmber,
                        fontWeight = FontWeight.Bold
                    )

                    NeuroscienceConstants.REHEARSAL_PARAGRAPHS.forEachIndexed { index, paragraph ->
                        val isCurrent = isPlaying && currentParagraphIndex == index
                        Surface(
                            color = if (isCurrent) WarmAmberSurface else androidx.compose.ui.graphics.Color.Transparent,
                            shape = RoundedCornerShape(10.dp),
                            border = if (isCurrent) BorderStroke(1.dp, WarmAmber.copy(alpha = 0.6f)) else null
                        ) {
                            Text(
                                text = "\"$paragraph\"",
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Italic,
                                color = if (isCurrent) UltraDimAmberText else NightTextSecondary,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.padding(
                                    horizontal = if (isCurrent) 10.dp else 2.dp,
                                    vertical = if (isCurrent) 8.dp else 2.dp
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HindiVoiceStatusPanel(hindiTtsState: HindiTtsState) {
    val statusLabel: String
    val statusColor: androidx.compose.ui.graphics.Color
    val networkBadgeText: String?
    val networkBadgeColor: androidx.compose.ui.graphics.Color
    val selectedVoiceName: String?
    val helperInstruction: String?

    when (hindiTtsState) {
        is HindiTtsState.Initializing -> {
            statusLabel = "Hindi Voice: Initializing"
            statusColor = WarmAmber
            networkBadgeText = "Not Verified"
            networkBadgeColor = NightTextMuted
            selectedVoiceName = null
            helperInstruction = "Checking installed Hindi (hi-IN) voice packages on this device..."
        }
        is HindiTtsState.Ready -> {
            statusLabel = "Hindi Voice: Ready"
            statusColor = SoftEmerald
            selectedVoiceName = hindiTtsState.voiceName
            when (hindiTtsState.networkStatus) {
                VoiceNetworkStatus.OFFLINE_CONFIRMED -> {
                    networkBadgeText = "Offline"
                    networkBadgeColor = SoftEmerald
                    helperInstruction = null
                }
                VoiceNetworkStatus.NETWORK_REQUIRED -> {
                    networkBadgeText = "Network Required"
                    networkBadgeColor = WarmAmber
                    helperInstruction = hindiTtsState.infoMessage
                        ?: "Internet connection required. Download offline Hindi voice data in Android Text-to-Speech settings for offline use."
                }
                VoiceNetworkStatus.UNKNOWN -> {
                    networkBadgeText = "Not Verified"
                    networkBadgeColor = WarmAmber
                    helperInstruction = hindiTtsState.infoMessage
                        ?: "Hindi language active, but the device TTS engine did not report offline voice metadata."
                }
            }
        }
        is HindiTtsState.Unavailable -> {
            statusLabel = "Hindi Voice: Unavailable"
            statusColor = WarmAmber
            networkBadgeText = null
            networkBadgeColor = WarmAmber
            selectedVoiceName = null
            helperInstruction = hindiTtsState.errorMessage
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hindi_voice_status_panel"),
        color = DarkSlateElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = statusColor,
                    fontWeight = FontWeight.Bold
                )

                if (networkBadgeText != null) {
                    Surface(
                        color = networkBadgeColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, networkBadgeColor.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = networkBadgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = networkBadgeColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (!selectedVoiceName.isNullOrBlank()) {
                Text(
                    text = "Voice: $selectedVoiceName",
                    style = MaterialTheme.typography.labelSmall,
                    color = NightTextSecondary
                )
            }

            if (!helperInstruction.isNullOrBlank()) {
                Text(
                    text = helperInstruction,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hindiTtsState is HindiTtsState.Unavailable) UltraDimAmberText else NightTextSecondary
                )
            }
        }
    }
}

/**
 * Full-screen ultra-dim OLED black overlay for "Dim Screen Mode" during the 3-Minute Guided Mental Rehearsal,
 * allowing the user to close their eyes with zero light emission and tap anywhere to wake.
 */
@Composable
fun DimScreenRehearsalOverlay(
    isPlaying: Boolean,
    currentParagraphIndex: Int,
    onExitDimMode: () -> Unit,
    onTogglePlayStop: () -> Unit
) {
    val currentText = NeuroscienceConstants.REHEARSAL_PARAGRAPHS
        .getOrElse(currentParagraphIndex) { NeuroscienceConstants.REHEARSAL_PARAGRAPHS.first() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color(0xFF030407))
            .clickable { onExitDimMode() }
            .padding(28.dp)
            .testTag("dim_screen_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(WarmAmber.copy(alpha = 0.35f))
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "OLED DIM SCREEN MODE • EYES CLOSED",
                style = MaterialTheme.typography.labelSmall,
                color = WarmAmber.copy(alpha = 0.5f)
            )

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "\"$currentText\"",
                style = MaterialTheme.typography.titleMedium,
                color = UltraDimAmberText.copy(alpha = 0.45f),
                fontStyle = FontStyle.Italic,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Spacer(modifier = Modifier.height(36.dp))

            OutlinedButton(
                onClick = onTogglePlayStop,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    contentColor = WarmAmber.copy(alpha = 0.55f)
                ),
                border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.3f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = if (isPlaying) "Pause Audio" else "Resume Audio",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Tap anywhere on screen to exit Dim Mode",
                style = MaterialTheme.typography.bodySmall,
                color = NightTextMuted.copy(alpha = 0.45f)
            )
        }
    }
}
