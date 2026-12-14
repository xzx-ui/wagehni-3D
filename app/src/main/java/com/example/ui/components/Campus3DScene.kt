package com.example.ui.components

import android.annotation.SuppressLint
import android.opengl.Matrix
import android.view.Choreographer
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
import androidx.compose.material.icons.filled.FlightLand
import androidx.compose.material.icons.filled.Layers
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
import androidx.compose.ui.graphics.Color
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
import com.google.android.filament.Camera
import com.google.android.filament.IndirectLight
import com.google.android.filament.Skybox
import com.google.android.filament.utils.Manipulator
import com.google.android.filament.utils.ModelViewer
import com.google.android.filament.utils.Utils
import kotlinx.coroutines.delay
import java.nio.ByteBuffer

private class FilamentCampusState(
    val surfaceView: SurfaceView,
    val modelViewer: ModelViewer,
    val manipulator: Manipulator,
    val modelCenter: FloatArray,
    val modelScale: Float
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
    var autoOrbit by remember { mutableStateOf(false) }
    var glbErrorMessage by remember { mutableStateOf<String?>(null) }
    var filamentState by remember { mutableStateOf<FilamentCampusState?>(null) }

    // Smooth auto-orbit when toggled
    LaunchedEffect(autoOrbit, filamentState) {
        val state = filamentState ?: return@LaunchedEffect
        while (autoOrbit) {
            delay(16L)
            state.manipulator.grabBegin(0, 0, false)
            state.manipulator.grabUpdate(3, 0)
            state.manipulator.grabEnd()
        }
    }

    // Focus Filament camera on selected building by centering its offset under the orbit pivot
    LaunchedEffect(selectedBuilding, filamentState) {
        val state = filamentState ?: return@LaunchedEffect
        val asset = state.modelViewer.asset ?: return@LaunchedEffect
        val tm = state.modelViewer.engine.transformManager
        val rootInst = tm.getInstance(asset.root)
        val focusX = selectedBuilding.gridX * 2.2f
        val focusZ = selectedBuilding.gridZ * 4.2f
        val m = FloatArray(16)
        Matrix.setIdentityM(m, 0)
        Matrix.translateM(m, 0, -focusX, 0f, -focusZ)
        Matrix.scaleM(m, 0, state.modelScale, state.modelScale, state.modelScale)
        Matrix.translateM(m, 0, -state.modelCenter[0], -state.modelCenter[1], -state.modelCenter[2])
        tm.setTransform(rootInst, m)
    }

    // Single persistent 60fps Choreographer render loop (never double-destroys ModelViewer/ResourceLoader)
    DisposableEffect(Unit) {
        var isActive = true
        val choreographer = Choreographer.getInstance()
        val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!isActive) return
                val state = filamentState
                if (state != null && state.surfaceView.isAttachedToWindow) {
                    val sv = state.surfaceView
                    if (sv.width > 0 && sv.height > 0) {
                        val aspect = sv.width.toDouble() / sv.height.toDouble()
                        state.modelViewer.camera.setProjection(
                            45.0,
                            aspect,
                            0.05,
                            1000.0,
                            Camera.Fov.VERTICAL
                        )
                    }
                    state.modelViewer.render(frameTimeNanos)
                }
                choreographer.postFrameCallback(this)
            }
        }
        choreographer.postFrameCallback(frameCallback)
        onDispose {
            // Only stop frame callbacks here; ModelViewer's own SurfaceView detach listener
            // safely tears down ResourceLoader, AssetLoader, and Engine in strict native order.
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
        // 1. Native Google Filament 3D GLB Viewport (NO procedural cube fallback)
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .testTag("campus_3d_canvas"),
            factory = { context ->
                val surfaceView = SurfaceView(context)
                try {
                    Utils.init()

                    val manipulator = Manipulator.Builder()
                        .targetPosition(0f, -1.35f, 0f)
                        .orbitHomePosition(7.8f, 7.6f, 11.8f)
                        .orbitSpeed(0.005f, 0.005f)
                        .zoomSpeed(0.06f)
                        .viewport(1080, 1920)
                        .build(Manipulator.Mode.ORBIT)

                    val modelViewer = ModelViewer(
                        surfaceView = surfaceView,
                        manipulator = manipulator
                    )

                    val engine = modelViewer.engine

                    // Deep tactical slate/navy skybox (#0B111A)
                    modelViewer.scene.skybox = Skybox.Builder()
                        .color(0.043f, 0.067f, 0.102f, 1.0f)
                        .build(engine)

                    // 3-band Spherical Harmonics IndirectLight (IBL environment)
                    val shIrradiance = floatArrayOf(
                        0.90f, 0.92f, 0.96f,
                        0.18f, 0.20f, 0.24f,
                        0.09f, 0.07f, 0.05f,
                        0.03f, 0.03f, 0.03f,
                        0.00f, 0.00f, 0.00f,
                        0.00f, 0.00f, 0.00f,
                        0.00f, 0.00f, 0.00f,
                        0.00f, 0.00f, 0.00f,
                        0.00f, 0.00f, 0.00f
                    )
                    modelViewer.scene.indirectLight = IndirectLight.Builder()
                        .irradiance(3, shIrradiance)
                        .intensity(34_000f)
                        .build(engine)

                    // Calibrated DirectionalLight so pink brick, sand concrete, turf & glass look crisp
                    val lm = engine.lightManager
                    val sun = lm.getInstance(modelViewer.light)
                    lm.setColor(sun, 1.0f, 0.97f, 0.92f)
                    lm.setIntensity(sun, 95_000f)
                    lm.setDirection(sun, -0.45f, -0.82f, -0.35f)

                    // Load app/src/main/assets/college_campus.glb directly into Filament
                    val glbBytes = context.assets.open("college_campus.glb").use { it.readBytes() }
                    modelViewer.loadModelGlb(ByteBuffer.wrap(glbBytes))

                    val asset = modelViewer.asset
                        ?: throw IllegalStateException("Filament could not parse college_campus.glb")

                    // Compute bounding box at runtime, center at (0,0,0), and normalize scale (12f / maxExtent)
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

                    // Wire native Filament orbit, pinch-to-zoom, and pan touch gestures
                    surfaceView.setOnTouchListener { _, event ->
                        modelViewer.onTouchEvent(event)
                        true
                    }

                    glbErrorMessage = null
                    filamentState = FilamentCampusState(
                        surfaceView = surfaceView,
                        modelViewer = modelViewer,
                        manipulator = manipulator,
                        modelCenter = center.copyOf(),
                        modelScale = scale
                    )
                } catch (t: Throwable) {
                    glbErrorMessage = "${t::class.java.simpleName}: ${t.message ?: "Unknown Filament error"}"
                    onGlbLoadFailed()
                }
                surfaceView
            }
        )

        // Exact Error Display if college_campus.glb fails to load (NO procedural cube fallback)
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

        // 2. Top Tactical HUD Bar (Mini-Radar + Filament Camera Controls + Filters)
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(1.dp, NeonCyan.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    IconButton(
                        onClick = { autoOrbit = !autoOrbit },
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
                        onClick = { filamentState?.manipulator?.scroll(0, 0, -2.5f) },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomIn,
                            contentDescription = "تكبير الحرم",
                            tint = TacticalTextPrimary
                        )
                    }
                    IconButton(
                        onClick = { filamentState?.manipulator?.scroll(0, 0, 2.5f) },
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
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = TacticalGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "مزامنة الجدول التدريبي: محاضرتك القادمة في قاعة 124 - معمل سيسكو بعد 15 دقيقة - اضغط للانطلاق",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TacticalTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 3. Bottom Building Selector & Selected Building Tactical Card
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
                                        text = "${hall.code} ${hall.officialName} (${hall.floorLabel})",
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
