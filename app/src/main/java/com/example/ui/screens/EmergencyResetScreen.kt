package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.audio.SoundAndSpeechEngine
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
import kotlinx.coroutines.delay

enum class ResetMode {
    MODE_A_PHYSIOLOGICAL_SIGH,
    MODE_B_SIT_UP_TIMER
}

@Composable
fun EmergencyResetScreen(
    soundEngine: SoundAndSpeechEngine,
    soundEnabled: Boolean,
    vibrationEnabled: Boolean
) {
    var activeMode by remember { mutableStateOf(ResetMode.MODE_A_PHYSIOLOGICAL_SIGH) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBackground)
            .testTag("emergency_reset_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Banner & Large Mode Switcher Buttons (for a half-asleep brain)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reset_header_card"),
                colors = CardDefaults.cardColors(containerColor = DarkSlateCard),
                border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Text(
                        text = "EMERGENCY HALF-SLEEP / URGE INTERRUPT",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmAmber,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Autopilot Loop Interrupt",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NightTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Ultra-dim warm amber glow • Large touch targets for instant half-sleep logical cortex activation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NightTextSecondary
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Large Touch Target Mode Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val isModeA = activeMode == ResetMode.MODE_A_PHYSIOLOGICAL_SIGH
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { activeMode = ResetMode.MODE_A_PHYSIOLOGICAL_SIGH }
                                .testTag("tab_mode_a_sigh"),
                            color = if (isModeA) WarmAmberSurface else DarkSlateElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (isModeA) 1.5.dp else 1.dp,
                                color = if (isModeA) WarmAmber else DarkSlateBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Air,
                                    contentDescription = "Mode A Physiological Sigh",
                                    tint = if (isModeA) WarmAmber else NightTextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Mode A: 3 Sighs",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isModeA) WarmAmber else NightTextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Physiological Sigh",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NightTextSecondary
                                    )
                                }
                            }
                        }

                        val isModeB = activeMode == ResetMode.MODE_B_SIT_UP_TIMER
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { activeMode = ResetMode.MODE_B_SIT_UP_TIMER }
                                .testTag("tab_mode_b_situp"),
                            color = if (isModeB) WarmAmberSurface else DarkSlateElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (isModeB) 1.5.dp else 1.dp,
                                color = if (isModeB) WarmAmber else DarkSlateBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalDrink,
                                    contentDescription = "Mode B 2-Minute Sit-Up & Water",
                                    tint = if (isModeB) WarmAmber else NightTextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Mode B: 2-Min Timer",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isModeB) WarmAmber else NightTextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Sit-Up & Water",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NightTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Active Mode Content
        item {
            if (activeMode == ResetMode.MODE_A_PHYSIOLOGICAL_SIGH) {
                PhysiologicalSighVisualizerCard(
                    soundEngine = soundEngine,
                    soundEnabled = soundEnabled,
                    vibrationEnabled = vibrationEnabled,
                    onSwitchToModeB = { activeMode = ResetMode.MODE_B_SIT_UP_TIMER }
                )
            } else {
                TwoMinuteSitUpTimerCard(
                    soundEngine = soundEngine,
                    soundEnabled = soundEnabled,
                    vibrationEnabled = vibrationEnabled
                )
            }
        }
    }
}

@Composable
private fun PhysiologicalSighVisualizerCard(
    soundEngine: SoundAndSpeechEngine,
    soundEnabled: Boolean,
    vibrationEnabled: Boolean,
    onSwitchToModeB: () -> Unit
) {
    var isRunning by remember { mutableStateOf(false) }
    var currentCycle by remember { mutableIntStateOf(1) } // 1..3
    var currentPhaseIndex by remember { mutableIntStateOf(0) } // 1, 2, 3
    var isCompleted by remember { mutableStateOf(false) }

    val circleScale = remember { Animatable(0.45f) }

    val phaseInstruction = when {
        isCompleted -> "3 Cycles Complete — Vagus nerve & heart rate slowed down."
        !isRunning -> "Tap Start below for 3 guided Physiological Sigh cycles."
        currentPhaseIndex == 1 -> "Naak se lambi saans lein..."
        currentPhaseIndex == 2 -> "...ek chhoti saans aur upar se!"
        currentPhaseIndex == 3 -> "Munh se dheere-dheere chhodein..."
        else -> "Naak se lambi saans lein..."
    }

    val phaseDurationLabel = when {
        !isRunning -> "2.5s Inhale • 1.0s Top-Up • 5.0s Exhale"
        currentPhaseIndex == 1 -> "PHASE 1 (2.5s) • DEEP NASAL INHALE"
        currentPhaseIndex == 2 -> "PHASE 2 (1.0s) • SECOND TOP-UP INHALE"
        currentPhaseIndex == 3 -> "PHASE 3 (5.0s) • LONG SLOW MOUTH EXHALE"
        else -> ""
    }

    LaunchedEffect(isRunning) {
        if (isRunning) {
            isCompleted = false
            for (cycle in 1..3) {
                currentCycle = cycle

                // Phase 1 (2.5s): "Naak se lambi saans lein..."
                currentPhaseIndex = 1
                soundEngine.triggerGentleHaptic(60L, vibrationEnabled)
                soundEngine.playSoftChime(396.0, 550, soundEnabled)
                circleScale.animateTo(
                    targetValue = 0.80f,
                    animationSpec = tween(durationMillis = 2500, easing = LinearEasing)
                )

                // Phase 2 (1.0s): "...ek chhoti saans aur upar se!"
                currentPhaseIndex = 2
                soundEngine.triggerGentleHaptic(85L, vibrationEnabled)
                soundEngine.playSoftChime(528.0, 420, soundEnabled)
                circleScale.animateTo(
                    targetValue = 1.0f,
                    animationSpec = tween(durationMillis = 1000, easing = LinearEasing)
                )

                // Phase 3 (5.0s): "Munh se dheere-dheere chhodein..."
                currentPhaseIndex = 3
                soundEngine.triggerGentleHaptic(110L, vibrationEnabled)
                soundEngine.playSoftChime(330.0, 800, soundEnabled)
                circleScale.animateTo(
                    targetValue = 0.42f,
                    animationSpec = tween(durationMillis = 5000, easing = LinearEasing)
                )
            }
            isRunning = false
            isCompleted = true
            soundEngine.playSoftChime(528.0, 1100, soundEnabled)
            soundEngine.triggerGentleHaptic(120L, vibrationEnabled)
        } else {
            circleScale.snapTo(0.45f)
            currentPhaseIndex = 0
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mode_a_sigh_card"),
        colors = CardDefaults.cardColors(containerColor = DarkSlateCard),
        border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MODE A • PHYSIOLOGICAL SIGH",
                    style = MaterialTheme.typography.labelMedium,
                    color = WarmAmber,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    color = WarmAmberSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = if (isRunning) "Cycle $currentCycle of 3" else if (isCompleted) "3 / 3 Done" else "3 Cycles",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmAmber,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Expanding / Contracting Breathing Circle Visualizer
            Box(
                modifier = Modifier
                    .size(250.dp)
                    .testTag("breathing_visualizer_circle"),
                contentAlignment = Alignment.Center
            ) {
                val scaleValue = circleScale.value
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val maxRadius = size.minDimension / 2f
                    val activeRadius = maxRadius * scaleValue

                    // Outer target boundary ring
                    drawCircle(
                        color = WarmAmber.copy(alpha = 0.16f),
                        radius = maxRadius,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    // 80% first inhale guide ring
                    drawCircle(
                        color = WarmAmber.copy(alpha = 0.10f),
                        radius = maxRadius * 0.80f,
                        style = Stroke(width = 1.dp.toPx())
                    )

                    // Warm Amber ambient glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                WarmAmber.copy(alpha = 0.42f),
                                WarmAmberSurface.copy(alpha = 0.18f),
                                androidx.compose.ui.graphics.Color.Transparent
                            ),
                            radius = (activeRadius * 1.25f).coerceAtLeast(10f)
                        ),
                        radius = (activeRadius * 1.2f).coerceAtLeast(10f)
                    )

                    // Core breathing circle
                    drawCircle(
                        color = WarmAmber.copy(alpha = 0.25f),
                        radius = activeRadius
                    )
                    drawCircle(
                        color = WarmAmber,
                        radius = activeRadius,
                        style = Stroke(width = 3.dp.toPx())
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = when {
                            isCompleted -> "SHANT"
                            !isRunning -> "READY"
                            currentPhaseIndex == 1 -> "INHALE 1"
                            currentPhaseIndex == 2 -> "TOP-UP +"
                            else -> "EXHALE"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = UltraDimAmberText,
                        fontWeight = FontWeight.Bold
                    )
                    if (isRunning) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Cycle $currentCycle/3",
                            style = MaterialTheme.typography.labelMedium,
                            color = NightTextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = phaseDurationLabel,
                style = MaterialTheme.typography.labelSmall,
                color = WarmAmber,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                color = WarmAmberSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = phaseInstruction,
                    style = MaterialTheme.typography.titleLarge,
                    color = UltraDimAmberText,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                        .testTag("sigh_phase_instruction_text")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 3 Phase Reference Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SighPhaseChip(
                    modifier = Modifier.weight(1f),
                    label = "2.5s Inhale",
                    sub = "Naak se lambi",
                    active = isRunning && currentPhaseIndex == 1
                )
                SighPhaseChip(
                    modifier = Modifier.weight(1f),
                    label = "1.0s Top-Up",
                    sub = "Chhoti saans",
                    active = isRunning && currentPhaseIndex == 2
                )
                SighPhaseChip(
                    modifier = Modifier.weight(1f),
                    label = "5.0s Exhale",
                    sub = "Munh se chhodein",
                    active = isRunning && currentPhaseIndex == 3
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Extra-large 60.dp Touch Target Button for Half-Sleep usability
            Button(
                onClick = { isRunning = !isRunning },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .testTag("btn_toggle_physiological_sigh"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRunning) WarmAmberDim else WarmAmber,
                    contentColor = OledBackground
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(
                    imageVector = if (isRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = if (isRunning) "Stop Sigh Visualizer" else "Start 3-Cycle Physiological Sigh",
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isRunning) "Stop Breathing Cycle" else "Start 3-Cycle Physiological Sigh",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (isCompleted) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onSwitchToModeB,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = DarkSlateElevated,
                        contentColor = UltraDimAmberText
                    ),
                    border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "Urge abhi bhi bachi hai? -> Start 2-Min Sit-Up Timer",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SighPhaseChip(
    modifier: Modifier = Modifier,
    label: String,
    sub: String,
    active: Boolean
) {
    Surface(
        modifier = modifier,
        color = if (active) WarmAmberSurface else DarkSlateElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (active) WarmAmber else DarkSlateBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) WarmAmber else NightTextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                color = if (active) UltraDimAmberText else NightTextMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun TwoMinuteSitUpTimerCard(
    soundEngine: SoundAndSpeechEngine,
    soundEnabled: Boolean,
    vibrationEnabled: Boolean
) {
    var remainingSeconds by remember { mutableIntStateOf(120) }
    var isTimerRunning by remember { mutableStateOf(false) }
    var isTimerCompleted by remember { mutableStateOf(false) }

    LaunchedEffect(isTimerRunning) {
        if (isTimerRunning) {
            isTimerCompleted = false
            soundEngine.triggerGentleHaptic(75L, vibrationEnabled)
            soundEngine.playSoftChime(432.0, 600, soundEnabled)
            while (remainingSeconds > 0 && isTimerRunning) {
                delay(1000L)
                remainingSeconds -= 1
                if (remainingSeconds == 80 || remainingSeconds == 40) {
                    // Gentle step transition pulse
                    soundEngine.triggerGentleHaptic(50L, vibrationEnabled)
                }
            }
            if (remainingSeconds == 0) {
                isTimerRunning = false
                isTimerCompleted = true
                soundEngine.playSoftChime(528.0, 1200, soundEnabled)
                soundEngine.triggerGentleHaptic(140L, vibrationEnabled)
            }
        }
    }

    val minutes = remainingSeconds / 60
    val seconds = remainingSeconds % 60
    val formattedTime = String.format("%02d:%02d", minutes, seconds)

    val steps = listOf(
        "1. Bistar par uthkar baith jayein" to "Letne ki position todte hi half-sleep trance (ardhnidra) turant toot jaata hai.",
        "2. Do ghoont paani piyein" to "Swallowing reflex vagus nerve ko stimulate karta hai aur urge loop ko override karta hai.",
        "3. Karwat badalkar haath upar rakhein" to "Dono haath takiye ke upar rakhein aur dusri taraf karwat badalkar shanti se let jayein."
    )

    val activeStepIndex = when {
        remainingSeconds > 80 -> 0
        remainingSeconds > 40 -> 1
        else -> 2
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mode_b_situp_card"),
        colors = CardDefaults.cardColors(containerColor = DarkSlateCard),
        border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MODE B • 2-MINUTE SIT-UP & WATER TIMER",
                    style = MaterialTheme.typography.labelMedium,
                    color = WarmAmber,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = {
                        isTimerRunning = false
                        isTimerCompleted = false
                        remainingSeconds = 120
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("btn_reset_120s_timer")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reset 120s Timer",
                        tint = NightTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Big Ultra-Dim Amber Countdown Display
            Surface(
                color = WarmAmberSurface,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.5.dp, WarmAmber.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.displayLarge,
                        color = UltraDimAmberText,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("timer_countdown_text")
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${remainingSeconds}s Remaining • Pre-Frontal Reboot",
                        style = MaterialTheme.typography.labelMedium,
                        color = WarmAmber
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 3 Calm Step Cards
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                steps.forEachIndexed { index, (title, subtitle) ->
                    val isStepHighlighted = (isTimerRunning && activeStepIndex == index) || isTimerCompleted
                    Surface(
                        color = if (isTimerCompleted) SoftEmeraldSurface else if (isStepHighlighted) WarmAmberSurface else DarkSlateElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            when {
                                isTimerCompleted -> SoftEmerald
                                isStepHighlighted -> WarmAmber
                                else -> DarkSlateBorder
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                color = when {
                                    isTimerCompleted -> SoftEmerald
                                    isStepHighlighted -> UltraDimAmberText
                                    else -> NightTextPrimary
                                },
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = NightTextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Completion message card (also previewable or shown upon completion / manual mark complete)
            AnimatedVisibility(visible = isTimerCompleted) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                        .testTag("situp_completion_banner"),
                    color = SoftEmeraldSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, SoftEmerald)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Completed",
                            tint = SoftEmerald,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Logical brain wapas online hai. Well done — ab shanti se so jayein.",
                            style = MaterialTheme.typography.titleMedium,
                            color = NightTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        if (remainingSeconds == 0) {
                            remainingSeconds = 120
                        }
                        isTimerRunning = !isTimerRunning
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(58.dp)
                        .testTag("btn_start_situp_timer"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isTimerRunning) WarmAmberDim else WarmAmber,
                        contentColor = OledBackground
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(
                        imageVector = if (isTimerRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = if (isTimerRunning) "Pause Timer" else "Start 120s Timer",
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isTimerRunning) "Pause 120s Timer" else "Start 2-Min Timer",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (!isTimerCompleted) {
                    OutlinedButton(
                        onClick = {
                            isTimerRunning = false
                            remainingSeconds = 0
                            isTimerCompleted = true
                            soundEngine.playSoftChime(528.0, 900, soundEnabled)
                        },
                        modifier = Modifier
                            .height(58.dp)
                            .testTag("btn_complete_situp_now"),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = DarkSlateElevated,
                            contentColor = SoftEmerald
                        ),
                        border = BorderStroke(1.dp, SoftEmerald.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
