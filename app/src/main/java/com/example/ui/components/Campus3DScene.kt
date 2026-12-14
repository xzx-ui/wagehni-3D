package com.example.ui.components

import android.annotation.SuppressLint
import android.opengl.Matrix
import android.view.Choreographer
import android.view.MotionEvent
import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessible
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlightLand
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.CampusBuilding
import com.example.model.CampusHall
import com.example.sensors.CompassTelemetry
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.TacticalCardSurface
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalDeepNavy
import com.example.ui.theme.TacticalGold
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary
import com.google.android.filament.Camera
import com.google.android.filament.IndirectLight
import com.google.android.filament.Skybox
import com.google.android.filament.View
import com.google.android.filament.utils.Manipulator
import com.google.android.filament.utils.ModelViewer
import com.google.android.filament.utils.Utils
import kotlinx.coroutines.delay
import java.nio.ByteBuffer
import kotlin.math.hypot
import kotlin.math.roundToInt

// Exact glTF Y-up roof coordinates for each building (Blender X, Z=10.5, -Blender Y)
private val BUILDING_GLTF_ROOF_POS = mapOf(
    6 to floatArrayOf(-18f, 10.5f, -50f),
    5 to floatArrayOf(-18f, 10.5f, -30f),
    4 to floatArrayOf(-18f, 10.5f, -10f),
    3 to floatArrayOf(-18f, 10.5f, 10f),
    2 to floatArrayOf(-18f, 10.5f, 30f),
    1 to floatArrayOf(-18f, 10.5f, 50f),
    7 to floatArrayOf(18f, 10.5f, -50f),
    8 to floatArrayOf(18f, 10.5f, -30f),
    9 to floatArrayOf(18f, 10.5f, -10f),
    10 to floatArrayOf(18f, 10.5f, 10f),
    11 to floatArrayOf(18f, 10.5f, 30f),
    12 to floatArrayOf(18f, 10.5f, 50f),
    13 to floatArrayOf(0f, 9.5f, 8f),     // Cafeteria
    14 to floatArrayOf(0f, 9.5f, -50f)    // Library
)

private class FilamentCampusState(
    val surfaceView: SurfaceView,
    val modelViewer: ModelViewer,
    val manipulator: Manipulator,
    val modelCenter: FloatArray,
    val modelScale: Float,
    var currentRootMatrix: FloatArray = FloatArray(16)
)

@SuppressLint("ClickableViewAccessibility")
@Composable
fun Campus3DSceneScreen(
    buildings: List<CampusBuilding>,
    halls: List<CampusHall>,
    selectedBuilding: CampusBuilding,
    selectedFloorFilter: Int?,
    activeHall: CampusHall,
    compass: CompassTelemetry,
    showIotLiveOverlay: Boolean,
    showGlbModel: Boolean,
    glbLoadFailed: Boolean,
    onlyWheelchairAccessible: Boolean,
    scheduleAlertVisible: Boolean,
    onSelectBuilding: (CampusBuilding) -> Unit,
    onSelectBuildingByMeshName: (String) -> Unit,
    onSelectFloorFilter: (Int?) -> Unit,
    onToggleIotOverlay: () -> Unit,
    onToggleGlbModel: () -> Unit,
    onGlbLoadFailed: () -> Unit,
    onToggleWheelchair: () -> Unit,
    onDismissScheduleAlert: () -> Unit,
    onOpenRadarPopup: () -> Unit,
    onLaunchAerialDrop: (CampusHall) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var autoOrbit by remember { mutableStateOf(false) }
    var isAerialMode by remember { mutableStateOf(false) }
    var glbErrorMessage by remember { mutableStateOf<String?>(null) }
    var filamentState by remember { mutableStateOf<FilamentCampusState?>(null) }
    var projectedPins by remember { mutableStateOf<Map<Int, Offset>>(emptyMap()) }

    // Smooth auto-orbit when toggled (disabled in 90° aerial mode)
    LaunchedEffect(autoOrbit, isAerialMode, filamentState) {
        val state = filamentState ?: return@LaunchedEffect
        while (autoOrbit && !isAerialMode) {
            delay(16L)
            state.manipulator.grabBegin(0, 0, false)
            state.manipulator.grabUpdate(3, 0)
            state.manipulator.grabEnd()
        }
    }

    // Focus Filament scene on selected building & switch between 3D Orbit and 90° Overhead Aerial Map
    LaunchedEffect(selectedBuilding, isAerialMode, filamentState) {
        val state = filamentState ?: return@LaunchedEffect
        val asset = state.modelViewer.asset ?: return@LaunchedEffect
        val tm = state.modelViewer.engine.transformManager
        val rootInst = tm.getInstance(asset.root)
        val rawRoof = BUILDING_GLTF_ROOF_POS[selectedBuilding.id]
        val focusX = if (isAerialMode || rawRoof == null) 0f else (rawRoof[0] - state.modelCenter[0]) * state.modelScale * 0.55f
        val focusZ = if (isAerialMode || rawRoof == null) 0f else (rawRoof[2] - state.modelCenter[2]) * state.modelScale * 0.55f
        val m = FloatArray(16)
        Matrix.setIdentityM(m, 0)
        Matrix.translateM(m, 0, -focusX, 0f, -focusZ)
        Matrix.scaleM(m, 0, state.modelScale, state.modelScale, state.modelScale)
        Matrix.translateM(m, 0, -state.modelCenter[0], -state.modelCenter[1], -state.modelCenter[2])
        tm.setTransform(rootInst, m)
        state.currentRootMatrix = m
    }

    LaunchedEffect(isAerialMode, filamentState) {
        val state = filamentState ?: return@LaunchedEffect
        state.manipulator.jumpToBookmark(state.manipulator.homeBookmark)
        if (isAerialMode) {
            // Pitch orbit manipulator cleanly to 90° overhead top-down view and zoom slightly out
            state.manipulator.grabBegin(0, 0, false)
            state.manipulator.grabUpdate(0, 1800)
            state.manipulator.grabEnd()
            state.manipulator.scroll(0, 0, 3.0f)
        }
    }

    // Single persistent 60fps Choreographer render loop + live 3D-to-screen roof pin projection
    DisposableEffect(Unit) {
        var isActive = true
        var frameCounter = 0
        val choreographer = Choreographer.getInstance()
        val viewMat = DoubleArray(16)
        val projMat = DoubleArray(16)
        val viewF = FloatArray(16)
        val projF = FloatArray(16)
        val vpMat = FloatArray(16)
        val worldPt = FloatArray(4)
        val clipPt = FloatArray(4)

        val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!isActive) return
                val state = filamentState
                if (state != null && state.surfaceView.isAttachedToWindow) {
                    val sv = state.surfaceView
                    val sw = sv.width
                    val sh = sv.height
                    if (sw > 0 && sh > 0) {
                        val aspect = sw.toDouble() / sh.toDouble()
                        // nearPlane = 0.2f, farPlane = 1000f
                        state.modelViewer.camera.setProjection(
                            45.0,
                            aspect,
                            0.2,
                            1000.0,
                            Camera.Fov.VERTICAL
                        )

                        state.modelViewer.render(frameTimeNanos)

                        // Project building roofs into screen space every 3 frames (~20Hz) for crisp pins
                        frameCounter++
                        if (frameCounter % 3 == 0) {
                            state.modelViewer.camera.getViewMatrix(viewMat)
                            state.modelViewer.camera.getProjectionMatrix(projMat)
                            for (i in 0..15) {
                                viewF[i] = viewMat[i].toFloat()
                                projF[i] = projMat[i].toFloat()
                            }
                            Matrix.multiplyMM(vpMat, 0, projF, 0, viewF, 0)
                            val rootM = state.currentRootMatrix
                            val nextPins = HashMap<Int, Offset>(BUILDING_GLTF_ROOF_POS.size)
                            for ((bId, localRoof) in BUILDING_GLTF_ROOF_POS) {
                                val src = floatArrayOf(localRoof[0], localRoof[1], localRoof[2], 1f)
                                Matrix.multiplyMV(worldPt, 0, rootM, 0, src, 0)
                                Matrix.multiplyMV(clipPt, 0, vpMat, 0, worldPt, 0)
                                val cw = clipPt[3]
                                if (cw > 0.1f) {
                                    val ndcX = clipPt[0] / cw
                                    val ndcY = clipPt[1] / cw
                                    val sx = (ndcX * 0.5f + 0.5f) * sw
                                    val sy = (1f - (ndcY * 0.5f + 0.5f)) * sh
                                    if (sx in -40f..(sw + 40f) && sy in 60f..(sh * 0.78f)) {
                                        nextPins[bId] = Offset(sx, sy)
                                    }
                                }
                            }
                            projectedPins = nextPins
                        }
                    }
                }
                choreographer.postFrameCallback(this)
            }
        }
        choreographer.postFrameCallback(frameCallback)
        onDispose {
            isActive = false
            choreographer.removeFrameCallback(frameCallback)
            filamentState = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B111A))
    ) {
        // 1. Native Google Filament 3D GLB Viewport
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .testTag("campus_3d_canvas"),
            factory = { context ->
                val surfaceView = SurfaceView(context)
                try {
                    Utils.init()

                    val manipulator = Manipulator.Builder()
                        .targetPosition(0f, -1.25f, 0f)
                        .orbitHomePosition(7.8f, 7.6f, 11.8f)
                        .orbitSpeed(0.005f, 0.005f)
                        .zoomSpeed(0.055f)
                        .viewport(1080, 1920)
                        .build(Manipulator.Mode.ORBIT)

                    val modelViewer = ModelViewer(
                        surfaceView = surfaceView,
                        manipulator = manipulator
                    )

                    val engine = modelViewer.engine

                    // Soft Ambient Occlusion for crisp courtyard & roof contrast
                    modelViewer.view.ambientOcclusionOptions = View.AmbientOcclusionOptions().apply {
                        enabled = true
                        intensity = 1.15f
                        radius = 0.35f
                    }

                    // Deep tactical slate/navy skybox (#0B111A)
                    modelViewer.scene.skybox = Skybox.Builder()
                        .color(0.043f, 0.067f, 0.102f, 1.0f)
                        .build(engine)

                    // Calibrated IndirectLight (IBL) without washout
                    val shIrradiance = floatArrayOf(
                        0.78f, 0.80f, 0.85f,
                        0.15f, 0.17f, 0.20f,
                        0.08f, 0.06f, 0.04f,
                        0.02f, 0.02f, 0.02f,
                        0.00f, 0.00f, 0.00f,
                        0.00f, 0.00f, 0.00f,
                        0.00f, 0.00f, 0.00f,
                        0.00f, 0.00f, 0.00f,
                        0.00f, 0.00f, 0.00f
                    )
                    modelViewer.scene.indirectLight = IndirectLight.Builder()
                        .irradiance(3, shIrradiance)
                        .intensity(25_000f)
                        .build(engine)

                    // Balanced DirectionalLight (~0.85f sun contrast so pavers/turf/roofs stay crisp)
                    val lm = engine.lightManager
                    val sun = lm.getInstance(modelViewer.light)
                    lm.setColor(sun, 1.0f, 0.96f, 0.90f)
                    lm.setIntensity(sun, 76_000f)
                    lm.setDirection(sun, -0.45f, -0.82f, -0.35f)

                    // Load app/src/main/assets/college_campus.glb
                    val glbBytes = context.assets.open("college_campus.glb").use { it.readBytes() }
                    modelViewer.loadModelGlb(ByteBuffer.wrap(glbBytes))

                    val asset = modelViewer.asset
                        ?: throw IllegalStateException("Filament could not parse college_campus.glb")

                    val bbox = asset.boundingBox
                    val center = bbox.center
                    val half = bbox.halfExtent
                    val maxExtent = maxOf(half[0] * 2f, half[1] * 2f, half[2] * 2f).coerceAtLeast(0.001f)
                    val scale = 12f / maxExtent

                    val tm = engine.transformManager
                    val rootInst = tm.getInstance(asset.root)
                    val transform = FloatArray(16)
                    Matrix.setIdentityM(transform, 0)
                    Matrix.scaleM(transform, 0, scale, scale, scale)
                    Matrix.translateM(transform, 0, -center[0], -center[1], -center[2])
                    tm.setTransform(rootInst, transform)

                    var downX = 0f
                    var downY = 0f
                    surfaceView.setOnTouchListener { _, event ->
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                downX = event.x
                                downY = event.y
                                if (scheduleAlertVisible) {
                                    onDismissScheduleAlert()
                                }
                            }
                            MotionEvent.ACTION_UP -> {
                                val dist = hypot(event.x - downX, event.y - downY)
                                if (dist < 18f) {
                                    val tappedId = projectedPins.entries
                                        .minByOrNull { hypot(it.value.x - event.x, it.value.y - event.y) }
                                        ?.takeIf { hypot(it.value.x - event.x, it.value.y - event.y) < 110f }
                                        ?.key
                                    if (tappedId != null) {
                                        buildings.find { it.id == tappedId }?.let { onSelectBuilding(it) }
                                    }
                                }
                            }
                        }
                        if (!isAerialMode) {
                            modelViewer.onTouchEvent(event)
                        }
                        true
                    }

                    glbErrorMessage = null
                    filamentState = FilamentCampusState(
                        surfaceView = surfaceView,
                        modelViewer = modelViewer,
                        manipulator = manipulator,
                        modelCenter = center.copyOf(),
                        modelScale = scale,
                        currentRootMatrix = transform
                    )
                } catch (t: Throwable) {
                    glbErrorMessage = "${t::class.java.simpleName}: ${t.message ?: "Unknown Filament error"}"
                    onGlbLoadFailed()
                }
                surfaceView
            }
        )

        // 2. Interactive 3D Building Pin Overlay:
        //    - In 3D Orbit View: ONLY selected building's floating pin ("مبنى 01 ↓")
        //    - In 90° Aerial Map Mode: ALL 14 clickable badges ("01".."12", "الكافتيريا", "المكتبة")
        if (glbErrorMessage == null) {
            if (isAerialMode) {
                buildings.forEach { bld ->
                    val pos = projectedPins[bld.id] ?: return@forEach
                    val isSel = bld.id == selectedBuilding.id
                    val badgeText = when (bld.id) {
                        13 -> "الكافتيريا"
                        14 -> "المكتبة"
                        else -> bld.id.toString().padStart(2, '0')
                    }
                    val halfW = with(density) { (if (bld.id >= 13) 34.dp else 18.dp).roundToPx() }
                    val halfH = with(density) { 18.dp.roundToPx() }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .offset { IntOffset(pos.x.roundToInt() - halfW, pos.y.roundToInt() - halfH) }
                            .clickable { onSelectBuilding(bld) }
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSel) NeonCyan else Color.Black.copy(alpha = 0.80f),
                            modifier = Modifier.border(
                                width = if (isSel) 2.dp else 1.dp,
                                color = if (isSel) NeonEmerald else bld.tacticalColor,
                                shape = RoundedCornerShape(10.dp)
                            )
                        ) {
                            Text(
                                text = if (isSel) "$badgeText ↓" else badgeText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isSel) TacticalObsidian else Color.White,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            } else {
                val selPos = projectedPins[selectedBuilding.id]
                if (selPos != null) {
                    val halfW = with(density) { 44.dp.roundToPx() }
                    val offsetH = with(density) { 54.dp.roundToPx() }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.offset {
                            IntOffset(selPos.x.roundToInt() - halfW, selPos.y.roundToInt() - offsetH)
                        }
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.84f),
                            modifier = Modifier.border(1.8.dp, NeonCyan, RoundedCornerShape(12.dp))
                        ) {
                            Text(
                                text = selectedBuilding.shortTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = NeonCyan,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = "↓",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = NeonEmerald
                        )
                    }
                }
            }
        }

        // Exact Error Display if college_campus.glb fails to load
        glbErrorMessage?.let { err ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = TacticalDeepNavy.copy(alpha = 0.95f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 20.dp)
                    .border(1.5.dp, TacticalCrimson, RoundedCornerShape(18.dp))
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(18.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = TacticalCrimson,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "تعذر تحميل نموذج الحرم ثلاثي الأبعاد (college_campus.glb)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TacticalTextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TacticalGold
                    )
                }
            }
        }

        // 3. Top Tactical HUD Bar (Mini-Radar + 90° Aerial Toggle + Camera Controls)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .align(Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniRadarWidget(
                    compass = compass,
                    buildings = buildings,
                    activeHall = activeHall,
                    onClick = onOpenRadarPopup
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(1.dp, NeonCyan.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    // 90° Top-Down Interactive Aerial Map Toggle
                    IconButton(
                        onClick = {
                            isAerialMode = !isAerialMode
                            if (isAerialMode) autoOrbit = false
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("toggle_aerial_map_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Map,
                            contentDescription = "خريطة جوية 90 درجة",
                            tint = if (isAerialMode) NeonEmerald else NeonCyan
                        )
                    }
                    IconButton(
                        onClick = {
                            if (isAerialMode) isAerialMode = false
                            autoOrbit = !autoOrbit
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("toggle_auto_orbit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RotateRight,
                            contentDescription = "تدوير حر 360 درجة",
                            tint = if (autoOrbit) NeonEmerald else NeonCyan
                        )
                    }
                    IconButton(
                        onClick = {
                            if (!isAerialMode) filamentState?.manipulator?.scroll(0, 0, -2.0f)
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomIn,
                            contentDescription = "تكبير الحرم",
                            tint = TacticalTextPrimary
                        )
                    }
                    IconButton(
                        onClick = {
                            if (!isAerialMode) filamentState?.manipulator?.scroll(0, 0, 2.0f)
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomOut,
                            contentDescription = "تصغير الحرم",
                            tint = TacticalTextPrimary
                        )
                    }
                    IconButton(
                        onClick = {
                            autoOrbit = false
                            isAerialMode = false
                            filamentState?.let { st ->
                                st.manipulator.jumpToBookmark(st.manipulator.homeBookmark)
                            }
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CenterFocusStrong,
                            contentDescription = "إعادة ضبط الكاميرا",
                            tint = TacticalGold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Floor Filter & Accessibility Pill Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .border(1.dp, NeonCyan.copy(alpha = 0.32f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("floor_slicing_bar")
            ) {
                Icon(
                    imageVector = Icons.Default.Layers,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(18.dp)
                )
                val floorOptions = listOf(
                    null to "كل الطوابق",
                    0 to "الأرضي 0",
                    2 to "العلوي 2"
                )
                floorOptions.forEach { (floorVal, label) ->
                    val selected = selectedFloorFilter == floorVal
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectFloorFilter(floorVal) },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonCyan.copy(alpha = 0.25f),
                            selectedLabelColor = NeonCyan,
                            containerColor = Color.Transparent,
                            labelColor = TacticalTextPrimary
                        )
                    )
                }

                FilterChip(
                    selected = onlyWheelchairAccessible,
                    onClick = onToggleWheelchair,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Accessible,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = "مسارات الكراسي",
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TacticalGold.copy(alpha = 0.28f),
                        selectedLabelColor = TacticalGold,
                        containerColor = Color.Transparent,
                        labelColor = TacticalTextPrimary
                    )
                )
            }

            // Collapsible Schedule Reminder Banner (dismissible via X or touching the 3D viewport)
            if (scheduleAlertVisible) {
                Spacer(modifier = Modifier.height(6.dp))
                val hall124 = halls.find { it.rawNumber == "124" } ?: activeHall
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = TacticalCardSurface.copy(alpha = 0.95f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, TacticalGold.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                        .clickable {
                            onDismissScheduleAlert()
                            onLaunchAerialDrop(hall124)
                        }
                        .testTag("sis_schedule_alert_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = TacticalGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "محاضرتك القادمة في قاعة 124 - معمل سيسكو بعد 15 دقيقة",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TacticalTextPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissScheduleAlert,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "إغلاق التنبيه",
                                tint = TacticalTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // 4. Bottom Building Selector & Selected Building Tactical Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 8.dp)
            ) {
                buildings.forEach { bld ->
                    val isSelected = bld.id == selectedBuilding.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) bld.tacticalColor.copy(alpha = 0.22f) else TacticalDeepNavy.copy(alpha = 0.9f),
                        modifier = Modifier
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) bld.tacticalColor else bld.tacticalColor.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onSelectBuilding(bld) }
                            .testTag("building_chip_${bld.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(bld.tacticalColor)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = bld.shortTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) bld.tacticalColor else TacticalTextPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            val buildingHalls = halls.filter { hall ->
                hall.buildingId == selectedBuilding.id &&
                    (selectedFloorFilter == null || hall.floorNumber == selectedFloorFilter)
            }.ifEmpty {
                halls.filter { it.buildingId == selectedBuilding.id }
            }
            val primaryHall = buildingHalls.firstOrNull() ?: activeHall

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = TacticalDeepNavy.copy(alpha = 0.94f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.5.dp,
                        color = selectedBuilding.tacticalColor.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(20.dp)
                    )
                    .testTag("selected_building_card")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedBuilding.officialName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TacticalTextPrimary
                            )
                            Text(
                                text = "${selectedBuilding.floorsCount} طوابق | ${selectedBuilding.entrancesCount} مداخل رئيسية",
                                style = MaterialTheme.typography.bodyMedium,
                                color = selectedBuilding.tacticalColor
                            )
                        }

                        Button(
                            onClick = { onLaunchAerialDrop(primaryHall) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonCyan,
                                contentColor = TacticalObsidian
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("campus_3d_drop_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FlightLand,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "ملاحة ${primaryHall.code}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = selectedBuilding.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TacticalTextSecondary
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        buildingHalls.forEach { hall ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = TacticalCardSurface,
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        if (hall.isAvailableNow) NeonEmerald.copy(alpha = 0.6f) else TacticalGold.copy(alpha = 0.6f),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { onLaunchAerialDrop(hall) }
                                    .testTag("quick_hall_chip_${hall.rawNumber}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (hall.isAvailableNow) NeonEmerald else TacticalGold)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${hall.code} • ${hall.officialName} (${hall.floorLabel})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TacticalTextPrimary,
                                        maxLines = 1,
                                        softWrap = false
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
