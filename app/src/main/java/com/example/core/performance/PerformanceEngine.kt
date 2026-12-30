package com.example.core.performance

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import com.example.core.common.DiagnosticStatus
import com.example.core.common.DiagnosticThresholds
import java.io.File

data class DisplayModeInfo(
    val widthPx: Int,
    val heightPx: Int,
    val refreshRateHz: Float
)

data class PerformanceSnapshot(
    val timestampMs: Long = System.currentTimeMillis(),
    val availableRamBytes: Long = 0L,
    val totalRamBytes: Long = 0L,
    val usedRamPercent: Float = 0f,
    val lowMemoryFlag: Boolean = false,
    val cpuCores: Int = Runtime.getRuntime().availableProcessors(),
    val cpuHardware: String = "Unavailable",
    val cpuAbi: String = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown",
    val batteryPercent: Int? = null,
    val batteryTempCelsius: Float? = null,
    val batteryVoltageMv: Int? = null,
    val batteryHealthLabel: String = "Unknown",
    val isCharging: Boolean = false,
    val isPowerSaveMode: Boolean = false,
    val thermalStatusCode: Int = -1,
    val thermalStatusLabel: String = "Not Available",
    val currentRefreshRateHz: Float = 0f,
    val maxSupportedRefreshRateHz: Float = 0f,
    val supportedModes: List<DisplayModeInfo> = emptyList(),
    val appRenderFps: Float = 0f,
    val thirdPartyGameFps: Float? = null,
    val tempStatus: DiagnosticStatus = DiagnosticStatus.NOT_AVAILABLE,
    val tempExplanation: String = "",
    val ramStatus: DiagnosticStatus = DiagnosticStatus.NOT_AVAILABLE,
    val ramExplanation: String = "",
    val batteryStatus: DiagnosticStatus = DiagnosticStatus.NOT_AVAILABLE,
    val batteryExplanation: String = ""
)

data class DeviceHardwareInfo(
    val manufacturer: String,
    val brand: String,
    val model: String,
    val device: String,
    val product: String,
    val board: String,
    val hardware: String,
    val androidVersion: String,
    val sdkInt: Int,
    val securityPatch: String,
    val abis: List<String>,
    val cpuCores: Int,
    val cpuDescription: String,
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val totalStorageBytes: Long,
    val freeStorageBytes: Long,
    val resolutionText: String,
    val densityDpi: Int,
    val currentRefreshRateHz: Float,
    val maxRefreshRateHz: Float,
    val supportedModes: List<DisplayModeInfo>,
    val openglEsVersion: String,
    val thermalApiSupported: Boolean,
    val isHonorDevice: Boolean,
    val honorCompatibilityNote: String
)

class PerformanceEngine(private val context: Context) {

    private val activityManager = context.getSystemService(ActivityManager::class.java)
    private val powerManager = context.getSystemService(PowerManager::class.java)
    private val displayManager = context.getSystemService(DisplayManager::class.java)

    fun captureSnapshot(measuredAppFps: Float = 0f): PerformanceSnapshot {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val totalRam = memInfo.totalMem.coerceAtLeast(0L)
        val availRam = memInfo.availMem.coerceAtLeast(0L)
        val usedPct = if (totalRam > 0L) ((totalRam - availRam).toFloat() / totalRam.toFloat()) * 100f else 0f

        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()

        val batteryPct = batteryIntent?.let {
            val level = it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = it.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level >= 0 && scale > 0) ((level * 100f) / scale.toFloat()).toInt() else null
        }

        val batteryTemp = batteryIntent?.let {
            val tenths = it.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            if (tenths != Int.MIN_VALUE && tenths > -500) tenths / 10f else null
        }

        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)?.takeIf { it > 0 }
        val statusInt = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = statusInt == BatteryManager.BATTERY_STATUS_CHARGING ||
            statusInt == BatteryManager.BATTERY_STATUS_FULL

        val healthInt = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1) ?: -1
        val healthLabel = when (healthInt) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Unknown"
        }

        val isPowerSave = powerManager?.isPowerSaveMode ?: false
        val thermalCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { powerManager?.currentThermalStatus ?: -1 }.getOrDefault(-1)
        } else {
            -1
        }
        val thermalLabel = thermalCodeToLabel(thermalCode)

        val defaultDisplay = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        val currentHz = defaultDisplay?.refreshRate ?: 0f
        val modes = defaultDisplay?.supportedModes?.map {
            DisplayModeInfo(it.physicalWidth, it.physicalHeight, it.refreshRate)
        }?.distinctBy { "${it.widthPx}x${it.heightPx}@${it.refreshRateHz.toInt()}" }
            ?.sortedByDescending { it.refreshRateHz }
            ?: emptyList()
        val maxHz = modes.maxOfOrNull { it.refreshRateHz } ?: currentHz

        val (tempStatus, tempReason) = DiagnosticThresholds.evaluateTemperature(batteryTemp)
        val (ramStatus, ramReason) = DiagnosticThresholds.evaluateRamRatio(availRam, totalRam)
        val (batStatus, batReason) = DiagnosticThresholds.evaluateBatteryLevel(batteryPct, isPowerSave)

        return PerformanceSnapshot(
            timestampMs = System.currentTimeMillis(),
            availableRamBytes = availRam,
            totalRamBytes = totalRam,
            usedRamPercent = usedPct,
            lowMemoryFlag = memInfo.lowMemory,
            cpuCores = Runtime.getRuntime().availableProcessors(),
            cpuHardware = readCpuHardware(),
            cpuAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown",
            batteryPercent = batteryPct,
            batteryTempCelsius = batteryTemp,
            batteryVoltageMv = voltageMv,
            batteryHealthLabel = healthLabel,
            isCharging = isCharging,
            isPowerSaveMode = isPowerSave,
            thermalStatusCode = thermalCode,
            thermalStatusLabel = thermalLabel,
            currentRefreshRateHz = currentHz,
            maxSupportedRefreshRateHz = maxHz,
            supportedModes = modes,
            appRenderFps = measuredAppFps,
            thirdPartyGameFps = null, // Never fabricated; public Android APIs restrict reading external game buffers.
            tempStatus = tempStatus,
            tempExplanation = tempReason,
            ramStatus = ramStatus,
            ramExplanation = ramReason,
            batteryStatus = batStatus,
            batteryExplanation = batReason
        )
    }

    fun getDeviceHardwareInfo(): DeviceHardwareInfo {
        val snap = captureSnapshot()
        val statFs = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val totalStorage = statFs?.totalBytes ?: 0L
        val freeStorage = statFs?.availableBytes ?: 0L

        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        display?.getRealMetrics(metrics)
        val width = if (metrics.widthPixels > 0) metrics.widthPixels else snap.supportedModes.firstOrNull()?.widthPx ?: 0
        val height = if (metrics.heightPixels > 0) metrics.heightPixels else snap.supportedModes.firstOrNull()?.heightPx ?: 0
        val resText = if (width > 0 && height > 0) "$width × $height px" else "Unavailable"

        val configInfo = activityManager?.deviceConfigurationInfo
        val glVersion = configInfo?.glEsVersion ?: "Unavailable"

        val mfr = Build.MANUFACTURER ?: "Unknown"
        val model = Build.MODEL ?: "Unknown"
        val isHonor = mfr.contains("HONOR", ignoreCase = true) ||
            (Build.BRAND ?: "").contains("HONOR", ignoreCase = true)

        val honorNote = when {
            model.contains("X9b", ignoreCase = true) || model.contains("ALI-NX", ignoreCase = true) ->
                "HONOR X9b profile detected: typically supports 120 Hz AMOLED and hardware gyroscope. MagicOS may restrict background HUD overlays unless protected in App Launch settings."
            model.contains("X6c", ignoreCase = true) ->
                "HONOR X6c profile detected: budget hardware class. Verify physical gyroscope availability in the Sensor Lab; MagicOS battery management may throttle background monitoring."
            isHonor ->
                "HONOR device detected (MagicOS). Exact thermal, refresh-rate, and sensor APIs vary by model (e.g., X9b vs X6c). Enable manual launch in Settings → Apps → App Launch to keep the HUD alive."
            else ->
                "Standard Android device compatibility. HONOR MagicOS-specific guidance applies only to HONOR models (X9b, X6c, etc.)."
        }

        return DeviceHardwareInfo(
            manufacturer = mfr,
            brand = Build.BRAND ?: "Unknown",
            model = model,
            device = Build.DEVICE ?: "Unknown",
            product = Build.PRODUCT ?: "Unknown",
            board = Build.BOARD ?: "Unknown",
            hardware = Build.HARDWARE ?: "Unknown",
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            sdkInt = Build.VERSION.SDK_INT,
            securityPatch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Build.VERSION.SECURITY_PATCH
            } else "N/A",
            abis = Build.SUPPORTED_ABIS.toList(),
            cpuCores = Runtime.getRuntime().availableProcessors(),
            cpuDescription = readCpuHardware(),
            totalRamBytes = snap.totalRamBytes,
            availableRamBytes = snap.availableRamBytes,
            totalStorageBytes = totalStorage,
            freeStorageBytes = freeStorage,
            resolutionText = resText,
            densityDpi = metrics.densityDpi,
            currentRefreshRateHz = snap.currentRefreshRateHz,
            maxRefreshRateHz = snap.maxSupportedRefreshRateHz,
            supportedModes = snap.supportedModes,
            openglEsVersion = glVersion,
            thermalApiSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
            isHonorDevice = isHonor,
            honorCompatibilityNote = honorNote
        )
    }

    private fun readCpuHardware(): String {
        val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.takeIf { !it.isNullOrBlank() && it != Build.UNKNOWN }
        } else null
        if (socModel != null) return socModel

        return runCatching {
            val file = File("/proc/cpuinfo")
            if (file.canRead()) {
                val lines = file.readLines().take(60)
                val hw = lines.firstOrNull { it.startsWith("Hardware", ignoreCase = true) }
                    ?.substringAfter(':')?.trim()
                val modelName = lines.firstOrNull { it.startsWith("model name", ignoreCase = true) }
                    ?.substringAfter(':')?.trim()
                hw?.takeIf { it.isNotEmpty() }
                    ?: modelName?.takeIf { it.isNotEmpty() }
                    ?: Build.HARDWARE
            } else {
                Build.HARDWARE
            }
        }.getOrElse { Build.HARDWARE ?: "Unavailable" }
    }

    private fun thermalCodeToLabel(code: Int): String = when (code) {
        PowerManager.THERMAL_STATUS_NONE -> "None (Cool)"
        PowerManager.THERMAL_STATUS_LIGHT -> "Light"
        PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
        PowerManager.THERMAL_STATUS_SEVERE -> "Severe (Throttling)"
        PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
        PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown"
        else -> if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            "API 29+ Required"
        } else {
            "Not Available"
        }
    }

    companion object {
        fun getDisplayRotation(context: Context): Int {
            val dm = context.getSystemService(DisplayManager::class.java)
            return dm?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: android.view.Surface.ROTATION_0
        }
    }
}
