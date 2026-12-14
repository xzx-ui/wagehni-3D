package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.SurfaceTexture
import android.graphics.Typeface
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.ShareLocation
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.CampusBuilding
import com.example.model.CampusHall
import com.example.model.CampusRepository
import com.example.model.NavigationStep
import com.example.model.StepStage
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
import kotlin.math.roundToInt

private data class WalkVideoSegment(
    val assetName: String,
    val startMs: Int = 0,
    val endMs: Int = -1
)

private fun resolveExactWalkVideoSegment(
    step: NavigationStep,
    activeHall: CampusHall
): WalkVideoSegment {
    val num = activeHall.rawNumber.uppercase()
    val bId = activeHall.buildingId
    val floor = activeHall.floorNumber

    // 1. Exterior approach — shows the EXACT building's real exterior facade & number!
    if (step.stage == StepStage.EXTERIOR) {
        return when (bId) {
            3 -> WalkVideoSegment("ext_west_3_6.mp4", 68_000, 82_000)
            4 -> WalkVideoSegment("ext_west_3_6.mp4", 46_000, 60_000)
            5 -> WalkVideoSegment("ext_west_3_6.mp4", 20_000, 34_000)
            6 -> WalkVideoSegment("ext_west_3_6.mp4", 0, 14_000)
            7 -> WalkVideoSegment("ext_east_7_8.mp4", 32_000, 44_000)
            8 -> WalkVideoSegment("ext_east_7_8.mp4", 0, 22_000)
            9, 10 -> WalkVideoSegment("bldg10_ground.mp4", 0, 18_000)
            11 -> WalkVideoSegment("bldg11_ground.mp4", 0, 18_000)
            12 -> WalkVideoSegment("bldg12_ground.mp4", 0, 14_000)
            else -> WalkVideoSegment("ext_central.mp4", 0, 17_000)
        }
    }

    // 2. Vertical stairs — matches that building's stairs (or neutral steps without wrong building number)
    if (step.stage == StepStage.VERTICAL) {
        return when (bId) {
            3 -> WalkVideoSegment("bldg03_upper.mp4", 0, 15_000)
            10 -> WalkVideoSegment("bldg10_upper.mp4", 0, 22_000)
            else -> WalkVideoSegment("bldg03_upper.mp4", 0, 5_000) // Pure concrete stairs, no wrong number
        }
    }

    // 3. Skybridges — matches the exact connecting bridge
    if (step.landmarkIconType == "BRIDGE") {
        return when {
            num == "C2" || bId == 6 -> WalkVideoSegment("bldg06_upper.mp4", 53_000, 69_000)
            bId == 4 -> WalkVideoSegment("bldg04_upper.mp4", 0, 18_000)
            bId == 5 -> WalkVideoSegment("bldg05_upper.mp4", 0, 16_000)
            bId == 7 || bId == 8 -> WalkVideoSegment("ext_east_7_8.mp4", 22_000, 35_000)
            bId == 9 -> WalkVideoSegment("bldg09_upper.mp4", 0, 14_000)
            else -> WalkVideoSegment("ext_central.mp4", 0, 17_000)
        }
    }

    // 4. Indoor Corridor & Exact Room Arrival — sliced per room number!
    return when (bId) {
        3 -> if (floor == 0) {
            when (num) {
                "304" -> WalkVideoSegment("bldg03_ground.mp4", 8_000, 22_000)
                "302" -> WalkVideoSegment("bldg03_ground.mp4", 22_000, 36_000)
                else -> WalkVideoSegment("bldg03_ground.mp4", 0, 16_000)
            }
        } else {
            when (num) {
                "326" -> WalkVideoSegment("bldg03_upper.mp4", 14_000, 20_000)
                "325" -> WalkVideoSegment("bldg03_upper.mp4", 21_000, 26_000)
                "324" -> WalkVideoSegment("bldg03_upper.mp4", 25_000, 30_000)
                "330", "331" -> WalkVideoSegment("bldg03_upper.mp4", 29_000, 35_000)
                "327", "328", "329" -> WalkVideoSegment("bldg03_upper.mp4", 35_000, 40_000)
                "323" -> WalkVideoSegment("bldg03_upper.mp4", 39_000, 43_000)
                "322" -> WalkVideoSegment("bldg03_upper.mp4", 42_000, 47_000)
                "321" -> WalkVideoSegment("bldg03_upper.mp4", 49_000, 55_000)
                else -> WalkVideoSegment("bldg03_upper.mp4", 15_000, 46_000)
            }
        }

        4 -> if (floor == 0) {
            when (num) {
                "402" -> WalkVideoSegment("bldg04_ground.mp4", 0, 11_000)
                "404" -> WalkVideoSegment("bldg04_ground.mp4", 10_000, 20_000)
                "405" -> WalkVideoSegment("bldg04_ground.mp4", 19_000, 29_000)
                "403" -> WalkVideoSegment("bldg04_ground.mp4", 28_000, 36_000)
                "401" -> WalkVideoSegment("bldg04_ground.mp4", 35_000, 44_000)
                else -> WalkVideoSegment("bldg04_ground.mp4", 0, 44_000)
            }
        } else {
            when (num) {
                "426" -> WalkVideoSegment("bldg04_upper.mp4", 19_000, 25_000)
                "425" -> WalkVideoSegment("bldg04_upper.mp4", 26_000, 31_000)
                "424" -> WalkVideoSegment("bldg04_upper.mp4", 30_000, 35_000)
                "429", "430", "431" -> WalkVideoSegment("bldg04_upper.mp4", 34_000, 40_000)
                "428" -> WalkVideoSegment("bldg04_upper.mp4", 39_000, 44_000)
                "427" -> WalkVideoSegment("bldg04_upper.mp4", 44_000, 50_000)
                "423" -> WalkVideoSegment("bldg04_upper.mp4", 51_000, 56_000)
                "422" -> WalkVideoSegment("bldg04_upper.mp4", 54_000, 59_000)
                "421" -> WalkVideoSegment("bldg04_upper.mp4", 60_000, 65_000)
                else -> WalkVideoSegment("bldg04_upper.mp4", 19_000, 64_000)
            }
        }

        5 -> if (floor == 0) {
            when (num) {
                "502" -> WalkVideoSegment("bldg05_ground.mp4", 0, 11_000)
                "504" -> WalkVideoSegment("bldg05_ground.mp4", 10_000, 20_000)
                "503" -> WalkVideoSegment("bldg05_ground.mp4", 20_000, 30_000)
                "501", "505" -> WalkVideoSegment("bldg05_ground.mp4", 29_000, 39_000)
                else -> WalkVideoSegment("bldg05_ground.mp4", 0, 39_000)
            }
        } else {
            when (num) {
                "529" -> WalkVideoSegment("bldg05_upper.mp4", 17_000, 23_000)
                "528" -> WalkVideoSegment("bldg05_upper.mp4", 23_000, 28_000)
                "527" -> WalkVideoSegment("bldg05_upper.mp4", 27_000, 31_000)
                "531", "532" -> WalkVideoSegment("bldg05_upper.mp4", 33_000, 39_000)
                "530" -> WalkVideoSegment("bldg05_upper.mp4", 38_000, 43_000)
                "526" -> WalkVideoSegment("bldg05_upper.mp4", 44_000, 48_000)
                "525" -> WalkVideoSegment("bldg05_upper.mp4", 47_000, 51_000)
                "524" -> WalkVideoSegment("bldg05_upper.mp4", 54_000, 58_000)
                "523" -> WalkVideoSegment("bldg05_upper.mp4", 57_000, 61_000)
                "522" -> WalkVideoSegment("bldg05_upper.mp4", 63_000, 67_000)
                "521" -> WalkVideoSegment("bldg05_upper.mp4", 66_000, 70_000)
                else -> WalkVideoSegment("bldg05_upper.mp4", 17_000, 69_000)
            }
        }

        6 -> if (floor == 0) {
            when (num) {
                "605" -> WalkVideoSegment("bldg06_ground.mp4", 10_000, 20_000)
                "603" -> WalkVideoSegment("bldg06_ground.mp4", 21_000, 29_000)
                "604" -> WalkVideoSegment("bldg06_ground.mp4", 28_000, 34_000)
                "601" -> WalkVideoSegment("bldg06_ground.mp4", 33_000, 39_000)
                "602" -> WalkVideoSegment("bldg06_ground.mp4", 38_000, 45_000)
                else -> WalkVideoSegment("bldg06_ground.mp4", 8_000, 45_000)
            }
        } else {
            when (num) {
                "C2" -> WalkVideoSegment("bldg06_upper.mp4", 53_000, 69_000)
                "626" -> WalkVideoSegment("bldg06_upper.mp4", 2_000, 7_000)
                "625" -> WalkVideoSegment("bldg06_upper.mp4", 6_000, 10_000)
                "624" -> WalkVideoSegment("bldg06_upper.mp4", 11_000, 16_000)
                "623" -> WalkVideoSegment("bldg06_upper.mp4", 15_000, 19_000)
                "622" -> WalkVideoSegment("bldg06_upper.mp4", 22_000, 27_000)
                "621" -> WalkVideoSegment("bldg06_upper.mp4", 26_000, 31_000)
                "630" -> WalkVideoSegment("bldg06_upper.mp4", 31_000, 35_000)
                "629" -> WalkVideoSegment("bldg06_upper.mp4", 33_000, 37_000)
                "628" -> WalkVideoSegment("bldg06_upper.mp4", 35_000, 40_000)
                "627" -> WalkVideoSegment("bldg06_upper.mp4", 39_000, 44_000)
                "631" -> WalkVideoSegment("bldg06_upper.mp4", 48_000, 54_000)
                else -> WalkVideoSegment("bldg06_upper.mp4", 0, 52_000)
            }
        }

        7 -> if (floor == 0) {
            WalkVideoSegment("bldg07_ground.mp4", 0, 11_500)
        } else {
            when (num) {
                "726" -> WalkVideoSegment("bldg07_upper.mp4", 0, 6_000)
                "725" -> WalkVideoSegment("bldg07_upper.mp4", 5_000, 10_000)
                "724" -> WalkVideoSegment("bldg07_upper.mp4", 14_000, 20_000)
                "723" -> WalkVideoSegment("bldg07_upper.mp4", 19_000, 24_000)
                "722" -> WalkVideoSegment("bldg07_upper.mp4", 28_000, 34_000)
                "721" -> WalkVideoSegment("bldg07_upper.mp4", 33_000, 38_000)
                "727" -> WalkVideoSegment("bldg07_upper.mp4", 48_000, 54_000)
                "728" -> WalkVideoSegment("bldg07_upper.mp4", 55_000, 61_000)
                "729" -> WalkVideoSegment("bldg07_upper.mp4", 60_000, 65_000)
                "730" -> WalkVideoSegment("bldg07_upper.mp4", 63_000, 69_000)
                else -> WalkVideoSegment("bldg07_upper.mp4", 0, 69_000)
            }
        }

        8 -> if (floor == 0) {
            when (num) {
                "803" -> WalkVideoSegment("bldg08_ground.mp4", 6_000, 13_000)
                "802" -> WalkVideoSegment("bldg08_ground.mp4", 13_000, 17_000)
                "801", "804", "805" -> WalkVideoSegment("bldg08_ground.mp4", 16_000, 20_500)
                else -> WalkVideoSegment("bldg08_ground.mp4", 0, 20_500)
            }
        } else {
            when (num) {
                "829" -> WalkVideoSegment("bldg08_upper.mp4", 0, 6_000)
                "828" -> WalkVideoSegment("bldg08_upper.mp4", 6_000, 11_000)
                "827" -> WalkVideoSegment("bldg08_upper.mp4", 10_000, 15_000)
                "830" -> WalkVideoSegment("bldg08_upper.mp4", 20_000, 27_000)
                "831" -> WalkVideoSegment("bldg08_upper.mp4", 29_000, 35_000)
                "832" -> WalkVideoSegment("bldg08_upper.mp4", 35_000, 41_000)
                "826" -> WalkVideoSegment("bldg08_upper.mp4", 40_000, 45_000)
                "825" -> WalkVideoSegment("bldg08_upper.mp4", 44_000, 49_000)
                "824" -> WalkVideoSegment("bldg08_upper.mp4", 53_000, 59_000)
                "823" -> WalkVideoSegment("bldg08_upper.mp4", 59_000, 65_000)
                "822" -> WalkVideoSegment("bldg08_upper.mp4", 68_000, 73_000)
                "821" -> WalkVideoSegment("bldg08_upper.mp4", 72_000, 77_000)
                else -> WalkVideoSegment("bldg08_upper.mp4", 0, 77_000)
            }
        }

        9 -> WalkVideoSegment("bldg09_upper.mp4", 0, 49_000)

        10 -> if (floor == 0) {
            when {
                activeHall.officialName.contains("العيادة") -> WalkVideoSegment("bldg10_ground.mp4", 20_000, 37_000)
                else -> WalkVideoSegment("bldg10_ground.mp4", 6_000, 22_000)
            }
        } else {
            when (num) {
                "1026" -> WalkVideoSegment("bldg10_upper.mp4", 24_000, 31_000)
                "1025" -> WalkVideoSegment("bldg10_upper.mp4", 31_000, 37_000)
                "1024" -> WalkVideoSegment("bldg10_upper.mp4", 36_000, 40_000)
                "1023" -> WalkVideoSegment("bldg10_upper.mp4", 39_000, 43_000)
                "1022" -> WalkVideoSegment("bldg10_upper.mp4", 41_000, 45_000)
                "1021" -> WalkVideoSegment("bldg10_upper.mp4", 43_000, 47_000)
                "1027" -> WalkVideoSegment("bldg10_upper.mp4", 51_000, 56_000)
                "1028" -> WalkVideoSegment("bldg10_upper.mp4", 55_000, 60_000)
                "1029" -> WalkVideoSegment("bldg10_upper.mp4", 63_000, 69_000)
                else -> WalkVideoSegment("bldg10_upper.mp4", 22_000, 75_000)
            }
        }

        11 -> when (num) {
            "1102" -> WalkVideoSegment("bldg11_ground.mp4", 28_000, 37_000)
            "1101" -> WalkVideoSegment("bldg11_ground.mp4", 36_000, 43_000)
            "1103" -> WalkVideoSegment("bldg11_ground.mp4", 42_000, 49_000)
            "1104" -> WalkVideoSegment("bldg11_ground.mp4", 48_000, 54_000)
            "1105" -> WalkVideoSegment("bldg11_ground.mp4", 53_000, 60_000)
            else -> WalkVideoSegment("bldg11_ground.mp4", 18_000, 60_000)
        }

        12 -> WalkVideoSegment("bldg12_ground.mp4", 12_000, 33_000)

        // Buildings 01, 02, Cafeteria, Library: neutral central courtyard (never shows wrong building number)
        else -> WalkVideoSegment("ext_central.mp4", 0, 17_000)
    }
}

@Composable
fun Indoor3DWalkthroughScene(
    activeHall: CampusHall,
    buildings: List<CampusBuilding>,
    currentStepIndex: Int,
    stepProgressFraction: Float,
    isContinuousWalkActive: Boolean,
    corridorYawOffset: Float,
    isArCameraMode: Boolean,
    isSplitArView: Boolean,
    arWalkedMetersInStep: Float,
    isVoiceMuted: Boolean,
    compass: CompassTelemetry,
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentStep = activeHall.steps.getOrElse(currentStepIndex) { activeHall.steps.first() }
    val buildingColor = buildings.find { it.id == activeHall.buildingId }?.tacticalColor ?: NeonCyan
    val wingInfo = remember(activeHall) { CampusRepository.getWingRenderInfo(activeHall) }
    val walkVideoSegment = remember(currentStep, activeHall) { resolveExactWalkVideoSegment(currentStep, activeHall) }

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

    val infiniteTransition = rememberInfiniteTransition(label = "walkthrough_photoreal")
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
        // 1. Live CameraX OR Real First-Person Campus Walking Video (from verified campus recordings)
        if (liveCameraVisible) {
            LiveCameraArPreview(modifier = Modifier.fillMaxSize())
        } else {
            RealCampusWalkVideoPlayer(
                segment = walkVideoSegment,
                isActiveWalk = isContinuousWalkActive,
                modifier = Modifier.fillMaxSize()
            )
            // Subtle atmospheric gradient at top & bottom so HUD & glowing floor path read crisply
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.42f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.22f),
                                Color.Black.copy(alpha = 0.72f)
                            )
                        )
                    )
            )
        }

        // 2. AR Glowing Directional Floor Carpet, Floating Chevrons & Clean Destination Sign Overlay
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { _, dragAmount ->
                        onUpdateCorridorYaw(dragAmount * 0.25f)
                    }
                }
                .testTag("indoor_3d_walkthrough_canvas")
        ) {
            val w = size.width
            val h = size.height
            val vpX = (w * 0.5f + corridorYawOffset * (w * 0.003f)).coerceIn(w * 0.28f, w * 0.72f)
            val vpY = h * 0.48f

            // Glowing perspective floor path carpet overlaid directly onto the real campus floor
            drawGlowingArPathCarpet(
                w = w,
                h = h,
                vpX = vpX,
                vpY = vpY,
                step = currentStep,
                chevronFlow = chevronFlow,
                laserGlow = laserGlow
            )

            // Live Visual-Inertial Compass Arrow HUD when Camera AR is active
            if (liveCameraVisible) {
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

            // Clean Floating Destination Plaque (one auto-scaled title, never duplicated)
            val badgeW = 290f
            val badgeH = 74f
            val badgeLeft = (vpX - badgeW * 0.5f).coerceIn(16f, w - badgeW - 16f)
            val badgeTop = if (liveCameraVisible) h * 0.37f else h * 0.25f
            drawRoundRect(
                color = Color(0xCC0B111A),
                topLeft = Offset(badgeLeft, badgeTop),
                size = Size(badgeW, badgeH),
                cornerRadius = CornerRadius(16f, 16f)
            )
            drawRoundRect(
                color = if (currentStep.stage == StepStage.ARRIVAL) NeonEmerald else NeonCyan,
                topLeft = Offset(badgeLeft, badgeTop),
                size = Size(badgeW, badgeH),
                cornerRadius = CornerRadius(16f, 16f),
                style = Stroke(width = 2.2f)
            )
            drawContext.canvas.nativeCanvas.apply {
                val primaryTitle = activeHall.code
                signPaint.color = if (currentStep.stage == StepStage.ARRIVAL) NeonEmerald.toArgb() else NeonCyan.toArgb()
                var sz = 22f
                signPaint.textSize = sz
                while (signPaint.measureText(primaryTitle) > badgeW - 24f && sz > 12f) {
                    sz -= 1f
                    signPaint.textSize = sz
                }
                drawText(primaryTitle, badgeLeft + badgeW * 0.5f, badgeTop + 32f, signPaint)

                val sub = "${wingInfo.buildingLabel} • ${wingInfo.floorLabel}"
                signPaint.color = TacticalGold.toArgb()
                signPaint.textSize = 16f
                drawText(sub, badgeLeft + badgeW * 0.5f, badgeTop + 58f, signPaint)
            }
        }

        // 3. Toggleable PIP Real Walking Video Preview alongside Live AR Camera
        if (liveCameraVisible && isSplitArView) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xE60B111A),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp)
                    .size(width = 160.dp, height = 120.dp)
                    .border(1.5.dp, NeonCyan.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .clickable { onToggleArCameraMode() }
            ) {
                RealCampusWalkVideoPlayer(
                    segment = walkVideoSegment,
                    isActiveWalk = isContinuousWalkActive,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // 4. Top Tactical Header (Mini-Radar + AR Camera Toggle + Voice Controls)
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
        }

        // 5. Bottom Step Guidance & Controls Card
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
                        onClick = onToggleContinuousWalk,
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

    // Animated Floating Directional Chevrons along Floor Carpet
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
private fun RealCampusWalkVideoPlayer(
    segment: WalkVideoSegment,
    isActiveWalk: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val playerHolder = remember {
        object {
            var mediaPlayer: MediaPlayer? = null
            var surface: Surface? = null
            var textureView: TextureView? = null
            var loadedClip: String? = null
            var currentSegment: WalkVideoSegment = segment
            var isPrepared: Boolean = false
            var clipVideoWidth: Int = 256
            var clipVideoHeight: Int = 456

            fun applyCenterCrop(viewWidth: Int, viewHeight: Int) {
                val tv = textureView ?: return
                if (viewWidth <= 0 || viewHeight <= 0 || clipVideoWidth <= 0 || clipVideoHeight <= 0) return
                val viewRatio = viewWidth.toFloat() / viewHeight.toFloat()
                val videoRatio = clipVideoWidth.toFloat() / clipVideoHeight.toFloat()
                val scaleX: Float
                val scaleY: Float
                if (videoRatio > viewRatio) {
                    scaleX = videoRatio / viewRatio
                    scaleY = 1f
                } else {
                    scaleX = 1f
                    scaleY = viewRatio / videoRatio
                }
                val matrix = Matrix().apply {
                    setScale(scaleX, scaleY, viewWidth * 0.5f, viewHeight * 0.5f)
                }
                tv.setTransform(matrix)
            }

            fun loadSegment(seg: WalkVideoSegment, activeWalk: Boolean) {
                currentSegment = seg
                val surf = surface ?: return
                if (loadedClip == seg.assetName && mediaPlayer != null) {
                    if (isPrepared) {
                        try {
                            mediaPlayer?.seekTo(seg.startMs.coerceAtLeast(0))
                        } catch (_: Exception) {
                        }
                    }
                    updateSpeed(activeWalk)
                    return
                }
                loadedClip = seg.assetName
                isPrepared = false
                try {
                    mediaPlayer?.release()
                } catch (_: Exception) {
                }
                mediaPlayer = null
                try {
                    val afd = context.assets.openFd("walk_videos/${seg.assetName}")
                    val mp = MediaPlayer().apply {
                        setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                        afd.close()
                        setSurface(surf)
                        isLooping = true
                        setVolume(0f, 0f)
                        setOnVideoSizeChangedListener { _, w, h ->
                            if (w > 0 && h > 0) {
                                clipVideoWidth = w
                                clipVideoHeight = h
                                textureView?.let { applyCenterCrop(it.width, it.height) }
                            }
                        }
                        setOnPreparedListener { player ->
                            isPrepared = true
                            try {
                                if (currentSegment.startMs > 0) {
                                    player.seekTo(currentSegment.startMs)
                                }
                                player.playbackParams = player.playbackParams.setSpeed(if (activeWalk) 1.15f else 0.85f)
                            } catch (_: Exception) {
                            }
                            player.start()
                        }
                        prepareAsync()
                    }
                    mediaPlayer = mp
                } catch (_: Exception) {
                }
            }

            fun updateSpeed(activeWalk: Boolean) {
                val mp = mediaPlayer ?: return
                try {
                    if (isPrepared && mp.isPlaying) {
                        mp.playbackParams = mp.playbackParams.setSpeed(if (activeWalk) 1.15f else 0.85f)
                    }
                } catch (_: Exception) {
                }
            }

            fun checkSegmentLoop() {
                val mp = mediaPlayer ?: return
                val seg = currentSegment
                if (!isPrepared || seg.endMs <= seg.startMs) return
                try {
                    if (mp.isPlaying && mp.currentPosition >= seg.endMs) {
                        mp.seekTo(seg.startMs.coerceAtLeast(0))
                    }
                } catch (_: Exception) {
                }
            }

            fun releaseAll() {
                isPrepared = false
                try {
                    mediaPlayer?.release()
                } catch (_: Exception) {
                }
                mediaPlayer = null
                try {
                    surface?.release()
                } catch (_: Exception) {
                }
                surface = null
                loadedClip = null
            }
        }
    }

    LaunchedEffect(segment, isActiveWalk) {
        playerHolder.loadSegment(segment, isActiveWalk)
        while (true) {
            delay(180L)
            playerHolder.checkSegmentLoop()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            playerHolder.releaseAll()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                playerHolder.textureView = this
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                        playerHolder.surface = Surface(st)
                        playerHolder.applyCenterCrop(width, height)
                        playerHolder.loadSegment(playerHolder.currentSegment, isActiveWalk)
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
                        playerHolder.applyCenterCrop(width, height)
                    }

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        playerHolder.releaseAll()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
            }
        }
    )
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
                    // Safe fallback if device has no back camera
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        }
    )
}
