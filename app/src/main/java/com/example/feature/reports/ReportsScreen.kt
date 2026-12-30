package com.example.feature.reports

import android.content.Intent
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.R
import com.example.core.database.DeviceSnapshotEntity
import com.example.core.database.DiagnosticRepository
import com.example.core.database.GamingSessionEntity
import com.example.core.database.NetworkRecordEntity
import com.example.core.database.OptimizationHistoryEntity
import com.example.ui.components.SectionHeader
import com.example.ui.components.SubScreenHeader
import com.example.ui.components.TacticalCard
import com.example.ui.theme.MonoFontFamily
import java.io.File

@Composable
fun ReportsScreen(
    repository: DiagnosticRepository,
    sessions: List<GamingSessionEntity>,
    networkRecords: List<NetworkRecordEntity>,
    snapshots: List<DeviceSnapshotEntity>,
    optimizations: List<OptimizationHistoryEntity>,
    onBack: () -> Unit,
    contentPadding: PaddingValues
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var exportStatus by remember { mutableStateOf<String?>(null) }

    fun shareExport(fileName: String, mimeType: String, content: String) {
        runCatching {
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val outFile = File(dir, fileName)
            outFile.writeText(content)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Export MT MAN Report"))
            exportStatus = "Prepared $fileName (${outFile.length()} bytes)"
        }.onFailure {
            exportStatus = "Export failed: ${it.message}"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = contentPadding.calculateTopPadding())
    ) {
        SubScreenHeader(
            title = stringResource(R.string.screen_reports),
            subtitle = "Local Room Database Exports (JSON & CSV)",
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
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Stored Diagnostic Records", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Sessions: ${sessions.size}  |  Network: ${networkRecords.size}  |  Device: ${snapshots.size}  |  Optimizations: ${optimizations.size}",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "All diagnostic records remain strictly on-device. Nothing is uploaded automatically.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { SectionHeader(title = "Export Data") }
            item {
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                shareExport(
                                    "mt_man_sessions.json",
                                    "application/json",
                                    repository.exportSessionsJson(sessions)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Outlined.Download, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Sessions → ${stringResource(R.string.action_export_json)}")
                        }
                        OutlinedButton(
                            onClick = {
                                shareExport(
                                    "mt_man_sessions.csv",
                                    "text/csv",
                                    repository.exportSessionsCsv(sessions)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Sessions → ${stringResource(R.string.action_export_csv)}")
                        }
                        OutlinedButton(
                            onClick = {
                                shareExport(
                                    "mt_man_network.csv",
                                    "text/csv",
                                    repository.exportNetworkCsv(networkRecords)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Network History → ${stringResource(R.string.action_export_csv)}")
                        }
                        if (exportStatus != null) {
                            Text(exportStatus!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
