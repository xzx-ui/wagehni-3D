package com.example.ui.components

import android.annotation.SuppressLint
import android.opengl.Matrix
import android.view.Choreographer
import android.view.Surface
import android.view.SurfaceView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FlightLand
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.google.android.filament.Box as FilamentBox
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.Skybox
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.utils.Utils
import kotlinx.coroutines.delay
import java.nio.ByteBuffer
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private data class BuildingWorldBounds(
    val centerX: Float,
    val centerZ: Float,
    val maxYAll: Float,
    val maxYFloor0: Float
)

private class NativeFilamentHolder(
    val surfaceView: SurfaceView,
    val engine: Engine,
    val renderer: Renderer,
    val scene: Scene,
    val view: View,
    val camera: Camera,
    val cameraEntity: Int,
    val sunEntity: Int,
    val skybox: Skybox,
    val indirectLight: IndirectLight,
    val uiHelper: UiHelper,
    val materialProvider: UbershaderProvider,
    val assetLoader: AssetLoader,
    val resourceLoader: ResourceLoader,
    val asset: FilamentAsset,
    val modelScale: Float,
    val groundWorldY: Float,
    val floor0Entities: IntArray,
    val envFloor0Entities: IntArray,
    val floor1Entities: IntArray,
    val buildingBounds: Map<Int, BuildingWorldBounds>,
    var swapChain: SwapChain? = null,
    var isDestroyed: Boolean = false
)

/**
 * Places the composable's bottom-center tip (the `↓` pointer) at exact physical LTR screen pixel `(pos.x, pos.y)`.
 * Uses `place()` rather than `placeRelative()` so Arabic RTL layout NEVER mirrors the 3D X coordinate!
 */
private fun Modifier.pinTipAtScreenPx(screenPos: Offset): Modifier =
    this.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            placeable.place(
                x = (screenPos.x - placeable.width * 0.5f).roundToInt(),
                y = (screenPos.y - placeable.height).roundToInt()
            )
        }
    }

/**
 * Places the composable's exact center at physical LTR screen pixel `(pos.x, pos.y)` (for 85° aerial map pills).
 */
private fun Modifier.pinCenterAtScreenPx(screenPos: Offset): Modifier =
    this.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            placeable.place(
                x = (screenPos.x - placeable.width * 0.5f).roundToInt(),
                y = (screenPos.y - placeable.height * 0.5f).roundToInt()
            )
        }
    }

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
    // Strict spherical orbit camera state: pitch strictly clamped 15°..85°, never 90° Gimbal Lock, never underground!
    var targetYawDeg by remember { mutableFloatStateOf(36f) }
    var targetPitchDeg by remember { mutableFloatStateOf(42f) }
    var targetDistance by remember { mutableFloatStateOf(13.5f) }
    var focusWorldX by remember { mutableFloatStateOf(0f) }
    var focusWorldZ by remember { mutableFloatStateOf(0f) }

    var autoOrbit by remember { mutableStateOf(false) }
    var isAerialMode by remember { mutableStateOf(false) }
    var isRoomsDrawerExpanded by remember { mutableStateOf(false) }
    var showBuildingPins by remember { mutableStateOf(true) }
    var glbErrorMessage by remember { mutableStateOf<String?>(null) }
    var holder by remember { mutableStateOf<NativeFilamentHolder?>(null) }
    var projectedPins by remember { mutableStateOf<Map<Int, Offset>>(emptyMap()) }

    val latestFloorFilter by rememberUpdatedState(selectedFloorFilter)
    val latestIsAerialMode by rememberUpdatedState(isAerialMode)
    val latestIsDrawerExpanded by rememberUpdatedState(isRoomsDrawerExpanded)

    // Smooth auto-orbit (disabled in 85° aerial map mode)
    LaunchedEffect(autoOrbit, isAerialMode) {
        while (autoOrbit && !isAerialMode) {
            delay(16L)
            targetYawDeg = (targetYawDeg + 0.45f) % 360f
        }
    }

    // Live Floor Isolation Toggle (عزل الطوابق: الأرضي 0 shows Floor0 only, الأول 1/العلوي shows Floor1 only, كل الطوابق shows both)
    LaunchedEffect(selectedFloorFilter, holder) {
        val h = holder ?: return@LaunchedEffect
        if (h.isDestroyed) return@LaunchedEffect
        when (selectedFloorFilter) {
            0 -> {
                if (h.floor1Entities.isNotEmpty()) h.scene.removeEntities(h.floor1Entities)
                if (h.floor0Entities.isNotEmpty()) h.scene.addEntities(h.floor0Entities)
            }
            2 -> {
                val envSet = h.envFloor0Entities.toHashSet()
                val nonEnvF0 = h.floor0Entities.filterNot { it in envSet }.toIntArray()
                if (nonEnvF0.isNotEmpty()) h.scene.removeEntities(nonEnvF0)
                if (h.envFloor0Entities.isNotEmpty()) h.scene.addEntities(h.envFloor0Entities)
                if (h.floor1Entities.isNotEmpty()) h.scene.addEntities(h.floor1Entities)
            }
            else -> {
                if (h.floor0Entities.isNotEmpty()) h.scene.addEntities(h.floor0Entities)
                if (h.floor1Entities.isNotEmpty()) h.scene.addEntities(h.floor1Entities)
            }
        }
    }

    // Focus camera cleanly onto the selected building's REAL combined mesh bounding box center
    LaunchedEffect(selectedBuilding, isAerialMode, holder) {
        val h = holder ?: return@LaunchedEffect
        if (isAerialMode) {
            focusWorldX = 0f
            focusWorldZ = 0f
            targetPitchDeg = 85f // Strict 85° overhead cap (prevents 90.0° Gimbal Lock black screen!)
            targetYawDeg = 0f
            targetDistance = 15.6f
        } else {
            val bounds = h.buildingBounds[selectedBuilding.id]
            if (bounds != null) {
                focusWorldX = bounds.centerX
                focusWorldZ = bounds.centerZ
            }
        }
    }

    // 60fps Choreographer Render Loop + Every-Frame Exact worldToScreen Projection + Strict Native Disposal
    DisposableEffect(Unit) {
        var isActive = true
        var curYaw = targetYawDeg
        var curPitch = targetPitchDeg
        var curDist = targetDistance
        var curTx = focusWorldX
        var curTz = focusWorldZ

        val choreographer = Choreographer.getInstance()
        val viewMat = DoubleArray(16)
        val projMat = DoubleArray(16)
        val viewF = FloatArray(16)
        val projF = FloatArray(16)
        val vpMat = FloatArray(16)
        val clipPt = FloatArray(4)
        val worldPt = FloatArray(4)

        val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!isActive) return
                val h = holder
                if (h != null && !h.isDestroyed && h.surfaceView.isAttachedToWindow) {
                    val sc = h.swapChain
                    val sw = h.surfaceView.width
                    val sh = h.surfaceView.height
                    if (sc != null && sw > 0 && sh > 0) {
                        val lerp = 0.18f
                        // Shortest-arc yaw interpolation prevents 360° -> 0° spin wraparound!
                        val yawDelta = ((targetYawDeg - curYaw + 540f) % 360f) - 180f
                        curYaw = (curYaw + yawDelta * lerp + 360f) % 360f
                        curPitch = (curPitch + (targetPitchDeg - curPitch) * lerp).coerceIn(15f, 85f)
                        curDist = (curDist + (targetDistance - curDist) * lerp).coerceIn(5.5f, 22.0f)
                        curTx += (focusWorldX - curTx) * lerp
                        curTz += (focusWorldZ - curTz) * lerp

                        val pitchRad = Math.toRadians(curPitch.toDouble())
                        val yawRad = Math.toRadians(curYaw.toDouble())
                        val horiz = curDist * cos(pitchRad)
                        val eyeX = curTx + horiz * sin(yawRad)
                        val eyeZ = curTz + horiz * cos(yawRad)
                        // Strict ground floor clamp: camera.position.y >= groundY + 1.5f ALWAYS (never goes underground!)
                        val minEyeY = (h.groundWorldY + 1.5f).toDouble()
                        val eyeY = (curDist * sin(pitchRad)).coerceAtLeast(minEyeY)

                        val lookY = when {
                            latestIsAerialMode -> 0.0
                            latestIsDrawerExpanded -> -0.65
                            else -> -0.05
                        }

                        val aspect = sw.toDouble() / sh.toDouble()
                        h.camera.setProjection(45.0, aspect, 0.2, 1000.0, Camera.Fov.VERTICAL)
                        h.camera.lookAt(eyeX, eyeY, eyeZ, curTx.toDouble(), lookY, curTz.toDouble(), 0.0, 1.0, 0.0)

                        if (h.renderer.beginFrame(sc, frameTimeNanos)) {
                            h.renderer.render(h.view)
                            h.renderer.endFrame()
                        }

                        // Project EVERY building's exact 3D anchor point (centerX, maxY + 0.6m, centerZ) EVERY frame!
                        h.camera.getViewMatrix(viewMat)
                        h.camera.getProjectionMatrix(projMat)
                        for (i in 0..15) {
                            viewF[i] = viewMat[i].toFloat()
                            projF[i] = projMat[i].toFloat()
                        }
                        Matrix.multiplyMM(vpMat, 0, projF, 0, viewF, 0)

                        val isGroundOnly = latestFloorFilter == 0
                        val yLift = (if (latestIsAerialMode) 0.25f else 0.60f) * h.modelScale
                        val nextPins = HashMap<Int, Offset>(h.buildingBounds.size)
                        for ((bId, bBounds) in h.buildingBounds) {
                            val topY = if (isGroundOnly) bBounds.maxYFloor0 else bBounds.maxYAll
                            worldPt[0] = bBounds.centerX
                            worldPt[1] = topY + yLift
                            worldPt[2] = bBounds.centerZ
                            worldPt[3] = 1f
                            Matrix.multiplyMV(clipPt, 0, vpMat, 0, worldPt, 0)
                            val cw = clipPt[3]
                            if (cw > 0.15f) {
                                val ndcX = clipPt[0] / cw
                                val ndcY = clipPt[1] / cw
                                val sx = (ndcX * 0.5f + 0.5f) * sw
                                val sy = (1f - (ndcY * 0.5f + 0.5f)) * sh
                                if (sx in -80f..(sw + 80f) && sy in -40f..(sh + 40f)) {
                                    nextPins[bId] = Offset(sx, sy)
                                }
                            }
                        }
                        projectedPins = nextPins
                    }
                }
                choreographer.postFrameCallback(this)
            }
        }
        choreographer.postFrameCallback(frameCallback)

        onDispose {
            isActive = false
            choreographer.removeFrameCallback(frameCallback)
            val h = holder
            holder = null
            if (h != null && !h.isDestroyed) {
                h.isDestroyed = true
                runCatching { h.uiHelper.detach() }
                runCatching { h.resourceLoader.asyncCancelLoad() }
                runCatching { h.resourceLoader.destroy() }
                runCatching { h.assetLoader.destroyAsset(h.asset) }
                runCatching { h.assetLoader.destroy() }
                runCatching { h.materialProvider.destroyMaterials() }
                runCatching { h.materialProvider.destroy() }
                runCatching { h.swapChain?.let { h.engine.destroySwapChain(it) } }
                runCatching { h.engine.destroySkybox(h.skybox) }
                runCatching { h.engine.destroyIndirectLight(h.indirectLight) }
                runCatching { h.engine.destroyEntity(h.sunEntity) }
                runCatching { h.engine.destroyRenderer(h.renderer) }
                runCatching { h.engine.destroyView(h.view) }
                runCatching { h.engine.destroyScene(h.scene) }
                runCatching { h.engine.destroyCameraComponent(h.cameraEntity) }
                runCatching { EntityManager.get().destroy(h.cameraEntity) }
                runCatching { EntityManager.get().destroy(h.sunEntity) }
                runCatching { h.engine.destroy() }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B111A))
    ) {
        // 1. Native Google Filament 3D GLB Viewport with Clamped Orbit (15°..85°), Pinch-Zoom & Tap Selection
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isAerialMode) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (scheduleAlertVisible) onDismissScheduleAlert()
                        if (isAerialMode) {
                            targetDistance = (targetDistance / zoom).coerceIn(8.0f, 22.0f)
                            focusWorldX = (focusWorldX - pan.x * 0.01f).coerceIn(-4.5f, 4.5f)
                            focusWorldZ = (focusWorldZ - pan.y * 0.01f).coerceIn(-6.5f, 6.5f)
                        } else {
                            autoOrbit = false
                            targetYawDeg = (targetYawDeg - pan.x * 0.32f + 360f) % 360f
                            targetPitchDeg = (targetPitchDeg + pan.y * 0.24f).coerceIn(15f, 85f)
                            targetDistance = (targetDistance / zoom).coerceIn(5.5f, 22.0f)
                        }
                    }
                }
                .pointerInput(buildings) {
                    detectTapGestures { tap ->
                        if (scheduleAlertVisible) onDismissScheduleAlert()
                        val tappedId = projectedPins.entries
                            .minByOrNull { hypot(it.value.x - tap.x, it.value.y - tap.y) }
                            ?.takeIf { hypot(it.value.x - tap.x, it.value.y - tap.y) < 115f }
                            ?.key
                        if (tappedId != null) {
                            buildings.find { it.id == tappedId }?.let { onSelectBuilding(it) }
                        }
                    }
                }
                .testTag("campus_3d_canvas"),
            factory = { context ->
                val surfaceView = SurfaceView(context)
                try {
                    Utils.init()
                    val engine = Engine.create()
                    val renderer = engine.createRenderer()
                    val scene = engine.createScene()
                    val view = engine.createView()
                    val cameraEntity = EntityManager.get().create()
                    val camera = engine.createCamera(cameraEntity)

                    view.scene = scene
                    view.camera = camera
                    view.ambientOcclusionOptions = View.AmbientOcclusionOptions().apply {
                        enabled = true
                        intensity = 1.15f
                        radius = 0.35f
                    }

                    val skybox = Skybox.Builder()
                        .color(0.043f, 0.067f, 0.102f, 1.0f)
                        .build(engine)
                    scene.skybox = skybox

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
                    val indirectLight = IndirectLight.Builder()
                        .irradiance(3, shIrradiance)
                        .intensity(26_000f)
                        .build(engine)
                    scene.indirectLight = indirectLight

                    val sunEntity = EntityManager.get().create()
                    LightManager.Builder(LightManager.Type.DIRECTIONAL)
                        .color(1.0f, 0.96f, 0.90f)
                        .intensity(76_000f)
                        .direction(-0.45f, -0.82f, -0.35f)
                        .castShadows(false)
                        .build(engine, sunEntity)
                    scene.addEntity(sunEntity)

                    val materialProvider = UbershaderProvider(engine)
                    val assetLoader = AssetLoader(engine, materialProvider, EntityManager.get())
                    val resourceLoader = ResourceLoader(engine)

                    val glbBytes = context.assets.open("college_campus.glb").use { it.readBytes() }
                    val asset = assetLoader.createAsset(ByteBuffer.wrap(glbBytes))
                        ?: throw IllegalStateException("Filament could not parse college_campus.glb")

                    resourceLoader.loadResources(asset)
                    asset.releaseSourceData()
                    scene.addEntities(asset.entities)

                    val tm = engine.transformManager
                    val rm = engine.renderableManager
                    val bbox = asset.boundingBox
                    val center = bbox.center
                    val half = bbox.halfExtent
                    val maxExtent = minOf(maxOf(half[0] * 2f, half[2] * 2f), 160f).coerceAtLeast(10f)
                    val scale = 12.0f / maxExtent
                    val yOffset = -center[1] + half[1] * 0.4f

                    // Synchronously commit root transform so ALL descendant world transforms are immediately accurate!
                    val rootInst = tm.getInstance(asset.root)
                    val rootTransform = FloatArray(16)
                    Matrix.setIdentityM(rootTransform, 0)
                    Matrix.scaleM(rootTransform, 0, scale, scale, scale)
                    Matrix.translateM(rootTransform, 0, -center[0], yOffset, -center[2])
                    tm.openLocalTransformTransaction()
                    tm.setTransform(rootInst, rootTransform)
                    tm.commitLocalTransformTransaction()

                    // Walk up ancestor entities via TransformManager.getParent(instance) -> parentEntity
                    fun collectAncestorNames(entity: Int): List<String> {
                        val names = ArrayList<String>(4)
                        var curEnt = entity
                        var guard = 0
                        while (curEnt != 0 && guard < 12) {
                            val nm = asset.getName(curEnt)
                            if (!nm.isNullOrEmpty()) names.add(nm)
                            val curInst = tm.getInstance(curEnt)
                            if (curInst == 0) break
                            curEnt = tm.getParent(curInst)
                            guard++
                        }
                        return names
                    }

                    val floor0List = ArrayList<Int>()
                    val envFloor0List = ArrayList<Int>()
                    val floor1List = ArrayList<Int>()

                    // Accumulate exact union world-space AABB across ALL child primitives of each building!
                    class MutableBounds(
                        var minX: Float = Float.POSITIVE_INFINITY,
                        var minY: Float = Float.POSITIVE_INFINITY,
                        var minZ: Float = Float.POSITIVE_INFINITY,
                        var maxX: Float = Float.NEGATIVE_INFINITY,
                        var maxYAll: Float = Float.NEGATIVE_INFINITY,
                        var maxZ: Float = Float.NEGATIVE_INFINITY,
                        var maxYFloor0: Float = Float.NEGATIVE_INFINITY,
                        var hasAny: Boolean = false
                    )

                    val accumMap = HashMap<Int, MutableBounds>(buildings.size)
                    for (b in buildings) accumMap[b.id] = MutableBounds()

                    val nodeBox = FilamentBox()
                    val worldM = FloatArray(16)
                    val cornerIn = FloatArray(4)
                    val cornerOut = FloatArray(4)

                    for (ent in asset.entities) {
                        if (!rm.hasComponent(ent)) continue
                        val rInst = rm.getInstance(ent)
                        val tInst = tm.getInstance(ent)
                        if (rInst == 0 || tInst == 0) continue

                        val ancNames = collectAncestorNames(ent)
                        val isFloor1 = ancNames.any { it.endsWith("_Floor1", ignoreCase = true) }
                        val isEnvF0 = !isFloor1 && ancNames.any { it.contains("Campus_Environment_Floor0", ignoreCase = true) }
                        if (isFloor1) {
                            floor1List.add(ent)
                        } else {
                            floor0List.add(ent)
                            if (isEnvF0) envFloor0List.add(ent)
                        }

                        val matchedBuilding = buildings.find { bld ->
                            ancNames.any { nm ->
                                nm.equals(bld.glbMeshName, ignoreCase = true) ||
                                    nm.startsWith("${bld.glbMeshName}_", ignoreCase = true)
                            }
                        }
                        if (matchedBuilding != null) {
                            val acc = accumMap[matchedBuilding.id]!!
                            rm.getAxisAlignedBoundingBox(rInst, nodeBox)
                            tm.getWorldTransform(tInst, worldM)
                            val cx = nodeBox.center[0]
                            val cy = nodeBox.center[1]
                            val cz = nodeBox.center[2]
                            val hx = nodeBox.halfExtent[0]
                            val hy = nodeBox.halfExtent[1]
                            val hz = nodeBox.halfExtent[2]

                            for (sx in -1..1 step 2) {
                                for (sy in -1..1 step 2) {
                                    for (sz in -1..1 step 2) {
                                        cornerIn[0] = cx + sx * hx
                                        cornerIn[1] = cy + sy * hy
                                        cornerIn[2] = cz + sz * hz
                                        cornerIn[3] = 1f
                                        Matrix.multiplyMV(cornerOut, 0, worldM, 0, cornerIn, 0)
                                        val wx = cornerOut[0]
                                        val wy = cornerOut[1]
                                        val wz = cornerOut[2]
                                        if (wx < acc.minX) acc.minX = wx
                                        if (wx > acc.maxX) acc.maxX = wx
                                        if (wy < acc.minY) acc.minY = wy
                                        if (wy > acc.maxYAll) acc.maxYAll = wy
                                        if (!isFloor1 && wy > acc.maxYFloor0) acc.maxYFloor0 = wy
                                        if (wz < acc.minZ) acc.minZ = wz
                                        if (wz > acc.maxZ) acc.maxZ = wz
                                        acc.hasAny = true
                                    }
                                }
                            }
                        }
                    }

                    val groundYWorld = yOffset * scale
                    val finalBounds = HashMap<Int, BuildingWorldBounds>(buildings.size)
                    for ((bId, acc) in accumMap) {
                        if (acc.hasAny) {
                            val f0Top = if (acc.maxYFloor0.isFinite()) acc.maxYFloor0 else (acc.minY + acc.maxYAll) * 0.5f
                            finalBounds[bId] = BuildingWorldBounds(
                                centerX = (acc.minX + acc.maxX) * 0.5f,
                                centerZ = (acc.minZ + acc.maxZ) * 0.5f,
                                maxYAll = acc.maxYAll,
                                maxYFloor0 = f0Top
                            )
                        }
                    }

                    val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
                    val createdHolder = NativeFilamentHolder(
                        surfaceView = surfaceView,
                        engine = engine,
                        renderer = renderer,
                        scene = scene,
                        view = view,
                        camera = camera,
                        cameraEntity = cameraEntity,
                        sunEntity = sunEntity,
                        skybox = skybox,
                        indirectLight = indirectLight,
                        uiHelper = uiHelper,
                        materialProvider = materialProvider,
                        assetLoader = assetLoader,
                        resourceLoader = resourceLoader,
                        asset = asset,
                        modelScale = scale,
                        groundWorldY = groundYWorld,
                        floor0Entities = floor0List.toIntArray(),
                        envFloor0Entities = envFloor0List.toIntArray(),
                        floor1Entities = floor1List.toIntArray(),
                        buildingBounds = finalBounds
                    )

                    uiHelper.renderCallback = object : UiHelper.RendererCallback {
                        override fun onNativeWindowChanged(surface: Surface) {
                            if (createdHolder.isDestroyed) return
                            createdHolder.swapChain?.let { engine.destroySwapChain(it) }
                            createdHolder.swapChain = engine.createSwapChain(surface)
                        }

                        override fun onDetachedFromSurface() {
                            if (createdHolder.isDestroyed) return
                            createdHolder.swapChain?.let {
                                engine.destroySwapChain(it)
                                engine.flushAndWait()
                                createdHolder.swapChain = null
                            }
                        }

                        override fun onResized(width: Int, height: Int) {
                            if (createdHolder.isDestroyed) return
                            view.viewport = Viewport(0, 0, width, height)
                        }
                    }
                    uiHelper.attachTo(surfaceView)

                    glbErrorMessage = null
                    holder = createdHolder
                } catch (t: Throwable) {
                    glbErrorMessage = "${t::class.java.simpleName}: ${t.message ?: "Unknown Filament error"}"
                    onGlbLoadFailed()
                }
                surfaceView
            }
        )

        // 2. Exact-Center-Locked Building Pins (LTR absolute screen pixel placement — zero RTL mirroring or rotation drift!):
        //    - 3D Orbit View: Selected building's floating badge + `↓` tip glued directly onto its 3D roof center!
        //    - 85° Aerial Map Mode: ALL 14 clickable badges centered directly on each building's real 3D worldToScreen center!
        if (glbErrorMessage == null && showBuildingPins) {
            if (isAerialMode) {
                buildings.forEach { bld ->
                    val pos = projectedPins[bld.id] ?: return@forEach
                    val isSel = bld.id == selectedBuilding.id
                    val badgeText = when (bld.id) {
                        13 -> "الكافتيريا"
                        14 -> "المكتبة"
                        15 -> "المعرفة"
                        else -> bld.id.toString().padStart(2, '0')
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .pinCenterAtScreenPx(pos)
                            .clickable { onSelectBuilding(bld) }
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSel) NeonCyan else Color.Black.copy(alpha = 0.85f),
                            modifier = Modifier.border(
                                width = if (isSel) 2.dp else 1.2.dp,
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
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            } else {
                val selPos = projectedPins[selectedBuilding.id]
                if (selPos != null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.pinTipAtScreenPx(selPos)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.88f),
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
                            style = MaterialTheme.typography.titleLarge,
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

        // 3. Top Tactical HUD Bar (Mini-Radar + 90°/85° Aerial Map Toggle + Floor Isolation + Camera Controls)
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
                    IconButton(
                        onClick = { showBuildingPins = !showBuildingPins },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("toggle_pins_visibility_button")
                    ) {
                        Icon(
                            imageVector = if (showBuildingPins) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = if (showBuildingPins) "إخفاء أرقام المباني" else "إظهار أرقام المباني",
                            tint = if (showBuildingPins) NeonCyan else TacticalTextSecondary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isAerialMode) NeonEmerald.copy(alpha = 0.25f) else Color.Transparent,
                        modifier = Modifier
                            .clickable {
                                isAerialMode = !isAerialMode
                                if (isAerialMode) {
                                    autoOrbit = false
                                    showBuildingPins = true
                                } else {
                                    targetPitchDeg = 42f
                                    targetYawDeg = 36f
                                    targetDistance = 13.5f
                                }
                            }
                            .testTag("toggle_aerial_map_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Map,
                                contentDescription = "خريطة جوية 90°",
                                tint = if (isAerialMode) NeonEmerald else NeonCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "90°",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isAerialMode) NeonEmerald else NeonCyan,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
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
                        onClick = { targetDistance = (targetDistance - 2.0f).coerceIn(5.5f, 22.0f) },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomIn,
                            contentDescription = "تكبير الحرم",
                            tint = TacticalTextPrimary
                        )
                    }
                    IconButton(
                        onClick = { targetDistance = (targetDistance + 2.0f).coerceIn(5.5f, 22.0f) },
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
                            targetYawDeg = 36f
                            targetPitchDeg = 42f
                            targetDistance = 13.5f
                            focusWorldX = 0f
                            focusWorldZ = 0f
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

            // Floor Isolation (عزل الطوابق) & Accessibility Pill Bar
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
                    2 to "الأول 1 / العلوي"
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
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = TacticalCrimson.copy(alpha = 0.22f),
                            modifier = Modifier
                                .border(1.dp, TacticalCrimson.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                .clickable { onDismissScheduleAlert() }
                                .testTag("clear_notifications_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsOff,
                                    contentDescription = "مسح الإشعارات",
                                    tint = TacticalCrimson,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "مسح",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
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

        // 4. Collapsible Bottom Building & Rooms Drawer (زر إدراج لإخفاء/إظهار القاعات)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            val buildingHalls = halls.filter { hall ->
                hall.buildingId == selectedBuilding.id &&
                    (selectedFloorFilter == null || hall.floorNumber == selectedFloorFilter)
            }.ifEmpty {
                halls.filter { it.buildingId == selectedBuilding.id }
            }
            val primaryHall = buildingHalls.firstOrNull() ?: activeHall

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = TacticalDeepNavy.copy(alpha = 0.94f),
                modifier = Modifier
                    .border(
                        width = 1.3.dp,
                        color = if (isRoomsDrawerExpanded) NeonCyan else selectedBuilding.tacticalColor.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(999.dp)
                    )
                    .clickable { isRoomsDrawerExpanded = !isRoomsDrawerExpanded }
                    .testTag("toggle_rooms_drawer_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = if (isRoomsDrawerExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                        contentDescription = if (isRoomsDrawerExpanded) "إخفاء القاعات" else "إظهار القاعات",
                        tint = NeonCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isRoomsDrawerExpanded) {
                            "إدراج وإخفاء القاعات"
                        } else {
                            "${selectedBuilding.shortTitle} • إظهار القاعات (${buildingHalls.size})"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = TacticalTextPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            AnimatedVisibility(
                visible = isRoomsDrawerExpanded,
                enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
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
                                                selectedBuilding.tacticalColor.copy(alpha = 0.6f),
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
                                                    .background(selectedBuilding.tacticalColor)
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
    }
}
