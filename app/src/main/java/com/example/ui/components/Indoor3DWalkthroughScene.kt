package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Matrix as GraphicsMatrix
import android.graphics.Paint
import android.graphics.SurfaceTexture
import android.graphics.Typeface
import android.media.MediaPlayer
import android.opengl.Matrix
import android.view.Choreographer
import android.view.Surface
import android.view.SurfaceView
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
import androidx.compose.material.icons.filled.Videocam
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
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private data class ProjectedDoorPlaque(
    val key: String,
    val title: String,
    val screenPos: Offset,
    val isTarget: Boolean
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
    val asset: FilamentAsset,
    val nodeEntities: Map<String, IntArray>,
    val targetFrameRootEntity: Int,
    val targetFrameBaseTransform: FloatArray,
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

/**
 * Formats ONE clean, centered, non-duplicated Arabic door plaque title (never "القبول والتسجيل • القبول والتسجيل").
 */
private fun formatCleanDoorTitle(hall: CampusHall): String {
    val code = hall.code.trim()
    val official = hall.officialName.trim()
    return when {
        official.equals(code, ignoreCase = true) -> official
        official.contains(hall.rawNumber, ignoreCase = true) -> official
        code.contains(official, ignoreCase = true) -> code
        hall.rawNumber.any { it.isDigit() } -> "$code • $official"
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
    // q = q_y(yaw) * q_x(pitch)
    out[0] = cy * sp        // qx
    out[1] = sy * cp        // qy
    out[2] = -sy * sp       // qz
    out[3] = cy * cp        // qw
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

/**
 * Rotates OpenGL forward vector `(0, 0, -1)` by unit quaternion `q = (qx, qy, qz, qw)`.
 */
private fun quaternionForward(q: FloatArray, outFwd: FloatArray) {
    val qx = q[0]
    val qy = q[1]
    val qz = q[2]
    val qw = q[3]
    // q * (0, 0, -1) * q_conj
    outFwd[0] = -2f * (qx * qz + qw * qy)
    outFwd[1] = -2f * (qy * qz - qw * qx)
    outFwd[2] = -(1f - 2f * (qx * qx + qy * qy))
}

private fun slabHeightAtZ(camZ: Float, isUpperRoute: Boolean): Float {
    if (!isUpperRoute) return 0f
    return when {
        camZ >= -1.0f -> 0f
        camZ <= -9.0f -> 4.20f
        else -> (((-camZ - 1.0f) / 8.0f).coerceIn(0f, 1f)) * 4.20f
    }
}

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
    if (step.stage == StepStage.VERTICAL) {
        return when (bId) {
            3 -> WalkVideoSegment("bldg03_upper.mp4", 0, 15_000)
            10 -> WalkVideoSegment("bldg10_upper.mp4", 0, 22_000)
            else -> WalkVideoSegment("bldg03_upper.mp4", 0, 5_000)
        }
    }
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

    // Default to Smooth Eye-Level 3D Architectural Walkthrough; optional 1-tap toggle to real room video!
    var showRealVideoOverlay by remember { mutableStateOf(false) }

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
        // 1. Primary Viewport: Live AR Camera OR Real Video OR Smooth Eye-Level 3D Filament Architectural Walkthrough!
        when {
            liveCameraVisible -> {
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
            }

            showRealVideoOverlay -> {
                RealCampusWalkVideoPlayer(
                    segment = walkVideoSegment,
                    isActiveWalk = isContinuousWalkActive,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.38f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.18f),
                                    Color.Black.copy(alpha = 0.68f)
                                )
                            )
                        )
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawGlowingArPathCarpet(
                        w = size.width,
                        h = size.height,
                        vpX = size.width * 0.5f,
                        vpY = size.height * 0.48f,
                        step = currentStep,
                        chevronFlow = chevronFlow,
                        laserGlow = laserGlow
                    )
                }
            }

            else -> {
                FilamentEyeLevelWalkthroughView(
                    activeHall = activeHall,
                    wingLeftRooms = wingInfo.leftRooms,
                    wingRightRooms = wingInfo.rightRooms,
                    currentStep = currentStep,
                    currentStepIndex = currentStepIndex,
                    stepProgressFraction = stepProgressFraction,
                    isContinuousWalkActive = isContinuousWalkActive,
                    corridorYawOffset = corridorYawOffset,
                    onUpdateCorridorYaw = onUpdateCorridorYaw,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // 2. Toggleable PIP Real Room Video alongside Live AR Camera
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

        // 3. Top Tactical Header (Mini-Radar + 3D/Real-Video Toggle + AR Camera Toggle + Voice Controls)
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
                    if (!liveCameraVisible) {
                        Button(
                            onClick = { showRealVideoOverlay = !showRealVideoOverlay },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (showRealVideoOverlay) TacticalGold else Color.Black.copy(alpha = 0.72f),
                                contentColor = if (showRealVideoOverlay) TacticalObsidian else NeonCyan
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.testTag("toggle_real_video_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = "تبديل الفيديو الواقعي",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (showRealVideoOverlay) "ممر 3D" else "فيديو القاعة",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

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

        // 4. Bottom Step Guidance & Controls Card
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

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun FilamentEyeLevelWalkthroughView(
    activeHall: CampusHall,
    wingLeftRooms: List<String>,
    wingRightRooms: List<String>,
    currentStep: NavigationStep,
    currentStepIndex: Int,
    stepProgressFraction: Float,
    isContinuousWalkActive: Boolean,
    corridorYawOffset: Float,
    onUpdateCorridorYaw: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var wtHolder by remember { mutableStateOf<WalkthroughFilamentHolder?>(null) }
    var doorPlaques by remember { mutableStateOf<List<ProjectedDoorPlaque>>(emptyList()) }

    val isUpperRoute = activeHall.floorNumber != 0
    val isCiscoBlueWing = activeHall.buildingId == 1 && isUpperRoute
    val isC2RedBridge = activeHall.buildingId in 6..7 || activeHall.rawNumber.equals("C2", ignoreCase = true)

    val isLeftTarget = remember(activeHall, wingLeftRooms, wingRightRooms) {
        val inLeft = wingLeftRooms.any {
            it.equals(activeHall.rawNumber, ignoreCase = true) ||
                activeHall.code.contains(it, ignoreCase = true) ||
                activeHall.officialName.contains(it, ignoreCase = true)
        }
        val inRight = wingRightRooms.any {
            it.equals(activeHall.rawNumber, ignoreCase = true) ||
                activeHall.code.contains(it, ignoreCase = true) ||
                activeHall.officialName.contains(it, ignoreCase = true)
        }
        when {
            inLeft -> true
            inRight -> false
            else -> (activeHall.rawNumber.filter { it.isDigit() }.toIntOrNull() ?: activeHall.buildingId) % 2 == 1
        }
    }
    val targetSide = if (isLeftTarget) -1f else 1f
    val cleanTargetPlaqueTitle = remember(activeHall) { formatCleanDoorTitle(activeHall) }

    // Real verified neighbouring room labels for non-target side doors (never duplicates target, never fake 1202/1203)
    val verifiedSideLabels = remember(activeHall, wingLeftRooms, wingRightRooms, isUpperRoute, targetSide) {
        val slabY = if (isUpperRoute) 4.20f else 0.0f
        val z1 = if (isUpperRoute) -25.0f else -5.0f
        val z2 = if (isUpperRoute) -31.0f else -11.0f
        val leftCandidates = wingLeftRooms.filterNot {
            it.equals(activeHall.rawNumber, ignoreCase = true) ||
                it.equals(activeHall.officialName, ignoreCase = true) ||
                cleanTargetPlaqueTitle.contains(it, ignoreCase = true)
        }
        val rightCandidates = wingRightRooms.filterNot {
            it.equals(activeHall.rawNumber, ignoreCase = true) ||
                it.equals(activeHall.officialName, ignoreCase = true) ||
                cleanTargetPlaqueTitle.contains(it, ignoreCase = true)
        }
        buildList {
            leftCandidates.getOrNull(0)?.let { add(Triple("L1", it, floatArrayOf(-1.58f, slabY + 2.46f, z1))) }
            rightCandidates.getOrNull(0)?.let { add(Triple("R1", it, floatArrayOf(1.58f, slabY + 2.46f, z1))) }
            leftCandidates.getOrNull(1)?.let { add(Triple("L2", it, floatArrayOf(-1.58f, slabY + 2.46f, z2))) }
            rightCandidates.getOrNull(1)?.let { add(Triple("R2", it, floatArrayOf(1.58f, slabY + 2.46f, z2))) }
        }
    }

    // Dynamically toggle Ground vs Upper hallway, Cisco Blue vs Cream walls, C2 Red Bridge, and Single Target Door Frame!
    LaunchedEffect(wtHolder, isUpperRoute, isCiscoBlueWing, isC2RedBridge, targetSide) {
        val h = wtHolder ?: return@LaunchedEffect
        if (h.isDestroyed) return@LaunchedEffect

        fun setNodeVisible(nodeName: String, visible: Boolean) {
            val ents = h.nodeEntities[nodeName] ?: return
            if (ents.isEmpty()) return
            if (visible) h.scene.addEntities(ents) else h.scene.removeEntities(ents)
        }

        setNodeVisible("Walk_Outdoor_Approach", true)
        setNodeVisible("Walk_Ground_Struct", !isUpperRoute)
        setNodeVisible("Walk_Ground_Walls", !isUpperRoute)

        setNodeVisible("Walk_Upper_Stairs_Bridge", isUpperRoute)
        setNodeVisible("Walk_Bridge_C2_RedTile", isUpperRoute && isC2RedBridge)
        setNodeVisible("Walk_Upper_Struct", isUpperRoute)
        setNodeVisible("Walk_Upper_Walls_Cream", isUpperRoute && !isCiscoBlueWing)
        setNodeVisible("Walk_Upper_Walls_CiscoBlue", isUpperRoute && isCiscoBlueWing)

        setNodeVisible("Walk_Path_Ground_Left", !isUpperRoute && targetSide < 0f)
        setNodeVisible("Walk_Path_Ground_Right", !isUpperRoute && targetSide > 0f)
        setNodeVisible("Walk_Path_Upper_Left", isUpperRoute && targetSide < 0f)
        setNodeVisible("Walk_Path_Upper_Right", isUpperRoute && targetSide > 0f)

        // Position the SINGLE glowing green target door frame onto ONLY the destination door!
        if (h.targetFrameRootEntity != 0) {
            val tm = h.engine.transformManager
            val tInst = tm.getInstance(h.targetFrameRootEntity)
            if (tInst != 0) {
                val tx = targetSide * 1.66f
                val ty = if (isUpperRoute) 4.20f else 0.0f
                val tz = if (isUpperRoute) -37.0f else -17.0f
                val transM = FloatArray(16)
                val finalM = FloatArray(16)
                Matrix.setIdentityM(transM, 0)
                Matrix.translateM(transM, 0, tx, ty, tz)
                Matrix.multiplyMM(finalM, 0, transM, 0, h.targetFrameBaseTransform, 0)
                tm.setTransform(tInst, finalM)
            }
            setNodeVisible("Target_Door_Glow_Frame", true)
        }
    }

    val latestStep by rememberUpdatedState(currentStep)
    val latestHall by rememberUpdatedState(activeHall)
    val latestProgress by rememberUpdatedState(stepProgressFraction)
    val latestWalking by rememberUpdatedState(isContinuousWalkActive)
    val latestYawOffset by rememberUpdatedState(corridorYawOffset)
    val latestIsUpper by rememberUpdatedState(isUpperRoute)
    val latestTargetSide by rememberUpdatedState(targetSide)
    val latestCleanTitle by rememberUpdatedState(cleanTargetPlaqueTitle)
    val latestSideLabels by rememberUpdatedState(verifiedSideLabels)

    // Smooth 60fps First-Person Eye-Level Camera (Y = 1.65m above slab, X = 0 centerline, lerp + quaternion slerp!)
    DisposableEffect(Unit) {
        var isActive = true
        var curCamX = 0f
        var curCamZ = 10.5f
        var curCamY = 1.65f
        var lastHallCode = ""
        var walkBobPhase = 0f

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
                        val hall = latestHall
                        val p = latestProgress.coerceIn(0f, 1f)
                        val upper = latestIsUpper
                        val side = latestTargetSide
                        val hasBridgeStep = hall.steps.any { it.landmarkIconType == "BRIDGE" }

                        val desiredZ: Float
                        var desiredYaw = 0f
                        var desiredPitch = 0f

                        if (!upper) {
                            when (step.stage) {
                                StepStage.EXTERIOR -> {
                                    desiredZ = 10.5f + (-0.2f - 10.5f) * p
                                }
                                StepStage.ARRIVAL -> {
                                    desiredZ = -14.2f
                                    desiredYaw = if (side < 0f) 29f else -29f
                                    desiredPitch = 2.5f
                                }
                                else -> {
                                    desiredZ = -1.2f + (-13.2f - (-1.2f)) * p
                                }
                            }
                        } else {
                            when {
                                step.stage == StepStage.EXTERIOR -> {
                                    desiredZ = 10.5f + (-0.2f - 10.5f) * p
                                }
                                step.stage == StepStage.VERTICAL -> {
                                    desiredZ = -0.8f + (-8.8f - (-0.8f)) * p
                                    desiredPitch = if (p < 0.85f) 15f else 4f
                                }
                                step.landmarkIconType == "BRIDGE" -> {
                                    desiredZ = -9.4f + (-19.8f - (-9.4f)) * p
                                }
                                step.stage == StepStage.ARRIVAL -> {
                                    desiredZ = -34.2f
                                    desiredYaw = if (side < 0f) 29f else -29f
                                    desiredPitch = 2.5f
                                }
                                else -> {
                                    val zStart = if (hasBridgeStep) -20.8f else -18.5f
                                    desiredZ = zStart + (-33.2f - zStart) * p
                                }
                            }
                        }

                        // Reset smoothly at exterior start only when user picks a completely new destination hall
                        if (hall.code != lastHallCode) {
                            lastHallCode = hall.code
                            curCamX = 0f
                            curCamZ = desiredZ
                            curCamY = slabHeightAtZ(curCamZ, upper) + 1.65f
                            eulerToQuaternion(desiredYaw, desiredPitch, qCurrent)
                        }

                        // Smooth position lerp along X = 0 centerline, locked at Y = 1.65m above current floor/stair slab!
                        val posLerp = 0.085f
                        val prevZ = curCamZ
                        curCamX += (0f - curCamX) * posLerp
                        curCamZ += (desiredZ - curCamZ) * posLerp
                        val exactEyeY = slabHeightAtZ(curCamZ, upper) + 1.65f
                        curCamY += (exactEyeY - curCamY) * 0.22f

                        // Gentle realistic walking head-bob ONLY while actively advancing steps
                        val zSpeed = abs(curCamZ - prevZ)
                        val bobOffset = if (latestWalking || zSpeed > 0.015f) {
                            walkBobPhase = (walkBobPhase + 0.17f) % (2f * Math.PI.toFloat())
                            sin(walkBobPhase) * 0.032f
                        } else {
                            0f
                        }

                        // Clamp user horizontal drag look-around to ±45° so camera NEVER clips into side walls
                        val clampedUserYaw = (-latestYawOffset * 0.52f).coerceIn(-45f, 45f)
                        eulerToQuaternion(desiredYaw + clampedUserYaw, desiredPitch, qTarget)
                        slerpQuaternion(qCurrent, qTarget, 0.11f, qNext)
                        qCurrent[0] = qNext[0]
                        qCurrent[1] = qNext[1]
                        qCurrent[2] = qNext[2]
                        qCurrent[3] = qNext[3]
                        quaternionForward(qCurrent, fwd)

                        val eyeX = curCamX.toDouble()
                        val eyeY = (curCamY + bobOffset).toDouble()
                        val eyeZ = curCamZ.toDouble()
                        val aspect = sw.toDouble() / sh.toDouble()
                        h.camera.setProjection(58.0, aspect, 0.12, 200.0, Camera.Fov.VERTICAL)
                        h.camera.lookAt(
                            eyeX,
                            eyeY,
                            eyeZ,
                            eyeX + fwd[0].toDouble(),
                            eyeY + fwd[1].toDouble(),
                            eyeZ + fwd[2].toDouble(),
                            0.0,
                            1.0,
                            0.0
                        )

                        if (h.renderer.beginFrame(sc, frameTimeNanos)) {
                            h.renderer.render(h.view)
                            h.renderer.endFrame()
                        }

                        // Project the SINGLE Target Door Plaque + Verified Neighbour Door Plaques via worldToScreen!
                        h.camera.getViewMatrix(viewMat)
                        h.camera.getProjectionMatrix(projMat)
                        for (i in 0..15) {
                            viewF[i] = viewMat[i].toFloat()
                            projF[i] = projMat[i].toFloat()
                        }
                        Matrix.multiplyMM(vpMat, 0, projF, 0, viewF, 0)

                        val nextPlaques = ArrayList<ProjectedDoorPlaque>(5)
                        val targetSlabY = if (upper) 4.20f else 0.0f
                        val targetDoorZ = if (upper) -37.0f else -17.0f

                        // 1) Single Target Door Plaque (only when within 22m of target door so it doesn't float through outer walls)
                        if (abs(curCamZ - targetDoorZ) < 20.5f) {
                            worldPt[0] = side * 1.54f
                            worldPt[1] = targetSlabY + 2.48f
                            worldPt[2] = targetDoorZ
                            worldPt[3] = 1f
                            Matrix.multiplyMV(clipPt, 0, vpMat, 0, worldPt, 0)
                            val cw = clipPt[3]
                            if (cw > 0.25f) {
                                val sx = ((clipPt[0] / cw) * 0.5f + 0.5f) * sw
                                val sy = (1f - ((clipPt[1] / cw) * 0.5f + 0.5f)) * sh
                                if (sx in 20f..(sw - 20f) && sy in 60f..(sh - 160f)) {
                                    nextPlaques.add(
                                        ProjectedDoorPlaque(
                                            key = "TARGET",
                                            title = latestCleanTitle,
                                            screenPos = Offset(sx, sy),
                                            isTarget = true
                                        )
                                    )
                                }
                            }
                        }

                        // 2) Verified Wing Side-Door Plaques (only when inside hallway within 10m of that door)
                        val inHallwayZone = if (upper) curCamZ < -19.5f else curCamZ < -0.2f
                        if (inHallwayZone) {
                            for ((key, label, pt3) in latestSideLabels) {
                                val distZ = abs(curCamZ - pt3[2])
                                if (distZ in 1.4f..10.5f) {
                                    worldPt[0] = pt3[0]
                                    worldPt[1] = pt3[1]
                                    worldPt[2] = pt3[2]
                                    worldPt[3] = 1f
                                    Matrix.multiplyMV(clipPt, 0, vpMat, 0, worldPt, 0)
                                    val cw = clipPt[3]
                                    if (cw > 0.35f) {
                                        val sx = ((clipPt[0] / cw) * 0.5f + 0.5f) * sw
                                        val sy = (1f - ((clipPt[1] / cw) * 0.5f + 0.5f)) * sh
                                        if (sx in 30f..(sw - 30f) && sy in 70f..(sh - 180f)) {
                                            nextPlaques.add(
                                                ProjectedDoorPlaque(
                                                    key = key,
                                                    title = label,
                                                    screenPos = Offset(sx, sy),
                                                    isTarget = false
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        doorPlaques = nextPlaques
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
                        intensity = 1.1f
                        radius = 0.32f
                    }

                    val skybox = Skybox.Builder()
                        .color(0.055f, 0.086f, 0.133f, 1.0f)
                        .build(engine)
                    scene.skybox = skybox

                    val shIrradiance = floatArrayOf(
                        0.88f, 0.87f, 0.85f,
                        0.12f, 0.14f, 0.16f,
                        0.06f, 0.05f, 0.04f,
                        0.02f, 0.02f, 0.02f,
                        0.00f, 0.00f, 0.00f,
                        0.00f, 0.00f, 0.00f,
                        0.00f, 0.00f, 0.00f,
                        0.00f, 0.00f, 0.00f,
                        0.00f, 0.00f, 0.00f
                    )
                    val indirectLight = IndirectLight.Builder()
                        .irradiance(3, shIrradiance)
                        .intensity(30_000f)
                        .build(engine)
                    scene.indirectLight = indirectLight

                    val sunEntity = EntityManager.get().create()
                    LightManager.Builder(LightManager.Type.DIRECTIONAL)
                        .color(1.0f, 0.97f, 0.92f)
                        .intensity(68_000f)
                        .direction(-0.35f, -0.85f, -0.40f)
                        .castShadows(false)
                        .build(engine, sunEntity)
                    scene.addEntity(sunEntity)

                    val materialProvider = UbershaderProvider(engine)
                    val assetLoader = AssetLoader(engine, materialProvider, EntityManager.get())
                    val resourceLoader = ResourceLoader(engine)

                    val glbBytes = ctx.assets.open("walkthrough_corridor.glb").use { it.readBytes() }
                    val asset = assetLoader.createAsset(ByteBuffer.wrap(glbBytes))
                        ?: throw IllegalStateException("Could not parse walkthrough_corridor.glb")

                    resourceLoader.loadResources(asset)
                    asset.releaseSourceData()

                    val tm = engine.transformManager
                    val rm = engine.renderableManager

                    val knownNodes = listOf(
                        "Walk_Outdoor_Approach",
                        "Walk_Ground_Struct",
                        "Walk_Ground_Walls",
                        "Walk_Upper_Stairs_Bridge",
                        "Walk_Bridge_C2_RedTile",
                        "Walk_Upper_Struct",
                        "Walk_Upper_Walls_Cream",
                        "Walk_Upper_Walls_CiscoBlue",
                        "Target_Door_Glow_Frame",
                        "Walk_Path_Ground_Left",
                        "Walk_Path_Ground_Right",
                        "Walk_Path_Upper_Left",
                        "Walk_Path_Upper_Right"
                    )
                    val grouped = HashMap<String, ArrayList<Int>>()
                    for (kn in knownNodes) grouped[kn] = ArrayList()

                    for (ent in asset.entities) {
                        if (!rm.hasComponent(ent)) continue
                        var curEnt = ent
                        var guard = 0
                        while (curEnt != 0 && guard < 10) {
                            val nm = asset.getName(curEnt)
                            if (!nm.isNullOrEmpty()) {
                                val matched = knownNodes.firstOrNull {
                                    nm.equals(it, ignoreCase = true) || nm.startsWith("${it}_", ignoreCase = true)
                                }
                                if (matched != null) {
                                    grouped[matched]?.add(ent)
                                    break
                                }
                            }
                            val curInst = tm.getInstance(curEnt)
                            if (curInst == 0) break
                            curEnt = tm.getParent(curInst)
                            guard++
                        }
                    }

                    val targetRoot = asset.getFirstEntityByName("Target_Door_Glow_Frame")
                    val targetBaseM = FloatArray(16)
                    Matrix.setIdentityM(targetBaseM, 0)
                    if (targetRoot != 0) {
                        val ti = tm.getInstance(targetRoot)
                        if (ti != 0) tm.getTransform(ti, targetBaseM)
                    }

                    val nodeMap = grouped.mapValues { it.value.toIntArray() }
                    nodeMap["Walk_Outdoor_Approach"]?.let { if (it.isNotEmpty()) scene.addEntities(it) }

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
                        asset = asset,
                        nodeEntities = nodeMap,
                        targetFrameRootEntity = targetRoot,
                        targetFrameBaseTransform = targetBaseM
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

        // Projected 3D Door Plaques (ONE clean glowing green plaque on Target Door + real verified wing labels on neighbour doors)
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
                val matrix = GraphicsMatrix().apply {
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
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        }
    )
}
