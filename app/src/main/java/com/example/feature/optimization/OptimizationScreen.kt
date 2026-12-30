package com.example.feature.optimization

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.database.OptimizationHistoryEntity
import com.example.core.monitoring.OptimizationTarget
import com.example.core.monitoring.TelemetryCoordinator
import com.example.core.performance.PerformanceSnapshot
import com.example.core.permissions.PermissionHelper
import com.example.ui.components.HonestyNoticeBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenHeader
import com.example.ui.components.TacticalCard
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun OptimizationScreen(
    performance: PerformanceSnapshot,
    coordinator: TelemetryCoordinator,
    history: List<OptimizationHistoryEntity>,
    onBack: () -> Unit,
    contentPadding: PaddingValues
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recs = remember(performance) { coordinator.buildOptimizationRecommendations() }
    var beforeSnapshot by remember { mutableStateOf<PerformanceSnapshot?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = contentPadding.calculateTopPadding())
    ) {
        SubScreenHeader(
            title = stringResource(R.string.screen_optimization),
            subtitle = "Safe, Reversible Settings & Before/After Diagnostics",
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
            item {
                HonestyNoticeBanner(
                    text = "MT MAN never force-stops system services, overclocks hardware, or guarantees FPS boosts. It guides reversible OS settings and records real before/after telemetry.",
                    accent = MaterialTheme.colorScheme.secondary
                )
            }

            // Before / After Comparison Tool
            item {
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Before / After Snapshot", style = MaterialTheme.typography.titleMedium)
                        val b = beforeSnapshot
                        if (b == null) {
                            Text(
                                "1) Capture baseline before adjusting settings.\n2) Apply safe OS changes.\n3) Record after snapshot to compare real RAM & thermal delta.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    beforeSnapshot = performance
                                    statusBanner = "Baseline captured: ${performance.availableRamBytes / (1024L * 1024L)} MB free RAM."
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Capture Baseline Snapshot")
                            }
                        } else {
                            val beforeMb = b.availableRamBytes / (1024L * 1024L)
                            val nowMb = performance.availableRamBytes / (1024L * 1024L)
                            Text(
                                "Baseline: $beforeMb MB  →  Now: $nowMb MB (${if (nowMb >= beforeMb) "+" else ""}${nowMb - beforeMb} MB)",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            coordinator.recordOptimizationSnapshot(
                                                "Manual Pre-Game Tuning",
                                                b,
                                                "RAM delta: ${nowMb - beforeMb} MB"
                                            )
                                            beforeSnapshot = null
                                            statusBanner = "Saved before/after comparison to Room history."
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Save Result") }
                                OutlinedButton(
                                    onClick = { beforeSnapshot = null },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Reset") }
                            }
                        }
                        if (statusBanner != null) {
                            Text(statusBanner!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            item { SectionHeader(title = "Recommendations") }

            items(recs) { rec ->
                TacticalCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(rec.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            StatusPill(status = rec.severity)
                        }
                        Text(rec.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (rec.actionLabel != null) {
                            OutlinedButton(
                                onClick = {
                                    when (rec.targetSetting) {
                                        OptimizationTarget.DISPLAY_REFRESH -> PermissionHelper.openDisplaySettings(context)
                                        OptimizationTarget.BATTERY_SAVER -> PermissionHelper.openBatterySaverSettings(context)
                                        OptimizationTarget.WIFI_SETTINGS -> PermissionHelper.openWifiSettings(context)
                                        OptimizationTarget.APP_INFO -> PermissionHelper.openAppSettings(context)
                                        OptimizationTarget.COOL_DOWN_INFO -> Unit
                                    }
                                }
                            ) {
                                Text(rec.actionLabel)
                            }
                        }
                    }
                }
            }

            if (history.isNotEmpty()) {
                item { SectionHeader(title = "Optimization History (${history.size})") }
                items(history.take(15)) { entry ->
                    TacticalCard {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(entry.actionTitle, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "RAM: ${entry.beforeRamMb} MB → ${entry.afterRamMb} MB  |  ${entry.resultSummary}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
