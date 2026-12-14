package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Paint
import android.graphics.Typeface
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.CampusBuilding
import com.example.model.CampusHall
import com.example.sensors.CompassTelemetry
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.TacticalCardSurface
import com.example.ui.theme.TacticalDeepNavy
import com.example.ui.theme.TacticalGold
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class ProjectedBuildingHitbox(
    val building: CampusBuilding,
    val screenCenter: Offset,
    val hitRadius: Float
)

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
    var cameraYawDeg by remember { mutableFloatStateOf(38f) }
    var cameraPitchDeg by remember { mutableFloatStateOf(52f) }
    var cameraZoom by remember { mutableFloatStateOf(1.05f) }
    var autoOrbit by remember { mutableStateOf(false) }

    val hitboxes = remember { mutableListOf<ProjectedBuildingHitbox>() }

    LaunchedEffect(autoOrbit) {
        while (autoOrbit) {
            delay(32L)
            cameraYawDeg = (cameraYawDeg + 0.55f) % 360f
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "campus_3d_glow")
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )
    val laserFlowPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 40f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "laser_phase"
    )

    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 28f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val subLabelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NeonCyan.toArgb()
            textSize = 22f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    val tacticalBg = remember { Color(0xFF0B111A) }
    var isGlbReady by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize().background(tacticalBg)) {
        // Always keep procedural 3D Canvas ready as fallback so screen is NEVER blank
        if (!showGlbModel || !isGlbReady || glbLoadFailed) {
        // 1. Native 3D Isometric / Perspective Canvas Engine
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        cameraYawDeg = (cameraYawDeg - pan.x * 0.35f + 360f) % 360f
                        cameraPitchDeg = (cameraPitchDeg + pan.y * 0.22f).coerceIn(5f, 85f)
                        cameraZoom = (cameraZoom * zoom).coerceIn(0.68f, 1.85f)
                    }
                }
                .pointerInput(buildings, cameraYawDeg, cameraPitchDeg, cameraZoom) {
                    detectTapGestures { tapOffset ->
                        val tapped = hitboxes
                            .minByOrNull { hypot(tapOffset.x - it.screenCenter.x, tapOffset.y - it.screenCenter.y) }
                            ?.takeIf {
                                hypot(tapOffset.x - it.screenCenter.x, tapOffset.y - it.screenCenter.y) <= it.hitRadius
                            }
                        if (tapped != null) {
                            onSelectBuilding(tapped.building)
                        }
                    }
                }
                .testTag("campus_3d_canvas")
        ) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.45f
            val baseScale = w.coerceAtMost(h) * 0.42f * cameraZoom

            val yawRad = Math.toRadians(cameraYawDeg.toDouble())
            val pitchRad = Math.toRadians(cameraPitchDeg.toDouble())
            val cosYaw = cos(yawRad).toFloat()
            val sinYaw = sin(yawRad).toFloat()
            val sinPitch = sin(pitchRad).toFloat()
            val cosPitch = cos(pitchRad).toFloat()

            fun project3D(gx: Float, gy: Float, gz: Float): Offset {
                val rx = gx * cosYaw - gz * sinYaw
                val rz = gx * sinYaw + gz * cosYaw
                // Perspective foreshortening
                val perspective = 1f / (1f + rz * 0.22f)
                val sx = cx + rx * baseScale * perspective
                val sy = cy + (rz * sinPitch - gy * cosPitch) * baseScale * perspective
                return Offset(sx, sy)
            }

            fun depthKey(gx: Float, gz: Float): Float {
                return gx * sinYaw + gz * cosYaw
            }

            // Deep tactical slate/navy backdrop (#0B111A)
            drawRect(color = Color(0xFF0B111A))

            // 3D Ground Coordinate Grid (-1.1 to +1.1)
            val gridSteps = 10
            for (i in -gridSteps..gridSteps) {
                val g = i / gridSteps.toFloat() * 1.15f
                val p1 = project3D(g, 0f, -1.15f)
                val p2 = project3D(g, 0f, 1.15f)
                val q1 = project3D(-1.15f, 0f, g)
                val q2 = project3D(1.15f, 0f, g)
                val alpha = if (i == 0) 0.36f else 0.14f
                drawLine(
                    color = NeonCyan.copy(alpha = alpha),
                    start = p1,
                    end = p2,
                    strokeWidth = if (i == 0) 2f else 1f
                )
                drawLine(
                    color = NeonCyan.copy(alpha = alpha),
                    start = q1,
                    end = q2,
                    strokeWidth = if (i == 0) 2f else 1f
                )
            }

            // Tactical Laser Pathways Connecting Central Hub (Building 5) to All Buildings
            val hubCenter = project3D(0f, 0.01f, 0f)
            buildings.forEach { bld ->
                val bCenter = project3D(bld.gridX, 0.01f, bld.gridZ)
                val isSelectedPath = bld.id == selectedBuilding.id
                val pathColor = if (onlyWheelchairAccessible) {
                    TacticalGold
                } else if (isSelectedPath) {
                    NeonCyan
                } else {
                    bld.tacticalColor.copy(alpha = 0.45f)
                }

                drawLine(
                    color = pathColor,
                    start = hubCenter,
                    end = bCenter,
                    strokeWidth = if (isSelectedPath) 5f else 2.5f,
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf(18f, 12f),
                        phase = -laserFlowPhase
                    )
                )
            }

            // Sort buildings back-to-front by rotated Z depth so closer 3D buildings occlude farther ones
            val sortedBuildings = buildings.sortedBy { depthKey(it.gridX, it.gridZ) }
            hitboxes.clear()

            sortedBuildings.forEach { bld ->
                val isSelected = bld.id == selectedBuilding.id
                val hw = bld.widthUnits * 0.5f
                val hd = bld.depthUnits * 0.5f
                val floorHeightUnit = 0.11f

                val groundCenter = project3D(bld.gridX, 0f, bld.gridZ)
                hitboxes.add(
                    ProjectedBuildingHitbox(
                        building = bld,
                        screenCenter = groundCenter,
                        hitRadius = baseScale * 0.32f
                    )
                )

                // Selected Building Neon Glow Halo on Ground
                if (isSelected) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                bld.tacticalColor.copy(alpha = 0.52f * glowPulse),
                                Color.Transparent
                            ),
                            center = groundCenter,
                            radius = baseScale * 0.36f
                        ),
                        radius = baseScale * 0.36f,
                        center = groundCenter
                    )
                    drawCircle(
                        color = bld.tacticalColor.copy(alpha = 0.85f),
                        radius = baseScale * 0.24f * glowPulse,
                        center = groundCenter,
                        style = Stroke(width = 3f)
                    )
                }

                // Render Each Floor Slab (with Floor Slicing & Isolation support)
                val totalFloors = bld.floorsCount
                for (floorIdx in 0..totalFloors) {
                    val isIsolatedFloor = selectedFloorFilter != null && selectedFloorFilter == floorIdx
                    val isDimmedBySlice = selectedFloorFilter != null && selectedFloorFilter != floorIdx

                    // When floor slicing is active, vertically explode/separate higher floors
                    val sliceGap = if (selectedFloorFilter != null && floorIdx > selectedFloorFilter) {
                        0.14f
                    } else if (isIsolatedFloor) {
                        0.04f
                    } else {
                        0f
                    }

                    val yBottom = floorIdx * floorHeightUnit + sliceGap
                    val yTop = (floorIdx + 0.86f) * floorHeightUnit + sliceGap

                    // 4 corners bottom & top
                    val b0 = project3D(bld.gridX - hw, yBottom, bld.gridZ - hd)
                    val b1 = project3D(bld.gridX + hw, yBottom, bld.gridZ - hd)
                    val b2 = project3D(bld.gridX + hw, yBottom, bld.gridZ + hd)
                    val b3 = project3D(bld.gridX - hw, yBottom, bld.gridZ + hd)

                    val t0 = project3D(bld.gridX - hw, yTop, bld.gridZ - hd)
                    val t1 = project3D(bld.gridX + hw, yTop, bld.gridZ - hd)
                    val t2 = project3D(bld.gridX + hw, yTop, bld.gridZ + hd)
                    val t3 = project3D(bld.gridX - hw, yTop, bld.gridZ + hd)

                    val fillAlpha = when {
                        isIsolatedFloor -> 0.82f
                        isDimmedBySlice -> 0.10f
                        isSelected -> 0.48f
                        else -> 0.28f
                    }
                    val strokeAlpha = when {
                        isIsolatedFloor -> 1.0f
                        isDimmedBySlice -> 0.22f
                        isSelected -> 0.95f
                        else -> 0.62f
                    }

                    val baseColor = if (isIsolatedFloor) NeonCyan else bld.tacticalColor

                    // Draw 4 side walls of the floor slab
                    val faces = listOf(
                        listOf(b0, b1, t1, t0),
                        listOf(b1, b2, t2, t1),
                        listOf(b2, b3, t3, t2),
                        listOf(b3, b0, t0, t3)
                    )
                    faces.forEachIndexed { faceIdx, pts ->
                        val shadeFactor = when (faceIdx) {
                            0 -> 0.7f
                            1 -> 0.9f
                            2 -> 1.0f
                            else -> 0.8f
                        }
                        val wallPath = Path().apply {
                            moveTo(pts[0].x, pts[0].y)
                            lineTo(pts[1].x, pts[1].y)
                            lineTo(pts[2].x, pts[2].y)
                            lineTo(pts[3].x, pts[3].y)
                            close()
                        }
                        drawPath(
                            path = wallPath,
                            color = baseColor.copy(alpha = (fillAlpha * shadeFactor).coerceIn(0.05f, 0.9f))
                        )
                        drawPath(
                            path = wallPath,
                            color = baseColor.copy(alpha = strokeAlpha),
                            style = Stroke(width = if (isSelected || isIsolatedFloor) 2.2f else 1.2f)
                        )
                    }

                    // Roof / Floor Slab Top
                    val roofPath = Path().apply {
                        moveTo(t0.x, t0.y)
                        lineTo(t1.x, t1.y)
                        lineTo(t2.x, t2.y)
                        lineTo(t3.x, t3.y)
                        close()
                    }
                    drawPath(
                        path = roofPath,
                        color = baseColor.copy(alpha = (fillAlpha * 1.15f).coerceIn(0.08f, 0.95f))
                    )
                    drawPath(
                        path = roofPath,
                        color = baseColor.copy(alpha = strokeAlpha),
                        style = Stroke(width = if (isIsolatedFloor) 3f else 1.6f)
                    )

                    // Internal Room Partitions when Floor Slicing is active on this floor
                    if (isIsolatedFloor) {
                        val midA = Offset((t0.x + t1.x) / 2f, (t0.y + t1.y) / 2f)
                        val midB = Offset((t3.x + t2.x) / 2f, (t3.y + t2.y) / 2f)
                        val midC = Offset((t0.x + t3.x) / 2f, (t0.y + t3.y) / 2f)
                        val midD = Offset((t1.x + t2.x) / 2f, (t1.y + t2.y) / 2f)
                        drawLine(color = TacticalGold, start = midA, end = midB, strokeWidth = 2.2f)
                        drawLine(color = TacticalGold, start = midC, end = midD, strokeWidth = 2.2f)
                    }
                }

                // Draw Building Top Beacon & Floating Tactical Tag
                val topY = (totalFloors + 1.15f) * floorHeightUnit + (if (selectedFloorFilter != null) 0.14f else 0f)
                val roofCenter = project3D(bld.gridX, topY, bld.gridZ)

                if (isSelected) {
                    val beamTop = project3D(bld.gridX, topY + 0.35f, bld.gridZ)
                    drawLine(
                        brush = Brush.verticalGradient(
                            colors = listOf( Color.Transparent, bld.tacticalColor)
                        ),
                        start = beamTop,
                        end = roofCenter,
                        strokeWidth = 4f
                    )
                    drawCircle(
                        color = bld.tacticalColor,
                        radius = 7f * glowPulse,
                        center = roofCenter
                    )
                }

                // Distance-based & pitch-based visibility/scaling on 3D floating labels to eliminate overlap
                val showLabel = isSelected || (cameraZoom >= 0.96f && cameraPitchDeg >= 22f)
                if (showLabel) {
                    drawContext.canvas.nativeCanvas.apply {
                        labelPaint.color = if (isSelected) bld.tacticalColor.toArgb() else android.graphics.Color.WHITE
                        labelPaint.textSize = (24f * cameraZoom).coerceIn(16f, 30f)
                        drawText(
                            bld.shortTitle,
                            roofCenter.x,
                            roofCenter.y - 22f,
                            labelPaint
                        )
                        if (isSelected || cameraZoom >= 1.08f) {
                            val subInfo = if (showIotLiveOverlay) {
                                "${bld.floorsCount} طوابق • إشغال ${bld.crowdLoadPercent}%"
                            } else {
                                "${bld.floorsCount} طوابق • ${bld.entrancesCount} مداخل"
                            }
                            subLabelPaint.color = bld.tacticalColor.toArgb()
                            subLabelPaint.textSize = (18f * cameraZoom).coerceIn(13f, 22f)
                            drawText(
                                subInfo,
                                roofCenter.x,
                                roofCenter.y - 2f,
                                subLabelPaint
                            )
                        }
                    }
                }
            }
        }
        }

        // Primary Real Blender 3D GLB Campus Viewport (overlaid once ready, safe fallback on error)
        if (showGlbModel && !glbLoadFailed) {
            GlbCampusModelWebView(
                selectedBuilding = selectedBuilding,
                onBuildingMeshTapped = onSelectBuildingByMeshName,
                onGlbReady = { isGlbReady = true },
                onGlbError = {
                    isGlbReady = false
                    onGlbLoadFailed()
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2. Top Tactical HUD Bar (Mini-Radar + Camera/Layer Controls)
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

                // 3D Camera & Overlay Controls
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(TacticalDeepNavy.copy(alpha = 0.88f))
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
                        onClick = { cameraZoom = (cameraZoom + 0.15f).coerceAtMost(1.85f) },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomIn,
                            contentDescription = "تكبير الحرم",
                            tint = TacticalTextPrimary
                        )
                    }
                    IconButton(
                        onClick = { cameraZoom = (cameraZoom - 0.15f).coerceAtLeast(0.68f) },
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
                            cameraYawDeg = 38f
                            cameraPitchDeg = 52f
                            cameraZoom = 1.05f
                            autoOrbit = false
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

            // Floor Slicing & Isolation Bar (عزل الطوابق وتفكيك الطبقات)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(14.dp))
                    .background(TacticalDeepNavy.copy(alpha = 0.86f))
                    .border(1.dp, NeonCyan.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("floor_slicing_bar")
            ) {
                Icon(
                    imageVector = Icons.Default.Layers,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "عزل الطوابق:",
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonCyan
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
                            containerColor = TacticalCardSurface,
                            labelColor = TacticalTextSecondary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Floating 3D Toggle Chips with Semi-Transparent Dark Pill Backdrop
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .border(1.dp, NeonCyan.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                FilterChip(
                    selected = showIotLiveOverlay,
                    onClick = onToggleIotOverlay,
                    label = {
                        Text(
                            text = "مؤشرات IoT",
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonEmerald.copy(alpha = 0.28f),
                        selectedLabelColor = NeonEmerald,
                        containerColor = Color.Transparent,
                        labelColor = TacticalTextPrimary
                    )
                )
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
                FilterChip(
                    selected = showGlbModel,
                    onClick = onToggleGlbModel,
                    label = {
                        Text(
                            text = "نموذج GLB الحقيقي",
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonCyan.copy(alpha = 0.28f),
                        selectedLabelColor = NeonCyan,
                        containerColor = Color.Transparent,
                        labelColor = TacticalTextPrimary
                    )
                )
            }

            // Smart Academic Schedule Sync Notification (Section 7.3 SIS/LMS Integration)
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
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
        }

        // 3. Bottom Building Selector & Selected Building Tactical Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            // 5 Buildings Horizontal Selector Strip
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
                                color = if (isSelected) bld.tacticalColor else TacticalTextPrimary
                            )
                        }
                    }
                }
            }

            // Glassmorphic Selected Building & Quick Drop Card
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
                                text = "${selectedBuilding.floorsCount} طوابق | ${selectedBuilding.entrancesCount} مداخل رئيسية | كود ${selectedBuilding.colorName}",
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
                                text = "هبوط وملاحة ${primaryHall.code}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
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

                    // Hall chips inside this building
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
                                        color = TacticalTextPrimary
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun GlbCampusModelWebView(
    selectedBuilding: CampusBuilding,
    onBuildingMeshTapped: (String) -> Unit,
    onGlbReady: () -> Unit,
    onGlbError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val html = remember {
        """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
          <script type="importmap">
            {
              "imports": {
                "three": "https://unpkg.com/three@0.165.0/build/three.module.js",
                "three/addons/": "https://unpkg.com/three@0.165.0/examples/jsm/"
              }
            }
          </script>
          <style>
            html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #0B111A; overflow: hidden; }
            canvas { display: block; width: 100%; height: 100%; }
          </style>
        </head>
        <body>
          <script type="module">
            import * as THREE from 'three';
            import { OrbitControls } from 'three/addons/controls/OrbitControls.js';
            import { GLTFLoader } from 'three/addons/loaders/GLTFLoader.js';

            const failTimer = setTimeout(() => {
              if (!window.__glbLoaded && window.WajehniBridge) {
                window.WajehniBridge.onGlbError();
              }
            }, 7000);

            const scene = new THREE.Scene();
            scene.background = new THREE.Color(0x0B111A);

            const camera = new THREE.PerspectiveCamera(45, window.innerWidth / window.innerHeight, 0.1, 500);
            camera.position.set(7.8, 7.2, 11.8);

            const renderer = new THREE.WebGLRenderer({ antialias: true, powerPreference: 'high-performance' });
            renderer.setSize(window.innerWidth, window.innerHeight);
            renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2));
            renderer.toneMapping = THREE.ACESFilmicToneMapping;
            renderer.toneMappingExposure = 0.95;
            document.body.appendChild(renderer.domElement);

            // Calibrated Ambient + Hemisphere + Directional Lighting (no blown-out highlights)
            const hemi = new THREE.HemisphereLight(0xdbeafe, 0x263244, 0.90);
            scene.add(hemi);
            const dir = new THREE.DirectionalLight(0xfff5e6, 1.35);
            dir.position.set(12, 22, 14);
            scene.add(dir);
            const fill = new THREE.DirectionalLight(0x88ccff, 0.48);
            fill.position.set(-14, 10, -12);
            scene.add(fill);

            const controls = new OrbitControls(camera, renderer.domElement);
            controls.enableDamping = true;
            controls.dampingFactor = 0.08;
            controls.minPolarAngle = THREE.MathUtils.degToRad(5);
            controls.maxPolarAngle = THREE.MathUtils.degToRad(85);
            controls.minDistance = 4.0;
            controls.maxDistance = 30.0;
            // Shift target slightly downward so campus sits centered in upper viewport above bottom sheet
            controls.target.set(0, -0.9, 0);

            const selectableMeshes = [];
            const loader = new GLTFLoader();
            loader.load(
              'https://wajehni.local/college_campus.glb',
              (gltf) => {
                const root = gltf.scene;
                // Auto-center at (0,0,0) and normalize scale (12 / maxExtent)
                const box = new THREE.Box3().setFromObject(root);
                const center = box.getCenter(new THREE.Vector3());
                const size = box.getSize(new THREE.Vector3());
                const maxExtent = Math.max(size.x, size.y, size.z) || 1.0;
                const scale = 12.0 / maxExtent;
                root.scale.setScalar(scale);
                root.position.set(-center.x * scale, -box.min.y * scale, -center.z * scale);

                root.traverse((obj) => {
                  if (obj.isMesh) {
                    const n = obj.name || (obj.parent ? obj.parent.name : '');
                    if (/^(Building_\d\d|Cafeteria|Library)/i.test(n)) {
                      selectableMeshes.push(obj);
                    }
                  }
                });
                scene.add(root);
                window.__glbLoaded = true;
                clearTimeout(failTimer);
                if (window.WajehniBridge) window.WajehniBridge.onGlbReady();
              },
              undefined,
              () => {
                clearTimeout(failTimer);
                if (window.WajehniBridge) window.WajehniBridge.onGlbError();
              }
            );

            const raycaster = new THREE.Raycaster();
            const pointer = new THREE.Vector2();
            renderer.domElement.addEventListener('click', (ev) => {
              const rect = renderer.domElement.getBoundingClientRect();
              pointer.x = ((ev.clientX - rect.left) / rect.width) * 2 - 1;
              pointer.y = -((ev.clientY - rect.top) / rect.height) * 2 + 1;
              raycaster.setFromCamera(pointer, camera);
              const hits = raycaster.intersectObjects(selectableMeshes, true);
              if (hits.length > 0 && window.WajehniBridge) {
                let obj = hits[0].object;
                while (obj && !/^(Building_\d\d|Cafeteria|Library)/i.test(obj.name)) {
                  obj = obj.parent;
                }
                if (obj) {
                  const match = obj.name.match(/^(Building_\d\d|Cafeteria|Library)/i);
                  if (match) window.WajehniBridge.onBuildingTapped(match[1]);
                }
              }
            });

            window.addEventListener('resize', () => {
              camera.aspect = window.innerWidth / window.innerHeight;
              camera.updateProjectionMatrix();
              renderer.setSize(window.innerWidth, window.innerHeight);
            });

            function animate() {
              requestAnimationFrame(animate);
              controls.update();
              renderer.render(scene, camera);
            }
            animate();
          </script>
        </body>
        </html>
        """.trimIndent()
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(android.graphics.Color.parseColor("#0B111A"))
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = true
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val url = request?.url?.toString() ?: return null
                        if (url.startsWith("https://wajehni.local/college_campus.glb")) {
                            return try {
                                val stream = context.assets.open("college_campus.glb")
                                WebResourceResponse(
                                    "model/gltf-binary",
                                    null,
                                    200,
                                    "OK",
                                    mapOf("Access-Control-Allow-Origin" to "*"),
                                    stream
                                )
                            } catch (_: Exception) {
                                post { onGlbError() }
                                null
                            }
                        }
                        if (url == "https://wajehni.local/viewer.html") {
                            return WebResourceResponse(
                                "text/html",
                                "UTF-8",
                                html.byteInputStream(Charsets.UTF_8)
                            )
                        }
                        return super.shouldInterceptRequest(view, request)
                    }
                }
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onBuildingTapped(meshName: String) {
                            post { onBuildingMeshTapped(meshName) }
                        }

                        @JavascriptInterface
                        fun onGlbReady() {
                            post { onGlbReady() }
                        }

                        @JavascriptInterface
                        fun onGlbError() {
                            post { onGlbError() }
                        }
                    },
                    "WajehniBridge"
                )
                loadUrl("https://wajehni.local/viewer.html")
            }
        }
    )
}
