package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.Typeface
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
import androidx.compose.material.icons.filled.DirectionsWalk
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
import com.example.model.WingRenderInfo
import com.example.sensors.CompassTelemetry
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.TacticalCardSurface
import com.example.ui.theme.TacticalDeepNavy
import com.example.ui.theme.TacticalGold
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary
import kotlin.math.roundToInt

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

    val infiniteTransition = rememberInfiniteTransition(label = "walkthrough_3d")
    val chevronFlow by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "chevron_flow"
    )
    val laserGlow by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laser_glow"
    )

    val doorLabelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 24f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }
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
        // 1. Live CameraX Background when AR Camera Mode is active
        if (liveCameraVisible) {
            LiveCameraArPreview(modifier = Modifier.fillMaxSize())
        }

        // 2. Main Architectural 3D Scene (or AR Floor-Plane Guidance Overlay over Camera)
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
            val vpX = (w * 0.5f + corridorYawOffset * (w * 0.0045f) + currentStep.targetTurnAngle * 1.3f)
                .coerceIn(w * 0.18f, w * 0.82f)
            val vpY = h * 0.39f

            if (!liveCameraVisible) {
                drawArchitecturalScene(
                    w = w,
                    h = h,
                    vpX = vpX,
                    vpY = vpY,
                    step = currentStep,
                    activeHall = activeHall,
                    wingInfo = wingInfo,
                    stepProgress = stepProgressFraction,
                    doorLabelPaint = doorLabelPaint,
                    signPaint = signPaint
                )
            }

            // 3D Glowing Directional Floor Path Carpet & Floating AR Arrows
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

            // Arrival / Target Floating Sign (single clean title, no duplication)
            if (currentStep.stage == StepStage.ARRIVAL || liveCameraVisible) {
                val badgeW = 300f
                val badgeH = 78f
                val badgeLeft = (vpX - badgeW * 0.5f).coerceIn(16f, w - badgeW - 16f)
                val badgeTop = if (liveCameraVisible) h * 0.37f else (vpY - 125f).coerceAtLeast(110f)
                drawRoundRect(
                    color = Color(0xD90B111A),
                    topLeft = Offset(badgeLeft, badgeTop),
                    size = Size(badgeW, badgeH),
                    cornerRadius = CornerRadius(16f, 16f)
                )
                drawRoundRect(
                    color = NeonEmerald,
                    topLeft = Offset(badgeLeft, badgeTop),
                    size = Size(badgeW, badgeH),
                    cornerRadius = CornerRadius(16f, 16f),
                    style = Stroke(width = 2.2f)
                )
                drawContext.canvas.nativeCanvas.apply {
                    val primaryTitle = activeHall.code
                    signPaint.color = NeonEmerald.toArgb()
                    var sz = 22f
                    signPaint.textSize = sz
                    while (signPaint.measureText(primaryTitle) > badgeW - 24f && sz > 12f) {
                        sz -= 1f
                        signPaint.textSize = sz
                    }
                    drawText(
                        primaryTitle,
                        badgeLeft + badgeW * 0.5f,
                        badgeTop + 34f,
                        signPaint
                    )
                    signPaint.color = TacticalGold.toArgb()
                    signPaint.textSize = 17f
                    drawText(
                        "${activeHall.buildingName} • ${activeHall.floorLabel}",
                        badgeLeft + badgeW * 0.5f,
                        badgeTop + 62f,
                        signPaint
                    )
                }
            }
        }

        // 3. Toggleable PIP 3D Architectural Preview alongside Live AR Camera
        if (liveCameraVisible && isSplitArView) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xE60B111A),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp)
                    .size(width = 165.dp, height = 132.dp)
                    .border(1.5.dp, NeonCyan.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .clickable { onToggleArCameraMode() }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArchitecturalScene(
                        w = size.width,
                        h = size.height,
                        vpX = size.width * 0.5f,
                        vpY = size.height * 0.42f,
                        step = currentStep,
                        activeHall = activeHall,
                        wingInfo = wingInfo,
                        stepProgress = stepProgressFraction,
                        doorLabelPaint = doorLabelPaint,
                        signPaint = signPaint
                    )
                    drawGlowingArPathCarpet(
                        w = size.width,
                        h = size.height,
                        vpX = size.width * 0.5f,
                        vpY = size.height * 0.42f,
                        step = currentStep,
                        chevronFlow = chevronFlow,
                        laserGlow = laserGlow
                    )
                }
            }
        }

        // 4. Top Tactical Header (Mini-Radar + AR Camera Toggle + PIP Toggle + Voice Controls)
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
                                contentDescription = "تبديل نافذة 3D",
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

        // 5. Bottom Step Guidance & Controls Card (No BLE/UWB/QR, No Room Booking)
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
                            text = if (isContinuousWalkActive) "إيقاف المحاكاة" else "بدء التوجيه",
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

private fun DrawScope.drawArchitecturalScene(
    w: Float,
    h: Float,
    vpX: Float,
    vpY: Float,
    step: NavigationStep,
    activeHall: CampusHall,
    wingInfo: WingRenderInfo,
    stepProgress: Float,
    doorLabelPaint: Paint,
    signPaint: Paint
) {
    val brickPink = Color(0xFFC4837B)
    val brickMortar = Color(0xFF9E6A63)
    val concreteSand = Color(0xFFD4C4AA)
    val concreteShadow = Color(0xFF9F917A)
    val paverGrey = Color(0xFF8B9094)
    val interiorCream = Color(0xFFEAE3D5)
    val ciscoBlue = Color(0xFF1E5AA8)
    val dadoTile = Color(0xFFC8BFB0)
    val acousticCeiling = Color(0xFFF2EFE9)
    val speckledFloor = Color(0xFFC4C0B8)
    val doorGrey = Color(0xFFB4BCC4)
    val glassBlue = Color(0xFF4A6070)

    val backHalfW = w * 0.14f
    val backHalfH = h * 0.10f
    val bL = vpX - backHalfW
    val bR = vpX + backHalfW
    val bT = vpY - backHalfH
    val bB = vpY + backHalfH

    when {
        step.stage == StepStage.EXTERIOR -> {
            // Sky gradient
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF1D3B60), Color(0xFF3E6894), Color(0xFF7CA0BF)),
                    startY = 0f,
                    endY = vpY
                ),
                size = Size(w, vpY)
            )
            // Interlocking Paver Courtyard Floor
            val floorPath = Path().apply {
                moveTo(0f, h); lineTo(w, h); lineTo(bR, bB); lineTo(bL, bB); close()
            }
            drawPath(floorPath, paverGrey)
            // Paver horizontal courses
            for (i in 1..10) {
                val t = (i / 10f).let { it * it }
                val fy = bB + (h - bB) * t
                drawLine(Color(0xFF6B7075), Offset(0f, fy), Offset(w, fy), strokeWidth = 1.4f)
            }
            // Pink Brick Left & Right Building Facades
            val leftWall = Path().apply { moveTo(0f, 0f); lineTo(bL, bT); lineTo(bL, bB); lineTo(0f, h); close() }
            val rightWall = Path().apply { moveTo(w, 0f); lineTo(bR, bT); lineTo(bR, bB); lineTo(w, h); close() }
            drawPath(leftWall, brickPink)
            drawPath(rightWall, brickPink)
            // Horizontal brick mortar lines & sand concrete colonnade columns
            for (k in 1..6) {
                val frac = k / 6f
                drawLine(brickMortar, Offset(0f, h * frac), Offset(bL, bT + (bB - bT) * frac), strokeWidth = 1.2f)
                drawLine(brickMortar, Offset(w, h * frac), Offset(bR, bT + (bB - bT) * frac), strokeWidth = 1.2f)
            }
            // Square concrete colonnade columns with plinth bases
            for (c in 1..4) {
                val t = ((c / 4.2f) + stepProgress * 0.15f).coerceIn(0.1f, 0.95f).let { it * it }
                val colW = (14f + 34f * t)
                val lx = bL * (1f - t)
                val rx = bR + (w - bR) * t - colW
                val topY = bT * (1f - t)
                val botY = bB + (h - bB) * t
                drawRect(concreteSand, Offset(lx, topY), Size(colW, botY - topY))
                drawRect(concreteShadow, Offset(lx, topY), Size(colW, botY - topY), style = Stroke(2f))
                drawRect(concreteSand, Offset(rx, topY), Size(colW, botY - topY))
                drawRect(concreteShadow, Offset(rx, topY), Size(colW, botY - topY), style = Stroke(2f))
            }
            // Vaulted Concrete Overhanging Canopy
            val roofPath = Path().apply { moveTo(0f, 0f); lineTo(w, 0f); lineTo(bR, bT); lineTo(bL, bT); close() }
            drawPath(roofPath, concreteSand)
            // Lit Glass Entrance Doorway leading into interior lobby/stairs (replaces black void!)
            drawRect(Color(0xFFEDE6D8), Offset(bL, bT), Size(bR - bL, bB - bT))
            // Visible lit interior steps inside lobby
            for (st in 0..3) {
                val sy = bB - st * ((bB - bT) * 0.08f)
                drawLine(Color(0xFFC2B7A3), Offset(bL + 8f, sy), Offset(bR - 8f, sy), strokeWidth = 2f)
            }
            // Translucent double glass entrance doors + brushed silver aluminum frame
            val doorMargin = (bR - bL) * 0.14f
            val dL = bL + doorMargin
            val dW = (bR - bL) - doorMargin * 2f
            val dT = bT + (bB - bT) * 0.16f
            val dH = bB - dT
            drawRect(glassBlue.copy(alpha = 0.55f), Offset(dL, dT), Size(dW, dH))
            drawRect(Color(0xFFA8B0B8), Offset(dL, dT), Size(dW, dH), style = Stroke(width = 4f))
            // Center mullion & silver push handles
            drawLine(Color(0xFFA8B0B8), Offset(vpX, dT), Offset(vpX, bB), strokeWidth = 3.5f)
            drawLine(Color.White.copy(alpha = 0.85f), Offset(vpX - 10f, dT + dH * 0.45f), Offset(vpX - 10f, dT + dH * 0.62f), strokeWidth = 3f)
            drawLine(Color.White.copy(alpha = 0.85f), Offset(vpX + 10f, dT + dH * 0.45f), Offset(vpX + 10f, dT + dH * 0.62f), strokeWidth = 3f)

            // Building number sign mounted above entrance
            drawRoundRect(Color(0xFF1D3557), Offset(vpX - 58f, bT - 34f), Size(116f, 30f), CornerRadius(6f, 6f))
            drawContext.canvas.nativeCanvas.apply {
                signPaint.color = android.graphics.Color.WHITE
                signPaint.textSize = 18f
                drawText(wingInfo.buildingLabel, vpX, bT - 13f, signPaint)
            }
        }

        step.stage == StepStage.VERTICAL -> {
            // Concrete Stairwell Enclosure
            drawRect(concreteShadow, size = Size(w, h))
            val leftWall = Path().apply { moveTo(0f, 0f); lineTo(bL, bT); lineTo(bL, bB); lineTo(0f, h); close() }
            val rightWall = Path().apply { moveTo(w, 0f); lineTo(bR, bT); lineTo(bR, bB); lineTo(w, h); close() }
            drawPath(leftWall, brickPink)
            drawPath(rightWall, brickPink)
            // Multi-step 3D Concrete Staircase rising toward upper landing
            val numSteps = 10
            for (s in 0 until numSteps) {
                val t0 = s / numSteps.toFloat()
                val t1 = (s + 1) / numSteps.toFloat()
                val yBot = h - (h - bB) * t0
                val yTop = h - (h - bB) * t1
                val leftX = w * 0.12f + (bL - w * 0.12f) * t0
                val rightX = w * 0.88f - (w * 0.88f - bR) * t0
                // Riser (darker sand) + Tread (lighter sand)
                drawRect(concreteShadow, Offset(leftX, yTop), Size(rightX - leftX, (yBot - yTop) * 0.55f))
                drawRect(concreteSand, Offset(leftX, yTop + (yBot - yTop) * 0.55f), Size(rightX - leftX, (yBot - yTop) * 0.45f))
                drawLine(Color(0xFF6B6255), Offset(leftX, yTop), Offset(rightX, yTop), strokeWidth = 2f)
            }
            // Metal Handrails on both sides
            drawLine(Color(0xFFCBD5E1), Offset(w * 0.14f, h * 0.82f), Offset(bL + 10f, bT + 30f), strokeWidth = 6f)
            drawLine(Color(0xFFCBD5E1), Offset(w * 0.86f, h * 0.82f), Offset(bR - 10f, bT + 30f), strokeWidth = 6f)
        }

        step.landmarkIconType == "BRIDGE" -> {
            // Open Colonnade Skybridge overlooking Courtyard
            drawRect(
                brush = Brush.verticalGradient(listOf(Color(0xFF285580), Color(0xFF6F9FC4))),
                size = Size(w, h)
            )
            // Skybridge concrete roof & ribbed beams
            val roof = Path().apply { moveTo(0f, 0f); lineTo(w, 0f); lineTo(bR, bT); lineTo(bL, bT); close() }
            drawPath(roof, concreteSand)
            // Tiled bridge deck (red-tiled if C2, warm sand otherwise)
            val deckColor = if (activeHall.rawNumber == "C2" || activeHall.buildingId in 6..7) Color(0xFF9C3B33) else Color(0xFFD6CEC0)
            val deck = Path().apply { moveTo(0f, h); lineTo(w, h); lineTo(bR, bB); lineTo(bL, bB); close() }
            drawPath(deck, deckColor)
            // Horizontal metal railings on left & right open edges
            for (r in 0..2) {
                val railY = h * (0.62f + r * 0.08f)
                val backRailY = bB - (bB - bT) * (0.35f - r * 0.08f)
                drawLine(Color(0xFFCBD5E1), Offset(0f, railY), Offset(bL, backRailY), strokeWidth = 4f)
                drawLine(Color(0xFFCBD5E1), Offset(w, railY), Offset(bR, backRailY), strokeWidth = 4f)
            }
        }

        else -> {
            // Smooth Painted Off-White / Warm Cream Plaster Interior (#EAE3D5) — NEVER Pink Brick Indoors!
            val wallTone = if (activeHall.buildingId == 1 && activeHall.floorNumber == 2) ciscoBlue else interiorCream
            val ceiling = Path().apply { moveTo(0f, 0f); lineTo(w, 0f); lineTo(bR, bT); lineTo(bL, bT); close() }
            val floor = Path().apply { moveTo(0f, h); lineTo(w, h); lineTo(bR, bB); lineTo(bL, bB); close() }
            val leftWall = Path().apply { moveTo(0f, 0f); lineTo(bL, bT); lineTo(bL, bB); lineTo(0f, h); close() }
            val rightWall = Path().apply { moveTo(w, 0f); lineTo(bR, bT); lineTo(bR, bB); lineTo(w, h); close() }
            drawPath(ceiling, acousticCeiling)
            drawPath(floor, speckledFloor)
            drawPath(leftWall, wallTone)
            drawPath(rightWall, wallTone)

            // Subtle lower dado/baseboard trim (#C8BFB0)
            val leftDado = Path().apply { moveTo(0f, h * 0.62f); lineTo(bL, bT + (bB - bT) * 0.62f); lineTo(bL, bB); lineTo(0f, h); close() }
            val rightDado = Path().apply { moveTo(w, h * 0.62f); lineTo(bR, bT + (bB - bT) * 0.62f); lineTo(bR, bB); lineTo(w, h); close() }
            drawPath(leftDado, dadoTile)
            drawPath(rightDado, dadoTile)

            // Determine whether the destination room is already on the side wall (ONLY ONE target door highlighted!)
            val doors = step.sideDoorsInSegment.ifEmpty { (wingInfo.leftRooms + wingInfo.rightRooms) }.take(4)
            val targetIsOnSideWall = doors.any { it == activeHall.rawNumber || it == activeHall.code }

            // CLOSED END WALL OF CORRIDOR (eliminates empty black void at end of hallway!)
            drawRect(wallTone, Offset(bL, bT), Size(bR - bL, bB - bT))
            drawRect(dadoTile, Offset(bL, bT + (bB - bT) * 0.62f), Size(bR - bL, (bB - bT) * 0.38f))
            drawRect(Color(0xFF9E9689), Offset(bL, bT), Size(bR - bL, bB - bT), style = Stroke(width = 2f))

            // End-wall doorway: ONLY highlighted if target is NOT on the side wall; otherwise normal exit door
            val endDoorW = (bR - bL) * 0.34f
            val endDoorH = (bB - bT) * 0.66f
            val endDoorLeft = vpX - endDoorW * 0.5f
            val endDoorTop = bB - endDoorH
            val highlightEndDoor = !targetIsOnSideWall && step.stage == StepStage.ARRIVAL
            drawRect(Color(0xFF5A6572), Offset(endDoorLeft - 4f, endDoorTop - 4f), Size(endDoorW + 8f, endDoorH + 4f))
            drawRect(if (highlightEndDoor) NeonEmerald.copy(alpha = 0.85f) else doorGrey, Offset(endDoorLeft, endDoorTop), Size(endDoorW, endDoorH))
            drawRect(glassBlue, Offset(endDoorLeft + endDoorW * 0.28f, endDoorTop + endDoorH * 0.16f), Size(endDoorW * 0.44f, endDoorH * 0.24f))

            // End-wall plaque: ONE clean centered title with auto-scaling (never duplicates or overflows!)
            val plaqueW = (bR - bL) * 0.84f
            val plaqueH = 26f
            val plaqueTop = (endDoorTop - plaqueH - 6f).coerceAtLeast(bT + 4f)
            drawRoundRect(Color(0xFF1E293B), Offset(vpX - plaqueW * 0.5f, plaqueTop), Size(plaqueW, plaqueH), CornerRadius(5f, 5f))
            drawRoundRect(if (highlightEndDoor) NeonEmerald else Color(0xFF64748B), Offset(vpX - plaqueW * 0.5f, plaqueTop), Size(plaqueW, plaqueH), CornerRadius(5f, 5f), style = Stroke(width = 1.5f))
            drawContext.canvas.nativeCanvas.apply {
                signPaint.color = android.graphics.Color.WHITE
                val endLabel = if (!targetIsOnSideWall) activeHall.code else "مخرج الممر"
                var ts = 15f
                signPaint.textSize = ts
                while (signPaint.measureText(endLabel) > plaqueW - 14f && ts > 9f) {
                    ts -= 1f
                    signPaint.textSize = ts
                }
                drawText(endLabel, vpX, plaqueTop + 18f, signPaint)
            }

            // Visible Floor Tile Perspective Grid Lines (converging longitudinal + transverse grout lines)
            val groutColor = Color(0xFFA29C92)
            for (g in 1..3) {
                val frac = g / 4f
                drawLine(groutColor, Offset(w * frac, h), Offset(bL + (bR - bL) * frac, bB), strokeWidth = 1.3f)
            }
            for (i in 1..6) {
                val ft = (i / 6f).let { it * it }
                val fy = bB + (h - bB) * ft
                val flX = bL * (1f - ft)
                val frX = bR + (w - bR) * ft
                drawLine(groutColor, Offset(flX, fy), Offset(frX, fy), strokeWidth = 1.3f)
            }

            // Acoustic Ceiling Grid + Glowing White Rectangular Fluorescent Lights + Extruded Recessed Doors
            for (i in 1..5) {
                val rawT = ((i / 5.5f) + stepProgress * 0.12f).coerceIn(0.12f, 0.96f)
                val t = rawT * rawT
                val sL = bL * (1f - t)
                val sR = bR + (w - bR) * t
                val sT = bT * (1f - t)
                val sB = bB + (h - bB) * t

                // Acoustic grid transverse line & glowing white rectangular fluorescent fixture
                drawLine(Color(0xFFD5D1C8), Offset(sL, sT), Offset(sR, sT), strokeWidth = 1.2f)
                val lightW = (sR - sL) * 0.36f
                drawRect(Color.White, Offset((sL + sR - lightW) * 0.5f, sT + 3f), Size(lightW, 8f + 7f * t))

                if (doors.isNotEmpty() && i <= doors.size) {
                    val doorCode = doors[i - 1]
                    val isTarget = doorCode == activeHall.rawNumber || doorCode == activeHall.code
                    val nextT = (rawT + 0.14f).coerceAtMost(0.99f).let { it * it }
                    val dRN = bR + (w - bR) * nextT
                    val dBN = bB + (h - bB) * nextT
                    val dTop = sT + (sB - sT) * 0.22f
                    val dTopN = bT * (1f - nextT) + (dBN - bT * (1f - nextT)) * 0.22f

                    // Extruded outer recessed door jam shadow + door leaf
                    val framePath = Path().apply {
                        moveTo(sR - 4f, dTop - 4f); lineTo(dRN + 4f, dTopN - 4f); lineTo(dRN + 4f, dBN); lineTo(sR - 4f, sB); close()
                    }
                    drawPath(framePath, Color(0xFF525D6A))

                    val doorPath = Path().apply {
                        moveTo(sR, dTop); lineTo(dRN, dTopN); lineTo(dRN, dBN); lineTo(sR, sB); close()
                    }
                    drawPath(doorPath, if (isTarget) NeonEmerald.copy(alpha = 0.88f) else doorGrey)
                    drawPath(doorPath, Color(0xFF334155), style = Stroke(width = 2.5f))

                    // Small glass vision window + silver handle in door
                    val winX = (sR + dRN) * 0.5f
                    val winY = (dTop + dTopN) * 0.5f + (sB - dTop) * 0.26f
                    drawRect(glassBlue, Offset(winX - 10f * t, winY), Size(20f * t, 22f * t))
                    drawLine(Color(0xFFE2E8F0), Offset(sR + (dRN - sR) * 0.22f, (dTop + sB) * 0.55f), Offset(sR + (dRN - sR) * 0.22f, (dTop + sB) * 0.65f), strokeWidth = 3f)

                    // Legible Room Number Plaque above door
                    val px = (sR + dRN) * 0.5f
                    val py = (dTop + dTopN) * 0.5f - 8f
                    drawContext.canvas.nativeCanvas.apply {
                        doorLabelPaint.color = if (isTarget) NeonEmerald.toArgb() else android.graphics.Color.BLACK
                        doorLabelPaint.textSize = (14f + 14f * t)
                        drawText(doorCode, px, py, doorLabelPaint)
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
    val bB = vpY + h * 0.10f
    // Keep glowing path centered straight down the hallway (x = vpX) until arrival
    val targetX = vpX
    val carpet = Path().apply {
        moveTo(w * 0.34f, h)
        lineTo(w * 0.66f, h)
        lineTo(targetX + 22f, bB)
        lineTo(targetX - 22f, bB)
        close()
    }
    val glowColor = if (step.stage == StepStage.ARRIVAL) NeonEmerald else NeonCyan
    drawPath(
        path = carpet,
        brush = Brush.verticalGradient(
            colors = listOf(glowColor.copy(alpha = 0.14f), glowColor.copy(alpha = 0.48f * laserGlow)),
            startY = bB,
            endY = h
        )
    )
    drawLine(glowColor.copy(alpha = 0.95f), Offset(w * 0.34f, h), Offset(targetX - 22f, bB), strokeWidth = 4f)
    drawLine(glowColor.copy(alpha = 0.95f), Offset(w * 0.66f, h), Offset(targetX + 22f, bB), strokeWidth = 4f)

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
            color = glowColor.copy(alpha = (0.25f + 0.75f * t) * laserGlow),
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
                    // Safe fallback if device has no back camera
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        }
    )
}
