package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.ui.theme.SoftEmeraldGlow
import com.example.ui.theme.SoftEmeraldSurface
import com.example.ui.theme.UltraDimAmberText
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmAmberGlow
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
        // 1. Hero Neural Pathway Header & Current Day / Phase Banner
        item {
            CurrentDayPhaseBannerCard(
                currentDay = uiState.currentDay,
                cleanNights = uiState.cleanNightCount,
                activePhaseNumber = uiState.phaseInfo.phaseNumber,
                selectedPhaseNumber = selectedPhasePreview,
                displayedPhase = displayedPhase,
                onSelectPhasePreview = { selectedPhasePreview = it }
            )
        }

        // 2. Quick Action Card: Emergency Urge Reset & Start Night Protocol
        item {
            QuickActionCard(
                onJumpToEmergencyReset = onJumpToEmergencyReset,
                onJumpToNightProtocol = onJumpToNightProtocol
            )
        }

        // 3. Visual Synaptic Pruning Meter
        item {
            SynapticPruningMeterCard(
                oldPathwayPercent = uiState.oldPathwayTrafficPercent,
                newCalmPathwayPercent = uiState.newCalmPathwayPercent,
                cleanNights = uiState.cleanNightCount,
                systemPatches = uiState.slipCount
            )
        }

        // 4. 21-Day Interactive Grid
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

    // Bottom Sheet to inspect or log any specific day from the 21-Day Interactive Grid
    inspectedDayCell?.let { cell ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var showSlipTagPicker by remember(cell.dayNumber) {
            mutableStateOf(cell.status == DayStatus.SYSTEM_PATCH_SLIP)
        }
        val initialTags = remember(cell.log?.rootCauseTagsCsv) {
            cell.log?.rootCauseTagsCsv
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                ?: setOf("Late Mobile Use")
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
                    Column {
                        Text(
                            text = "Day ${cell.dayNumber} of 21 • Neural Log",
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

                    val statusBadgeText = when (cell.status) {
                        DayStatus.CLEAN_NIGHT -> "CLEAN NIGHT"
                        DayStatus.SYSTEM_PATCH_SLIP -> "SYSTEM PATCH"
                        DayStatus.UPCOMING -> "UPCOMING"
                    }
                    val statusColor = when (cell.status) {
                        DayStatus.CLEAN_NIGHT -> SoftEmerald
                        DayStatus.SYSTEM_PATCH_SLIP -> WarmAmber
                        DayStatus.UPCOMING -> NightTextMuted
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
                            .testTag("sheet_clean_night_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SoftEmerald,
                            contentColor = OledBackground
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Log Clean Night",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Clean Night",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = { showSlipTagPicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("sheet_system_patch_btn"),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (showSlipTagPicker) WarmAmberSurface else Color.Transparent,
                            contentColor = WarmAmber
                        ),
                        border = BorderStroke(1.dp, WarmAmber),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = "System Patch",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "System Patch",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                AnimatedVisibility(visible = showSlipTagPicker) {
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
                                text = "Zero Guilt Rule: Guilt se Cortisol badhta hai. Ek slip aapki purani synaptic pruning ko zero nahi karti — bas ek technician ki tarah bug fix karein.",
                                style = MaterialTheme.typography.bodySmall,
                                color = UltraDimAmberText,
                                modifier = Modifier.padding(12.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Select Root Cause Trigger(s):",
                            style = MaterialTheme.typography.labelLarge,
                            color = NightTextSecondary
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NeuroscienceConstants.ROOT_CAUSE_TAGS.forEach { tag ->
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
                                .testTag("save_sheet_patch_btn"),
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

                if (cell.status != DayStatus.UPCOMING) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            onResetDayLog(cell.dayNumber)
                            inspectedDayCell = null
                        },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(
                            text = "Clear Day ${cell.dayNumber} Log",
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
    cleanNights: Int,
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
            // Subtle Neural Pathway Hero Header with OLED Overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_synapse_1795840206395),
                    contentDescription = "Neural Pathway Rewiring Illustration",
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
                                    imageVector = Icons.Default.Psychology,
                                    contentDescription = null,
                                    tint = SoftEmerald,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "21-DAY SYNAPTIC PROTOCOL",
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
                                text = "$cleanNights / 21",
                                style = MaterialTheme.typography.titleLarge,
                                color = SoftEmerald,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Clean Nights",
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
                // Phase Selector Pills (Phase 1, Phase 2, Phase 3) so user can inspect all 3 phases anytime
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val phaseLabels = listOf(
                        1 to "P1: Days 1–7",
                        2 to "P2: Days 8–14",
                        3 to "P3: Days 15–21"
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

                // Visible Extinction Burst Info Badge for Phase 2 (or always inspectable when Phase 2 selected)
                displayedPhase.extinctionBadge?.let { badgeText ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("extinction_burst_badge"),
                        color = WarmAmberSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = "Extinction Burst Shield",
                                tint = WarmAmber,
                                modifier = Modifier
                                    .size(20.dp)
                                    .padding(top = 2.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "EXTINCTION BURST SHIELD (DAYS 8–14)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmAmber,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = UltraDimAmberText
                                )
                            }
                        }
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
                text = "QUICK PROTOCOL ACTIONS",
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
                        contentDescription = "Emergency Urge Reset",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Emergency Urge Reset",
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
                        contentDescription = "Start Night Protocol",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Start Night Protocol",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SynapticPruningMeterCard(
    oldPathwayPercent: Int,
    newCalmPathwayPercent: Int,
    cleanNights: Int,
    systemPatches: Int
) {
    val animatedOldFraction by animateFloatAsState(
        targetValue = (oldPathwayPercent / 100f).coerceIn(0.04f, 1f),
        animationSpec = tween(durationMillis = 600),
        label = "oldPathwayAnim"
    )
    val animatedNewFraction by animateFloatAsState(
        targetValue = (newCalmPathwayPercent / 100f).coerceIn(0.06f, 1f),
        animationSpec = tween(durationMillis = 600),
        label = "newPathwayAnim"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("synaptic_pruning_meter_card"),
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
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = SoftEmerald,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Visual Synaptic Pruning Meter",
                        style = MaterialTheme.typography.titleMedium,
                        color = NightTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Neuroplasticity",
                    style = MaterialTheme.typography.labelSmall,
                    color = NightTextMuted
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 1. Old Pathway Traffic (gradually fades/shrinks as clean nights increase)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Old Pathway Traffic",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NightTextSecondary
                )
                Text(
                    text = "$oldPathwayPercent% (Weakening)",
                    style = MaterialTheme.typography.labelLarge,
                    color = WarmAmber.copy(alpha = (0.45f + 0.55f * animatedOldFraction).coerceIn(0.4f, 1f))
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(DarkSlateElevated)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedOldFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    WarmAmber.copy(alpha = 0.35f),
                                    WarmAmber.copy(alpha = (0.4f + 0.5f * animatedOldFraction).coerceIn(0.35f, 0.9f))
                                )
                            )
                        )
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Har clean night ke saath purana Autopilot Loop fade aur shrink hota hai.",
                style = MaterialTheme.typography.bodySmall,
                color = NightTextMuted
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 2. New Calm Pathway (grows stronger and brighter)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "New Calm Pathway",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NightTextPrimary,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "$newCalmPathwayPercent% (Myelinating)",
                    style = MaterialTheme.typography.labelLarge,
                    color = SoftEmerald
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(DarkSlateElevated)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedNewFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    SoftEmerald.copy(alpha = 0.7f),
                                    SoftEmerald
                                )
                            )
                        )
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Deep sleep & physical friction synapse lock.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NightTextMuted
                )
                if (systemPatches > 0) {
                    Text(
                        text = "$systemPatches Patch(es) Active",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmAmber
                    )
                }
            }
        }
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
                        text = "21-Day Rewiring Matrix",
                        style = MaterialTheme.typography.titleMedium,
                        color = NightTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tap any day cell to log or inspect System Patch",
                        style = MaterialTheme.typography.bodySmall,
                        color = NightTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Legend Row: Clean Night (emerald), System Patch/Slip (soft amber), Upcoming
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(color = SoftEmerald, label = "Clean Night")
                LegendDot(color = WarmAmber, label = "System Patch / Slip")
                LegendDot(color = DarkSlateBorder, label = "Upcoming")
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3 rows of 7 days (Phase 1, Phase 2, Phase 3)
            val weeks = daysGrid.chunked(7)
            val weekTitles = listOf(
                "PHASE 1 • AUTOPILOT TODNA (DAYS 1–7)",
                "PHASE 2 • EXTINCTION BURST SHIELD (DAYS 8–14)",
                "PHASE 3 • NAYA PATHWAY LOCK (DAYS 15–21)"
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
                                val isCurrentDay = cell.dayNumber == currentDay
                                val bgColor = when (cell.status) {
                                    DayStatus.CLEAN_NIGHT -> SoftEmeraldSurface
                                    DayStatus.SYSTEM_PATCH_SLIP -> WarmAmberSurface
                                    DayStatus.UPCOMING -> DarkSlateElevated
                                }
                                val borderColor = when {
                                    cell.status == DayStatus.CLEAN_NIGHT -> SoftEmerald
                                    cell.status == DayStatus.SYSTEM_PATCH_SLIP -> WarmAmber
                                    isCurrentDay -> WarmAmber.copy(alpha = 0.75f)
                                    else -> DarkSlateBorder
                                }
                                val textColor = when (cell.status) {
                                    DayStatus.CLEAN_NIGHT -> SoftEmerald
                                    DayStatus.SYSTEM_PATCH_SLIP -> WarmAmber
                                    DayStatus.UPCOMING -> if (isCurrentDay) NightTextPrimary else NightTextSecondary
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
                                        if (cell.status != DayStatus.UPCOMING) {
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
