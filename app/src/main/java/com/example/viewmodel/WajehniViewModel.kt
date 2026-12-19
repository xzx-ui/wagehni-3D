package com.example.viewmodel

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.CampusBuilding
import com.example.model.CampusHall
import com.example.model.CampusRepository
import com.example.model.CampusRouteGraph
import com.example.model.HallCategory
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

enum class TacticalScreen {
    CAMPUS_3D,
    DIRECTORY,
    WALKTHROUGH
}

data class WajehniUiState(
    val currentScreen: TacticalScreen = TacticalScreen.CAMPUS_3D,
    val buildings: List<CampusBuilding> = CampusRepository.buildings,
    val halls: List<CampusHall> = CampusRepository.halls,
    val selectedBuilding: CampusBuilding = CampusRepository.buildings.first(),
    val selectedFloorFilter: Int? = null,
    val searchQuery: String = "",
    val selectedCategory: HallCategory = HallCategory.ALL,
    val onlyWheelchairAccessible: Boolean = false,
    val showIotLiveOverlay: Boolean = true,
    val showGlbModel: Boolean = true,
    val glbLoadFailed: Boolean = false,
    val activeHall: CampusHall = CampusRepository.halls.firstOrNull { it.rawNumber == "124" }
        ?: CampusRepository.halls.first(),
    val startHall: CampusHall = CampusRepository.defaultStartHall,
    val startBuildingId: Int = CampusRepository.defaultStartHall.buildingId,
    val startFloor: Int = CampusRepository.defaultStartHall.floorNumber,
    val isNavigationStarted: Boolean = false,
    val currentStepIndex: Int = 0,
    val isContinuousWalkActive: Boolean = false,
    val stepProgressFraction: Float = 0f,
    val corridorYawOffset: Float = 0f,
    val isArCameraMode: Boolean = false,
    val isSplitArView: Boolean = true,
    val useCompassCameraSync: Boolean = false,
    val arWalkedMetersInStep: Float = 0f,
    val isAerialDropActive: Boolean = false,
    val aerialAltitudeMeters: Int = 280,
    val isRadarPopupOpen: Boolean = false,
    val isVoiceMuted: Boolean = false,
    val lastSpokenBanner: String = "النظام التكتيكي جاهز - اختر قاعة لبدء الملاحة",
    val scheduleAlertDismissed: Boolean = false
)

class WajehniViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(WajehniUiState())
    val uiState: StateFlow<WajehniUiState> = _uiState.asStateFlow()

    private var aerialDropJob: Job? = null
    private var continuousWalkJob: Job? = null
    private var ttsEngine: TextToSpeech? = null
    private var isTtsReady = false

    fun initTts(context: Context) {
        if (ttsEngine != null) return
        ttsEngine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsEngine?.language = Locale("ar")
                isTtsReady = true
            }
        }
    }

    fun speakArabic(text: String) {
        _uiState.update { it.copy(lastSpokenBanner = text) }
        if (!_uiState.value.isVoiceMuted && isTtsReady) {
            ttsEngine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "wajehni_${System.currentTimeMillis()}")
        }
    }

    fun toggleVoiceMute() {
        val next = !_uiState.value.isVoiceMuted
        if (next) ttsEngine?.stop()
        _uiState.update { it.copy(isVoiceMuted = next) }
    }

    fun navigateToScreen(screen: TacticalScreen) {
        if (screen != TacticalScreen.WALKTHROUGH) {
            stopContinuousWalk()
        }
        _uiState.update { it.copy(currentScreen = screen) }
    }

    fun selectBuilding(building: CampusBuilding) {
        _uiState.update { it.copy(selectedBuilding = building) }
    }

    fun selectBuildingByMeshName(meshName: String) {
        val found = _uiState.value.buildings.find {
            it.glbMeshName.equals(meshName, ignoreCase = true) ||
                it.shortTitle.equals(meshName, ignoreCase = true)
        } ?: return
        _uiState.update { it.copy(selectedBuilding = found) }
    }

    fun selectFloorFilter(floor: Int?) {
        _uiState.update { it.copy(selectedFloorFilter = floor) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectCategory(category: HallCategory) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun toggleGlbModel() {
        _uiState.update { it.copy(showGlbModel = !it.showGlbModel, glbLoadFailed = false) }
    }

    fun markGlbLoadFailed() {
        _uiState.update { it.copy(glbLoadFailed = true, showGlbModel = false) }
    }

    fun toggleWheelchairFilter() {
        _uiState.update { state ->
            val nextWheelchair = !state.onlyWheelchairAccessible
            val updatedHalls = state.halls.map { h ->
                h.copy(
                    steps = CampusRouteGraph.buildHallToHallRoute(
                        fromHall = state.startHall,
                        toHall = h,
                        wheelchairOnly = nextWheelchair
                    )
                )
            }
            val updatedActive = updatedHalls.find { it.rawNumber == state.activeHall.rawNumber } ?: state.activeHall
            state.copy(
                onlyWheelchairAccessible = nextWheelchair,
                halls = updatedHalls,
                activeHall = updatedActive
            )
        }
    }

    fun toggleIotLiveOverlay() {
        _uiState.update { it.copy(showIotLiveOverlay = !it.showIotLiveOverlay) }
    }

    fun setRadarPopupOpen(open: Boolean) {
        _uiState.update { it.copy(isRadarPopupOpen = open) }
    }

    fun toggleArCameraMode() {
        _uiState.update { it.copy(isArCameraMode = !it.isArCameraMode) }
    }

    fun toggleSplitArView() {
        _uiState.update { it.copy(isSplitArView = !it.isSplitArView) }
    }

    fun toggleCompassCameraSync() {
        _uiState.update { it.copy(useCompassCameraSync = !it.useCompassCameraSync) }
    }

    fun onVisualInertialStep(deltaMeters: Float, userAzimuthDeg: Float? = null) {
        if (deltaMeters <= 0f) return
        val state = _uiState.value
        val step = state.activeHall.steps.getOrNull(state.currentStepIndex) ?: return
        // When hardware compass is active & step has 3D waypoints, only advance when facing within ±80° of travel bearing
        if (userAzimuthDeg != null && step.waypoints.size >= 2) {
            val a = step.waypoints.first()
            val b = step.waypoints.last()
            val dx = b.x - a.x
            val dz = b.z - a.z
            if (dx * dx + dz * dz > 0.25f) {
                val targetBearing = ((Math.toDegrees(kotlin.math.atan2(dx.toDouble(), (-dz).toDouble())).toFloat()) + 360f) % 360f
                val delta = kotlin.math.abs(((targetBearing - userAzimuthDeg + 540f) % 360f) - 180f)
                if (delta > 80f && state.useCompassCameraSync) return
            }
        }
        val stepDist = step.distanceMeters.coerceAtLeast(1).toFloat()
        val newWalked = state.arWalkedMetersInStep + deltaMeters
        if (newWalked >= stepDist && state.currentStepIndex < state.activeHall.steps.lastIndex) {
            selectWalkthroughStep(state.currentStepIndex + 1)
        } else {
            _uiState.update {
                it.copy(
                    arWalkedMetersInStep = newWalked.coerceAtMost(stepDist),
                    stepProgressFraction = (newWalked / stepDist).coerceIn(0f, 1f)
                )
            }
        }
    }

    fun updateCorridorYaw(deltaYaw: Float) {
        _uiState.update { state ->
            val updated = (state.corridorYawOffset + deltaYaw).coerceIn(-85f, 85f)
            state.copy(corridorYawOffset = updated)
        }
    }

    fun resetCorridorYaw() {
        _uiState.update { it.copy(corridorYawOffset = 0f) }
    }

    fun dismissScheduleAlert() {
        _uiState.update { it.copy(scheduleAlertDismissed = true) }
    }

    fun setStartHall(hall: CampusHall) {
        stopContinuousWalk()
        _uiState.update { state ->
            val updatedHalls = state.halls.map { h ->
                h.copy(
                    steps = CampusRouteGraph.buildHallToHallRoute(
                        fromHall = hall,
                        toHall = h,
                        wheelchairOnly = state.onlyWheelchairAccessible
                    )
                )
            }
            val updatedActive = updatedHalls.find { it.rawNumber == state.activeHall.rawNumber } ?: state.activeHall
            state.copy(
                startHall = hall,
                startBuildingId = hall.buildingId,
                startFloor = hall.floorNumber,
                halls = updatedHalls,
                activeHall = updatedActive,
                isNavigationStarted = false,
                currentStepIndex = 0,
                stepProgressFraction = 0f,
                arWalkedMetersInStep = 0f,
                corridorYawOffset = 0f
            )
        }
        speakArabic("تم تحديد موقعك الحالي عند ${hall.officialName} في ${hall.buildingName}.")
    }

    fun setDestinationHall(hall: CampusHall) {
        stopContinuousWalk()
        _uiState.update { state ->
            val rebuilt = hall.copy(
                steps = CampusRouteGraph.buildHallToHallRoute(
                    fromHall = state.startHall,
                    toHall = hall,
                    wheelchairOnly = state.onlyWheelchairAccessible
                )
            )
            val targetBuilding = state.buildings.find { it.id == hall.buildingId } ?: state.selectedBuilding
            state.copy(
                activeHall = rebuilt,
                selectedBuilding = targetBuilding,
                isNavigationStarted = false,
                currentStepIndex = 0,
                stepProgressFraction = 0f,
                arWalkedMetersInStep = 0f,
                corridorYawOffset = 0f
            )
        }
        speakArabic("تم اختيار الوجهة: ${hall.officialName}. اضغط بدء التوجيه للانطلاق.")
    }

    fun swapStartAndDestination() {
        stopContinuousWalk()
        val prevStart = _uiState.value.startHall
        val prevDest = _uiState.value.activeHall
        _uiState.update { state ->
            val updatedHalls = state.halls.map { h ->
                h.copy(
                    steps = CampusRouteGraph.buildHallToHallRoute(
                        fromHall = prevDest,
                        toHall = h,
                        wheelchairOnly = state.onlyWheelchairAccessible
                    )
                )
            }
            val newDest = updatedHalls.find { it.rawNumber == prevStart.rawNumber } ?: prevStart
            val targetBuilding = state.buildings.find { it.id == newDest.buildingId } ?: state.selectedBuilding
            state.copy(
                startHall = prevDest,
                startBuildingId = prevDest.buildingId,
                startFloor = prevDest.floorNumber,
                activeHall = newDest,
                selectedBuilding = targetBuilding,
                isNavigationStarted = false,
                currentStepIndex = 0,
                stepProgressFraction = 0f,
                arWalkedMetersInStep = 0f,
                corridorYawOffset = 0f
            )
        }
        speakArabic("تم تبديل نقطة الانطلاق والوجهة.")
    }

    fun startHallNavigation() {
        stopContinuousWalk()
        val state = _uiState.value
        val rebuilt = state.activeHall.copy(
            steps = CampusRouteGraph.buildHallToHallRoute(
                fromHall = state.startHall,
                toHall = state.activeHall,
                wheelchairOnly = state.onlyWheelchairAccessible
            )
        )
        val targetBuilding = state.buildings.find { it.id == rebuilt.buildingId } ?: state.selectedBuilding
        _uiState.update {
            it.copy(
                activeHall = rebuilt,
                selectedBuilding = targetBuilding,
                currentScreen = TacticalScreen.WALKTHROUGH,
                isNavigationStarted = true,
                currentStepIndex = 0,
                stepProgressFraction = 0f,
                arWalkedMetersInStep = 0f,
                corridorYawOffset = 0f
            )
        }
        speakArabic("بدء التوجيه من ${state.startHall.officialName} إلى ${rebuilt.officialName}. المسافة الإجمالية ${rebuilt.totalDistanceMeters} متراً.")
        startContinuousWalk()
    }

    fun stopHallNavigationToPlanner() {
        stopContinuousWalk()
        _uiState.update { it.copy(isNavigationStarted = false) }
    }

    fun setStartingLocation(buildingId: Int, floor: Int) {
        val matched = _uiState.value.halls.firstOrNull { it.buildingId == buildingId && it.floorNumber == floor }
            ?: _uiState.value.halls.firstOrNull { it.buildingId == buildingId }
            ?: CampusRepository.defaultStartHall
        setStartHall(matched)
    }

    fun launchAerialDropAndNavigate(hall: CampusHall) {
        stopContinuousWalk()
        aerialDropJob?.cancel()
        val state = _uiState.value
        val targetBuilding = state.buildings.find { it.id == hall.buildingId }
            ?: state.selectedBuilding
        val rebuiltHall = hall.copy(
            steps = CampusRouteGraph.buildHallToHallRoute(
                fromHall = state.startHall,
                toHall = hall,
                wheelchairOnly = state.onlyWheelchairAccessible
            )
        )

        _uiState.update {
            it.copy(
                activeHall = rebuiltHall,
                selectedBuilding = targetBuilding,
                isNavigationStarted = true,
                currentStepIndex = 0,
                stepProgressFraction = 0f,
                arWalkedMetersInStep = 0f,
                corridorYawOffset = 0f,
                isAerialDropActive = true,
                aerialAltitudeMeters = 280
            )
        }

        speakArabic("بدء التوجيه من ${state.startHall.officialName} نحو ${rebuiltHall.officialName} في ${targetBuilding.shortTitle}.")

        aerialDropJob = viewModelScope.launch {
            val startAlt = 280
            val endAlt = 12
            val totalTicks = 30
            for (tick in 1..totalTicks) {
                delay(48L)
                val fraction = tick.toFloat() / totalTicks
                val eased = 1f - (1f - fraction) * (1f - fraction)
                val currentAlt = (startAlt - ((startAlt - endAlt) * eased)).toInt()
                _uiState.update { it.copy(aerialAltitudeMeters = currentAlt) }
            }
            delay(260L)
            completeAerialDropToWalkthrough()
        }
    }

    fun completeAerialDropToWalkthrough() {
        aerialDropJob?.cancel()
        val hall = _uiState.value.activeHall
        val firstStep = hall.steps.firstOrNull()
        _uiState.update {
            it.copy(
                isAerialDropActive = false,
                aerialAltitudeMeters = 12,
                currentScreen = TacticalScreen.WALKTHROUGH,
                currentStepIndex = 0,
                stepProgressFraction = 0f,
                arWalkedMetersInStep = 0f
            )
        }
        if (firstStep != null) {
            speakArabic(firstStep.voiceGuidanceArabic)
        }
    }

    fun selectWalkthroughStep(index: Int) {
        val hall = _uiState.value.activeHall
        if (index in hall.steps.indices) {
            _uiState.update {
                it.copy(
                    currentStepIndex = index,
                    stepProgressFraction = 0f,
                    arWalkedMetersInStep = 0f,
                    corridorYawOffset = 0f
                )
            }
            speakArabic(hall.steps[index].voiceGuidanceArabic)
        }
    }

    fun nextWalkthroughStep() {
        val state = _uiState.value
        val nextIdx = state.currentStepIndex + 1
        if (nextIdx in state.activeHall.steps.indices) {
            selectWalkthroughStep(nextIdx)
        }
    }

    fun previousWalkthroughStep() {
        val state = _uiState.value
        val prevIdx = state.currentStepIndex - 1
        if (prevIdx in state.activeHall.steps.indices) {
            selectWalkthroughStep(prevIdx)
        }
    }

    fun toggleContinuousWalkSimulation() {
        if (_uiState.value.isContinuousWalkActive) {
            stopContinuousWalk()
        } else {
            startContinuousWalk()
        }
    }

    private fun startContinuousWalk() {
        continuousWalkJob?.cancel()
        val state = _uiState.value
        val startIndex = if (state.currentStepIndex >= state.activeHall.steps.lastIndex) 0 else state.currentStepIndex
        _uiState.update {
            it.copy(
                isContinuousWalkActive = true,
                currentStepIndex = startIndex,
                stepProgressFraction = 0f,
                arWalkedMetersInStep = 0f
            )
        }

        continuousWalkJob = viewModelScope.launch {
            val steps = _uiState.value.activeHall.steps
            for (idx in startIndex until steps.size) {
                val step = steps[idx]
                _uiState.update {
                    it.copy(
                        currentStepIndex = idx,
                        stepProgressFraction = 0f,
                        arWalkedMetersInStep = 0f,
                        corridorYawOffset = 0f
                    )
                }
                speakArabic(step.voiceGuidanceArabic)
                val ticks = 40
                for (t in 1..ticks) {
                    delay(75L)
                    val frac = t.toFloat() / ticks
                    _uiState.update {
                        it.copy(
                            stepProgressFraction = frac,
                            arWalkedMetersInStep = step.distanceMeters * frac
                        )
                    }
                }
            }
            _uiState.update { it.copy(isContinuousWalkActive = false, stepProgressFraction = 1f) }
        }
    }

    fun stopContinuousWalk() {
        continuousWalkJob?.cancel()
        continuousWalkJob = null
        _uiState.update { it.copy(isContinuousWalkActive = false) }
    }

    override fun onCleared() {
        aerialDropJob?.cancel()
        continuousWalkJob?.cancel()
        ttsEngine?.stop()
        ttsEngine?.shutdown()
        super.onCleared()
    }
}
