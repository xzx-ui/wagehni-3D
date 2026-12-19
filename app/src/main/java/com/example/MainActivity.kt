package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.CampusRouteGraph
import com.example.sensors.TacticalCompassManager
import com.example.ui.components.AerialDropOverlay
import com.example.ui.components.Campus3DSceneScreen
import com.example.ui.components.Indoor3DWalkthroughScene
import com.example.ui.components.TacticalRadarDialog
import com.example.ui.screens.DirectoryScreen
import com.example.ui.theme.NeonCyan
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

    val compassManager = remember {
        TacticalCompassManager(
            context = context,
            onStepDisplacementMeters = { meters, azimuth ->
                if (viewModel.uiState.value.currentScreen == TacticalScreen.WALKTHROUGH) {
                    viewModel.onVisualInertialStep(meters, azimuth)
                }
            }
        )
    }
    val compassTelemetry by compassManager.telemetry.collectAsStateWithLifecycle()

    val activityRecognitionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) compassManager.registerStepDetector()
    }

    LaunchedEffect(Unit) {
        viewModel.initTts(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                activityRecognitionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
            }
        }
    }

    val activeRoutePolyline = remember(
        uiState.startHall.graphNodeId,
        uiState.activeHall.graphNodeId,
        uiState.onlyWheelchairAccessible
    ) {
        CampusRouteGraph.buildFullRoutePolyline(
            fromHall = uiState.startHall,
            toHall = uiState.activeHall,
            wheelchairOnly = uiState.onlyWheelchairAccessible
        )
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
                        Triple(TacticalScreen.WALKTHROUGH, "التوجيه التكتيكي", Icons.Default.DirectionsWalk)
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
                            glbLoadFailed = uiState.glbLoadFailed,
                            onlyWheelchairAccessible = uiState.onlyWheelchairAccessible,
                            scheduleAlertVisible = !uiState.scheduleAlertDismissed,
                            onSelectBuilding = viewModel::selectBuilding,
                            onSelectBuildingByMeshName = viewModel::selectBuildingByMeshName,
                            onSelectFloorFilter = viewModel::selectFloorFilter,
                            onToggleIotOverlay = viewModel::toggleIotLiveOverlay,
                            onToggleGlbModel = viewModel::toggleGlbModel,
                            onGlbLoadFailed = viewModel::markGlbLoadFailed,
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
                            startHall = uiState.startHall,
                            searchQuery = uiState.searchQuery,
                            selectedCategory = uiState.selectedCategory,
                            onlyWheelchairAccessible = uiState.onlyWheelchairAccessible,
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onSelectCategory = viewModel::selectCategory,
                            onToggleWheelchair = viewModel::toggleWheelchairFilter,
                            onSetAsCurrentLocation = viewModel::setStartHall,
                            onLaunchAerialDrop = viewModel::launchAerialDropAndNavigate,
                            onSpeakHallSummary = { hall ->
                                viewModel.speakArabic("${hall.officialName} في ${hall.buildingName} ${hall.floorLabel}")
                            }
                        )
                    }

                    TacticalScreen.WALKTHROUGH -> {
                        Indoor3DWalkthroughScene(
                            activeHall = uiState.activeHall,
                            startHall = uiState.startHall,
                            halls = uiState.halls,
                            buildings = uiState.buildings,
                            startBuildingId = uiState.startBuildingId,
                            startFloor = uiState.startFloor,
                            isNavigationStarted = uiState.isNavigationStarted,
                            currentStepIndex = uiState.currentStepIndex,
                            stepProgressFraction = uiState.stepProgressFraction,
                            isContinuousWalkActive = uiState.isContinuousWalkActive,
                            corridorYawOffset = uiState.corridorYawOffset,
                            isArCameraMode = uiState.isArCameraMode,
                            isSplitArView = uiState.isSplitArView,
                            useCompassCameraSync = uiState.useCompassCameraSync,
                            onlyWheelchairAccessible = uiState.onlyWheelchairAccessible,
                            routeWaypoints = activeRoutePolyline,
                            arWalkedMetersInStep = uiState.arWalkedMetersInStep,
                            isVoiceMuted = uiState.isVoiceMuted,
                            compass = compassTelemetry,
                            onSelectStartHall = viewModel::setStartHall,
                            onSelectDestinationHall = viewModel::setDestinationHall,
                            onSwapStartAndDestination = viewModel::swapStartAndDestination,
                            onStartHallNavigation = viewModel::startHallNavigation,
                            onSelectStartLocation = viewModel::setStartingLocation,
                            onSelectStep = viewModel::selectWalkthroughStep,
                            onNextStep = viewModel::nextWalkthroughStep,
                            onPreviousStep = viewModel::previousWalkthroughStep,
                            onToggleContinuousWalk = viewModel::toggleContinuousWalkSimulation,
                            onUpdateCorridorYaw = viewModel::updateCorridorYaw,
                            onResetCorridorYaw = viewModel::resetCorridorYaw,
                            onToggleArCameraMode = viewModel::toggleArCameraMode,
                            onToggleSplitArView = viewModel::toggleSplitArView,
                            onToggleCompassCameraSync = viewModel::toggleCompassCameraSync,
                            onToggleVoiceMute = viewModel::toggleVoiceMute,
                            onSpeakCurrentStep = {
                                val step = uiState.activeHall.steps.getOrNull(uiState.currentStepIndex)
                                if (step != null) viewModel.speakArabic(step.voiceGuidanceArabic)
                            },
                            onOpenRadarPopup = { viewModel.setRadarPopupOpen(true) }
                        )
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
                onDismiss = { viewModel.setRadarPopupOpen(false) },
                routeWaypoints = activeRoutePolyline
            )
        }
    }
}
