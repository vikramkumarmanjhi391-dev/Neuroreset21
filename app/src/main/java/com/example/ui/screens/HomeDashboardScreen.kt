package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.SelfImprovement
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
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
import com.example.viewmodel.DayCellModel
import com.example.viewmodel.getPhaseInfoForDay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeDashboardScreen(
    uiState: DashboardUiState,
    onJumpToEmergencyReset: () -> Unit,
    onJumpToNightProtocol: () -> Unit,
    onLogCleanNightForDay: (Int) -> Unit,
    onLogSlipForDay: (Int, Set<String>) -> Unit,
    onResetDayLog: (Int) -> Unit
) {
    var selectedPhasePreview by remember(uiState.phaseInfo.phaseNumber) {
        mutableStateOf(uiState.phaseInfo.phaseNumber)
    }
    var inspectedDayCell by remember { mutableStateOf<DayCellModel?>(null) }

    val displayedPhase = remember(selectedPhasePreview, uiState.currentDay) {
        when (selectedPhasePreview) {
            1 -> getPhaseInfoForDay(1)
            2 -> getPhaseInfoForDay(8)
            else -> getPhaseInfoForDay(15)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBackground)
            .testTag("home_dashboard_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Current Day & 21-Day Starter Routine Phase Banner
        item {
            CurrentDayPhaseBannerCard(
                currentDay = uiState.currentDay,
                totalCheckIns = uiState.totalCheckInsCount,
                activePhaseNumber = uiState.phaseInfo.phaseNumber,
                selectedPhaseNumber = selectedPhasePreview,
                displayedPhase = displayedPhase,
                onSelectPhasePreview = { selectedPhasePreview = it }
            )
        }

        // 2. Quick Action Card: Calm Breathing Reset & Review Tonight's Routine
        item {
            QuickActionCard(
                onJumpToEmergencyReset = onJumpToEmergencyReset,
                onJumpToNightProtocol = onJumpToNightProtocol
            )
        }

        // 3. Honest Routine Check-In Summary Card
        item {
            RoutineCheckInSummaryCard(
                totalCheckInsCount = uiState.totalCheckInsCount,
                routineFollowedCount = uiState.routineFollowedCount,
                routineNeedsAdjustmentCount = uiState.routineNeedsAdjustmentCount,
                unrecordedDaysCount = uiState.unrecordedDaysCount
            )
        }

        // 4. 21-Day Interactive Routine Check-In Grid
        item {
            Interactive21DayGridCard(
                daysGrid = uiState.daysGrid,
                currentDay = uiState.currentDay,
                onDayCellClick = { cell ->
                    inspectedDayCell = cell
                }
            )
        }
    }

    // Bottom Sheet to inspect or record a check-in for any day from the 21-Day Grid
    inspectedDayCell?.let { cell ->
        val normalizedStatus = cell.status.normalized()
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var showAdjustmentContextPicker by remember(cell.dayNumber) {
            mutableStateOf(normalizedStatus == DayStatus.ROUTINE_NEEDS_ADJUSTMENT)
        }
        val initialTags = remember(cell.log?.rootCauseTagsCsv) {
            cell.log?.rootCauseTagsCsv
                ?.split(",")
                ?.mapNotNull { NeuroscienceConstants.normalizeContextTag(it) }
                ?.toSet()
                ?: emptySet()
        }
        var selectedTags by remember(cell.dayNumber) { mutableStateOf(initialTags) }

        ModalBottomSheet(
            onDismissRequest = { inspectedDayCell = null },
            sheetState = sheetState,
            containerColor = DarkSlateCard,
            contentColor = NightTextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Day ${cell.dayNumber} of 21 • Routine Check-in",
                            style = MaterialTheme.typography.titleLarge,
                            color = NightTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        val phaseForDay = getPhaseInfoForDay(cell.dayNumber)
                        Text(
                            text = phaseForDay.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = NightTextSecondary
                        )
                    }

                    val statusBadgeText = normalizedStatus.displayLabel
                    val statusColor = when (normalizedStatus) {
                        DayStatus.ROUTINE_FOLLOWED -> SoftEmerald
                        DayStatus.ROUTINE_NEEDS_ADJUSTMENT -> WarmAmber
                        else -> NightTextMuted
                    }
                    Surface(
                        color = statusColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = statusBadgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            onLogCleanNightForDay(cell.dayNumber)
                            inspectedDayCell = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("sheet_routine_followed_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SoftEmerald,
                            contentColor = OledBackground
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Routine Followed",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Routine Followed",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = { showAdjustmentContextPicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("sheet_routine_adjustment_btn"),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (showAdjustmentContextPicker) WarmAmberSurface else Color.Transparent,
                            contentColor = WarmAmber
                        ),
                        border = BorderStroke(1.dp, WarmAmber),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = "Routine Needs Adjustment",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Routine Needs Adjustment",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                AnimatedVisibility(visible = showAdjustmentContextPicker) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                    ) {
                        Surface(
                            color = WarmAmberSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "One difficult night does not mean failure or lost progress. You can record optional context below if helpful.",
                                style = MaterialTheme.typography.bodySmall,
                                color = UltraDimAmberText,
                                modifier = Modifier.padding(12.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = NeuroscienceConstants.OPTIONAL_CONTEXT_SECTION_LABEL,
                            style = MaterialTheme.typography.labelLarge,
                            color = NightTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = NeuroscienceConstants.OPTIONAL_CONTEXT_NOTE_TEXT,
                            style = MaterialTheme.typography.bodySmall,
                            color = NightTextSecondary
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NeuroscienceConstants.OPTIONAL_CONTEXT_TAGS.forEach { tag ->
                                val isSelected = selectedTags.contains(tag)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedTags = if (isSelected) {
                                            selectedTags - tag
                                        } else {
                                            selectedTags + tag
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = tag,
                                            style = MaterialTheme.typography.bodySmall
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
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = {
                                onLogSlipForDay(cell.dayNumber, selectedTags)
                                inspectedDayCell = null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_sheet_checkin_btn"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WarmAmber,
                                contentColor = OledBackground
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "Save Check-in",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (normalizedStatus != DayStatus.UPCOMING) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            onResetDayLog(cell.dayNumber)
                            inspectedDayCell = null
                        },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(
                            text = "Clear Day ${cell.dayNumber} Check-in",
                            style = MaterialTheme.typography.labelMedium,
                            color = NightTextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun CurrentDayPhaseBannerCard(
    currentDay: Int,
    totalCheckIns: Int,
    activePhaseNumber: Int,
    selectedPhaseNumber: Int,
    displayedPhase: com.example.viewmodel.PhaseInfo,
    onSelectPhasePreview: (Int) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("phase_banner_card"),
        colors = CardDefaults.cardColors(containerColor = DarkSlateCard),
        border = BorderStroke(1.dp, DarkSlateBorder),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_synapse_1795840206395),
                    contentDescription = "Calm Night Routine Illustration",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.65f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    OledBackground.copy(alpha = 0.25f),
                                    DarkSlateCard.copy(alpha = 0.96f)
                                )
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Surface(
                            color = SoftEmeraldSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, SoftEmerald.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NightlightRound,
                                    contentDescription = null,
                                    tint = SoftEmerald,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "21-DAY SLEEP ROUTINE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoftEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Day $currentDay of 21",
                            style = MaterialTheme.typography.displayMedium,
                            color = NightTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Surface(
                        color = DarkSlateElevated.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, DarkSlateBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "$totalCheckIns / 21",
                                style = MaterialTheme.typography.titleLarge,
                                color = SoftEmerald,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Check-ins Recorded",
                                style = MaterialTheme.typography.labelSmall,
                                color = NightTextSecondary
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val phaseLabels = listOf(
                        1 to "Days 1–7",
                        2 to "Days 8–14",
                        3 to "Days 15–21"
                    )
                    phaseLabels.forEach { (num, label) ->
                        val isSelected = selectedPhaseNumber == num
                        val isCurrentActive = activePhaseNumber == num
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectPhasePreview(num) }
                                .testTag("phase_pill_$num"),
                            color = when {
                                isSelected && num == 2 -> WarmAmberSurface
                                isSelected -> SoftEmeraldSurface
                                else -> DarkSlateElevated
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isSelected && num == 2 -> WarmAmber
                                    isSelected -> SoftEmerald
                                    isCurrentActive -> SoftEmerald.copy(alpha = 0.4f)
                                    else -> DarkSlateBorder
                                }
                            )
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    isSelected && num == 2 -> WarmAmber
                                    isSelected -> SoftEmerald
                                    else -> NightTextSecondary
                                },
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = displayedPhase.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (displayedPhase.phaseNumber == 2) WarmAmber else SoftEmerald,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = displayedPhase.focusSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = NightTextPrimary
                )

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("program_starting_period_note"),
                    color = DarkSlateElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, DarkSlateBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Program Note",
                            tint = NightTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = displayedPhase.programNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = NightTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    onJumpToEmergencyReset: () -> Unit,
    onJumpToNightProtocol: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_action_card"),
        colors = CardDefaults.cardColors(containerColor = DarkSlateCard),
        border = BorderStroke(1.dp, DarkSlateBorder),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "QUICK ROUTINE ACTIONS",
                style = MaterialTheme.typography.labelMedium,
                color = NightTextSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onJumpToEmergencyReset,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("btn_emergency_urge_reset"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WarmAmber,
                        contentColor = OledBackground
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SelfImprovement,
                        contentDescription = "Calm Breathing Reset",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Calm Breathing Reset",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onJumpToNightProtocol,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("btn_start_night_protocol"),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = DarkSlateElevated,
                        contentColor = SoftEmerald
                    ),
                    border = BorderStroke(1.dp, SoftEmerald.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.NightlightRound,
                        contentDescription = "Review Tonight's Routine",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Review Tonight's Routine",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun RoutineCheckInSummaryCard(
    totalCheckInsCount: Int,
    routineFollowedCount: Int,
    routineNeedsAdjustmentCount: Int,
    unrecordedDaysCount: Int
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("routine_checkin_summary_card"),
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
                    Icon(
                        imageVector = Icons.Default.FactCheck,
                        contentDescription = null,
                        tint = SoftEmerald,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "MY ROUTINE CHECK-IN SUMMARY",
                        style = MaterialTheme.typography.titleMedium,
                        color = NightTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Self-Reported",
                    style = MaterialTheme.typography.labelSmall,
                    color = NightTextMuted
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            SummaryStatRow(
                label = "Total check-ins recorded",
                valueText = "$totalCheckInsCount of 21 days",
                valueColor = NightTextPrimary,
                testTag = "summary_total_checkins"
            )

            HorizontalDivider(
                color = DarkSlateBorder,
                modifier = Modifier.padding(vertical = 10.dp)
            )

            SummaryStatRow(
                label = "Routine Followed",
                valueText = "$routineFollowedCount",
                valueColor = SoftEmerald,
                testTag = "summary_routine_followed"
            )

            HorizontalDivider(
                color = DarkSlateBorder,
                modifier = Modifier.padding(vertical = 10.dp)
            )

            SummaryStatRow(
                label = "Routine Needs Adjustment",
                valueText = "$routineNeedsAdjustmentCount",
                valueColor = WarmAmber,
                testTag = "summary_routine_needs_adjustment"
            )

            HorizontalDivider(
                color = DarkSlateBorder,
                modifier = Modifier.padding(vertical = 10.dp)
            )

            SummaryStatRow(
                label = "Days with no recorded check-in",
                valueText = "$unrecordedDaysCount",
                valueColor = NightTextSecondary,
                testTag = "summary_unrecorded_days"
            )

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                color = DarkSlateElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, DarkSlateBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("routine_summary_disclaimer")
            ) {
                Text(
                    text = NeuroscienceConstants.ROUTINE_SUMMARY_DISCLAIMER_TEXT,
                    style = MaterialTheme.typography.bodySmall,
                    color = NightTextSecondary,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun SummaryStatRow(
    label: String,
    valueText: String,
    valueColor: Color,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = NightTextSecondary
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.titleMedium,
            color = valueColor,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun Interactive21DayGridCard(
    daysGrid: List<DayCellModel>,
    currentDay: Int,
    onDayCellClick: (DayCellModel) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("interactive_21_day_grid_card"),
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
                        text = "21-Day Routine Check-In Log",
                        style = MaterialTheme.typography.titleMedium,
                        color = NightTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tap any day to record or review your routine check-in",
                        style = MaterialTheme.typography.bodySmall,
                        color = NightTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Legend Row: Routine Followed (emerald), Routine Needs Adjustment (soft amber), No Check-in
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(color = SoftEmerald, label = "Routine Followed")
                LegendDot(color = WarmAmber, label = "Routine Needs Adjustment")
                LegendDot(color = DarkSlateBorder, label = "No Check-in")
            }

            Spacer(modifier = Modifier.height(14.dp))

            val weeks = daysGrid.chunked(7)
            val weekTitles = listOf(
                "DAYS 1–7 • NOTICE YOUR ROUTINE",
                "DAYS 8–14 • TRY SMALL ADJUSTMENTS",
                "DAYS 15–21 • CONTINUE WHAT HELPS"
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                weeks.forEachIndexed { weekIndex, weekCells ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = weekTitles.getOrElse(weekIndex) { "" },
                            style = MaterialTheme.typography.labelSmall,
                            color = NightTextMuted
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            weekCells.forEach { cell ->
                                val normalizedStatus = cell.status.normalized()
                                val isCurrentDay = cell.dayNumber == currentDay
                                val bgColor = when (normalizedStatus) {
                                    DayStatus.ROUTINE_FOLLOWED -> SoftEmeraldSurface
                                    DayStatus.ROUTINE_NEEDS_ADJUSTMENT -> WarmAmberSurface
                                    else -> DarkSlateElevated
                                }
                                val borderColor = when {
                                    normalizedStatus == DayStatus.ROUTINE_FOLLOWED -> SoftEmerald
                                    normalizedStatus == DayStatus.ROUTINE_NEEDS_ADJUSTMENT -> WarmAmber
                                    isCurrentDay -> WarmAmber.copy(alpha = 0.75f)
                                    else -> DarkSlateBorder
                                }
                                val textColor = when (normalizedStatus) {
                                    DayStatus.ROUTINE_FOLLOWED -> SoftEmerald
                                    DayStatus.ROUTINE_NEEDS_ADJUSTMENT -> WarmAmber
                                    else -> if (isCurrentDay) NightTextPrimary else NightTextSecondary
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(bgColor)
                                        .border(
                                            width = if (isCurrentDay) 1.8.dp else 1.dp,
                                            color = borderColor,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onDayCellClick(cell) }
                                        .testTag("day_cell_${cell.dayNumber}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = "${cell.dayNumber}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = textColor,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (normalizedStatus != DayStatus.UPCOMING) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(textColor)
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
    }
}

@Composable
private fun LegendDot(
    color: Color,
    label: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = NightTextSecondary
        )
    }
}
