package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.NightlightRound
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.SoundAndSpeechEngine
import com.example.data.NeuroResetDatabase
import com.example.data.NeuroResetRepository
import com.example.ui.screens.DimScreenRehearsalOverlay
import com.example.ui.screens.EmergencyResetScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LogAndSettingsScreen
import com.example.ui.screens.NightProtocolScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.theme.DarkSlateBorder
import com.example.ui.theme.DarkSlateCard
import com.example.ui.theme.DarkSlateElevated
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.NightTextMuted
import com.example.ui.theme.NightTextPrimary
import com.example.ui.theme.NightTextSecondary
import com.example.ui.theme.OledBackground
import com.example.ui.theme.SoftEmerald
import com.example.ui.theme.SoftEmeraldSurface
import com.example.ui.theme.UltraDimAmberText
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmAmberSurface
import com.example.viewmodel.AppTab
import com.example.viewmodel.NeuroResetViewModel
import com.example.viewmodel.NeuroResetViewModelFactory
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(OledBackground.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(DarkSlateCard.toArgb())
        )
        setContent {
            MyApplicationTheme {
                NeuroResetApp()
            }
        }
    }
}

@Composable
fun NeuroResetApp() {
    val context = LocalContext.current
    val factory = remember(context) {
        val db = NeuroResetDatabase.getInstance(context)
        val repository = NeuroResetRepository(db.dailyLogDao(), context)
        val soundEngine = SoundAndSpeechEngine(context)
        NeuroResetViewModelFactory(repository, soundEngine)
    }
    val viewModel: NeuroResetViewModel = viewModel(factory = factory)

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
    val isRehearsalPlaying by viewModel.isRehearsalPlaying.collectAsStateWithLifecycle()
    val isPreviewPlaying by viewModel.isPreviewPlaying.collectAsStateWithLifecycle()
    val hindiTtsState by viewModel.hindiTtsState.collectAsStateWithLifecycle()
    val currentParagraph by viewModel.currentRehearsalParagraph.collectAsStateWithLifecycle()
    val rehearsalProgress by viewModel.rehearsalProgress.collectAsStateWithLifecycle()
    val isDimScreenMode by viewModel.isDimScreenMode.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.statusBannerMessage.collectAsStateWithLifecycle()

    // Auto-dismiss status toast/banner after 3.8 seconds
    LaunchedEffect(bannerMessage) {
        if (bannerMessage != null) {
            delay(3800L)
            viewModel.dismissBanner()
        }
    }

    // BackHandler for Dim Screen Mode or Secondary Tabs returning to Home
    BackHandler(enabled = isDimScreenMode || selectedTab != AppTab.HOME) {
        if (isDimScreenMode) {
            viewModel.setDimScreenMode(false)
        } else {
            viewModel.selectTab(AppTab.HOME)
        }
    }

    val requiresPin = uiState.prefs.pinCode.isNotEmpty() && !isUnlocked

    if (requiresPin) {
        PinLockScreen(
            onUnlockAttempt = { pin -> viewModel.unlockWithPin(pin) }
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(OledBackground)
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = OledBackground,
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    NeuroResetTopHeader(
                        currentDay = uiState.currentDay,
                        phaseNumber = uiState.phaseInfo.phaseNumber,
                        onQuickResetClick = { viewModel.selectTab(AppTab.RESET) }
                    )
                },
                bottomBar = {
                    NeuroResetBottomNavBar(
                        selectedTab = selectedTab,
                        onSelectTab = { viewModel.selectTab(it) }
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (selectedTab) {
                        AppTab.HOME -> {
                            HomeDashboardScreen(
                                uiState = uiState,
                                onJumpToEmergencyReset = { viewModel.selectTab(AppTab.RESET) },
                                onJumpToNightProtocol = { viewModel.selectTab(AppTab.NIGHT_PROTOCOL) },
                                onLogCleanNightForDay = { day -> viewModel.logCleanNight(day) },
                                onLogSlipForDay = { day, tags -> viewModel.logSlipWithPatches(tags, day) },
                                onResetDayLog = { day -> viewModel.clearDayLog(day) }
                            )
                        }

                        AppTab.NIGHT_PROTOCOL -> {
                            NightProtocolScreen(
                                uiState = uiState,
                                isRehearsalPlaying = isRehearsalPlaying,
                                isPreviewPlaying = isPreviewPlaying,
                                hindiTtsState = hindiTtsState,
                                currentParagraphIndex = currentParagraph,
                                rehearsalProgress = rehearsalProgress,
                                onUpdateBedtime = { h, m -> viewModel.updateBedtime(h, m) },
                                onToggleChecklistItem = { idx -> viewModel.toggleChecklistItem(idx) },
                                onToggleDynamicPatch = { viewModel.toggleDynamicPatchChecked() },
                                onResetChecklist = { viewModel.resetTonightChecklist() },
                                onToggleRehearsalPlayback = { viewModel.toggleRehearsalPlayback() },
                                onStartRehearsalWithDimMode = { viewModel.startRehearsalPlayback(enableDimMode = true) },
                                onEnableDimScreenOverlay = { viewModel.setDimScreenMode(true) },
                                onTestHindiVoicePreview = { viewModel.testHindiVoicePreview() },
                                onTestScreenCutoffAlert = { viewModel.testT45ScreenCutoffAlert() },
                                onOpenNativeAlarmAtT45 = { viewModel.openNativePhoneAlarmAtT45(context) },
                                onToggleInAppAlarm = { enabled -> viewModel.setInAppAlarmEnabled(enabled) }
                            )
                        }

                        AppTab.RESET -> {
                            EmergencyResetScreen(
                                soundEngine = viewModel.soundEngine,
                                soundEnabled = uiState.prefs.soundEnabled,
                                vibrationEnabled = uiState.prefs.vibrationEnabled
                            )
                        }

                        AppTab.LOG_SETTINGS -> {
                            LogAndSettingsScreen(
                                uiState = uiState,
                                onLogCleanNight = { viewModel.logCleanNight() },
                                onLogSlipWithPatches = { tags -> viewModel.logSlipWithPatches(tags) },
                                onUpdateBedtime = { h, m -> viewModel.updateBedtime(h, m) },
                                onToggleSound = { enabled -> viewModel.setSoundEnabled(enabled) },
                                onToggleVibration = { enabled -> viewModel.setVibrationEnabled(enabled) },
                                onSavePinCode = { pin -> viewModel.savePinCode(pin) },
                                onExportJsonSummary = { viewModel.buildExportSummaryJson() },
                                onResetAllData = { viewModel.resetAllData() },
                                onShowMessage = { msg -> viewModel.showBanner(msg) }
                            )
                        }
                    }

                    // Non-intrusive Night-Safe Status Banner at bottom of content
                    androidx.compose.animation.AnimatedVisibility(
                        visible = bannerMessage != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Surface(
                            color = DarkSlateElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, SoftEmerald.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.dismissBanner() }
                                .testTag("status_feedback_banner")
                        ) {
                            Text(
                                text = bannerMessage ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = NightTextPrimary,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }

            // Full-Screen OLED Dim Screen Mode Overlay for Stage 3 Rehearsal Player
            AnimatedVisibility(
                visible = isDimScreenMode,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                DimScreenRehearsalOverlay(
                    isPlaying = isRehearsalPlaying,
                    currentParagraphIndex = currentParagraph,
                    onExitDimMode = { viewModel.setDimScreenMode(false) },
                    onTogglePlayStop = { viewModel.toggleRehearsalPlayback() }
                )
            }
        }
    }
}

@Composable
private fun NeuroResetTopHeader(
    currentDay: Int,
    phaseNumber: Int,
    onQuickResetClick: () -> Unit
) {
    Surface(
        color = OledBackground,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(WarmAmberSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Psychology,
                            contentDescription = "NeuroReset 21 Icon",
                            tint = WarmAmber,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "NeuroReset 21",
                            style = MaterialTheme.typography.titleLarge,
                            color = NightTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Sleep Routine & Self-Tracking Companion",
                            style = MaterialTheme.typography.bodySmall,
                            color = NightTextSecondary
                        )
                    }
                }

                Surface(
                    color = WarmAmberSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onQuickResetClick() }
                        .testTag("top_bar_day_phase_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "D$currentDay • P$phaseNumber",
                            style = MaterialTheme.typography.labelLarge,
                            color = UltraDimAmberText,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            HorizontalDivider(color = DarkSlateBorder, thickness = 1.dp)
        }
    }
}

@Composable
private fun NeuroResetBottomNavBar(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit
) {
    Column {
        HorizontalDivider(color = DarkSlateBorder, thickness = 1.dp)
        NavigationBar(
            containerColor = DarkSlateCard,
            contentColor = NightTextPrimary,
            tonalElevation = 0.dp,
            modifier = Modifier.testTag("bottom_navigation_bar")
        ) {
            NavigationBarItem(
                selected = selectedTab == AppTab.HOME,
                onClick = { onSelectTab(AppTab.HOME) },
                icon = {
                    Icon(
                        imageVector = if (selectedTab == AppTab.HOME) Icons.Filled.Home else Icons.Outlined.Home,
                        contentDescription = "Home Tab"
                    )
                },
                label = {
                    Text(
                        text = "Home",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selectedTab == AppTab.HOME) FontWeight.Bold else FontWeight.Normal
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = SoftEmerald,
                    selectedTextColor = SoftEmerald,
                    indicatorColor = SoftEmeraldSurface,
                    unselectedIconColor = NightTextMuted,
                    unselectedTextColor = NightTextMuted
                ),
                modifier = Modifier.testTag("nav_tab_home")
            )

            NavigationBarItem(
                selected = selectedTab == AppTab.NIGHT_PROTOCOL,
                onClick = { onSelectTab(AppTab.NIGHT_PROTOCOL) },
                icon = {
                    Icon(
                        imageVector = if (selectedTab == AppTab.NIGHT_PROTOCOL) Icons.Filled.NightlightRound else Icons.Outlined.NightlightRound,
                        contentDescription = "Night Protocol Tab"
                    )
                },
                label = {
                    Text(
                        text = "Night Protocol",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selectedTab == AppTab.NIGHT_PROTOCOL) FontWeight.Bold else FontWeight.Normal
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = WarmAmber,
                    selectedTextColor = WarmAmber,
                    indicatorColor = WarmAmberSurface,
                    unselectedIconColor = NightTextMuted,
                    unselectedTextColor = NightTextMuted
                ),
                modifier = Modifier.testTag("nav_tab_night_protocol")
            )

            NavigationBarItem(
                selected = selectedTab == AppTab.RESET,
                onClick = { onSelectTab(AppTab.RESET) },
                icon = {
                    Icon(
                        imageVector = if (selectedTab == AppTab.RESET) Icons.Filled.SelfImprovement else Icons.Outlined.SelfImprovement,
                        contentDescription = "Reset Tab"
                    )
                },
                label = {
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selectedTab == AppTab.RESET) FontWeight.Bold else FontWeight.Normal
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = WarmAmber,
                    selectedTextColor = WarmAmber,
                    indicatorColor = WarmAmberSurface,
                    unselectedIconColor = NightTextMuted,
                    unselectedTextColor = NightTextMuted
                ),
                modifier = Modifier.testTag("nav_tab_reset")
            )

            NavigationBarItem(
                selected = selectedTab == AppTab.LOG_SETTINGS,
                onClick = { onSelectTab(AppTab.LOG_SETTINGS) },
                icon = {
                    Icon(
                        imageVector = if (selectedTab == AppTab.LOG_SETTINGS) Icons.Filled.Build else Icons.Outlined.Build,
                        contentDescription = "Log and Settings Tab"
                    )
                },
                label = {
                    Text(
                        text = "Log & Settings",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selectedTab == AppTab.LOG_SETTINGS) FontWeight.Bold else FontWeight.Normal
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = SoftEmerald,
                    selectedTextColor = SoftEmerald,
                    indicatorColor = SoftEmeraldSurface,
                    unselectedIconColor = NightTextMuted,
                    unselectedTextColor = NightTextMuted
                ),
                modifier = Modifier.testTag("nav_tab_log_settings")
            )
        }
    }
}
