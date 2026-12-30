package com.example.feature.deviceinfo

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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.formatBytesMb
import com.example.core.database.DeviceSnapshotEntity
import com.example.core.database.DiagnosticRepository
import com.example.core.performance.DeviceHardwareInfo
import com.example.ui.components.HonestyNoticeBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.SubScreenHeader
import com.example.ui.components.TacticalCard
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun DeviceInfoScreen(
    info: DeviceHardwareInfo,
    hasGyroscope: Boolean,
    sensorCount: Int,
    repository: DiagnosticRepository,
    onBack: () -> Unit,
    contentPadding: PaddingValues
) {
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()
    var savedMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = contentPadding.calculateTopPadding())
    ) {
        SubScreenHeader(
            title = stringResource(R.string.screen_device_info),
            subtitle = "${info.manufacturer} ${info.model}",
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
                    text = info.honorCompatibilityNote,
                    accent = if (info.isHonorDevice) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                )
            }

            item { SectionHeader(title = "Identity & OS") }
            item {
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        InfoRow("Manufacturer", info.manufacturer)
                        InfoRow("Brand", info.brand)
                        InfoRow("Model", info.model)
                        InfoRow("Device / Board", "${info.device} / ${info.board}")
                        InfoRow("Android Version", "Android ${info.androidVersion} (API ${info.sdkInt})")
                        InfoRow("Security Patch", info.securityPatch)
                        InfoRow("Thermal API (29+)", if (info.thermalApiSupported) "Supported" else "Unavailable")
                    }
                }
            }

            item { SectionHeader(title = "CPU, Memory, Storage & GPU") }
            item {
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        InfoRow("SoC / Hardware", info.cpuDescription)
                        InfoRow("CPU Cores", "${info.cpuCores}")
                        InfoRow("ABIs", info.abis.joinToString(", "))
                        InfoRow("Total RAM", formatBytesMb(info.totalRamBytes))
                        InfoRow("Free RAM", formatBytesMb(info.availableRamBytes))
                        InfoRow("Storage Free / Total", "${formatBytesMb(info.freeStorageBytes)} / ${formatBytesMb(info.totalStorageBytes)}")
                        InfoRow("OpenGL ES", info.openglEsVersion)
                    }
                }
            }

            item { SectionHeader(title = "Display & Sensors") }
            item {
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        InfoRow("Resolution", info.resolutionText)
                        InfoRow("Density", "${info.densityDpi} dpi")
                        InfoRow("Active / Max Hz", "${info.currentRefreshRateHz.toInt()} Hz / ${info.maxRefreshRateHz.toInt()} Hz")
                        InfoRow("Gyroscope", if (hasGyroscope) "Physical Sensor Present" else "Not Present")
                        InfoRow("Tracked Sensors", "$sensorCount available")
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        scope.launch {
                            repository.saveDeviceSnapshot(
                                DeviceSnapshotEntity(
                                    manufacturer = info.manufacturer,
                                    model = info.model,
                                    androidVersion = info.androidVersion,
                                    sdkInt = info.sdkInt,
                                    abiList = info.abis.joinToString(","),
                                    totalRamBytes = info.totalRamBytes,
                                    totalStorageBytes = info.totalStorageBytes,
                                    displayResolution = info.resolutionText,
                                    maxRefreshRateHz = info.maxRefreshRateHz,
                                    hasGyroscope = hasGyroscope,
                                    sensorCount = sensorCount
                                )
                            )
                            savedMsg = "Device hardware snapshot saved to Room."
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Save Hardware Snapshot")
                }
                if (savedMsg != null) {
                    Text(savedMsg!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.onSurface)
    }
}
