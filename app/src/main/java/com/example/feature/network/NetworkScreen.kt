package com.example.feature.network

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.DiagnosticStatus
import com.example.core.database.NetworkRecordEntity
import com.example.core.network.NetworkStatsSnapshot
import com.example.core.network.PresetEndpoints
import com.example.ui.components.HonestyNoticeBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.components.TelemetryLineChart
import com.example.ui.components.color
import com.example.ui.theme.MonoFontFamily

@Composable
fun NetworkScreen(
    stats: NetworkStatsSnapshot,
    selectedEndpointHost: String,
    selectedEndpointPort: Int,
    isProbing: Boolean,
    isSpeedTesting: Boolean,
    speedTestMessage: String?,
    interruptions: List<NetworkRecordEntity>,
    onSelectEndpoint: (name: String, host: String, port: Int) -> Unit,
    onRunSingleProbe: () -> Unit,
    onToggleContinuousProbe: () -> Unit,
    onRunSpeedTest: () -> Unit,
    onClearHistory: () -> Unit,
    contentPadding: PaddingValues
) {
    var customHost by remember { mutableStateOf("") }
    var hostError by remember { mutableStateOf<String?>(null) }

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
                Text("Network Stability Analyzer", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "DNS timing, TCP RTT latency, jitter, packet loss, and bounded throughput tests",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            HonestyNoticeBanner(
                text = stringResource(R.string.honesty_notice_network),
                accent = MaterialTheme.colorScheme.secondary
            )
        }

        // Endpoint selector
        item {
            TacticalCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Diagnostic Endpoint: $selectedEndpointHost:$selectedEndpointPort",
                        style = MaterialTheme.typography.titleMedium
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PresetEndpoints.ALL) { ep ->
                            FilterChip(
                                selected = ep.host == selectedEndpointHost,
                                onClick = { onSelectEndpoint(ep.name, ep.host, ep.port) },
                                label = { Text(ep.name, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customHost,
                            onValueChange = {
                                customHost = it
                                hostError = null
                            },
                            label = { Text("Custom host / IP") },
                            singleLine = true,
                            isError = hostError != null,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("network_custom_host_input")
                        )
                        Button(
                            onClick = {
                                if (PresetEndpoints.isValidHost(customHost)) {
                                    onSelectEndpoint("Custom", customHost.trim(), 443)
                                    customHost = ""
                                } else {
                                    hostError = "Invalid host"
                                }
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Set")
                        }
                    }
                    if (hostError != null) {
                        Text(hostError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Action Controls
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onToggleContinuousProbe,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("network_continuous_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isProbing) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = if (isProbing) Icons.Outlined.Stop else Icons.Outlined.NetworkCheck,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isProbing) "Stop Monitor" else "Live Monitor")
                }
                OutlinedButton(
                    onClick = onRunSingleProbe,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("network_single_probe_button"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text("Single Probe")
                }
            }
        }

        // Live Latency Chart
        item {
            TacticalCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Live Latency (RTT)", style = MaterialTheme.typography.titleMedium)
                        StatusPill(status = stats.pingStatus)
                    }
                    TelemetryLineChart(
                        values = stats.latencyHistory.map { it.toFloat() },
                        lineColor = stats.pingStatus.color(),
                        unitLabel = "ms",
                        emptyLabel = "Tap Single Probe or Live Monitor to measure RTT"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        NetStat("AVG", stats.avgLatencyMs?.let { String.format(java.util.Locale.US, "%.1f ms", it) } ?: "N/A")
                        NetStat("MIN", stats.minLatencyMs?.let { String.format(java.util.Locale.US, "%.1f ms", it) } ?: "N/A")
                        NetStat("MAX", stats.maxLatencyMs?.let { String.format(java.util.Locale.US, "%.1f ms", it) } ?: "N/A")
                        NetStat("DNS", stats.latestDnsMs?.let { String.format(java.util.Locale.US, "%.1f ms", it) } ?: "N/A")
                    }
                }
            }
        }

        // Jitter, Packet Loss & Link Details
        item {
            TacticalCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Stability & Link Info", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        NetStat("CONNECTION", stats.connection.typeLabel)
                        NetStat("JITTER", stats.jitterMs?.let { String.format(java.util.Locale.US, "%.1f ms", it) } ?: "N/A")
                        NetStat("LOSS", stats.packetLossPercent?.let { String.format(java.util.Locale.US, "%.1f%%", it) } ?: "N/A")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        NetStat("WIFI RSSI", stats.connection.wifiRssiDbm?.let { "$it dBm" } ?: "N/A")
                        NetStat("LINK SPEED", stats.connection.wifiLinkSpeedMbps?.let { "$it Mbps" } ?: "N/A")
                        NetStat("METERED", if (stats.connection.isMetered) "Yes" else "No")
                    }
                    Text(
                        stats.jitterExplanation,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Throughput Speed Test Card
        item {
            TacticalCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Throughput Test (HTTPS)", style = MaterialTheme.typography.titleMedium)
                        Text("1 MB / 256 KB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        NetStat("DOWNLOAD", stats.latestDownloadMbps?.let { String.format(java.util.Locale.US, "%.1f Mbps", it) } ?: "N/A")
                        NetStat("UPLOAD", stats.latestUploadMbps?.let { String.format(java.util.Locale.US, "%.1f Mbps", it) } ?: "N/A")
                    }
                    if (!speedTestMessage.isNullOrBlank()) {
                        Text(speedTestMessage, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Button(
                        onClick = onRunSpeedTest,
                        enabled = !isSpeedTesting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("network_speedtest_button")
                    ) {
                        if (isSpeedTesting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Measuring Throughput...")
                        } else {
                            Icon(Icons.Outlined.Speed, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Run Download / Upload Test")
                        }
                    }
                }
            }
        }

        // Interruptions History
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(title = "Connection Interruptions (${interruptions.size})")
                IconButton(onClick = onClearHistory) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear network history")
                }
            }
        }

        if (interruptions.isEmpty()) {
            item {
                TacticalCard {
                    Text(
                        "No failed probes recorded yet in Room history.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(interruptions.take(10)) { item ->
                TacticalCard(accentBorder = DiagnosticStatus.CRITICAL.color().copy(alpha = 0.4f)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "${item.endpointHost} • ${item.connectionType}",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            item.errorReason ?: "Probe timeout",
                            style = MaterialTheme.typography.bodyMedium,
                            color = DiagnosticStatus.CRITICAL.color()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NetStat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
