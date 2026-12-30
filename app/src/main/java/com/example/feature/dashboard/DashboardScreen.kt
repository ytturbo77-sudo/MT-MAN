package com.example.feature.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.DeviceThermostat
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VideogameAsset
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.DiagnosticStatus
import com.example.core.common.formatBytesMb
import com.example.core.common.formatDuration
import com.example.core.monitoring.ActiveSessionState
import com.example.core.network.NetworkStatsSnapshot
import com.example.core.performance.PerformanceSnapshot
import com.example.ui.components.HonestyNoticeBanner
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.components.color

@Composable
fun DashboardScreen(
    performance: PerformanceSnapshot,
    network: NetworkStatsSnapshot,
    hasGyroscope: Boolean,
    availableSensorCount: Int,
    totalTrackedSensors: Int,
    hudRunning: Boolean,
    activeSession: ActiveSessionState?,
    onToggleHud: () -> Unit,
    onRunQuickProbe: () -> Unit,
    onOpenPerformance: () -> Unit,
    onOpenNetwork: () -> Unit,
    onOpenGyro: () -> Unit,
    onOpenSessions: () -> Unit,
    onOpenOptimization: () -> Unit,
    onOpenShizuku: () -> Unit,
    contentPadding: PaddingValues
) {
    val worstStatus = listOf(
        performance.tempStatus,
        performance.ramStatus,
        performance.batteryStatus,
        network.pingStatus
    ).filter { it != DiagnosticStatus.NOT_AVAILABLE }
        .maxByOrNull { it.priority } ?: DiagnosticStatus.GOOD

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Command Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.mt_man_hero_banner_1798659364981),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .alpha(0.32f)
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Black.copy(0.86f),
                                    Color.Black.copy(0.45f)
                                )
                            )
                        )
                )
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.dashboard_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Text(
                                text = stringResource(R.string.dashboard_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFC9D1D9)
                            )
                        }
                        StatusPill(status = worstStatus)
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onToggleHud,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_hud_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (hudRunning) Color(0xFF2B2F3A) else MaterialTheme.colorScheme.primary
                            ),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(
                                imageVector = if (hudRunning) Icons.Outlined.Stop else Icons.Outlined.Layers,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(if (hudRunning) R.string.action_stop_hud else R.string.action_start_hud),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        OutlinedButton(
                            onClick = onRunQuickProbe,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_probe_button"),
                            border = BorderStroke(1.dp, Color(0xFFC9D1D9).copy(alpha = 0.5f)),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NetworkCheck,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_run_probe),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Active Gaming Session banner
        if (activeSession != null) {
            item {
                TacticalCard(
                    accentBorder = MaterialTheme.colorScheme.primary,
                    onClick = onOpenSessions
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Outlined.VideogameAsset,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "RECORDING • ${activeSession.gameName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Elapsed ${formatDuration(activeSession.elapsedMs)} • Tap to manage",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        StatusPill(status = DiagnosticStatus.EXCELLENT)
                    }
                }
            }
        }

        // Hardware Telemetry Grid
        item {
            SectionHeader(
                title = "Hardware & Thermal",
                subtitle = "Live Android API readings with documented thresholds"
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    title = stringResource(R.string.metric_temp),
                    value = performance.batteryTempCelsius?.let { String.format(java.util.Locale.US, "%.1f°C", it) } ?: "N/A",
                    subtitle = performance.thermalStatusLabel,
                    icon = Icons.Outlined.DeviceThermostat,
                    status = performance.tempStatus,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenPerformance
                )
                MetricTile(
                    title = stringResource(R.string.metric_battery),
                    value = performance.batteryPercent?.let { "$it%" } ?: "N/A",
                    subtitle = when {
                        performance.isPowerSaveMode -> "Power Saver ON"
                        performance.isCharging -> "Charging"
                        else -> "Discharging"
                    },
                    icon = Icons.Outlined.BatteryChargingFull,
                    status = performance.batteryStatus,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenPerformance
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    title = stringResource(R.string.metric_ram),
                    value = formatBytesMb(performance.availableRamBytes),
                    subtitle = "of ${formatBytesMb(performance.totalRamBytes)}",
                    icon = Icons.Outlined.Memory,
                    status = performance.ramStatus,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenPerformance
                )
                MetricTile(
                    title = stringResource(R.string.metric_cpu),
                    value = "${performance.cpuCores} Cores",
                    subtitle = "${performance.cpuHardware} (${performance.cpuAbi})",
                    icon = Icons.Outlined.DeveloperBoard,
                    status = DiagnosticStatus.GOOD,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenPerformance
                )
            }
        }

        // Display & FPS distinction
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    title = stringResource(R.string.metric_refresh_rate),
                    value = if (performance.currentRefreshRateHz > 0f) {
                        "${performance.currentRefreshRateHz.toInt()} Hz"
                    } else "N/A",
                    subtitle = "Max panel: ${performance.maxSupportedRefreshRateHz.toInt()} Hz",
                    icon = Icons.Outlined.Speed,
                    status = if (performance.currentRefreshRateHz >= 90f) DiagnosticStatus.EXCELLENT else DiagnosticStatus.GOOD,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenPerformance
                )
                MetricTile(
                    title = stringResource(R.string.metric_game_fps),
                    value = "N/A",
                    subtitle = "MT MAN UI: ${String.format(java.util.Locale.US, "%.0f", performance.appRenderFps)} FPS",
                    icon = Icons.Outlined.VideogameAsset,
                    status = DiagnosticStatus.NOT_AVAILABLE,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenPerformance
                )
            }
        }

        // Network Diagnostics Summary
        item {
            SectionHeader(
                title = "Network Stability",
                subtitle = "Measured against selected diagnostic endpoint"
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    title = stringResource(R.string.metric_latency),
                    value = network.latestLatencyMs?.let { String.format(java.util.Locale.US, "%.0f ms", it) } ?: "N/A",
                    subtitle = "${network.samplesCount} probe(s)",
                    icon = Icons.Outlined.NetworkCheck,
                    status = network.pingStatus,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenNetwork
                )
                MetricTile(
                    title = stringResource(R.string.metric_jitter),
                    value = network.jitterMs?.let { String.format(java.util.Locale.US, "%.1f ms", it) } ?: "N/A",
                    subtitle = "Loss: ${network.packetLossPercent?.let { String.format(java.util.Locale.US, "%.1f%%", it) } ?: "N/A"}",
                    icon = Icons.Outlined.Wifi,
                    status = network.jitterStatus,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenNetwork
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    title = stringResource(R.string.metric_packet_loss),
                    value = network.packetLossPercent?.let { String.format(java.util.Locale.US, "%.1f%%", it) } ?: "N/A",
                    subtitle = "${network.interruptionsCount} dropped",
                    icon = Icons.Outlined.Wifi,
                    status = network.lossStatus,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenNetwork
                )
                MetricTile(
                    title = stringResource(R.string.metric_connection),
                    value = network.connection.typeLabel,
                    subtitle = network.connection.wifiLinkSpeedMbps?.let { "$it Mbps link" }
                        ?: if (network.connection.isValidated) "Validated" else "Check link",
                    icon = Icons.Outlined.Wifi,
                    status = if (network.connection.isConnected) DiagnosticStatus.EXCELLENT else DiagnosticStatus.CRITICAL,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenNetwork
                )
            }
        }

        // Sensors Summary
        item {
            SectionHeader(title = "Motion & Sensors")
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    title = stringResource(R.string.metric_gyroscope),
                    value = if (hasGyroscope) "Present" else "Missing",
                    subtitle = if (hasGyroscope) "Hardware sensor OK" else "No physical gyro",
                    icon = Icons.Outlined.ScreenRotation,
                    status = if (hasGyroscope) DiagnosticStatus.EXCELLENT else DiagnosticStatus.NOT_AVAILABLE,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenGyro
                )
                MetricTile(
                    title = stringResource(R.string.metric_sensors),
                    value = "$availableSensorCount / $totalTrackedSensors",
                    subtitle = "Tracked gaming sensors",
                    icon = Icons.Outlined.Sensors,
                    status = if (availableSensorCount >= 4) DiagnosticStatus.EXCELLENT else DiagnosticStatus.WARNING,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenGyro
                )
            }
        }

        // Quick Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onOpenSessions,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.PlayArrow, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Sessions", style = MaterialTheme.typography.titleMedium)
                    }
                }
                Surface(
                    onClick = onOpenOptimization,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Build, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Optimize", style = MaterialTheme.typography.titleMedium)
                    }
                }
                Surface(
                    onClick = onOpenShizuku,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.DeveloperBoard, null, tint = MaterialTheme.colorScheme.secondary)
                        Text("Shizuku", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        // Diagnostic Warnings Breakdown
        val explanations = listOfNotNull(
            performance.tempExplanation.takeIf { performance.tempStatus.priority >= DiagnosticStatus.WARNING.priority }?.let { "Thermal" to it to performance.tempStatus },
            performance.ramExplanation.takeIf { performance.ramStatus.priority >= DiagnosticStatus.WARNING.priority }?.let { "Memory" to it to performance.ramStatus },
            performance.batteryExplanation.takeIf { performance.batteryStatus.priority >= DiagnosticStatus.WARNING.priority }?.let { "Battery" to it to performance.batteryStatus },
            network.pingExplanation.takeIf { network.pingStatus.priority >= DiagnosticStatus.WARNING.priority && network.pingStatus != DiagnosticStatus.NOT_AVAILABLE }?.let { "Ping" to it to network.pingStatus }
        )
        if (explanations.isNotEmpty()) {
            item {
                SectionHeader(title = "Active Diagnostic Alerts")
            }
            items(explanations.size) { idx ->
                val (pair, status) = explanations[idx]
                HonestyNoticeBanner(
                    text = "${pair.first}: ${pair.second}",
                    accent = status.color()
                )
            }
        } else {
            item {
                HonestyNoticeBanner(
                    text = stringResource(R.string.game_fps_unavailable_reason),
                    accent = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}
