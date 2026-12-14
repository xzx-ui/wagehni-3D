package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.CampusHall
import com.example.sensors.TacticalCompassManager
import com.example.ui.components.AerialDropOverlay
import com.example.ui.components.Campus3DSceneScreen
import com.example.ui.components.Indoor3DWalkthroughScene
import com.example.ui.components.TacticalRadarDialog
import com.example.ui.screens.AiTacticalAssistantScreen
import com.example.ui.screens.DirectoryScreen
import com.example.ui.screens.FeasibilityInsightsScreen
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.TacticalCardSurface
import com.example.ui.theme.TacticalDeepNavy
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary
import com.example.ui.theme.WajehniTacticalTheme
import com.example.viewmodel.TacticalScreen
import com.example.viewmodel.WajehniViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            configureAppCheck(this, intent)
        } catch (_: Exception) {
            // Safe fallback if Firebase App Check is not configured
        }

        enableEdgeToEdge()

        setContent {
            WajehniTacticalTheme {
                WajehniTacticalApp()
            }
        }
    }
}

@Composable
fun WajehniTacticalApp(
    viewModel: WajehniViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val compassManager = remember { TacticalCompassManager(context) }
    val compassTelemetry by compassManager.telemetry.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.initTts(context)
    }

    DisposableEffect(Unit) {
        compassManager.startListening()
        onDispose {
            compassManager.stopListening()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(TacticalObsidian)) {
        Scaffold(
            containerColor = TacticalObsidian,
            bottomBar = {
                NavigationBar(
                    containerColor = TacticalDeepNavy,
                    contentColor = TacticalTextPrimary,
                    modifier = Modifier.navigationBarsPadding()
                ) {
                    val navItems = listOf(
                        Triple(TacticalScreen.CAMPUS_3D, "الحرم 3D", Icons.Default.Explore),
                        Triple(TacticalScreen.DIRECTORY, "دليل القاعات", Icons.Default.MenuBook),
                        Triple(TacticalScreen.WALKTHROUGH, "التوجيه التكتيكي", Icons.Default.DirectionsWalk),
                        Triple(TacticalScreen.AI_ASSISTANT, "المساعد الذكي", Icons.Default.AutoAwesome),
                        Triple(TacticalScreen.INSIGHTS, "الجدوى", Icons.Default.Analytics)
                    )
                    navItems.forEach { (screen, label, icon) ->
                        val selected = uiState.currentScreen == screen
                        NavigationBarItem(
                            selected = selected,
                            onClick = { viewModel.navigateToScreen(screen) },
                            icon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label
                                )
                            },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = NeonCyan,
                                selectedTextColor = NeonCyan,
                                indicatorColor = NeonCyan.copy(alpha = 0.16f),
                                unselectedIconColor = TacticalTextSecondary,
                                unselectedTextColor = TacticalTextSecondary
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                when (uiState.currentScreen) {
                    TacticalScreen.CAMPUS_3D -> {
                        Campus3DSceneScreen(
                            buildings = uiState.buildings,
                            halls = uiState.halls,
                            selectedBuilding = uiState.selectedBuilding,
                            selectedFloorFilter = uiState.selectedFloorFilter,
                            activeHall = uiState.activeHall,
                            compass = compassTelemetry,
                            showIotLiveOverlay = uiState.showIotLiveOverlay,
                            showGlbModel = uiState.showGlbModel,
                            onlyWheelchairAccessible = uiState.onlyWheelchairAccessible,
                            scheduleAlertVisible = !uiState.scheduleAlertDismissed,
                            onSelectBuilding = viewModel::selectBuilding,
                            onSelectBuildingByMeshName = viewModel::selectBuildingByMeshName,
                            onSelectFloorFilter = viewModel::selectFloorFilter,
                            onToggleIotOverlay = viewModel::toggleIotLiveOverlay,
                            onToggleGlbModel = viewModel::toggleGlbModel,
                            onToggleWheelchair = viewModel::toggleWheelchairFilter,
                            onDismissScheduleAlert = viewModel::dismissScheduleAlert,
                            onOpenRadarPopup = { viewModel.setRadarPopupOpen(true) },
                            onLaunchAerialDrop = viewModel::launchAerialDropAndNavigate
                        )
                    }

                    TacticalScreen.DIRECTORY -> {
                        DirectoryScreen(
                            buildings = uiState.buildings,
                            halls = uiState.halls,
                            searchQuery = uiState.searchQuery,
                            selectedCategory = uiState.selectedCategory,
                            onlyWheelchairAccessible = uiState.onlyWheelchairAccessible,
                            bookedHallCodes = uiState.bookedHallCodes,
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onSelectCategory = viewModel::selectCategory,
                            onToggleWheelchair = viewModel::toggleWheelchairFilter,
                            onLaunchAerialDrop = viewModel::launchAerialDropAndNavigate,
                            onBookHall = { code ->
                                uiState.halls.find { it.code == code }?.let { viewModel.openBookingModal(it) }
                            },
                            onSpeakHallSummary = { hall ->
                                viewModel.speakArabic("${hall.officialName} في ${hall.buildingName} ${hall.floorLabel}، ${hall.liveStatusText}")
                            }
                        )
                    }

                    TacticalScreen.WALKTHROUGH -> {
                        Indoor3DWalkthroughScene(
                            activeHall = uiState.activeHall,
                            buildings = uiState.buildings,
                            currentStepIndex = uiState.currentStepIndex,
                            stepProgressFraction = uiState.stepProgressFraction,
                            isContinuousWalkActive = uiState.isContinuousWalkActive,
                            corridorYawOffset = uiState.corridorYawOffset,
                            isArCameraMode = uiState.isArCameraMode,
                            isVoiceMuted = uiState.isVoiceMuted,
                            compass = compassTelemetry,
                            isBookedByUser = uiState.activeHall.code in uiState.bookedHallCodes,
                            onSelectStep = viewModel::selectWalkthroughStep,
                            onNextStep = viewModel::nextWalkthroughStep,
                            onPreviousStep = viewModel::previousWalkthroughStep,
                            onToggleContinuousWalk = viewModel::toggleContinuousWalkSimulation,
                            onUpdateCorridorYaw = viewModel::updateCorridorYaw,
                            onResetCorridorYaw = viewModel::resetCorridorYaw,
                            onToggleArCameraMode = viewModel::toggleArCameraMode,
                            onToggleVoiceMute = viewModel::toggleVoiceMute,
                            onSpeakCurrentStep = {
                                val step = uiState.activeHall.steps.getOrNull(uiState.currentStepIndex)
                                if (step != null) viewModel.speakArabic(step.voiceGuidanceArabic)
                            },
                            onBookHall = { code ->
                                uiState.halls.find { it.code == code }?.let { viewModel.openBookingModal(it) }
                            },
                            onOpenRadarPopup = { viewModel.setRadarPopupOpen(true) }
                        )
                    }

                    TacticalScreen.AI_ASSISTANT -> {
                        AiTacticalAssistantScreen(
                            selectedMode = uiState.selectedAiMode,
                            aiUiState = uiState.aiUiState,
                            messages = uiState.chatMessages,
                            halls = uiState.halls,
                            onSelectMode = viewModel::selectAiMode,
                            onSendPrompt = viewModel::sendAiPrompt,
                            onSpeakText = viewModel::speakArabic,
                            onLaunchHallDrop = viewModel::launchAerialDropAndNavigate
                        )
                    }

                    TacticalScreen.INSIGHTS -> {
                        FeasibilityInsightsScreen(buildings = uiState.buildings)
                    }
                }
            }
        }

        if (uiState.isAerialDropActive) {
            AerialDropOverlay(
                targetHall = uiState.activeHall,
                targetBuilding = uiState.selectedBuilding,
                altitudeMeters = uiState.aerialAltitudeMeters,
                onSkipToWalkthrough = viewModel::completeAerialDropToWalkthrough
            )
        }

        if (uiState.isRadarPopupOpen) {
            TacticalRadarDialog(
                compass = compassTelemetry,
                buildings = uiState.buildings,
                halls = uiState.halls,
                activeHall = uiState.activeHall,
                onSelectHallAndDrop = { hall ->
                    viewModel.setRadarPopupOpen(false)
                    viewModel.launchAerialDropAndNavigate(hall)
                },
                onManualAzimuthChange = compassManager::setSimulatedAzimuth,
                onResumeHardwareSensor = compassManager::resumeHardwareSensor,
                onDismiss = { viewModel.setRadarPopupOpen(false) }
            )
        }

        uiState.pendingBookingHall?.let { bookingHall ->
            HallBookingModalDialog(
                hall = bookingHall,
                onDismiss = viewModel::dismissBookingModal,
                onConfirm = { dateLabel, timeSlot ->
                    viewModel.bookHall(bookingHall.code, dateLabel, timeSlot)
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HallBookingModalDialog(
    hall: CampusHall,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    val dates = listOf("اليوم", "غداً", "الأحد القادم")
    val slots = listOf("08:00 - 09:30", "10:00 - 11:30", "12:00 - 13:30", "14:00 - 15:30")
    var selectedDate by remember { mutableStateOf(dates.first()) }
    var selectedSlot by remember { mutableStateOf(slots[1]) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TacticalDeepNavy,
        titleContentColor = TacticalTextPrimary,
        textContentColor = TacticalTextSecondary,
        title = {
            Text(
                text = "حجز القاعة ${hall.code}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = NeonCyan
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${hall.officialName} • ${hall.buildingName} (${hall.floorLabel})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TacticalTextPrimary
                )
                Text(
                    text = "اختر اليوم:",
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonCyan
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    dates.forEach { d ->
                        FilterChip(
                            selected = selectedDate == d,
                            onClick = { selectedDate = d },
                            label = { Text(d, maxLines = 1, softWrap = false) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonCyan.copy(alpha = 0.25f),
                                selectedLabelColor = NeonCyan,
                                containerColor = TacticalCardSurface,
                                labelColor = TacticalTextSecondary
                            )
                        )
                    }
                }
                Text(
                    text = "اختر الفترة الزمنية:",
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonCyan
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    slots.forEach { s ->
                        FilterChip(
                            selected = selectedSlot == s,
                            onClick = { selectedSlot = s },
                            label = { Text(s, maxLines = 1, softWrap = false) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonEmerald.copy(alpha = 0.25f),
                                selectedLabelColor = NeonEmerald,
                                containerColor = TacticalCardSurface,
                                labelColor = TacticalTextSecondary
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedDate, selectedSlot) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonEmerald,
                    contentColor = TacticalObsidian
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("تأكيد الحجز", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = TacticalTextSecondary)
            }
        }
    )
}
