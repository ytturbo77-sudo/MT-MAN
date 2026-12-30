package com.example.core.common

/**
 * Standardized diagnostic status classification with documented, evidence-based thresholds.
 */
enum class DiagnosticStatus(val label: String, val priority: Int) {
    EXCELLENT("Excellent", 0),
    GOOD("Good", 1),
    WARNING("Warning", 2),
    CRITICAL("Critical", 3),
    NOT_AVAILABLE("Not Available", 4)
}

/**
 * Documented threshold rules used across MT MAN so classifications are transparent,
 * reproducible, and never arbitrary.
 */
object DiagnosticThresholds {
    // Battery Temperature (°C) — Li-Ion gaming thermal safety envelope
    const val TEMP_EXCELLENT_MAX = 36.0f
    const val TEMP_GOOD_MAX = 40.0f
    const val TEMP_WARNING_MAX = 44.0f
    // > 44.0°C -> CRITICAL (thermal throttling & battery degradation risk)

    // Available RAM Ratio (availableBytes / totalBytes)
    const val RAM_FREE_EXCELLENT_MIN = 0.40f
    const val RAM_FREE_GOOD_MIN = 0.25f
    const val RAM_FREE_WARNING_MIN = 0.15f
    // < 15% free -> CRITICAL (LMK eviction / stutter risk)

    // Network Latency / Ping (ms) — against selected diagnostic endpoint
    const val PING_EXCELLENT_MAX = 35.0
    const val PING_GOOD_MAX = 70.0
    const val PING_WARNING_MAX = 120.0
    // > 120ms -> CRITICAL

    // Network Jitter (ms) — mean consecutive RTT variation
    const val JITTER_EXCELLENT_MAX = 5.0
    const val JITTER_GOOD_MAX = 15.0
    const val JITTER_WARNING_MAX = 30.0
    // > 30ms -> CRITICAL

    // Packet Loss (%)
    const val LOSS_EXCELLENT_MAX = 0.0
    const val LOSS_GOOD_MAX = 1.0
    const val LOSS_WARNING_MAX = 5.0
    // > 5% -> CRITICAL

    // Battery Level (%)
    const val BATTERY_EXCELLENT_MIN = 50
    const val BATTERY_GOOD_MIN = 25
    const val BATTERY_WARNING_MIN = 15
    // < 15% -> CRITICAL (power throttling likely)

    fun evaluateTemperature(tempCelsius: Float?): Pair<DiagnosticStatus, String> {
        if (tempCelsius == null || tempCelsius <= 0f) {
            return DiagnosticStatus.NOT_AVAILABLE to "Battery temperature sensor did not return a valid reading."
        }
        return when {
            tempCelsius <= TEMP_EXCELLENT_MAX -> DiagnosticStatus.EXCELLENT to "Cool thermal envelope (≤ 36°C). Sustained peak clocks are safe."
            tempCelsius <= TEMP_GOOD_MAX -> DiagnosticStatus.GOOD to "Normal gaming temperature (36–40°C). Minimal throttling expected."
            tempCelsius <= TEMP_WARNING_MAX -> DiagnosticStatus.WARNING to "Warm (40–44°C). OEM thermal governors may begin reducing CPU/GPU clocks."
            else -> DiagnosticStatus.CRITICAL to "Hot (> 44°C). High risk of frame drops, dimming, and thermal throttling. Pause charging or cool device."
        }
    }

    fun evaluateRamRatio(availableBytes: Long, totalBytes: Long): Pair<DiagnosticStatus, String> {
        if (totalBytes <= 0L) {
            return DiagnosticStatus.NOT_AVAILABLE to "Unable to query total device memory."
        }
        val ratio = availableBytes.toFloat() / totalBytes.toFloat()
        val pct = (ratio * 100f).toInt()
        return when {
            ratio >= RAM_FREE_EXCELLENT_MIN -> DiagnosticStatus.EXCELLENT to "$pct% free memory (≥ 40%). Plenty of headroom for large game textures."
            ratio >= RAM_FREE_GOOD_MIN -> DiagnosticStatus.GOOD to "$pct% free memory (25–40%). Normal headroom."
            ratio >= RAM_FREE_WARNING_MIN -> DiagnosticStatus.WARNING to "$pct% free memory (15–25%). Background apps may cause occasional hitches."
            else -> DiagnosticStatus.CRITICAL to "$pct% free memory (< 15%). Android Low Memory Killer may evict processes and cause stutter."
        }
    }

    fun evaluatePing(latencyMs: Double?): Pair<DiagnosticStatus, String> {
        if (latencyMs == null || latencyMs < 0) {
            return DiagnosticStatus.NOT_AVAILABLE to "No valid latency sample recorded yet."
        }
        return when {
            latencyMs <= PING_EXCELLENT_MAX -> DiagnosticStatus.EXCELLENT to "≤ 35 ms RTT to diagnostic endpoint. Crisp responsiveness."
            latencyMs <= PING_GOOD_MAX -> DiagnosticStatus.GOOD to "35–70 ms RTT. Suitable for most competitive titles."
            latencyMs <= PING_WARNING_MAX -> DiagnosticStatus.WARNING to "70–120 ms RTT. Slight action delay possible."
            else -> DiagnosticStatus.CRITICAL to "> 120 ms RTT. High latency; expect rubber-banding or delayed hit registration."
        }
    }

    fun evaluateJitter(jitterMs: Double?): Pair<DiagnosticStatus, String> {
        if (jitterMs == null || jitterMs < 0) {
            return DiagnosticStatus.NOT_AVAILABLE to "At least 2 samples are required to calculate jitter."
        }
        return when {
            jitterMs <= JITTER_EXCELLENT_MAX -> DiagnosticStatus.EXCELLENT to "≤ 5 ms variation. Very stable packet pacing."
            jitterMs <= JITTER_GOOD_MAX -> DiagnosticStatus.GOOD to "5–15 ms variation. Generally smooth."
            jitterMs <= JITTER_WARNING_MAX -> DiagnosticStatus.WARNING to "15–30 ms variation. Micro-stutter or inconsistent hit timing possible."
            else -> DiagnosticStatus.CRITICAL to "> 30 ms variation. Severe network instability."
        }
    }

    fun evaluatePacketLoss(lossPercent: Double?): Pair<DiagnosticStatus, String> {
        if (lossPercent == null || lossPercent < 0) {
            return DiagnosticStatus.NOT_AVAILABLE to "Run a probe to measure packet loss."
        }
        return when {
            lossPercent <= LOSS_EXCELLENT_MAX -> DiagnosticStatus.EXCELLENT to "0% packet loss across diagnostic probes."
            lossPercent <= LOSS_GOOD_MAX -> DiagnosticStatus.GOOD to "Minor packet loss (≤ 1%)."
            lossPercent <= LOSS_WARNING_MAX -> DiagnosticStatus.WARNING to "Noticeable packet loss (1–5%). Input drops may occur."
            else -> DiagnosticStatus.CRITICAL to "Severe packet loss (> 5%). Unstable connection."
        }
    }

    fun evaluateBatteryLevel(level: Int?, isPowerSave: Boolean): Pair<DiagnosticStatus, String> {
        if (level == null || level < 0) {
            return DiagnosticStatus.NOT_AVAILABLE to "Battery percentage unavailable."
        }
        if (isPowerSave) {
            return DiagnosticStatus.WARNING to "Battery Saver is ON ($level%). Android throttles background activity and often limits refresh rate/CPU."
        }
        return when {
            level >= BATTERY_EXCELLENT_MIN -> DiagnosticStatus.EXCELLENT to "Adequate charge ($level%)."
            level >= BATTERY_GOOD_MIN -> DiagnosticStatus.GOOD to "Moderate charge ($level%)."
            level >= BATTERY_WARNING_MIN -> DiagnosticStatus.WARNING to "Low charge ($level%). System may limit peak brightness or performance soon."
            else -> DiagnosticStatus.CRITICAL to "Critical charge ($level%). Aggressive power saving likely."
        }
    }
}

enum class AppThemeMode(val id: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromId(id: String): AppThemeMode = entries.firstOrNull { it.id == id } ?: DARK
    }
}

enum class AppLanguage(val tag: String) {
    SYSTEM("system"),
    ENGLISH("en"),
    ARABIC("ar");

    companion object {
        fun fromTag(tag: String): AppLanguage = entries.firstOrNull { it.tag == tag } ?: SYSTEM
    }
}

enum class HudMode(val id: String) {
    MINI("mini"),
    PRO("pro"),
    FULL("full");

    companion object {
        fun fromId(id: String): HudMode = entries.firstOrNull { it.id == id } ?: PRO
    }
}

fun formatBytesMb(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(java.util.Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(java.util.Locale.US, "%.0f MB", mb)
    }
}

fun formatDuration(millis: Long): String {
    val totalSec = (millis / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", m, s)
    }
}
