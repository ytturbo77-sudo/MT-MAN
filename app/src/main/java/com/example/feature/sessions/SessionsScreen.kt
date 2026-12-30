package com.example.feature.sessions

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.DiagnosticStatus
import com.example.core.common.formatBytesMb
import com.example.core.common.formatDuration
import com.example.core.database.DiagnosticRepository
import com.example.core.database.GamingSessionEntity
import com.example.core.monitoring.ActiveSessionState
import com.example.core.monitoring.InstalledAppItem
import com.example.core.monitoring.TelemetryCoordinator
import com.example.core.network.NetworkStatsSnapshot
import com.example.core.performance.PerformanceSnapshot
import com.example.core.permissions.PermissionHelper
import com.example.feature.gaminghud.GamingHudService
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenHeader
import com.example.ui.components.TacticalCard
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun SessionsScreen(
    coordinator: TelemetryCoordinator,
    repository: DiagnosticRepository,
    sessions: List<GamingSessionEntity>,
    activeSession: ActiveSessionState?,
    performance: PerformanceSnapshot,
    network: NetworkStatsSnapshot,
    hasGyroscope: Boolean,
    onBack: () -> Unit,
    contentPadding: PaddingValues
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val installedApps = remember { coordinator.getInstalledLaunchableApps() }
    var selectedApp by remember { mutableStateOf<InstalledAppItem?>(installedApps.firstOrNull()) }
    var showAppPicker by remember { mutableStateOf(false) }
    val compareIds = remember { mutableStateListOf<Long>() }
    var showCompareDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = contentPadding.calculateTopPadding())
    ) {
        SubScreenHeader(
            title = stringResource(R.string.screen_sessions),
            subtitle = "Readiness Check, Live Recording & Session Reports",
            onBack = onBack,
            trailing = {
                if (compareIds.size == 2) {
                    IconButton(onClick = { showCompareDialog = true }) {
                        Icon(Icons.Outlined.CompareArrows, contentDescription = "Compare sessions")
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Active Session OR Readiness & Start Workflow
            if (activeSession != null) {
                item {
                    TacticalCard(accentBorder = MaterialTheme.colorScheme.primary) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("LIVE: ${activeSession.gameName}", style = MaterialTheme.typography.titleLarge)
                                StatusPill(DiagnosticStatus.EXCELLENT)
                            }
                            Text(
                                "Duration: ${formatDuration(activeSession.elapsedMs)}  |  Samples: ${activeSession.tempSamples.size} perf / ${activeSession.totalProbes} net",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Button(
                                onClick = {
                                    scope.launch {
                                        coordinator.stopGamingSession()
                                        coordinator.stopContinuousNetworkMonitor()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("session_stop_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            ) {
                                Icon(Icons.Outlined.Stop, null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.action_stop_session))
                            }
                        }
                    }
                }
            } else {
                item {
                    TacticalCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("1. Select Game / App", style = MaterialTheme.typography.titleMedium)
                            OutlinedButton(
                                onClick = { showAppPicker = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(selectedApp?.let { "${it.appName}${if (it.isGameCategory) " [GAME]" else ""}" } ?: "No launchable apps found")
                            }

                            Text("2. Pre-Flight Readiness Check", style = MaterialTheme.typography.titleMedium)
                            ReadinessRow("Temperature", performance.batteryTempCelsius?.let { String.format(java.util.Locale.US, "%.1f°C", it) } ?: "N/A", performance.tempStatus)
                            ReadinessRow("Available RAM", formatBytesMb(performance.availableRamBytes), performance.ramStatus)
                            ReadinessRow("Network", network.connection.typeLabel, if (network.connection.isConnected) DiagnosticStatus.EXCELLENT else DiagnosticStatus.CRITICAL)
                            ReadinessRow("Gyroscope", if (hasGyroscope) "Hardware OK" else "Missing", if (hasGyroscope) DiagnosticStatus.EXCELLENT else DiagnosticStatus.NOT_AVAILABLE)

                            Spacer(Modifier.height(2.dp))
                            Button(
                                onClick = {
                                    val target = selectedApp ?: InstalledAppItem("Custom Session", "manual.session", true)
                                    scope.launch {
                                        coordinator.startGamingSession(target)
                                        coordinator.startCoreMonitoring()
                                        if (PermissionHelper.canDrawOverlays(context)) {
                                            GamingHudService.start(context)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("session_start_button")
                            ) {
                                Icon(Icons.Outlined.PlayArrow, null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.action_start_session))
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Recorded Sessions (${sessions.size})",
                    subtitle = if (compareIds.size == 2) "Tap compare icon above to compare selected pair" else "Select up to 2 sessions to compare"
                )
            }

            if (sessions.isEmpty()) {
                item {
                    TacticalCard {
                        Text(
                            "No gaming sessions recorded yet. Start a session above to save telemetry reports in Room.",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(sessions, key = { it.id }) { s ->
                    val isSelected = compareIds.contains(s.id)
                    TacticalCard(
                        accentBorder = if (isSelected) MaterialTheme.colorScheme.primary else null,
                        onClick = {
                            if (isSelected) {
                                compareIds.remove(s.id)
                            } else if (compareIds.size < 2) {
                                compareIds.add(s.id)
                            } else {
                                compareIds.removeAt(0)
                                compareIds.add(s.id)
                            }
                        }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(s.gameName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${formatDuration(s.durationMs)} • ${s.status} • ${s.refreshRateHz.toInt()} Hz",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { scope.launch { repository.deleteSession(s.id) } }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.action_delete))
                                }
                            }
                            Text(
                                "Ping avg ${s.avgLatencyMs?.let { String.format(java.util.Locale.US, "%.0fms", it) } ?: "N/A"} | Temp max ${s.maxTempCelsius?.let { String.format(java.util.Locale.US, "%.1f°C", it) } ?: "N/A"} | Loss ${s.packetLossPercent?.let { String.format(java.util.Locale.US, "%.1f%%", it) } ?: "N/A"}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAppPicker) {
        AlertDialog(
            onDismissRequest = { showAppPicker = false },
            title = { Text("Select Installed App / Game") },
            text = {
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    items(installedApps) { app ->
                        TextButton(
                            onClick = {
                                selectedApp = app
                                showAppPicker = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(app.appName)
                                if (app.isGameCategory) {
                                    Text("GAME", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppPicker = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (showCompareDialog && compareIds.size == 2) {
        val a = sessions.firstOrNull { it.id == compareIds[0] }
        val b = sessions.firstOrNull { it.id == compareIds[1] }
        if (a != null && b != null) {
            AlertDialog(
                onDismissRequest = { showCompareDialog = false },
                title = { Text("Session Comparison") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${a.gameName}  vs  ${b.gameName}", style = MaterialTheme.typography.titleMedium)
                        Text("Duration: ${formatDuration(a.durationMs)}  |  ${formatDuration(b.durationMs)}", style = MaterialTheme.typography.labelMedium)
                        Text("Avg Ping: ${a.avgLatencyMs?.toInt() ?: "N/A"} ms  |  ${b.avgLatencyMs?.toInt() ?: "N/A"} ms", style = MaterialTheme.typography.labelMedium)
                        Text("Max Temp: ${a.maxTempCelsius ?: "N/A"}°C  |  ${b.maxTempCelsius ?: "N/A"}°C", style = MaterialTheme.typography.labelMedium)
                        Text("Avg RAM: ${formatBytesMb(a.avgAvailableRamBytes)}  |  ${formatBytesMb(b.avgAvailableRamBytes)}", style = MaterialTheme.typography.labelMedium)
                        Text("Packet Loss: ${a.packetLossPercent?.toInt() ?: "N/A"}%  |  ${b.packetLossPercent?.toInt() ?: "N/A"}%", style = MaterialTheme.typography.labelMedium)
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showCompareDialog = false }) { Text("Close") }
                }
            )
        }
    }
}

@Composable
private fun ReadinessRow(label: String, value: String, status: DiagnosticStatus) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(value, style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily))
            StatusPill(status = status)
        }
    }
}
