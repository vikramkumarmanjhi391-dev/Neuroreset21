package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.data.DailyLogEntity
import com.example.data.DayStatus
import com.example.data.NeuroscienceConstants
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.NeuroResetTokens
import com.example.ui.theme.UltraDimAmberText
import com.example.viewmodel.DashboardUiState
import com.example.viewmodel.DayCellModel
import com.example.viewmodel.NeuroResetViewModel
import com.example.viewmodel.PhaseInfo
import com.example.viewmodel.getPhaseInfoForDay
import java.util.Locale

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
    var inspectedDayCell by remember { mutableStateOf<DayCellModel?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NeuroResetTokens.Colors.Background)
            .testTag("home_dashboard_list"),
        contentPadding = PaddingValues(
            horizontal = NeuroResetTokens.Spacing.ScreenMargin,
            vertical = NeuroResetTokens.Spacing.Standard
        ),
        verticalArrangement = Arrangement.spacedBy(NeuroResetTokens.Spacing.Section)
    ) {
        // 1. Compact Day Hero
        item {
            HomeDayHero(
                currentDay = uiState.currentDay,
                phaseInfo = uiState.phaseInfo,
                daysGrid = uiState.daysGrid
            )
        }

        // 2. Primary Action — Tonight's Routine (+ compact secondary Calm Reset)
        item {
            TonightRoutineCard(
                onOpenNightRoutine = onJumpToNightProtocol,
                onOpenCalmReset = onJumpToEmergencyReset
            )
        }

        // 3. Compact 2x2 Routine Check-in Summary
        item {
            CompactRoutineSummary(
                totalCheckInsCount = uiState.totalCheckInsCount,
                routineFollowedCount = uiState.routineFollowedCount,
                routineNeedsAdjustmentCount = uiState.routineNeedsAdjustmentCount,
                unrecordedDaysCount = uiState.unrecordedDaysCount
            )
        }

        // 4. Compact 21-Day Tracker (3x7 Calendar-Style Grid)
        item {
            Mini21DayTracker(
                daysGrid = uiState.daysGrid,
                currentDay = uiState.currentDay,
                onDayCellClick = { cell -> inspectedDayCell = cell }
            )
        }
    }

    // Preserve existing Bottom Sheet & neutral check-in logging options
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
            containerColor = NeuroResetTokens.Colors.PrimarySurface,
            contentColor = NeuroResetTokens.Colors.PrimaryText
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = NeuroResetTokens.Spacing.Standard,
                        vertical = NeuroResetTokens.Spacing.Compact
                    )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Day ${cell.dayNumber} of 21 • Routine Check-in",
                            style = NeuroResetTokens.TypographyScale.SectionHeading,
                            color = NeuroResetTokens.Colors.PrimaryText
                        )
                        val phaseForDay = getPhaseInfoForDay(cell.dayNumber)
                        Spacer(modifier = Modifier.height(NeuroResetTokens.Spacing.ExtraSmall))
                        Text(
                            text = phaseForDay.title,
                            style = NeuroResetTokens.TypographyScale.SupportingLabel,
                            color = NeuroResetTokens.Colors.SecondaryText
                        )
                    }

                    Spacer(modifier = Modifier.width(NeuroResetTokens.Spacing.Compact))

                    val statusBadgeText = normalizedStatus.displayLabel
                    val statusColor = when (normalizedStatus) {
                        DayStatus.ROUTINE_FOLLOWED -> NeuroResetTokens.Colors.RoutineFollowed
                        DayStatus.ROUTINE_NEEDS_ADJUSTMENT -> NeuroResetTokens.Colors.RoutineAdjustment
                        else -> NeuroResetTokens.Colors.MutedText
                    }
                    Surface(
                        color = statusColor.copy(alpha = 0.14f),
                        shape = NeuroResetTokens.Shapes.CompactTile,
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = statusBadgeText,
                            style = NeuroResetTokens.TypographyScale.SupportingLabel,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(NeuroResetTokens.Spacing.Standard))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(NeuroResetTokens.Spacing.Compact)
                ) {
                    Button(
                        onClick = {
                            onLogCleanNightForDay(cell.dayNumber)
                            inspectedDayCell = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = NeuroResetTokens.Spacing.MinTouchTarget)
                            .testTag("sheet_routine_followed_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeuroResetTokens.Colors.RoutineFollowed,
                            contentColor = NeuroResetTokens.Colors.Background
                        ),
                        shape = NeuroResetTokens.Shapes.Button
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Routine Followed",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Routine Followed",
                            style = NeuroResetTokens.TypographyScale.ButtonLabel
                        )
                    }

                    OutlinedButton(
                        onClick = { showAdjustmentContextPicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = NeuroResetTokens.Spacing.MinTouchTarget)
                            .testTag("sheet_routine_adjustment_btn"),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (showAdjustmentContextPicker) {
                                NeuroResetTokens.Colors.RoutineAdjustmentSubtle
                            } else {
                                Color.Transparent
                            },
                            contentColor = NeuroResetTokens.Colors.RoutineAdjustment
                        ),
                        border = BorderStroke(1.dp, NeuroResetTokens.Colors.RoutineAdjustment),
                        shape = NeuroResetTokens.Shapes.Button
                    ) {
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = "Routine Needs Adjustment",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Routine Needs Adjustment",
                            style = NeuroResetTokens.TypographyScale.ButtonLabel
                        )
                    }
                }

                AnimatedVisibility(visible = showAdjustmentContextPicker) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = NeuroResetTokens.Spacing.Standard)
                    ) {
                        Surface(
                            color = NeuroResetTokens.Colors.RoutineAdjustmentSubtle,
                            shape = NeuroResetTokens.Shapes.CompactTile,
                            border = BorderStroke(
                                1.dp,
                                NeuroResetTokens.Colors.RoutineAdjustment.copy(alpha = 0.35f)
                            )
                        ) {
                            Text(
                                text = "One difficult night does not mean failure or lost progress. You can record optional context below if helpful.",
                                style = NeuroResetTokens.TypographyScale.SupportingLabel,
                                color = UltraDimAmberText,
                                modifier = Modifier.padding(12.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(NeuroResetTokens.Spacing.Medium))

                        Text(
                            text = NeuroscienceConstants.OPTIONAL_CONTEXT_SECTION_LABEL,
                            style = NeuroResetTokens.TypographyScale.ButtonLabel,
                            color = NeuroResetTokens.Colors.PrimaryText
                        )

                        Spacer(modifier = Modifier.height(NeuroResetTokens.Spacing.ExtraSmall))

                        Text(
                            text = NeuroscienceConstants.OPTIONAL_CONTEXT_NOTE_TEXT,
                            style = NeuroResetTokens.TypographyScale.SupportingLabel,
                            color = NeuroResetTokens.Colors.SecondaryText
                        )

                        Spacer(modifier = Modifier.height(NeuroResetTokens.Spacing.Compact))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(NeuroResetTokens.Spacing.Compact),
                            verticalArrangement = Arrangement.spacedBy(NeuroResetTokens.Spacing.Compact)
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
                                            style = NeuroResetTokens.TypographyScale.SupportingLabel
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NeuroResetTokens.Colors.RoutineAdjustmentSubtle,
                                        selectedLabelColor = NeuroResetTokens.Colors.RoutineAdjustment,
                                        containerColor = NeuroResetTokens.Colors.ElevatedSurface,
                                        labelColor = NeuroResetTokens.Colors.SecondaryText
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isSelected,
                                        borderColor = NeuroResetTokens.Colors.SubtleBorder,
                                        selectedBorderColor = NeuroResetTokens.Colors.RoutineAdjustment
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(NeuroResetTokens.Spacing.Standard))

                        Button(
                            onClick = {
                                onLogSlipForDay(cell.dayNumber, selectedTags)
                                inspectedDayCell = null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = NeuroResetTokens.Spacing.MinTouchTarget)
                                .testTag("save_sheet_checkin_btn"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeuroResetTokens.Colors.PrimaryAccent,
                                contentColor = NeuroResetTokens.Colors.Background
                            ),
                            shape = NeuroResetTokens.Shapes.Button
                        ) {
                            Text(
                                text = "Save Check-in",
                                style = NeuroResetTokens.TypographyScale.ButtonLabel
                            )
                        }
                    }
                }

                if (normalizedStatus != DayStatus.UPCOMING) {
                    Spacer(modifier = Modifier.height(NeuroResetTokens.Spacing.Compact))
                    TextButton(
                        onClick = {
                            onResetDayLog(cell.dayNumber)
                            inspectedDayCell = null
                        },
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .heightIn(min = NeuroResetTokens.Spacing.MinTouchTarget)
                    ) {
                        Text(
                            text = "Clear Day ${cell.dayNumber} Check-in",
                            style = NeuroResetTokens.TypographyScale.SupportingLabel,
                            color = NeuroResetTokens.Colors.MutedText
                        )
                    }
                }

                Spacer(modifier = Modifier.height(NeuroResetTokens.Spacing.Standard))
            }
        }
    }
}

/**
 * A. Compact Day Hero
 * Displays Day XX of 21, the current phase label, one short phase description,
 * and a subtle visual 21-day starter-period indicator without decorative artwork or clutter.
 */
@Composable
fun HomeDayHero(
    currentDay: Int,
    phaseInfo: PhaseInfo,
    daysGrid: List<DayCellModel>,
    modifier: Modifier = Modifier
) {
    val formattedDayNumber = String.format(Locale.US, "%02d", currentDay.coerceIn(1, 21))

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("phase_banner_card"),
        color = NeuroResetTokens.Colors.PrimarySurface,
        shape = NeuroResetTokens.Shapes.HeroSurface,
        border = BorderStroke(1.dp, NeuroResetTokens.Colors.SubtleBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(NeuroResetTokens.Spacing.Standard)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Day $formattedDayNumber of 21",
                    style = NeuroResetTokens.TypographyScale.MainDayHeading,
                    color = NeuroResetTokens.Colors.PrimaryText
                )

                Surface(
                    color = NeuroResetTokens.Colors.ElevatedSurface,
                    shape = NeuroResetTokens.Shapes.Pill,
                    border = BorderStroke(1.dp, NeuroResetTokens.Colors.SubtleBorder)
                ) {
                    Text(
                        text = "Phase ${phaseInfo.phaseNumber} of 3",
                        style = NeuroResetTokens.TypographyScale.SupportingLabel,
                        color = NeuroResetTokens.Colors.PrimaryAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(NeuroResetTokens.Spacing.Compact))

            Text(
                text = phaseInfo.title,
                style = NeuroResetTokens.TypographyScale.CardTitle,
                color = NeuroResetTokens.Colors.PrimaryText
            )

            Spacer(modifier = Modifier.height(NeuroResetTokens.Spacing.ExtraSmall))

            Text(
                text = phaseInfo.focusSubtitle,
                style = NeuroResetTokens.TypographyScale.Body,
                color = NeuroResetTokens.Colors.SecondaryText
            )

            Spacer(modifier = Modifier.height(NeuroResetTokens.Spacing.Standard))

            // Subtle visual indication of the 21-day starter program
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentDescription = "21-day program indicator, currently on day $currentDay"
                    },
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (day in 1..21) {
                    val cellStatus = daysGrid.getOrNull(day - 1)?.status?.normalized() ?: DayStatus.UPCOMING
                    val isCurrent = day == currentDay
                    val segmentColor = when {
                        cellStatus == DayStatus.ROUTINE_FOLLOWED -> NeuroResetTokens.Colors.RoutineFollowed
                        cellStatus == DayStatus.ROUTINE_NEEDS_ADJUSTMENT -> NeuroResetTokens.Colors.RoutineAdjustment
                        isCurrent -> NeuroResetTokens.Colors.PrimaryAccent
                        else -> NeuroResetTokens.Colors.SubtleBorder
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(if (isCurrent) 6.dp else 4.dp)
                            .clip(NeuroResetTokens.Shapes.Pill)
                            .background(segmentColor)
                    )
                }
            }

            Spacer(modifier = Modifier.height(NeuroResetTokens.Spacing.Compact))

            Text(
                text = phaseInfo.programNote,
                style = NeuroResetTokens.TypographyScale.SupportingLabel,
                color = NeuroResetTokens.Colors.MutedText,
                modifier = Modifier.testTag("program_starting_period_note")
            )
        }
    }
}

/**
 * B. Primary Action — Tonight's Routine
 * Highlights "Open Night Routine" as the clear primary action while keeping a compact,
 * non-competing secondary action for "Calm Reset".
 */
@Composable
fun TonightRoutineCard(
    onOpenNightRoutine: () -> Unit,
    onOpenCalmReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("quick_action_card"),
        color = NeuroResetTokens.Colors.PrimarySurface,
        shape = NeuroResetTokens.Shapes.StandardCard,
        border = BorderStroke(1.dp, NeuroResetTokens.Colors.SubtleBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(NeuroResetTokens.Spacing.Standard)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(NeuroResetTokens.Shapes.CompactTile)
                        .background(NeuroResetTokens.Colors.PrimaryAccentSubtle),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.NightlightRound,
                        contentDescription = null,
                        tint = NeuroResetTokens.Colors.PrimaryAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(NeuroResetTokens.Spacing.Medium))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tonight's Routine",
                        style = NeuroResetTokens.TypographyScale.SectionHeading,
                        color = NeuroResetTokens.Colors.PrimaryText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Review your evening wind-down checklist and optional Hindi guided relaxation.",
                        style = NeuroResetTokens.TypographyScale.Body,
                        color = NeuroResetTokens.Colors.SecondaryText
                    )
                }
            }

            Spacer(modifier = Modifier.height(NeuroResetTokens.Spacing.Standard))

            Button(
                onClick = onOpenNightRoutine,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = NeuroResetTokens.Spacing.MinTouchTarget)
                    .testTag("btn_start_night_protocol"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeuroResetTokens.Colors.PrimaryAccent,
                    contentColor = NeuroResetTokens.Colors.Background
                ),
                shape = NeuroResetTokens.Shapes.Button
            ) {
                Icon(
                    imageVector = Icons.Default.NightlightRound,
                    contentDescription = "Open Night Routine",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(NeuroResetTokens.Spacing.Compact))
                Text(
                    text = "Open Night Routine",
                    style = NeuroResetTokens.TypographyScale.ButtonLabel
                )
            }

            Spacer(modifier = Modifier.height(NeuroResetTokens.Spacing.Compact))

            // Secondary, compact Calm Reset action that does not visually compete with primary CTA
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = NeuroResetTokens.Spacing.MinTouchTarget)
                    .clip(NeuroResetTokens.Shapes.Button)
                    .clickable(onClick = onOpenCalmReset)
                    .testTag("btn_emergency_urge_reset"),
                color = NeuroResetTokens.Colors.ElevatedSurface,
                shape = NeuroResetTokens.Shapes.Button
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SelfImprovement,
                            contentDescription = "Calm Reset",
                            tint = NeuroResetTokens.Colors.SecondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(NeuroResetTokens.Spacing.Compact))
                        Text(
                            text = "Need a brief pause right now?",
                            style = NeuroResetTokens.TypographyScale.SupportingLabel,
                            color = NeuroResetTokens.Colors.SecondaryText
                        )
                    }
                    Spacer(modifier = Modifier.width(NeuroResetTokens.Spacing.Compact))
                    Text(
                        text = "Calm Reset",
                        style = NeuroResetTokens.TypographyScale.ButtonLabel,
                        color = NeuroResetTokens.Colors.PrimaryText
                    )
                }
            }
        }
    }
}

/**
 * C. Routine Check-in Summary
 * Clean 2x2 responsive statistics grid backed strictly by user-recorded check-ins.
 */
@Composable
fun CompactRoutineSummary(
    totalCheckInsCount: Int,
    routineFollowedCount: Int,
    routineNeedsAdjustmentCount: Int,
    unrecordedDaysCount: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("routine_checkin_summary_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "MY ROUTINE CHECK-IN SUMMARY",
                style = NeuroResetTokens.TypographyScale.SupportingLabel,
                color = NeuroResetTokens.Colors.SecondaryText,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Self-Reported",
                style = NeuroResetTokens.TypographyScale.SupportingLabel,
                color = NeuroResetTokens.Colors.MutedText
            )
        }

        Spacer(modifier = Modifier.height(NeuroResetTokens.Spacing.Compact))

        // Row 1 of 2x2 Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(NeuroResetTokens.Spacing.Compact)
        ) {
            RoutineStatistic(
                modifier = Modifier.weight(1f),
                valueText = "$totalCheckInsCount / 21",
                label = "Total Check-ins",
                valueColor = NeuroResetTokens.Colors.PrimaryText,
                testTag = "summary_total_checkins"
            )
            RoutineStatistic(
                modifier = Modifier.weight(1f),
                valueText = "$routineFollowedCount",
                label = "Routine Followed",
                valueColor = NeuroResetTokens.Colors.RoutineFollowed,
                indicatorColor = NeuroResetTokens.Colors.RoutineFollowed,
                testTag = "summary_routine_followed"
            )
        }

        Spacer(modifier = Modifier.height(NeuroResetTokens.Spacing.Compact))

        // Row 2 of 2x2 Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(NeuroResetTokens.Spacing.Compact)
        ) {
            RoutineStatistic(
                modifier = Modifier.weight(1f),
                valueText = "$routineNeedsAdjustmentCount",
                label = "Needs Adjustment",
                valueColor = NeuroResetTokens.Colors.RoutineAdjustment,
                indicatorColor = NeuroResetTokens.Colors.RoutineAdjustment,
                testTag = "summary_routine_needs_adjustment"
            )
            RoutineStatistic(
                modifier = Modifier.weight(1f),
                valueText = "$unrecordedDaysCount",
                label = "No Check-in",
                valueColor = NeuroResetTokens.Colors.SecondaryText,
                testTag = "summary_unrecorded_days"
            )
        }

        Spacer(modifier = Modifier.height(NeuroResetTokens.Spacing.Compact))

        Text(
            text = NeuroscienceConstants.ROUTINE_SUMMARY_DISCLAIMER_TEXT,
            style = NeuroResetTokens.TypographyScale.SupportingLabel,
            color = NeuroResetTokens.Colors.MutedText,
            modifier = Modifier.testTag("routine_summary_disclaimer")
        )
    }
}

/**
 * Reusable compact statistic tile for the 2x2 summary grid.
 */
@Composable
fun RoutineStatistic(
    valueText: String,
    label: String,
    valueColor: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    indicatorColor: Color? = null
) {
    Surface(
        modifier = modifier.testTag(testTag),
        color = NeuroResetTokens.Colors.PrimarySurface,
        shape = NeuroResetTokens.Shapes.StandardCard,
        border = BorderStroke(1.dp, NeuroResetTokens.Colors.SubtleBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (indicatorColor != null) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(indicatorColor)
                    )
                }
                Text(
                    text = valueText,
                    style = NeuroResetTokens.TypographyScale.StatValue,
                    color = valueColor
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = NeuroResetTokens.TypographyScale.SupportingLabel,
                color = NeuroResetTokens.Colors.SecondaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * D. Compact 21-Day Tracker
 * Clean calendar-style 3x7 grid with accessible 48dp touch targets and clear status indicators.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Mini21DayTracker(
    daysGrid: List<DayCellModel>,
    currentDay: Int,
    onDayCellClick: (DayCellModel) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("interactive_21_day_grid_card"),
        color = NeuroResetTokens.Colors.PrimarySurface,
        shape = NeuroResetTokens.Shapes.StandardCard,
        border = BorderStroke(1.dp, NeuroResetTokens.Colors.SubtleBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(NeuroResetTokens.Spacing.Standard)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "21-Day Routine Tracker",
                    style = NeuroResetTokens.TypographyScale.SectionHeading,
                    color = NeuroResetTokens.Colors.PrimaryText
                )
                Text(
                    text = "Tap day to check in",
                    style = NeuroResetTokens.TypographyScale.SupportingLabel,
                    color = NeuroResetTokens.Colors.MutedText
                )
            }

            Spacer(modifier = Modifier.height(NeuroResetTokens.Spacing.Medium))

            // Compact 3x7 Calendar-Style Grid
            val weeks = daysGrid.chunked(7)
            Column(
                verticalArrangement = Arrangement.spacedBy(NeuroResetTokens.Spacing.Compact)
            ) {
                weeks.forEach { weekCells ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(NeuroResetTokens.Spacing.Compact)
                    ) {
                        weekCells.forEach { cell ->
                            DayStatusIndicator(
                                modifier = Modifier.weight(1f),
                                cell = cell,
                                isCurrentDay = cell.dayNumber == currentDay,
                                onClick = { onDayCellClick(cell) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(NeuroResetTokens.Spacing.Medium))

            // Compact Legend
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(NeuroResetTokens.Spacing.Standard),
                verticalArrangement = Arrangement.spacedBy(NeuroResetTokens.Spacing.ExtraSmall)
            ) {
                TrackerLegendItem(
                    color = NeuroResetTokens.Colors.RoutineFollowed,
                    label = "Followed"
                )
                TrackerLegendItem(
                    color = NeuroResetTokens.Colors.RoutineAdjustment,
                    label = "Needs Adjustment"
                )
                TrackerLegendItem(
                    color = NeuroResetTokens.Colors.SubtleBorder,
                    label = "No Check-in"
                )
            }
        }
    }
}

/**
 * Reusable single day cell inside the 3x7 tracker with minimum 48dp touch target.
 */
@Composable
fun DayStatusIndicator(
    cell: DayCellModel,
    isCurrentDay: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val normalizedStatus = cell.status.normalized()

    val backgroundColor = when (normalizedStatus) {
        DayStatus.ROUTINE_FOLLOWED -> NeuroResetTokens.Colors.RoutineFollowedSubtle
        DayStatus.ROUTINE_NEEDS_ADJUSTMENT -> NeuroResetTokens.Colors.RoutineAdjustmentSubtle
        else -> NeuroResetTokens.Colors.ElevatedSurface
    }

    val borderColor = when {
        isCurrentDay -> NeuroResetTokens.Colors.PrimaryAccent
        normalizedStatus == DayStatus.ROUTINE_FOLLOWED ->
            NeuroResetTokens.Colors.RoutineFollowed.copy(alpha = 0.55f)
        normalizedStatus == DayStatus.ROUTINE_NEEDS_ADJUSTMENT ->
            NeuroResetTokens.Colors.RoutineAdjustment.copy(alpha = 0.55f)
        else -> NeuroResetTokens.Colors.SubtleBorder
    }

    val textColor = when (normalizedStatus) {
        DayStatus.ROUTINE_FOLLOWED -> NeuroResetTokens.Colors.RoutineFollowed
        DayStatus.ROUTINE_NEEDS_ADJUSTMENT -> NeuroResetTokens.Colors.RoutineAdjustment
        else -> if (isCurrentDay) {
            NeuroResetTokens.Colors.PrimaryText
        } else {
            NeuroResetTokens.Colors.SecondaryText
        }
    }

    val statusDotColor = when (normalizedStatus) {
        DayStatus.ROUTINE_FOLLOWED -> NeuroResetTokens.Colors.RoutineFollowed
        DayStatus.ROUTINE_NEEDS_ADJUSTMENT -> NeuroResetTokens.Colors.RoutineAdjustment
        else -> Color.Transparent
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = NeuroResetTokens.Spacing.MinTouchTarget)
            .clip(NeuroResetTokens.Shapes.CompactTile)
            .background(backgroundColor)
            .border(
                width = if (isCurrentDay) 1.5.dp else 1.dp,
                color = borderColor,
                shape = NeuroResetTokens.Shapes.CompactTile
            )
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = "Day ${cell.dayNumber}, ${normalizedStatus.displayLabel}"
            }
            .testTag("day_cell_${cell.dayNumber}"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(vertical = 6.dp)
        ) {
            Text(
                text = "${cell.dayNumber}",
                style = MaterialTheme.typography.labelLarge,
                color = textColor,
                fontWeight = if (isCurrentDay || normalizedStatus != DayStatus.UPCOMING) {
                    FontWeight.Bold
                } else {
                    FontWeight.Medium
                }
            )
            Spacer(modifier = Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(statusDotColor)
            )
        }
    }
}

@Composable
private fun TrackerLegendItem(
    color: Color,
    label: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = NeuroResetTokens.TypographyScale.SupportingLabel,
            color = NeuroResetTokens.Colors.SecondaryText
        )
    }
}

// =============================================================================
// RESPONSIVE & REAL-STATE PREVIEWS (360dp narrow, standard phone, fontScale 1.3)
// =============================================================================

@Preview(
    name = "1. Empty State - Narrow 360dp",
    widthDp = 360,
    heightDp = 780,
    showBackground = true,
    backgroundColor = 0xFF0A0D14
)
@Composable
private fun HomeDashboardEmptyNarrowPreview() {
    MyApplicationTheme {
        HomeDashboardScreen(
            uiState = NeuroResetViewModel.buildDashboardUiState(emptyList()),
            onJumpToEmergencyReset = {},
            onJumpToNightProtocol = {},
            onLogCleanNightForDay = {},
            onLogSlipForDay = { _, _ -> },
            onResetDayLog = {}
        )
    }
}

@Preview(
    name = "2. Partial Progress - Standard Phone",
    widthDp = 411,
    heightDp = 860,
    showBackground = true,
    backgroundColor = 0xFF0A0D14
)
@Composable
private fun HomeDashboardPartialProgressPreview() {
    val sampleLogs = listOf(
        DailyLogEntity(1, "ROUTINE_FOLLOWED", "01 Nov 2026", ""),
        DailyLogEntity(2, "ROUTINE_FOLLOWED", "02 Nov 2026", ""),
        DailyLogEntity(3, "ROUTINE_NEEDS_ADJUSTMENT", "03 Nov 2026", "Late phone use"),
        DailyLogEntity(4, "ROUTINE_FOLLOWED", "04 Nov 2026", ""),
        DailyLogEntity(5, "ROUTINE_FOLLOWED", "05 Nov 2026", ""),
        DailyLogEntity(6, "ROUTINE_NEEDS_ADJUSTMENT", "06 Nov 2026", "Bedtime changed"),
        DailyLogEntity(7, "ROUTINE_FOLLOWED", "07 Nov 2026", ""),
        DailyLogEntity(8, "ROUTINE_FOLLOWED", "08 Nov 2026", "")
    )
    MyApplicationTheme {
        HomeDashboardScreen(
            uiState = NeuroResetViewModel.buildDashboardUiState(sampleLogs),
            onJumpToEmergencyReset = {},
            onJumpToNightProtocol = {},
            onLogCleanNightForDay = {},
            onLogSlipForDay = { _, _ -> },
            onResetDayLog = {}
        )
    }
}

@Preview(
    name = "3. Completed 21 Days - Large Font Scale (1.3x)",
    widthDp = 360,
    heightDp = 920,
    fontScale = 1.3f,
    showBackground = true,
    backgroundColor = 0xFF0A0D14
)
@Composable
private fun HomeDashboardFull21DaysLargeFontPreview() {
    val fullLogs = (1..21).map { day ->
        DailyLogEntity(
            dayNumber = day,
            status = if (day % 5 == 0) "ROUTINE_NEEDS_ADJUSTMENT" else "ROUTINE_FOLLOWED",
            dateString = "$day Nov 2026",
            rootCauseTagsCsv = if (day % 5 == 0) "Late phone use" else ""
        )
    }
    MyApplicationTheme {
        HomeDashboardScreen(
            uiState = NeuroResetViewModel.buildDashboardUiState(fullLogs),
            onJumpToEmergencyReset = {},
            onJumpToNightProtocol = {},
            onLogCleanNightForDay = {},
            onLogSlipForDay = { _, _ -> },
            onResetDayLog = {}
        )
    }
}
