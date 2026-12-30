package com.example.feature.performance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.DiagnosticStatus
import com.example.core.common.formatBytesMb
import com.example.core.performance.PerformanceSnapshot
import com.example.ui.components.HonestyNoticeBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.components.TelemetryLineChart
import com.example.ui.components.color
import com.example.ui.theme.MonoFontFamily

@Composable
fun PerformanceScreen(
    current: PerformanceSnapshot,
    history: List<PerformanceSnapshot>,
    contentPadding: PaddingValues
) {
    val ramSeries = history.map { it.usedRamPercent }
    val tempSeries = history.mapNotNull { it.batteryTempCelsius }
    val appFpsSeries = history.map { it.appRenderFps }.filter { it > 0f }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("Performance Monitor", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Real-time RAM, thermal state, battery, display modes, and frame pacing",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // FPS Honesty Breakdown Card
        item {
            TacticalCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Frame Rate Sources", style = MaterialTheme.typography.titleMedium)
                        StatusPill(status = DiagnosticStatus.NOT_AVAILABLE)
                    }
                    FpsRow("Display Refresh Rate", "${current.currentRefreshRateHz.toInt()} Hz", "Panel scan rate (not FPS)")
                    FpsRow(
                        "MT MAN Own Render FPS",
                        if (current.appRenderFps > 0f) String.format(java.util.Locale.US, "%.1f FPS", current.appRenderFps) else "Sampling...",
                        "Measured via Choreographer"
                    )
                    FpsRow("3rd-Party Game FPS", "N/A", "Blocked on standard Android")
                    HonestyNoticeBanner(
                        text = stringResource(R.string.game_fps_unavailable_reason),
                        accent = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        // RAM Pressure Card + History Graph
        item {
            TacticalCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Memory Pressure (RAM)", style = MaterialTheme.typography.titleMedium)
                        StatusPill(status = current.ramStatus)
                    }
                    Text(
                        text = "${formatBytesMb(current.availableRamBytes)} free / ${formatBytesMb(current.totalRamBytes)} total (${String.format(java.util.Locale.US, "%.1f%%", current.usedRamPercent)} used)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    LinearProgressIndicator(
                        progress = { (current.usedRamPercent / 100f).coerceIn(0f, 1f) },
                        color = current.ramStatus.color(),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                    )
                    Text(
                        text = current.ramExplanation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TelemetryLineChart(
                        values = ramSeries,
                        lineColor = current.ramStatus.color(),
                        unitLabel = "%",
                        minValueOverride = 0f,
                        maxValueOverride = 100f
                    )
                }
            }
        }

        // Thermal & Battery Card + Graph
        item {
            TacticalCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Thermal & Battery", style = MaterialTheme.typography.titleMedium)
                        StatusPill(status = current.tempStatus)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        MiniStat("Temp", current.batteryTempCelsius?.let { String.format(java.util.Locale.US, "%.1f°C", it) } ?: "N/A")
                        MiniStat("Thermal API", current.thermalStatusLabel)
                        MiniStat("Voltage", current.batteryVoltageMv?.let { "$it mV" } ?: "N/A")
                        MiniStat("Health", current.batteryHealthLabel)
                    }
                    Text(
                        text = current.tempExplanation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TelemetryLineChart(
                        values = tempSeries,
                        lineColor = current.tempStatus.color(),
                        unitLabel = "°C"
                    )
                }
            }
        }

        // MT MAN Render FPS Graph
        item {
            TacticalCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("MT MAN UI Frame Timing", style = MaterialTheme.typography.titleMedium)
                    TelemetryLineChart(
                        values = appFpsSeries,
                        lineColor = MaterialTheme.colorScheme.primary,
                        unitLabel = "FPS",
                        minValueOverride = 0f,
                        maxValueOverride = current.maxSupportedRefreshRateHz.coerceAtLeast(60f)
                    )
                }
            }
        }

        // Supported Display Modes
        item {
            SectionHeader(title = "Supported Display Modes")
        }
        item {
            TacticalCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (current.supportedModes.isEmpty()) {
                        Text("No display modes exposed by DisplayManager.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        current.supportedModes.forEach { mode ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${mode.widthPx} × ${mode.heightPx} px",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    String.format(java.util.Locale.US, "%.0f Hz", mode.refreshRateHz),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                    color = if (kotlin.math.abs(mode.refreshRateHz - current.currentRefreshRateHz) < 1f) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Note: Ordinary Android apps cannot query per-core CPU utilization (/proc/stat is blocked on Android 8+).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun FpsRow(label: String, value: String, note: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            value,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}
