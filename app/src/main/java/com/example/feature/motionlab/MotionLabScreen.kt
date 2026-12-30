package com.example.feature.motionlab

import android.hardware.Sensor
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.database.DiagnosticRepository
import com.example.core.database.UserProfileEntity
import com.example.core.sensors.SensorEngine
import com.example.ui.components.HonestyNoticeBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.SubScreenHeader
import com.example.ui.components.TacticalCard
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun MotionLabScreen(
    sensorEngine: SensorEngine,
    profiles: List<UserProfileEntity>,
    repository: DiagnosticRepository,
    onBack: () -> Unit,
    contentPadding: PaddingValues
) {
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()
    val hasGyro = remember { sensorEngine.hasHardwareGyroscope() }

    // Touch responsiveness test state
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapTimeMs by remember { mutableStateOf(0L) }
    var avgTapIntervalMs by remember { mutableFloatStateOf(0f) }
    var minTapIntervalMs by remember { mutableFloatStateOf(0f) }
    val tapIntervals = remember { mutableStateListOf<Long>() }

    // Drag tracking / scope simulation state
    var crosshairX by remember { mutableFloatStateOf(0f) }
    var crosshairY by remember { mutableFloatStateOf(0f) }
    var selectedScopeZoom by remember { mutableIntStateOf(1) } // 1x, 2x, 4x, 8x
    var gyroEnabledForSim by remember { mutableStateOf(hasGyro) }

    // Sensitivity Profile Editor
    var profileName by remember { mutableStateOf("Ranked Default") }
    var gameTitle by remember { mutableStateOf("FPS Mobile") }
    var cameraSens by remember { mutableFloatStateOf(100f) }
    var adsSens by remember { mutableFloatStateOf(80f) }
    var scope2xSens by remember { mutableFloatStateOf(55f) }
    var scope4xSens by remember { mutableFloatStateOf(35f) }
    var scope8xSens by remember { mutableFloatStateOf(18f) }
    var gyroSens by remember { mutableFloatStateOf(180f) }

    val activeZoomMultiplier = when (selectedScopeZoom) {
        2 -> scope2xSens / 100f
        4 -> scope4xSens / 100f
        8 -> scope8xSens / 100f
        else -> cameraSens / 100f
    }

    DisposableEffect(gyroEnabledForSim, hasGyro, gyroSens) {
        val job = if (hasGyro && gyroEnabledForSim) {
            scope.launch {
                sensorEngine.observeSensor(Sensor.TYPE_GYROSCOPE).collect { reading ->
                    val factor = (gyroSens / 180f) * 14f
                    crosshairX = (crosshairX - reading.y * factor).coerceIn(-120f, 120f)
                    crosshairY = (crosshairY + reading.x * factor).coerceIn(-100f, 100f)
                }
            }
        } else null
        onDispose { job?.cancel() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = contentPadding.calculateTopPadding())
    ) {
        SubScreenHeader(
            title = stringResource(R.string.screen_motion_lab),
            subtitle = "Standalone Touch, Drag, Scope & Sensitivity Lab",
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
                    text = stringResource(R.string.honesty_notice_lab),
                    accent = MaterialTheme.colorScheme.secondary
                )
            }

            // Touch Responsiveness Pad
            item {
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Touch Responsiveness Test", style = MaterialTheme.typography.titleMedium)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), MaterialTheme.shapes.small)
                                .pointerInput(Unit) {
                                    detectTapGestures {
                                        val now = SystemClock.elapsedRealtime()
                                        if (lastTapTimeMs > 0L) {
                                            val delta = now - lastTapTimeMs
                                            if (delta in 10..2000) {
                                                tapIntervals.add(delta)
                                                if (tapIntervals.size > 20) tapIntervals.removeAt(0)
                                                avgTapIntervalMs = tapIntervals.average().toFloat()
                                                minTapIntervalMs = (tapIntervals.minOrNull() ?: 0L).toFloat()
                                            }
                                        }
                                        lastTapTimeMs = now
                                        tapCount++
                                    }
                                }
                                .testTag("motion_lab_tap_pad"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "TAP RAPIDLY HERE ($tapCount)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "Avg ${String.format(java.util.Locale.US, "%.0f", avgTapIntervalMs)} ms  |  Fastest ${String.format(java.util.Locale.US, "%.0f", minTapIntervalMs)} ms",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily)
                                )
                            }
                        }
                    }
                }
            }

            // Drag & Scope Movement Simulator Canvas
            item {
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Drag & Scope Simulator", style = MaterialTheme.typography.titleMedium)
                            Text("×${String.format(java.util.Locale.US, "%.2f", activeZoomMultiplier)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 2, 4, 8).forEach { zoom ->
                                FilterChip(
                                    selected = selectedScopeZoom == zoom,
                                    onClick = { selectedScopeZoom = zoom },
                                    label = { Text("${zoom}x") }
                                )
                            }
                            FilterChip(
                                selected = gyroEnabledForSim && hasGyro,
                                onClick = { if (hasGyro) gyroEnabledForSim = !gyroEnabledForSim },
                                enabled = hasGyro,
                                label = { Text(if (hasGyro) "Gyro" else "No Gyro") }
                            )
                        }
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .background(Color(0xFF0A0C10), MaterialTheme.shapes.small)
                                .pointerInput(activeZoomMultiplier) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        crosshairX = (crosshairX + dragAmount.x * activeZoomMultiplier * 0.45f).coerceIn(-140f, 140f)
                                        crosshairY = (crosshairY + dragAmount.y * activeZoomMultiplier * 0.45f).coerceIn(-90f, 90f)
                                    }
                                }
                        ) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            // Grid lines
                            drawLine(Color.Gray.copy(0.25f), Offset(cx, 0f), Offset(cx, size.height), 1f)
                            drawLine(Color.Gray.copy(0.25f), Offset(0f, cy), Offset(size.width, cy), 1f)
                            // Target ring
                            val scopeRadius = when (selectedScopeZoom) {
                                8 -> 34f
                                4 -> 52f
                                2 -> 68f
                                else -> 82f
                            }
                            drawCircle(Color(0xFFC9D1D9).copy(0.35f), radius = scopeRadius, center = Offset(cx, cy), style = Stroke(2f))
                            // Active Reticle
                            val rx = cx + crosshairX
                            val ry = cy + crosshairY
                            drawCircle(Color(0xFFE51937), radius = 12f, center = Offset(rx, ry), style = Stroke(3f))
                            drawCircle(Color(0xFFE51937), radius = 3f, center = Offset(rx, ry))
                            drawLine(Color(0xFFE51937), Offset(rx - 22f, ry), Offset(rx + 22f, ry), 2f)
                            drawLine(Color(0xFFE51937), Offset(rx, ry - 22f), Offset(rx, ry + 22f), 2f)
                        }
                        Button(
                            onClick = { crosshairX = 0f; crosshairY = 0f },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Re-center Reticle")
                        }
                    }
                }
            }

            // Sensitivity Profile Manager
            item {
                SectionHeader(title = "Sensitivity Profile Manager")
            }
            item {
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = profileName,
                            onValueChange = { profileName = it },
                            label = { Text("Profile Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = gameTitle,
                            onValueChange = { gameTitle = it },
                            label = { Text("Game Label") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        SensSlider("Camera / Free Look", cameraSens) { cameraSens = it }
                        SensSlider("ADS", adsSens) { adsSens = it }
                        SensSlider("2x Scope", scope2xSens) { scope2xSens = it }
                        SensSlider("4x Scope", scope4xSens) { scope4xSens = it }
                        SensSlider("8x Scope", scope8xSens) { scope8xSens = it }
                        SensSlider("Gyroscope", gyroSens, range = 50f..400f) { gyroSens = it }
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = {
                                if (profileName.isNotBlank()) {
                                    scope.launch {
                                        repository.saveProfile(
                                            UserProfileEntity(
                                                profileName = profileName.trim(),
                                                gameTitle = gameTitle.trim(),
                                                cameraSensitivity = cameraSens,
                                                adsSensitivity = adsSens,
                                                scope2xSensitivity = scope2xSens,
                                                scope4xSensitivity = scope4xSens,
                                                scope8xSensitivity = scope8xSens,
                                                gyroSensitivity = gyroSens,
                                                gyroEnabled = hasGyro && gyroEnabledForSim
                                            )
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("motion_save_profile_button")
                        ) {
                            Text(stringResource(R.string.action_save))
                        }
                    }
                }
            }

            items(profiles, key = { it.id }) { p ->
                TacticalCard(onClick = {
                    profileName = p.profileName
                    gameTitle = p.gameTitle
                    cameraSens = p.cameraSensitivity
                    adsSens = p.adsSensitivity
                    scope2xSens = p.scope2xSensitivity
                    scope4xSens = p.scope4xSensitivity
                    scope8xSens = p.scope8xSensitivity
                    gyroSens = p.gyroSensitivity
                }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${p.profileName} • ${p.gameTitle}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Cam ${p.cameraSensitivity.toInt()} | ADS ${p.adsSensitivity.toInt()} | 2x ${p.scope2xSensitivity.toInt()} | 4x ${p.scope4xSensitivity.toInt()} | Gyro ${p.gyroSensitivity.toInt()}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { scope.launch { repository.deleteProfile(p.id) } }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.action_delete))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SensSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float> = 10f..200f,
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text("${value.toInt()}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}
