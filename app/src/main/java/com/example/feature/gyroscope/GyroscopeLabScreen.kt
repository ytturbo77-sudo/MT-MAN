package com.example.feature.gyroscope

import android.hardware.Sensor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.database.DiagnosticRepository
import com.example.core.database.SensorDiagnosticEntity
import com.example.core.sensors.LiveSensorReading
import com.example.core.sensors.SensorEngine
import com.example.core.sensors.SensorInfoModel
import com.example.ui.components.HonestyNoticeBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenHeader
import com.example.ui.components.TacticalCard
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun GyroscopeLabScreen(
    sensorEngine: SensorEngine,
    repository: DiagnosticRepository,
    onBack: () -> Unit,
    contentPadding: PaddingValues
) {
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()
    val sensors = remember { sensorEngine.inspectAllSensors() }
    val hasGyro = remember { sensorEngine.hasHardwareGyroscope() }

    var selectedType by remember {
        mutableIntStateOf(if (hasGyro) Sensor.TYPE_GYROSCOPE else Sensor.TYPE_ACCELEROMETER)
    }
    val selectedInfo = sensors.firstOrNull { it.type == selectedType } ?: sensors.first()
    var latestReading by remember { mutableStateOf(LiveSensorReading(selectedType)) }
    val xSeries = remember { mutableStateListOf<Float>() }
    val ySeries = remember { mutableStateListOf<Float>() }
    val zSeries = remember { mutableStateListOf<Float>() }
    var savedMsg by remember { mutableStateOf<String?>(null) }

    DisposableEffect(selectedType) {
        xSeries.clear()
        ySeries.clear()
        zSeries.clear()
        val job = scope.launch {
            sensorEngine.observeSensor(selectedType).collect { reading ->
                latestReading = reading
                if (xSeries.size >= 45) xSeries.removeAt(0)
                if (ySeries.size >= 45) ySeries.removeAt(0)
                if (zSeries.size >= 45) zSeries.removeAt(0)
                xSeries.add(reading.x)
                ySeries.add(reading.y)
                zSeries.add(reading.z)
            }
        }
        onDispose { job.cancel() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = contentPadding.calculateTopPadding())
    ) {
        SubScreenHeader(
            title = stringResource(R.string.screen_gyro_lab),
            subtitle = if (hasGyro) "Hardware gyroscope verified" else "No physical gyroscope detected",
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
            if (!hasGyro) {
                item {
                    HonestyNoticeBanner(
                        text = stringResource(R.string.honesty_notice_gyro),
                        accent = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Live 3-axis oscilloscope
            item {
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Live: ${selectedInfo.typeLabel}", style = MaterialTheme.typography.titleMedium)
                            StatusPill(status = selectedInfo.status)
                        }
                        if (selectedInfo.isAvailable) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                AxisChip("X", latestReading.x, Color(0xFFFF5252))
                                AxisChip("Y", latestReading.y, Color(0xFF2EE58B))
                                AxisChip("Z", latestReading.z, Color(0xFF56C2FF))
                            }
                            MultiAxisChart(xSeries, ySeries, zSeries)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Rate: ${String.format(java.util.Locale.US, "%.1f Hz", latestReading.sampleRateHz)}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    "Noise σ: ${String.format(java.util.Locale.US, "%.4f", latestReading.noiseStdDev)}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    "Unit: ${selectedInfo.unit}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        repository.recordSensorDiagnostic(
                                            SensorDiagnosticEntity(
                                                sensorTypeName = selectedInfo.typeLabel,
                                                sensorName = selectedInfo.name,
                                                vendor = selectedInfo.vendor,
                                                isAvailable = true,
                                                resolution = selectedInfo.resolution,
                                                maxRange = selectedInfo.maxRange,
                                                noiseStdDev = latestReading.noiseStdDev,
                                                sampleRateHz = latestReading.sampleRateHz,
                                                status = selectedInfo.status.name
                                            )
                                        )
                                        savedMsg = "Saved ${selectedInfo.typeLabel} snapshot to Room."
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Log Diagnostic Snapshot")
                            }
                            if (savedMsg != null) {
                                Text(savedMsg!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        } else {
                            Text(
                                selectedInfo.calibrationTip,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "All Hardware Sensors (${sensors.count { it.isAvailable }}/${sensors.size})")
            }

            items(sensors) { info ->
                SensorDetailCard(
                    info = info,
                    isSelected = info.type == selectedType,
                    onSelect = { selectedType = info.type }
                )
            }
        }
    }
}

@Composable
private fun SensorDetailCard(
    info: SensorInfoModel,
    isSelected: Boolean,
    onSelect: () -> Unit
) {
    TacticalCard(
        accentBorder = if (isSelected) MaterialTheme.colorScheme.primary else null,
        onClick = onSelect
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(info.typeLabel, style = MaterialTheme.typography.titleMedium)
                StatusPill(status = info.status)
            }
            Text(
                "${info.name} • ${info.vendor}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (info.isAvailable) {
                Text(
                    "Max: ${info.maxRange} ${info.unit}  |  Res: ${info.resolution}  |  Power: ${info.powerMa} mA",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                info.calibrationTip,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AxisChip(axis: String, value: Float, color: Color) {
    Column {
        Text(axis, style = MaterialTheme.typography.labelSmall, color = color)
        Text(
            String.format(java.util.Locale.US, "%+.3f", value),
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun MultiAxisChart(xs: List<Float>, ys: List<Float>, zs: List<Float>) {
    val allVals = xs + ys + zs
    val absMax = (allVals.maxOfOrNull { kotlin.math.abs(it) } ?: 1f).coerceAtLeast(1f)
    val bg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .background(bg, MaterialTheme.shapes.small)
    ) {
        val midY = size.height / 2f
        drawLine(Color.Gray.copy(alpha = 0.35f), Offset(0f, midY), Offset(size.width, midY), 1f)

        fun drawSeries(vals: List<Float>, c: Color) {
            if (vals.size < 2) return
            val path = Path()
            val stepX = size.width / (vals.size - 1).coerceAtLeast(1)
            vals.forEachIndexed { idx, v ->
                val x = idx * stepX
                val y = midY - ((v / absMax) * (size.height * 0.42f))
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, c, style = Stroke(width = 3f))
        }

        drawSeries(xs, Color(0xFFFF5252))
        drawSeries(ys, Color(0xFF2EE58B))
        drawSeries(zs, Color(0xFF56C2FF))
    }
}
