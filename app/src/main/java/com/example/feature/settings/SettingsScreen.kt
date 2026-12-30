package com.example.feature.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import com.example.core.common.AppLanguage
import com.example.core.common.AppThemeMode
import com.example.core.common.DiagnosticStatus
import com.example.core.common.PreferencesRepository
import com.example.core.common.UserPreferences
import com.example.core.database.AuditLogEntity
import com.example.core.database.DiagnosticRepository
import com.example.core.permissions.PermissionHelper
import com.example.core.permissions.PermissionKind
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenHeader
import com.example.ui.components.TacticalCard
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    preferencesRepository: PreferencesRepository,
    auditLogs: List<AuditLogEntity>,
    repository: DiagnosticRepository,
    onBack: () -> Unit,
    contentPadding: PaddingValues
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var permRefreshKey by remember { mutableStateOf(0) }
    val permissions = remember(permRefreshKey) { PermissionHelper.inspectAll(context) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { permRefreshKey++ }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = contentPadding.calculateTopPadding())
    ) {
        SubScreenHeader(
            title = stringResource(R.string.settings_title),
            subtitle = "Language, Theme, Sampling, Permissions & Audit Log",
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
            // Language & RTL
            item {
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = prefs.language == AppLanguage.SYSTEM,
                                onClick = { scope.launch { preferencesRepository.setLanguage(AppLanguage.SYSTEM) } },
                                label = { Text("System") }
                            )
                            FilterChip(
                                selected = prefs.language == AppLanguage.ENGLISH,
                                onClick = { scope.launch { preferencesRepository.setLanguage(AppLanguage.ENGLISH) } },
                                label = { Text("English") }
                            )
                            FilterChip(
                                selected = prefs.language == AppLanguage.ARABIC,
                                onClick = { scope.launch { preferencesRepository.setLanguage(AppLanguage.ARABIC) } },
                                label = { Text("العربية") }
                            )
                        }
                    }
                }
            }

            // Theme
            item {
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = prefs.themeMode == AppThemeMode.DARK,
                                onClick = { scope.launch { preferencesRepository.setThemeMode(AppThemeMode.DARK) } },
                                label = { Text("Dark") }
                            )
                            FilterChip(
                                selected = prefs.themeMode == AppThemeMode.LIGHT,
                                onClick = { scope.launch { preferencesRepository.setThemeMode(AppThemeMode.LIGHT) } },
                                label = { Text("Light") }
                            )
                            FilterChip(
                                selected = prefs.themeMode == AppThemeMode.SYSTEM,
                                onClick = { scope.launch { preferencesRepository.setThemeMode(AppThemeMode.SYSTEM) } },
                                label = { Text("System") }
                            )
                        }
                    }
                }
            }

            // Monitoring Interval
            item {
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Telemetry Polling Interval: ${prefs.monitoringIntervalMs} ms",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "Higher intervals reduce CPU & battery overhead during long gaming sessions.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = prefs.monitoringIntervalMs.toFloat(),
                            onValueChange = { scope.launch { preferencesRepository.setMonitoringIntervalMs(it.toLong()) } },
                            valueRange = 1000f..5000f,
                            steps = 7
                        )
                    }
                }
            }

            // Permissions Center
            item { SectionHeader(title = stringResource(R.string.settings_permissions)) }
            items(permissions) { perm ->
                TacticalCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(perm.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            StatusPill(if (perm.isGranted) DiagnosticStatus.EXCELLENT else DiagnosticStatus.WARNING)
                        }
                        Text(perm.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!perm.isGranted) {
                            OutlinedButton(
                                onClick = {
                                    when (perm.kind) {
                                        PermissionKind.SPECIAL_OVERLAY -> PermissionHelper.openOverlayPermissionSettings(context)
                                        PermissionKind.RUNTIME_NOTIFICATION -> {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        }
                                        else -> PermissionHelper.openAppSettings(context)
                                    }
                                    permRefreshKey++
                                }
                            ) {
                                Text(stringResource(R.string.action_grant))
                            }
                        }
                    }
                }
            }

            // Audit Log Viewer
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(title = "Security & Diagnostic Audit Log (${auditLogs.size})")
                    IconButton(onClick = { scope.launch { repository.clearAuditLogs() } }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear audit logs")
                    }
                }
            }

            if (auditLogs.isEmpty()) {
                item {
                    TacticalCard {
                        Text(
                            "No audit entries recorded yet.",
                            modifier = Modifier.padding(14.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(auditLogs.take(20)) { log ->
                    TacticalCard {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "[${log.category}] ${log.action} → ${log.result}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (log.details.isNotBlank()) {
                                Text(log.details, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
