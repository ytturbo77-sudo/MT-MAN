package com.example.core.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import com.example.core.common.DiagnosticStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.sqrt

data class TrackedSensorType(
    val type: Int,
    val label: String,
    val unit: String,
    val calibrationTip: String
)

data class SensorInfoModel(
    val type: Int,
    val typeLabel: String,
    val unit: String,
    val isAvailable: Boolean,
    val name: String,
    val vendor: String,
    val resolution: Float,
    val maxRange: Float,
    val minDelayUs: Int,
    val powerMa: Float,
    val status: DiagnosticStatus,
    val calibrationTip: String
)

data class LiveSensorReading(
    val type: Int,
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val magnitude: Float = 0f,
    val sampleRateHz: Float = 0f,
    val noiseStdDev: Float = 0f,
    val accuracy: Int = SensorManager.SENSOR_STATUS_UNRELIABLE,
    val timestampMs: Long = System.currentTimeMillis()
)

class SensorEngine(context: Context) {

    private val sensorManager = context.getSystemService(SensorManager::class.java)

    val trackedTypes = listOf(
        TrackedSensorType(
            Sensor.TYPE_GYROSCOPE,
            "Gyroscope",
            "rad/s",
            "Place the device flat on a stable surface for 5 seconds to check resting drift. If drift exceeds 0.05 rad/s, perform a figure-8 calibration or check OEM sensor settings."
        ),
        TrackedSensorType(
            Sensor.TYPE_ACCELEROMETER,
            "Accelerometer",
            "m/s²",
            "Resting magnitude should read near 9.81 m/s² (Earth gravity). Keep flat and still during verification."
        ),
        TrackedSensorType(
            Sensor.TYPE_MAGNETIC_FIELD,
            "Magnetometer",
            "µT",
            "Move the phone in a slow figure-8 pattern away from magnetic cases or chargers."
        ),
        TrackedSensorType(
            Sensor.TYPE_GRAVITY,
            "Gravity",
            "m/s²",
            "Derived from accelerometer + gyroscope fusion when available."
        ),
        TrackedSensorType(
            Sensor.TYPE_LINEAR_ACCELERATION,
            "Linear Acceleration",
            "m/s²",
            "Measures acceleration excluding gravity. Should stay near 0.0 m/s² when resting."
        ),
        TrackedSensorType(
            Sensor.TYPE_ROTATION_VECTOR,
            "Rotation Vector",
            "quat",
            "Composite orientation vector used by AR and smooth camera tracking."
        )
    )

    fun hasHardwareGyroscope(): Boolean =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null

    fun inspectAllSensors(): List<SensorInfoModel> {
        val sm = sensorManager
        return trackedTypes.map { tracked ->
            val sensor = sm?.getDefaultSensor(tracked.type)
            if (sensor != null) {
                SensorInfoModel(
                    type = tracked.type,
                    typeLabel = tracked.label,
                    unit = tracked.unit,
                    isAvailable = true,
                    name = sensor.name ?: tracked.label,
                    vendor = sensor.vendor ?: "Unknown",
                    resolution = sensor.resolution,
                    maxRange = sensor.maximumRange,
                    minDelayUs = sensor.minDelay,
                    powerMa = sensor.power,
                    status = DiagnosticStatus.EXCELLENT,
                    calibrationTip = tracked.calibrationTip
                )
            } else {
                SensorInfoModel(
                    type = tracked.type,
                    typeLabel = tracked.label,
                    unit = tracked.unit,
                    isAvailable = false,
                    name = "Not present on hardware",
                    vendor = "—",
                    resolution = 0f,
                    maxRange = 0f,
                    minDelayUs = 0,
                    powerMa = 0f,
                    status = DiagnosticStatus.NOT_AVAILABLE,
                    calibrationTip = if (tracked.type == Sensor.TYPE_GYROSCOPE) {
                        "This device lacks a physical gyroscope. Software cannot create a real hardware gyroscope or inject simulated motion into third-party games."
                    } else {
                        "Sensor not exposed by this device's hardware HAL."
                    }
                )
            }
        }
    }

    fun observeSensor(sensorType: Int, samplingPeriodUs: Int = SensorManager.SENSOR_DELAY_GAME): Flow<LiveSensorReading> =
        callbackFlow {
            val sm = sensorManager
            val sensor = sm?.getDefaultSensor(sensorType)
            if (sm == null || sensor == null) {
                close()
                return@callbackFlow
            }

            var lastEmitNs = 0L
            var sampleCount = 0
            var windowStartNs = SystemClock.elapsedRealtimeNanos()
            val recentMags = ArrayDeque<Float>(25)

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val nowNs = SystemClock.elapsedRealtimeNanos()
                    sampleCount++
                    val x = event.values.getOrNull(0) ?: 0f
                    val y = event.values.getOrNull(1) ?: 0f
                    val z = event.values.getOrNull(2) ?: 0f
                    val mag = sqrt(x * x + y * y + z * z)
                    if (recentMags.size >= 25) recentMags.removeFirst()
                    recentMags.addLast(mag)

                    // Throttle UI emissions to ~20 Hz to protect battery and avoid recomposition storms
                    if (nowNs - lastEmitNs >= 50_000_000L) {
                        val elapsedSec = ((nowNs - windowStartNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                        val hz = (sampleCount / elapsedSec).toFloat()
                        val mean = if (recentMags.isNotEmpty()) recentMags.average().toFloat() else 0f
                        val variance = if (recentMags.size > 1) {
                            recentMags.map { (it - mean) * (it - mean) }.average().toFloat()
                        } else 0f
                        val stdDev = sqrt(variance)

                        trySend(
                            LiveSensorReading(
                                type = sensorType,
                                x = x,
                                y = y,
                                z = z,
                                magnitude = mag,
                                sampleRateHz = hz,
                                noiseStdDev = stdDev,
                                accuracy = event.accuracy,
                                timestampMs = System.currentTimeMillis()
                            )
                        )
                        lastEmitNs = nowNs
                        if (elapsedSec > 2.0) {
                            sampleCount = 0
                            windowStartNs = nowNs
                        }
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                    // Reflected on subsequent SensorEvent callbacks
                }
            }

            sm.registerListener(listener, sensor, samplingPeriodUs)
            awaitClose { sm.unregisterListener(listener) }
        }
}
