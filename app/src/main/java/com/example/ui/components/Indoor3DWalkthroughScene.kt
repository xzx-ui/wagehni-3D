package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.Typeface
import android.opengl.Matrix
import android.view.Choreographer
import android.view.Surface
import android.view.SurfaceView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.ShareLocation
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.CampusBuilding
import com.example.model.CampusHall
import com.example.model.CampusRouteGraph
import com.example.model.NavigationStep
import com.example.model.StepStage
import com.example.model.Vec3
import com.example.sensors.CompassTelemetry
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.TacticalCardSurface
import com.example.ui.theme.TacticalDeepNavy
import com.example.ui.theme.TacticalGold
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary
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
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private data class ProjectedDoorPlaque(
    val key: String,
    val title: String,
    val screenPos: Offset,
    val isTarget: Boolean
)

private data class NavMarkerHandle(
    val name: String,
    val transformEntity: Int,
    val renderableEntities: IntArray
)

private class WalkthroughFilamentHolder(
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
    val campusAsset: FilamentAsset,
    val navAsset: FilamentAsset?,
    val floor0Entities: IntArray,
    val floor1Entities: IntArray,
    val segMarkers: List<NavMarkerHandle>,
    val chevMarkers: List<NavMarkerHandle>,
    val targetMarker: NavMarkerHandle?,
    var swapChain: SwapChain? = null,
    var isDestroyed: Boolean = false
)

private fun Modifier.plaqueCenterAtScreenPx(screenPos: Offset): Modifier =
    this.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            // Use physical LTR place() so Arabic RTL layout NEVER mirrors projected 3D X coordinates!
            placeable.place(
                x = (screenPos.x - placeable.width * 0.5f).roundToInt(),
                y = (screenPos.y - placeable.height * 0.5f).roundToInt()
            )
        }
    }

private fun formatCleanDoorTitle(hall: CampusHall): String {
    val code = hall.code.trim()
    val official = hall.officialName.trim()
    return when {
        official.equals(code, ignoreCase = true) -> official
        official.contains(hall.rawNumber, ignoreCase = true) -> code
        code.contains(official, ignoreCase = true) -> code
        hall.rawNumber.any { it.isDigit() } -> code
        else -> official
    }
}

private fun eulerToQuaternion(yawDeg: Float, pitchDeg: Float, out: FloatArray) {
    val hy = Math.toRadians(yawDeg.toDouble()) * 0.5
    val hp = Math.toRadians(pitchDeg.toDouble()) * 0.5
    val cy = cos(hy).toFloat()
    val sy = sin(hy).toFloat()
    val cp = cos(hp).toFloat()
    val sp = sin(hp).toFloat()
    out[0] = cy * sp
    out[1] = sy * cp
    out[2] = -sy * sp
    out[3] = cy * cp
}

private fun slerpQuaternion(q0: FloatArray, q1: FloatArray, t: Float, out: FloatArray) {
    var x1 = q1[0]
    var y1 = q1[1]
    var z1 = q1[2]
    var w1 = q1[3]
    var dot = q0[0] * x1 + q0[1] * y1 + q0[2] * z1 + q0[3] * w1
    if (dot < 0f) {
        dot = -dot
        x1 = -x1
        y1 = -y1
        z1 = -z1
        w1 = -w1
    }
    val w0Factor: Float
    val w1Factor: Float
    if (dot > 0.9995f) {
        w0Factor = 1f - t
        w1Factor = t
    } else {
        val theta = acos(dot.coerceIn(-1f, 1f))
        val sinTheta = sin(theta)
        w0Factor = sin((1f - t) * theta) / sinTheta
        w1Factor = sin(t * theta) / sinTheta
    }
    val rx = q0[0] * w0Factor + x1 * w1Factor
    val ry = q0[1] * w0Factor + y1 * w1Factor
    val rz = q0[2] * w0Factor + z1 * w1Factor
    val rw = q0[3] * w0Factor + w1 * w1Factor
    val invLen = 1f / sqrt((rx * rx + ry * ry + rz * rz + rw * rw).coerceAtLeast(1e-8f))
    out[0] = rx * invLen
    out[1] = ry * invLen
    out[2] = rz * invLen
    out[3] = rw * invLen
}

private fun quaternionForward(q: FloatArray, outFwd: FloatArray) {
    val qx = q[0]
    val qy = q[1]
    val qz = q[2]
    val qw = q[3]
    outFwd[0] = -2f * (qx * qz + qw * qy)
    outFwd[1] = -2f * (qy * qz - qw * qx)
    outFwd[2] = -(1f - 2f * (qx * qx + qy * qy))
}

private fun vecDist(a: Vec3, b: Vec3): Float {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val dz = b.z - a.z
    return sqrt(dx * dx + dy * dy + dz * dz)
}

private fun lerpVec(a: Vec3, b: Vec3, t: Float): Vec3 =
    Vec3(
        x = a.x + (b.x - a.x) * t,
        y = a.y + (b.y - a.y) * t,
        z = a.z + (b.z - a.z) * t
    )

private fun samplePolylineAtFraction(pts: List<Vec3>, fraction: Float): Vec3 {
    if (pts.isEmpty()) return Vec3(0f, 0f, 0f)
    if (pts.size == 1) return pts[0]
    val clamped = fraction.coerceIn(0f, 1f)
    val cum = FloatArray(pts.size)
    for (i in 1 until pts.size) {
        cum[i] = cum[i - 1] + vecDist(pts[i - 1], pts[i])
    }
    val total = cum.last()
    if (total < 1e-4f) return pts.last()
    val target = total * clamped
    for (i in 1 until pts.size) {
        if (cum[i] >= target) {
            val segLen = (cum[i] - cum[i - 1]).coerceAtLeast(1e-4f)
            return lerpVec(pts[i - 1], pts[i], ((target - cum[i - 1]) / segLen).coerceIn(0f, 1f))
        }
    }
    return pts.last()
}

private fun samplePolylineLookAhead(pts: List<Vec3>, fraction: Float, aheadMeters: Float): Vec3 {
    if (pts.size < 2) return pts.lastOrNull() ?: Vec3(0f, 0f, -1f)
    val cum = FloatArray(pts.size)
    for (i in 1 until pts.size) {
        cum[i] = cum[i - 1] + vecDist(pts[i - 1], pts[i])
    }
    val total = cum.last().coerceAtLeast(1e-4f)
    val targetDist = (total * fraction.coerceIn(0f, 1f) + aheadMeters).coerceAtMost(total)
    for (i in 1 until pts.size) {
        if (cum[i] >= targetDist) {
            val segLen = (cum[i] - cum[i - 1]).coerceAtLeast(1e-4f)
            return lerpVec(pts[i - 1], pts[i], ((targetDist - cum[i - 1]) / segLen).coerceIn(0f, 1f))
        }
    }
    return pts.last()
}

/**
 * Builds a right-handed column-major 4x4 transform matrix aligning local +Z along (p1 - p0),
 * scaled by [scaleZ] along local +Z, positioned at [mid] shifted vertically by [yLift].
 */
private fun buildAlignedMatrix(
    p0: Vec3,
    p1: Vec3,
    mid: Vec3,
    yLift: Float,
    scaleZ: Float,
    out: FloatArray
) {
    val dx = p1.x - p0.x
    val dy = p1.y - p0.y
    val dz = p1.z - p0.z
    val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-4f)
    val fx = dx / len
    val fy = dy / len
    val fz = dz / len

    // r = normalize(cross(worldUp(0,1,0), f))
    var rx = fz
    var ry = 0f
    var rz = -fx
    var rLen = sqrt(rx * rx + ry * ry + rz * rz)
    if (rLen < 1e-4f) {
        rx = 1f; ry = 0f; rz = 0f; rLen = 1f
    }
    rx /= rLen; ry /= rLen; rz /= rLen

    // u = cross(f, r)
    val ux = fy * rz - fz * ry
    val uy = fz * rx - fx * rz
    val uz = fx * ry - fy * rx

    out[0] = rx; out[1] = ry; out[2] = rz; out[3] = 0f
    out[4] = ux; out[5] = uy; out[6] = uz; out[7] = 0f
    out[8] = fx * scaleZ; out[9] = fy * scaleZ; out[10] = fz * scaleZ; out[11] = 0f
    out[12] = mid.x; out[13] = mid.y + yLift; out[14] = mid.z; out[15] = 1f
}

private fun parseNumericSuffix(name: String): Int {
    val digits = name.substringAfter("_").substringBefore(".").filter { it.isDigit() }
    return digits.toIntOrNull() ?: 999
}

@Composable
fun Indoor3DWalkthroughScene(
    activeHall: CampusHall,
    startHall: CampusHall,
    halls: List<CampusHall>,
    buildings: List<CampusBuilding>,
    startBuildingId: Int,
    startFloor: Int,
    isNavigationStarted: Boolean,
    currentStepIndex: Int,
    stepProgressFraction: Float,
    isContinuousWalkActive: Boolean,
    corridorYawOffset: Float,
    isArCameraMode: Boolean,
    isSplitArView: Boolean,
    arWalkedMetersInStep: Float,
    isVoiceMuted: Boolean,
    compass: CompassTelemetry,
    onSelectStartHall: (CampusHall) -> Unit,
    onSelectDestinationHall: (CampusHall) -> Unit,
    onSwapStartAndDestination: () -> Unit,
    onStartHallNavigation: () -> Unit,
    onSelectStartLocation: (Int, Int) -> Unit,
    onSelectStep: (Int) -> Unit,
    onNextStep: () -> Unit,
    onPreviousStep: () -> Unit,
    onToggleContinuousWalk: () -> Unit,
    onUpdateCorridorYaw: (Float) -> Unit,
    onResetCorridorYaw: () -> Unit,
    onToggleArCameraMode: () -> Unit,
    onToggleSplitArView: () -> Unit,
    onToggleVoiceMute: () -> Unit,
    onSpeakCurrentStep: () -> Unit,
    onOpenRadarPopup: () -> Unit,
    modifier: Modifier = Modifier,
    useCompassCameraSync: Boolean = false,
    onlyWheelchairAccessible: Boolean = false,
    routeWaypoints: List<Vec3> = emptyList(),
    onToggleCompassCameraSync: () -> Unit = {}
) {
    val context = LocalContext.current
    val currentStep = activeHall.steps.getOrElse(currentStepIndex) { activeHall.steps.first() }
    val buildingColor = buildings.find { it.id == activeHall.buildingId }?.tacticalColor ?: NeonCyan

    val effectivePolyline = remember(routeWaypoints, startHall.graphNodeId, activeHall.graphNodeId, onlyWheelchairAccessible) {
        if (routeWaypoints.size >= 2) {
            routeWaypoints
        } else {
            CampusRouteGraph.buildFullRoutePolyline(startHall, activeHall, onlyWheelchairAccessible)
        }
    }

    var liveUserWorldPos by remember(startHall.graphNodeId, activeHall.graphNodeId) {
        mutableStateOf(effectivePolyline.firstOrNull() ?: startHall.doorFilamentPos)
    }

    var showOriginPicker by remember { mutableStateOf(false) }
    var showDestinationPicker by remember { mutableStateOf(false) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted && !isArCameraMode) {
            onToggleArCameraMode()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "walkthrough_ar")
    val chevronFlow by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "chevron_flow"
    )
    val laserGlow by infiniteTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laser_glow"
    )

    val signPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 20f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    val liveCameraVisible = isArCameraMode && hasCameraPermission
    val remainingMeters = (currentStep.distanceMeters - arWalkedMetersInStep).coerceAtLeast(0f).roundToInt()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B111A))
    ) {
        // 1. Primary Viewport: Live AR Camera OR Unified REAL college_campus.glb Eye-Level Walkthrough!
        if (liveCameraVisible) {
            LiveCameraArPreview(modifier = Modifier.fillMaxSize())
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val vpX = (w * 0.5f + corridorYawOffset * (w * 0.003f)).coerceIn(w * 0.28f, w * 0.72f)
                val vpY = h * 0.48f
                drawGlowingArPathCarpet(w, h, vpX, vpY, currentStep, chevronFlow, laserGlow)

                val headingDelta = ((activeHall.radarAzimuthDeg - compass.azimuthDegrees + 540f) % 360f) - 180f
                val compassCenter = Offset(w * 0.5f, h * 0.26f)
                drawCircle(color = Color.Black.copy(alpha = 0.68f), radius = 56f, center = compassCenter)
                drawCircle(color = NeonCyan.copy(alpha = 0.9f), radius = 56f, center = compassCenter, style = Stroke(width = 2.5f))
                rotate(degrees = headingDelta, pivot = compassCenter) {
                    val arrow = Path().apply {
                        moveTo(compassCenter.x, compassCenter.y - 40f)
                        lineTo(compassCenter.x + 20f, compassCenter.y + 18f)
                        lineTo(compassCenter.x, compassCenter.y + 6f)
                        lineTo(compassCenter.x - 20f, compassCenter.y + 18f)
                        close()
                    }
                    drawPath(path = arrow, color = NeonEmerald)
                }
                drawContext.canvas.nativeCanvas.apply {
                    signPaint.color = NeonCyan.toArgb()
                    signPaint.textSize = 20f
                    drawText(
                        "AR • ${compass.azimuthDegrees.roundToInt()}° • المتبقي ${remainingMeters}م",
                        compassCenter.x,
                        compassCenter.y + 82f,
                        signPaint
                    )
                }
            }
        } else {
            FilamentEyeLevelWalkthroughView(
                activeHall = activeHall,
                startHall = startHall,
                halls = halls,
                routeWaypoints = effectivePolyline,
                currentStep = currentStep,
                currentStepIndex = currentStepIndex,
                stepProgressFraction = stepProgressFraction,
                isContinuousWalkActive = isContinuousWalkActive,
                corridorYawOffset = corridorYawOffset,
                compassAzimuthDeg = compass.azimuthDegrees,
                useCompassCameraSync = useCompassCameraSync,
                onUpdateCorridorYaw = onUpdateCorridorYaw,
                onUserWorldPosUpdated = { liveUserWorldPos = it },
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2. Top Tactical Header (Real Dijkstra Mini-Radar + AR Toggle + Compass Sync + Voice + Route Selector Bar)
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
                    onClick = onOpenRadarPopup,
                    startBuildingId = startBuildingId,
                    currentStepIndex = currentStepIndex,
                    stepProgressFraction = stepProgressFraction,
                    routeWaypoints = effectivePolyline,
                    userWorldPos = liveUserWorldPos
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            hasCameraPermission = granted
                            if (granted) {
                                onToggleArCameraMode()
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (liveCameraVisible) NeonEmerald else Color.Black.copy(alpha = 0.72f),
                            contentColor = if (liveCameraVisible) TacticalObsidian else NeonCyan
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.testTag("toggle_ar_camera_button")
                    ) {
                        Icon(
                            imageVector = if (liveCameraVisible) Icons.Default.ViewInAr else Icons.Default.CameraAlt,
                            contentDescription = "وضع الكاميرا AR",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (liveCameraVisible) "كاميرا AR" else "وضع AR",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    if (liveCameraVisible) {
                        IconButton(
                            onClick = onToggleSplitArView,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.72f))
                                .border(1.dp, NeonCyan.copy(alpha = 0.5f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureInPictureAlt,
                                contentDescription = "تبديل نافذة المعاينة",
                                tint = if (isSplitArView) NeonEmerald else TacticalTextSecondary
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleCompassCameraSync,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (useCompassCameraSync) NeonEmerald.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.72f))
                            .border(
                                1.dp,
                                if (useCompassCameraSync) NeonEmerald else NeonCyan.copy(alpha = 0.5f),
                                CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Explore,
                            contentDescription = "ربط البوصلة بالكاميرا",
                            tint = if (useCompassCameraSync) NeonEmerald else TacticalTextSecondary
                        )
                    }

                    IconButton(
                        onClick = onToggleVoiceMute,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.72f))
                            .border(1.dp, NeonCyan.copy(alpha = 0.5f), CircleShape)
                    ) {
                        Icon(
                            imageVector = if (isVoiceMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "كتم الصوت",
                            tint = if (isVoiceMuted) TacticalTextSecondary else NeonCyan
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Interactive Per-Hall Origin -> Destination Route Selector Bar
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Black.copy(alpha = 0.84f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.2.dp,
                        color = if (isNavigationStarted) NeonEmerald.copy(alpha = 0.65f) else NeonCyan.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(16.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(TacticalDeepNavy)
                                .border(1.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                .clickable { showOriginPicker = true }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("starting_location_chip")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = "موقعي الحالي",
                                tint = NeonCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "موقعي الحالي",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonCyan,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${startHall.code} • ${startHall.buildingName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TacticalTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "تغيير موقعي الحالي",
                                tint = NeonCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = onSwapStartAndDestination,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(TacticalCardSurface)
                                .border(1.dp, TacticalGold.copy(alpha = 0.55f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = "تبديل البداية والوجهة",
                                tint = TacticalGold,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(TacticalDeepNavy)
                                .border(1.dp, NeonEmerald.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                .clickable { showDestinationPicker = true }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("destination_location_chip")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Flag,
                                contentDescription = "الوجهة",
                                tint = NeonEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "الوجهة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonEmerald,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${activeHall.code} • ${activeHall.buildingName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TacticalTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "تغيير الوجهة",
                                tint = NeonEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${activeHall.totalDistanceMeters} م • ~${activeHall.estimatedWalkMinutes} د • ${activeHall.steps.size} خطوات • ${activeHall.doorTypeLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (!isNavigationStarted) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Button(
                                onClick = onStartHallNavigation,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NeonEmerald,
                                    contentColor = TacticalObsidian
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("start_route_guidance_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "بدء التوجيه",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Bottom Step Guidance & Controls Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = TacticalDeepNavy.copy(alpha = 0.94f),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .border(
                    width = 1.5.dp,
                    color = if (currentStep.stage == StepStage.ARRIVAL) NeonEmerald else buildingColor.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(22.dp)
                )
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${currentStep.stage.arabicLabel} • خطوة ${currentStepIndex + 1}/${activeHall.steps.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (currentStep.stage == StepStage.ARRIVAL) NeonEmerald else NeonCyan,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = currentStep.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TacticalTextPrimary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Black.copy(alpha = 0.6f)
                    ) {
                        Text(
                            text = if (currentStep.stage == StepStage.ARRIVAL) "وصلت" else "${remainingMeters} م",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (currentStep.stage == StepStage.ARRIVAL) NeonEmerald else TacticalGold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = currentStep.instruction,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TacticalTextSecondary
                )

                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = {
                        ((currentStepIndex + stepProgressFraction) / activeHall.steps.size.coerceAtLeast(1))
                            .coerceIn(0f, 1f)
                    },
                    color = if (currentStep.stage == StepStage.ARRIVAL) NeonEmerald else NeonCyan,
                    trackColor = TacticalCardSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPreviousStep,
                        enabled = currentStepIndex > 0
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "الخطوة السابقة",
                            tint = if (currentStepIndex > 0) NeonCyan else TacticalTextSecondary.copy(alpha = 0.4f)
                        )
                    }

                    Button(
                        onClick = {
                            if (!isNavigationStarted) onStartHallNavigation() else onToggleContinuousWalk()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isContinuousWalkActive) TacticalGold else NeonCyan,
                            contentColor = TacticalObsidian
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (isContinuousWalkActive) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isContinuousWalkActive) "إيقاف المشي" else "بدء التوجيه",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val shareText = "موقعي الحالي في كلية الاتصالات والإلكترونيات بجدة: ${activeHall.officialName} (${activeHall.code}) - ${activeHall.buildingName}"
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, "مشاركة الموقع"))
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ShareLocation,
                            contentDescription = "مشاركة",
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(onClick = onSpeakCurrentStep) {
                        Icon(
                            imageVector = Icons.Default.RecordVoiceOver,
                            contentDescription = "قراءة التوجيه",
                            tint = NeonEmerald
                        )
                    }

                    IconButton(
                        onClick = onNextStep,
                        enabled = currentStepIndex < activeHall.steps.lastIndex
                    ) {
                        Icon(
                            imageVector = if (currentStepIndex == activeHall.steps.lastIndex) Icons.Default.CheckCircle else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "الخطوة التالية",
                            tint = if (currentStepIndex < activeHall.steps.lastIndex) NeonCyan else NeonEmerald
                        )
                    }
                }
            }
        }

        if (showOriginPicker) {
            HallRoutePickerDialog(
                title = "تحديد موقعي الحالي (نقطة الانطلاق)",
                isOriginPicker = true,
                buildings = buildings,
                halls = halls,
                selectedHall = startHall,
                onSelectHall = onSelectStartHall,
                onDismiss = { showOriginPicker = false }
            )
        }

        if (showDestinationPicker) {
            HallRoutePickerDialog(
                title = "تحديد القاعة أو المرفق الوجهة",
                isOriginPicker = false,
                buildings = buildings,
                halls = halls,
                selectedHall = activeHall,
                onSelectHall = onSelectDestinationHall,
                onDismiss = { showDestinationPicker = false }
            )
        }
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun FilamentEyeLevelWalkthroughView(
    activeHall: CampusHall,
    startHall: CampusHall,
    halls: List<CampusHall>,
    routeWaypoints: List<Vec3>,
    currentStep: NavigationStep,
    currentStepIndex: Int,
    stepProgressFraction: Float,
    isContinuousWalkActive: Boolean,
    corridorYawOffset: Float,
    compassAzimuthDeg: Float,
    useCompassCameraSync: Boolean,
    onUpdateCorridorYaw: (Float) -> Unit,
    onUserWorldPosUpdated: (Vec3) -> Unit,
    modifier: Modifier = Modifier
) {
    var wtHolder by remember { mutableStateOf<WalkthroughFilamentHolder?>(null) }
    var doorPlaques by remember { mutableStateOf<List<ProjectedDoorPlaque>>(emptyList()) }

    // Update true 3D glowing Dijkstra path segments, directional chevrons & emerald target beacon ring in college_campus.glb!
    LaunchedEffect(wtHolder, routeWaypoints, activeHall.rawNumber) {
        val h = wtHolder ?: return@LaunchedEffect
        if (h.isDestroyed) return@LaunchedEffect

        // Hide all pooled nav markers first
        for (m in h.segMarkers) if (m.renderableEntities.isNotEmpty()) h.scene.removeEntities(m.renderableEntities)
        for (m in h.chevMarkers) if (m.renderableEntities.isNotEmpty()) h.scene.removeEntities(m.renderableEntities)
        h.targetMarker?.let { if (it.renderableEntities.isNotEmpty()) h.scene.removeEntities(it.renderableEntities) }

        val tm = h.engine.transformManager
        val mat4 = FloatArray(16)
        tm.openLocalTransformTransaction()

        var segUsed = 0
        var chevUsed = 0
        for (i in 0 until routeWaypoints.size - 1) {
            val p0 = routeWaypoints[i]
            val p1 = routeWaypoints[i + 1]
            val len = vecDist(p0, p1)
            if (len < 0.08f) continue

            if (segUsed < h.segMarkers.size) {
                val seg = h.segMarkers[segUsed++]
                val tInst = tm.getInstance(seg.transformEntity)
                if (tInst != 0) {
                    val mid = lerpVec(p0, p1, 0.5f)
                    buildAlignedMatrix(p0, p1, mid, yLift = 0.09f, scaleZ = len, out = mat4)
                    tm.setTransform(tInst, mat4)
                }
                if (seg.renderableEntities.isNotEmpty()) h.scene.addEntities(seg.renderableEntities)
            }

            val nChevs = (len / 4.2f).toInt().coerceAtLeast(if (len > 2.2f) 1 else 0)
            for (k in 1..nChevs) {
                if (chevUsed >= h.chevMarkers.size) break
                val t = k.toFloat() / (nChevs + 1).toFloat()
                val chevPos = lerpVec(p0, p1, t)
                val chev = h.chevMarkers[chevUsed++]
                val tInst = tm.getInstance(chev.transformEntity)
                if (tInst != 0) {
                    buildAlignedMatrix(p0, p1, chevPos, yLift = 0.16f, scaleZ = 1.0f, out = mat4)
                    tm.setTransform(tInst, mat4)
                }
                if (chev.renderableEntities.isNotEmpty()) h.scene.addEntities(chev.renderableEntities)
            }
        }

        // Place glowing emerald ring beacon at the EXACT destination door inside college_campus.glb!
        h.targetMarker?.let { tgt ->
            val tInst = tm.getInstance(tgt.transformEntity)
            if (tInst != 0) {
                val dPos = activeHall.doorFilamentPos
                Matrix.setIdentityM(mat4, 0)
                Matrix.translateM(mat4, 0, dPos.x, dPos.y + 0.04f, dPos.z)
                tm.setTransform(tInst, mat4)
            }
            if (tgt.renderableEntities.isNotEmpty()) h.scene.addEntities(tgt.renderableEntities)
        }

        tm.commitLocalTransformTransaction()
    }

    val latestStep by rememberUpdatedState(currentStep)
    val latestStepIndex by rememberUpdatedState(currentStepIndex)
    val latestHall by rememberUpdatedState(activeHall)
    val latestStartHall by rememberUpdatedState(startHall)
    val latestAllHalls by rememberUpdatedState(halls)
    val latestPolyline by rememberUpdatedState(routeWaypoints)
    val latestProgress by rememberUpdatedState(stepProgressFraction)
    val latestWalking by rememberUpdatedState(isContinuousWalkActive)
    val latestYawOffset by rememberUpdatedState(corridorYawOffset)
    val latestCompassAzimuth by rememberUpdatedState(compassAzimuthDeg)
    val latestCompassSync by rememberUpdatedState(useCompassCameraSync)
    val latestOnUserPos by rememberUpdatedState(onUserWorldPosUpdated)

    // Smooth 60fps True 3D First-Person Eye-Level Camera inside REAL roofless college_campus.glb!
    DisposableEffect(Unit) {
        var isActive = true
        var curX = 0f
        var curY = 0f
        var curZ = 0f
        var lastRouteKey = ""
        var walkBobPhase = 0f
        var showingFloor1 = true
        var lastReportedX = Float.NaN
        var lastReportedZ = Float.NaN
        var lastReportedMs = 0L

        val qCurrent = FloatArray(4).also { eulerToQuaternion(0f, 0f, it) }
        val qTarget = FloatArray(4)
        val qNext = FloatArray(4)
        val fwd = FloatArray(3)

        val viewMat = DoubleArray(16)
        val projMat = DoubleArray(16)
        val viewF = FloatArray(16)
        val projF = FloatArray(16)
        val vpMat = FloatArray(16)
        val worldPt = FloatArray(4)
        val clipPt = FloatArray(4)

        val choreographer = Choreographer.getInstance()
        val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!isActive) return
                val h = wtHolder
                if (h != null && !h.isDestroyed && h.surfaceView.isAttachedToWindow) {
                    val sc = h.swapChain
                    val sw = h.surfaceView.width
                    val sh = h.surfaceView.height
                    if (sc != null && sw > 0 && sh > 0) {
                        val step = latestStep
                        val stepIdx = latestStepIndex
                        val hall = latestHall
                        val startH = latestStartHall
                        val poly = latestPolyline
                        val p = latestProgress.coerceIn(0f, 1f)
                        val totalSteps = hall.steps.size.coerceAtLeast(1)

                        val desiredFloorPos: Vec3
                        val lookAtTarget: Vec3

                        if (step.stage == StepStage.ARRIVAL) {
                            val doorPos = hall.doorFilamentPos
                            // Stand 2.3m inside the corridor facing the destination door!
                            desiredFloorPos = Vec3(
                                x = doorPos.x + hall.doorNormalX * 2.3f,
                                y = doorPos.y,
                                z = doorPos.z + hall.doorNormalZ * 2.3f
                            )
                            lookAtTarget = Vec3(doorPos.x, doorPos.y + 1.60f, doorPos.z)
                        } else if (step.waypoints.size >= 2) {
                            desiredFloorPos = samplePolylineAtFraction(step.waypoints, p)
                            val la = samplePolylineLookAhead(step.waypoints, p, 2.8f)
                            lookAtTarget = Vec3(la.x, la.y + 1.65f, la.z)
                        } else {
                            val overallT = ((stepIdx + p) / totalSteps.toFloat()).coerceIn(0f, 1f)
                            desiredFloorPos = samplePolylineAtFraction(poly, overallT)
                            val la = samplePolylineLookAhead(poly, overallT, 2.8f)
                            lookAtTarget = Vec3(la.x, la.y + 1.65f, la.z)
                        }

                        val routeKey = "${startH.rawNumber}->${hall.rawNumber}"
                        if (routeKey != lastRouteKey) {
                            lastRouteKey = routeKey
                            curX = desiredFloorPos.x
                            curY = desiredFloorPos.y
                            curZ = desiredFloorPos.z
                            val dx0 = lookAtTarget.x - curX
                            val dz0 = lookAtTarget.z - curZ
                            val yaw0 = Math.toDegrees(atan2((-dx0).toDouble(), (-dz0).toDouble())).toFloat()
                            eulerToQuaternion(yaw0, 0f, qCurrent)
                        }

                        val prevX = curX
                        val prevZ = curZ
                        val posLerp = 0.095f
                        curX += (desiredFloorPos.x - curX) * posLerp
                        curY += (desiredFloorPos.y - curY) * 0.14f
                        curZ += (desiredFloorPos.z - curZ) * posLerp

                        // Toggle Floor1 cleanly: roofless bright Ground Floor when on ground (<1.6m), both floors when climbing/upper!
                        val shouldShowFloor1 = curY >= 1.60f || desiredFloorPos.y >= 1.60f
                        if (shouldShowFloor1 != showingFloor1) {
                            showingFloor1 = shouldShowFloor1
                            if (h.floor1Entities.isNotEmpty()) {
                                if (shouldShowFloor1) h.scene.addEntities(h.floor1Entities)
                                else h.scene.removeEntities(h.floor1Entities)
                            }
                        }

                        val nowMs = frameTimeNanos / 1_000_000L
                        if (nowMs - lastReportedMs > 180L ||
                            !lastReportedX.isFinite() ||
                            hypot((curX - lastReportedX).toDouble(), (curZ - lastReportedZ).toDouble()) > 0.35
                        ) {
                            lastReportedMs = nowMs
                            lastReportedX = curX
                            lastReportedZ = curZ
                            latestOnUserPos(Vec3(curX, curY, curZ))
                        }

                        // Subtle walking head-bob only while advancing
                        val speed = hypot((curX - prevX).toDouble(), (curZ - prevZ).toDouble()).toFloat()
                        val bobOffset = if (latestWalking || speed > 0.015f) {
                            walkBobPhase = (walkBobPhase + 0.17f) % (2f * Math.PI.toFloat())
                            sin(walkBobPhase) * 0.032f
                        } else {
                            0f
                        }

                        val eyeX = curX
                        val eyeY = curY + CampusRouteGraph.EYE_HEIGHT_METERS + bobOffset
                        val eyeZ = curZ

                        val ldx = lookAtTarget.x - eyeX
                        val ldy = lookAtTarget.y - eyeY
                        val ldz = lookAtTarget.z - eyeZ
                        val horizDist = hypot(ldx.toDouble(), ldz.toDouble()).toFloat().coerceAtLeast(0.05f)
                        val pathYawDeg = Math.toDegrees(atan2((-ldx).toDouble(), (-ldz).toDouble())).toFloat()
                        val pathPitchDeg = Math.toDegrees(atan2(ldy.toDouble(), horizDist.toDouble())).toFloat().coerceIn(-25f, 25f)

                        val desiredYaw = if (latestCompassSync) {
                            -latestCompassAzimuth
                        } else {
                            pathYawDeg + (-latestYawOffset * 0.65f).coerceIn(-70f, 70f)
                        }
                        eulerToQuaternion(desiredYaw, pathPitchDeg, qTarget)
                        slerpQuaternion(qCurrent, qTarget, 0.12f, qNext)
                        System.arraycopy(qNext, 0, qCurrent, 0, 4)
                        quaternionForward(qCurrent, fwd)

                        val aspect = sw.toDouble() / sh.toDouble()
                        h.camera.setProjection(58.0, aspect, 0.15, 220.0, Camera.Fov.VERTICAL)
                        h.camera.lookAt(
                            eyeX.toDouble(),
                            eyeY.toDouble(),
                            eyeZ.toDouble(),
                            (eyeX + fwd[0]).toDouble(),
                            (eyeY + fwd[1]).toDouble(),
                            (eyeZ + fwd[2]).toDouble(),
                            0.0,
                            1.0,
                            0.0
                        )

                        if (h.renderer.beginFrame(sc, frameTimeNanos)) {
                            h.renderer.render(h.view)
                            h.renderer.endFrame()
                        }

                        // Project EXACT eye-level Door Labels (floorY + 1.70m beside each real door!) from campus_ground_truth.json!
                        h.camera.getViewMatrix(viewMat)
                        h.camera.getProjectionMatrix(projMat)
                        for (i in 0..15) {
                            viewF[i] = viewMat[i].toFloat()
                            projF[i] = projMat[i].toFloat()
                        }
                        Matrix.multiplyMM(vpMat, 0, projF, 0, viewF, 0)

                        val candidates = ArrayList<Pair<Float, ProjectedDoorPlaque>>(8)
                        for (candidate in latestAllHalls) {
                            // Only show plaques on the active floor band!
                            if (abs(candidate.worldZ - curY) > 1.45f) continue
                            val isTarget = candidate.rawNumber == hall.rawNumber
                            val lx = candidate.labelFilamentX
                            val ly = candidate.labelFilamentY // EXACT floorY + 1.70f eye level!
                            val lz = candidate.labelFilamentZ
                            val vx = lx - eyeX
                            val vy = ly - eyeY
                            val vz = lz - eyeZ
                            val dist = sqrt(vx * vx + vy * vy + vz * vz)
                            val maxD = if (isTarget) 24.0f else 14.0f
                            val minD = if (isTarget) 0.7f else 0.9f
                            if (dist < minD || dist > maxD) continue
                            // Skip far non-target buildings unless close to doorway
                            if (!isTarget && candidate.buildingId != hall.buildingId && dist > 9.5f) continue

                            val dot = (vx * fwd[0] + vy * fwd[1] + vz * fwd[2]) / dist.coerceAtLeast(1e-4f)
                            if (dot < (if (isTarget) 0.18f else 0.35f)) continue

                            worldPt[0] = lx
                            worldPt[1] = ly
                            worldPt[2] = lz
                            worldPt[3] = 1f
                            Matrix.multiplyMV(clipPt, 0, vpMat, 0, worldPt, 0)
                            val cw = clipPt[3]
                            if (cw > 0.25f) {
                                val sx = ((clipPt[0] / cw) * 0.5f + 0.5f) * sw
                                val sy = (1f - ((clipPt[1] / cw) * 0.5f + 0.5f)) * sh
                                if (sx in 28f..(sw - 28f) && sy in 70f..(sh - 170f)) {
                                    candidates.add(
                                        (if (isTarget) -1000f else dist) to ProjectedDoorPlaque(
                                            key = candidate.rawNumber,
                                            title = formatCleanDoorTitle(candidate),
                                            screenPos = Offset(sx, sy),
                                            isTarget = isTarget
                                        )
                                    )
                                }
                            }
                        }

                        doorPlaques = candidates.sortedBy { it.first }.take(6).map { it.second }
                    }
                }
                choreographer.postFrameCallback(this)
            }
        }
        choreographer.postFrameCallback(frameCallback)

        onDispose {
            isActive = false
            choreographer.removeFrameCallback(frameCallback)
            val h = wtHolder
            wtHolder = null
            if (h != null && !h.isDestroyed) {
                h.isDestroyed = true
                runCatching { h.uiHelper.detach() }
                runCatching { h.resourceLoader.asyncCancelLoad() }
                runCatching { h.resourceLoader.destroy() }
                runCatching { h.assetLoader.destroyAsset(h.campusAsset) }
                runCatching { h.navAsset?.let { h.assetLoader.destroyAsset(it) } }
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

    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { _, dragAmount ->
                        onUpdateCorridorYaw(dragAmount * 0.25f)
                    }
                }
                .testTag("indoor_3d_walkthrough_canvas"),
            factory = { ctx ->
                val surfaceView = SurfaceView(ctx)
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
                        intensity = 1.0f
                        radius = 0.35f
                    }

                    // Bright outdoor skybox since both Ground & Upper floors are ROOFLESS!
                    val skybox = Skybox.Builder()
                        .color(0.42f, 0.62f, 0.85f, 1.0f)
                        .build(engine)
                    scene.skybox = skybox

                    val shIrradiance = floatArrayOf(
                        0.96f, 0.95f, 0.92f,
                        0.15f, 0.17f, 0.20f,
                        0.08f, 0.07f, 0.06f,
                        0.02f, 0.02f, 0.02f,
                        0.00f, 0.00f, 0.00f,
                        0.00f, 0.00f, 0.00f,
                        0.00f, 0.00f, 0.00f,
                        0.00f, 0.00f, 0.00f,
                        0.00f, 0.00f, 0.00f
                    )
                    val indirectLight = IndirectLight.Builder()
                        .irradiance(3, shIrradiance)
                        .intensity(34_000f)
                        .build(engine)
                    scene.indirectLight = indirectLight

                    val sunEntity = EntityManager.get().create()
                    LightManager.Builder(LightManager.Type.DIRECTIONAL)
                        .color(1.0f, 0.97f, 0.91f)
                        .intensity(78_000f)
                        .direction(-0.42f, -0.84f, -0.34f)
                        .castShadows(false)
                        .build(engine, sunEntity)
                    scene.addEntity(sunEntity)

                    val materialProvider = UbershaderProvider(engine)
                    val assetLoader = AssetLoader(engine, materialProvider, EntityManager.get())
                    val resourceLoader = ResourceLoader(engine)

                    // 1) Load the REAL FULL CAMPUS MODEL (college_campus.glb) at exact 1:1 metric scale!
                    val campusBytes = ctx.assets.open("college_campus.glb").use { it.readBytes() }
                    val campusAsset = assetLoader.createAsset(ByteBuffer.wrap(campusBytes))
                        ?: throw IllegalStateException("Could not parse college_campus.glb")
                    resourceLoader.loadResources(campusAsset)
                    campusAsset.releaseSourceData()
                    scene.addEntities(campusAsset.entities)

                    val tm = engine.transformManager
                    val rm = engine.renderableManager

                    // Identity root transform = exact 1:1 meter coordinates matching campus_ground_truth.json!
                    val rootInst = tm.getInstance(campusAsset.root)
                    val identityM = FloatArray(16)
                    Matrix.setIdentityM(identityM, 0)
                    tm.openLocalTransformTransaction()
                    if (rootInst != 0) tm.setTransform(rootInst, identityM)
                    tm.commitLocalTransformTransaction()

                    val floor0List = ArrayList<Int>()
                    val floor1List = ArrayList<Int>()
                    for (ent in campusAsset.entities) {
                        if (!rm.hasComponent(ent)) continue
                        var isFloor1 = false
                        var curEnt = ent
                        var guard = 0
                        while (curEnt != 0 && guard < 12) {
                            val nm = campusAsset.getName(curEnt)
                            if (!nm.isNullOrEmpty() && nm.endsWith("_Floor1", ignoreCase = true)) {
                                isFloor1 = true
                                break
                            }
                            val ci = tm.getInstance(curEnt)
                            if (ci == 0) break
                            curEnt = tm.getParent(ci)
                            guard++
                        }
                        if (isFloor1) floor1List.add(ent) else floor0List.add(ent)
                    }

                    // 2) Load pooled glowing 3D route markers (nav_markers.glb)
                    val navAsset = runCatching {
                        val navBytes = ctx.assets.open("nav_markers.glb").use { it.readBytes() }
                        assetLoader.createAsset(ByteBuffer.wrap(navBytes))?.also { na ->
                            resourceLoader.loadResources(na)
                            na.releaseSourceData()
                        }
                    }.getOrNull()

                    val segList = ArrayList<NavMarkerHandle>()
                    val chevList = ArrayList<NavMarkerHandle>()
                    var targetHandle: NavMarkerHandle? = null

                    if (navAsset != null) {
                        for (ent in navAsset.entities) {
                            val nm = navAsset.getName(ent) ?: continue
                            val renderables = if (rm.hasComponent(ent)) intArrayOf(ent) else IntArray(0)
                            if (renderables.isEmpty()) continue
                            when {
                                nm.startsWith("NavSeg_", ignoreCase = true) ->
                                    segList.add(NavMarkerHandle(nm, ent, renderables))
                                nm.startsWith("NavChev_", ignoreCase = true) ->
                                    chevList.add(NavMarkerHandle(nm, ent, renderables))
                                nm.startsWith("Nav_Target_Ring", ignoreCase = true) ->
                                    targetHandle = NavMarkerHandle(nm, ent, renderables)
                            }
                        }
                        segList.sortBy { parseNumericSuffix(it.name) }
                        chevList.sortBy { parseNumericSuffix(it.name) }
                    }

                    val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
                    val created = WalkthroughFilamentHolder(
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
                        campusAsset = campusAsset,
                        navAsset = navAsset,
                        floor0Entities = floor0List.toIntArray(),
                        floor1Entities = floor1List.toIntArray(),
                        segMarkers = segList,
                        chevMarkers = chevList,
                        targetMarker = targetHandle
                    )

                    uiHelper.renderCallback = object : UiHelper.RendererCallback {
                        override fun onNativeWindowChanged(surface: Surface) {
                            if (created.isDestroyed) return
                            created.swapChain?.let { engine.destroySwapChain(it) }
                            created.swapChain = engine.createSwapChain(surface)
                        }

                        override fun onDetachedFromSurface() {
                            if (created.isDestroyed) return
                            created.swapChain?.let {
                                engine.destroySwapChain(it)
                                engine.flushAndWait()
                                created.swapChain = null
                            }
                        }

                        override fun onResized(width: Int, height: Int) {
                            if (created.isDestroyed) return
                            view.viewport = Viewport(0, 0, width, height)
                        }
                    }
                    uiHelper.attachTo(surfaceView)
                    wtHolder = created
                } catch (_: Throwable) {
                }
                surfaceView
            }
        )

        // Projected EXACT Eye-Level (floorY + 1.70m) Door Plaques beside REAL 3D Doors!
        doorPlaques.forEach { plaque ->
            if (plaque.isTarget) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xEB0B111A),
                    modifier = Modifier
                        .plaqueCenterAtScreenPx(plaque.screenPos)
                        .border(2.dp, NeonEmerald, RoundedCornerShape(12.dp))
                ) {
                    Text(
                        text = plaque.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = NeonEmerald,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xCC141C28),
                    modifier = Modifier
                        .plaqueCenterAtScreenPx(plaque.screenPos)
                        .border(1.dp, TacticalTextSecondary.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                ) {
                    Text(
                        text = plaque.title,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TacticalTextPrimary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawGlowingArPathCarpet(
    w: Float,
    h: Float,
    vpX: Float,
    vpY: Float,
    step: NavigationStep,
    chevronFlow: Float,
    laserGlow: Float
) {
    val bB = vpY + h * 0.08f
    val targetX = vpX
    val carpet = Path().apply {
        moveTo(w * 0.34f, h)
        lineTo(w * 0.66f, h)
        lineTo(targetX + 24f, bB)
        lineTo(targetX - 24f, bB)
        close()
    }
    val glowColor = if (step.stage == StepStage.ARRIVAL) NeonEmerald else NeonCyan
    drawPath(
        path = carpet,
        brush = Brush.verticalGradient(
            colors = listOf(glowColor.copy(alpha = 0.12f), glowColor.copy(alpha = 0.46f * laserGlow)),
            startY = bB,
            endY = h
        )
    )
    drawLine(glowColor.copy(alpha = 0.92f), Offset(w * 0.34f, h), Offset(targetX - 24f, bB), strokeWidth = 4f)
    drawLine(glowColor.copy(alpha = 0.92f), Offset(w * 0.66f, h), Offset(targetX + 24f, bB), strokeWidth = 4f)

    for (k in 0..4) {
        val raw = ((k / 5f + chevronFlow) % 1f)
        val t = raw * raw
        val cy = bB + (h - bB) * t
        val cx = targetX + (w * 0.5f - targetX) * t
        val half = 16f + 44f * t
        val chev = Path().apply {
            moveTo(cx - half, cy + half * 0.42f)
            lineTo(cx, cy - half * 0.28f)
            lineTo(cx + half, cy + half * 0.42f)
        }
        drawPath(
            path = chev,
            color = glowColor.copy(alpha = (0.30f + 0.70f * t) * laserGlow),
            style = Stroke(width = 4f + 5f * t, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun LiveCameraArPreview(modifier: Modifier = Modifier) {
    val lifecycleOwner = LocalLifecycleOwner.current
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview
                    )
                } catch (_: Exception) {
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        }
    )
}
