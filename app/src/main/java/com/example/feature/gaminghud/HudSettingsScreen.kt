package com.example.feature.gaminghud

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.DiagnosticStatus
import com.example.core.common.HudMode
import com.example.core.common.PreferencesRepository
import com.example.core.common.UserPreferences
import com.example.core.common.formatBytesMb
import com.example.core.network.NetworkStatsSnapshot
import com.example.core.performance.PerformanceSnapshot
import com.example.core.permissions.PermissionHelper
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenHeader
import com.example.ui.components.TacticalCard
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun HudSettingsScreen(
    prefs: UserPreferences,
    preferencesRepository: PreferencesRepository,
    performance: PerformanceSnapshot,
    network: NetworkStatsSnapshot,
    hudRunning: Boolean,
    hasGyroscope: Boolean,
    onBack: () -> Unit,
    contentPadding: PaddingValues
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var canOverlay by remember { mutableStateOf(PermissionHelper.canDrawOverlays(context)) }
    var hasNotif by remember { mutableStateOf(PermissionHelper.hasNotificationPermission(context)) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasNotif = granted }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = contentPadding.calculateTopPadding())
    ) {
        SubScreenHeader(
            title = stringResource(R.string.screen_hud_settings),
            subtitle = "Floating WindowManager Overlay (Mini / Pro / Full)",
            onBack = onBack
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
            // Live Preview Card
            item {
                SectionHeader(title = "Overlay Preview")
            }
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    color = Color(0xFF0C0D11).copy(alpha = prefs.hudOpacity),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = prefs.hudOpacity))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            "MT • ${prefs.hudMode.name}   MODE   −   ×",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                        val pingStr = network.latestLatencyMs?.let { "${it.toInt()} ms" } ?: "N/A"
                        val tempStr = performance.batteryTempCelsius?.let { String.format(java.util.Locale.US, "%.1f°C", it) } ?: "N/A"
                        val batStr = performance.batteryPercent?.let { "$it%" } ?: "N/A"
                        val ramStr = formatBytesMb(performance.availableRamBytes)
                        val hzStr = if (performance.currentRefreshRateHz > 0f) "${performance.currentRefreshRateHz.toInt()} Hz" else "N/A"

                        when (prefs.hudMode) {
                            HudMode.MINI -> {
                                Text(
                                    "PNG $pingStr  |  $tempStr  |  BAT $batStr",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                    color = Color(0xFFF0F4F8)
                                )
                            }
                            HudMode.PRO -> {
                                Text(
                                    "PNG $pingStr  JIT ${network.jitterMs?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "N/A"}  LOS ${network.packetLossPercent?.let { "${it.toInt()}%" } ?: "N/A"}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                    color = Color(0xFFF0F4F8)
                                )
                                Text(
                                    "TMP $tempStr  RAM $ramStr  $hzStr",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                    color = Color(0xFFC9D1D9)
                                )
                            }
                            HudMode.FULL -> {
                                Text(
                                    "NET $pingStr  |  TMP $tempStr  |  BAT $batStr",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                    color = Color(0xFFF0F4F8)
                                )
                                Text(
                                    "RAM $ramStr  |  $hzStr  |  ${performance.thermalStatusLabel}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                    color = Color(0xFFC9D1D9)
                                )
                                Text(
                                    "GAME FPS: N/A (OS Restricted)  |  GYRO: ${if (hasGyroscope) "OK" else "Missing"}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = Color(0xFF9AA4B2)
                                )
                            }
                        }
                    }
                }
            }

            // Permissions & Launch
            item {
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Display Over Other Apps", style = MaterialTheme.typography.titleMedium)
                            StatusPill(if (canOverlay) DiagnosticStatus.EXCELLENT else DiagnosticStatus.WARNING)
                        }
                        if (!canOverlay) {
                            OutlinedButton(
                                onClick = {
                                    PermissionHelper.openOverlayPermissionSettings(context)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.action_grant))
                            }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotif) {
                            OutlinedButton(
                                onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Enable HUD Control Notification")
                            }
                        }
                        Button(
                            onClick = {
                                canOverlay = PermissionHelper.canDrawOverlays(context)
                                if (hudRunning) {
                                    GamingHudService.stop(context)
                                } else if (canOverlay) {
                                    GamingHudService.start(context)
                                } else {
                                    PermissionHelper.openOverlayPermissionSettings(context)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("hud_toggle_service_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (hudRunning) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(if (hudRunning) Icons.Outlined.Stop else Icons.Outlined.Layers, null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(if (hudRunning) R.string.action_stop_hud else R.string.action_start_hud))
                        }
                    }
                }
            }

            // Mode & Appearance Controls
            item {
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("HUD Mode", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HudMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = prefs.hudMode == mode,
                                    onClick = { scope.launch { preferencesRepository.setHudMode(mode) } },
                                    label = { Text(mode.name) }
                                )
                            }
                        }
                        Text(
                            "Transparency: ${(prefs.hudOpacity * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = prefs.hudOpacity,
                            onValueChange = { scope.launch { preferencesRepository.setHudOpacity(it) } },
                            valueRange = 0.35f..1.0f
                        )
                        Text(
                            "Scale: ${String.format(java.util.Locale.US, "%.2fx", prefs.hudScale)}",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = prefs.hudScale,
                            onValueChange = { scope.launch { preferencesRepository.setHudScale(it) } },
                            valueRange = 0.75f..1.35f
                        )
                        OutlinedButton(
                            onClick = { scope.launch { preferencesRepository.setHudPosition(24, 180) } },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Reset Saved Overlay Position")
                        }
                    }
                }
            }

            // Individual Metric Visibility
            item {
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Metric Visibility", style = MaterialTheme.typography.titleMedium)
                        ToggleRow("Latency (Ping)", prefs.hudShowLatency) { scope.launch { preferencesRepository.updateHudMetricVisibility(latency = it) } }
                        ToggleRow("Jitter", prefs.hudShowJitter) { scope.launch { preferencesRepository.updateHudMetricVisibility(jitter = it) } }
                        ToggleRow("Packet Loss", prefs.hudShowPacketLoss) { scope.launch { preferencesRepository.updateHudMetricVisibility(loss = it) } }
                        ToggleRow("Battery Temperature", prefs.hudShowTemp) { scope.launch { preferencesRepository.updateHudMetricVisibility(temp = it) } }
                        ToggleRow("Battery %", prefs.hudShowBattery) { scope.launch { preferencesRepository.updateHudMetricVisibility(battery = it) } }
                        ToggleRow("Available RAM", prefs.hudShowRam) { scope.launch { preferencesRepository.updateHudMetricVisibility(ram = it) } }
                        ToggleRow("Refresh Rate (Hz)", prefs.hudShowRefreshRate) { scope.launch { preferencesRepository.updateHudMetricVisibility(hz = it) } }
                        ToggleRow("Sensor / Gyro Status", prefs.hudShowSensors) { scope.launch { preferencesRepository.updateHudMetricVisibility(sensors = it) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
