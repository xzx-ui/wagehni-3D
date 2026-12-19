package com.example.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class CompassTelemetry(
    val azimuthDegrees: Float = 0f,
    val cardinalArabic: String = "شمال",
    val cardinalCode: String = "N",
    val isHardwareSensorActive: Boolean = false,
    val magneticFieldStrengthUt: Float = 45.2f,
    val sensorSourceLabel: String = "Simulation"
)

class TacticalCompassManager(
    context: Context,
    private val onStepDisplacementMeters: ((Float, Float) -> Unit)? = null
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    // Preferred fused indoor-resilient rotation vector sensors -> legacy accel+mag fallback
    private val rotationVector: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val gameRotationVector: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
    private val accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magnetometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    private val stepDetector: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)

    private var lastAccelStepMs = 0L
    private var gravityMagEma = SensorManager.GRAVITY_EARTH

    private val gravity = FloatArray(3)
    private val geomagnetic = FloatArray(3)
    private var hasGravity = false
    private var hasGeomagnetic = false

    private val rawRotMat = FloatArray(9)
    private val remappedRotMat = FloatArray(9)
    private val orientation = FloatArray(3)

    // Circular low-pass smoothing prevents 359° -> 0° wrap-around spikes
    private var smoothedSin = 0f
    private var smoothedCos = 1f
    private val smoothingAlpha = 0.16f

    private var manualOverrideActive = false
    private var currentAzimuthDeg = 18f

    private val activeSource: String = when {
        rotationVector != null -> "TYPE_ROTATION_VECTOR"
        gameRotationVector != null -> "TYPE_GAME_ROTATION_VECTOR"
        accelerometer != null && magnetometer != null -> "ACCEL+MAG"
        else -> "SIMULATION"
    }

    private val _telemetry = MutableStateFlow(
        CompassTelemetry(
            azimuthDegrees = 18f,
            cardinalArabic = getCardinalArabic(18f),
            cardinalCode = getCardinalCode(18f),
            isHardwareSensorActive = activeSource != "SIMULATION",
            sensorSourceLabel = activeSource
        )
    )
    val telemetry: StateFlow<CompassTelemetry> = _telemetry.asStateFlow()

    fun startListening() {
        val rv = rotationVector
        val grv = gameRotationVector
        when {
            rv != null -> sensorManager?.registerListener(this, rv, SensorManager.SENSOR_DELAY_UI)
            grv != null -> sensorManager?.registerListener(this, grv, SensorManager.SENSOR_DELAY_UI)
            accelerometer != null && magnetometer != null -> {
                sensorManager?.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
                sensorManager?.registerListener(this, magnetometer, SensorManager.SENSOR_DELAY_UI)
            }
        }
        // Always register accel for dynamic linear-acceleration step fallback if hardware step detector absent
        if (stepDetector == null && accelerometer != null && (rv != null || grv != null)) {
            sensorManager?.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
        }
        registerStepDetector()
    }

    fun registerStepDetector() {
        stepDetector?.let {
            sensorManager?.unregisterListener(this, it)
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    fun stopListening() {
        sensorManager?.unregisterListener(this)
    }

    fun setSimulatedAzimuth(degrees: Float) {
        manualOverrideActive = true
        val normalized = ((degrees % 360f) + 360f) % 360f
        currentAzimuthDeg = normalized
        _telemetry.value = _telemetry.value.copy(
            azimuthDegrees = normalized,
            cardinalArabic = getCardinalArabic(normalized),
            cardinalCode = getCardinalCode(normalized)
        )
    }

    fun resumeHardwareSensor() {
        manualOverrideActive = false
    }

    private fun publishRotationMatrix(rotMat: FloatArray, magUt: Float) {
        // Remap coordinate system for vertical portrait handheld orientation (screen facing user)
        val usePortraitRemap = abs(rotMat[7]) < 0.78f // device held upright/angled forward
        val ok = if (usePortraitRemap) {
            SensorManager.remapCoordinateSystem(
                rotMat,
                SensorManager.AXIS_X,
                SensorManager.AXIS_Z,
                remappedRotMat
            )
        } else {
            System.arraycopy(rotMat, 0, remappedRotMat, 0, 9)
            true
        }
        if (!ok) return

        SensorManager.getOrientation(remappedRotMat, orientation)
        val rawRad = orientation[0]
        smoothedSin += smoothingAlpha * (sin(rawRad) - smoothedSin)
        smoothedCos += smoothingAlpha * (cos(rawRad) - smoothedCos)
        val deg = ((Math.toDegrees(atan2(smoothedSin, smoothedCos).toDouble()).toFloat() + 360f) % 360f)
        currentAzimuthDeg = deg

        _telemetry.value = CompassTelemetry(
            azimuthDegrees = deg,
            cardinalArabic = getCardinalArabic(deg),
            cardinalCode = getCardinalCode(deg),
            isHardwareSensorActive = true,
            magneticFieldStrengthUt = (magUt * 10f).roundToInt() / 10f,
            sensorSourceLabel = activeSource
        )
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return

        when (event.sensor.type) {
            Sensor.TYPE_STEP_DETECTOR -> {
                onStepDisplacementMeters?.invoke(0.72f, currentAzimuthDeg)
                return
            }

            Sensor.TYPE_ROTATION_VECTOR, Sensor.TYPE_GAME_ROTATION_VECTOR -> {
                if (manualOverrideActive) return
                SensorManager.getRotationMatrixFromVector(rawRotMat, event.values)
                publishRotationMatrix(rawRotMat, _telemetry.value.magneticFieldStrengthUt)
                return
            }

            Sensor.TYPE_ACCELEROMETER -> {
                System.arraycopy(event.values, 0, gravity, 0, 3)
                hasGravity = true
                // High-pass linear acceleration step fallback (gravity removed via EMA)
                if (stepDetector == null) {
                    val mag = sqrt(
                        event.values[0] * event.values[0] +
                            event.values[1] * event.values[1] +
                            event.values[2] * event.values[2]
                    )
                    gravityMagEma = gravityMagEma * 0.88f + mag * 0.12f
                    val linearPeak = mag - gravityMagEma
                    val now = System.currentTimeMillis()
                    if (linearPeak > 2.25f && now - lastAccelStepMs > 460L) {
                        lastAccelStepMs = now
                        onStepDisplacementMeters?.invoke(0.72f, currentAzimuthDeg)
                    }
                }
            }

            Sensor.TYPE_MAGNETIC_FIELD -> {
                System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                hasGeomagnetic = true
            }
        }

        if (manualOverrideActive || rotationVector != null || gameRotationVector != null) return

        if (hasGravity && hasGeomagnetic) {
            val success = SensorManager.getRotationMatrix(rawRotMat, null, gravity, geomagnetic)
            if (success) {
                val magStrength = sqrt(
                    geomagnetic[0] * geomagnetic[0] +
                        geomagnetic[1] * geomagnetic[1] +
                        geomagnetic[2] * geomagnetic[2]
                )
                publishRotationMatrix(rawRotMat, magStrength)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        fun getCardinalArabic(degrees: Float): String {
            val d = ((degrees % 360f) + 360f) % 360f
            return when {
                d >= 337.5f || d < 22.5f -> "شمال"
                d < 67.5f -> "شمال شرق"
                d < 112.5f -> "شرق"
                d < 157.5f -> "جنوب شرق"
                d < 202.5f -> "جنوب"
                d < 247.5f -> "جنوب غرب"
                d < 292.5f -> "غرب"
                else -> "شمال غرب"
            }
        }

        fun getCardinalCode(degrees: Float): String {
            val d = ((degrees % 360f) + 360f) % 360f
            return when {
                d >= 337.5f || d < 22.5f -> "N"
                d < 67.5f -> "NE"
                d < 112.5f -> "E"
                d < 157.5f -> "SE"
                d < 202.5f -> "S"
                d < 247.5f -> "SW"
                d < 292.5f -> "W"
                else -> "NW"
            }
        }
    }
}
