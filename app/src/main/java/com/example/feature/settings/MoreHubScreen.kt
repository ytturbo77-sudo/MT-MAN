package com.example.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.common.DiagnosticStatus
import com.example.core.shizuku.ShizukuConnectionState
import com.example.feature.motionlab.HubCard

@Composable
fun MoreHubScreen(
    shizukuState: ShizukuConnectionState,
    sessionsCount: Int,
    onOpenSessions: () -> Unit,
    onOpenCloudSync: () -> Unit,
    onOpenOptimization: () -> Unit,
    onOpenShizuku: () -> Unit,
    onOpenDeviceInfo: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    contentPadding: PaddingValues
) {
    val shizukuStatus = when (shizukuState) {
        ShizukuConnectionState.CONNECTED -> DiagnosticStatus.EXCELLENT
        ShizukuConnectionState.PERMISSION_REQUIRED,
        ShizukuConnectionState.SERVICE_STOPPED -> DiagnosticStatus.WARNING
        ShizukuConnectionState.DISCONNECTED -> DiagnosticStatus.NOT_AVAILABLE
        ShizukuConnectionState.UNSUPPORTED -> DiagnosticStatus.CRITICAL
    }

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
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column {
                Text("System & Tools", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Sessions, Cloud Sync, Optimization, Shizuku, Reports & Settings",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            HubCard(
                title = "Cloud Backup & Sync",
                subtitle = "Google-authenticated Firestore vault for sessions, profiles & snapshots.",
                icon = Icons.Outlined.CloudUpload,
                status = DiagnosticStatus.EXCELLENT,
                tag = "more_cloud_card",
                onClick = onOpenCloudSync
            )
        }
        item {
            HubCard(
                title = "Gaming Sessions",
                subtitle = "$sessionsCount recorded session(s). Pre-flight readiness & comparisons.",
                icon = Icons.Outlined.PlayArrow,
                status = DiagnosticStatus.GOOD,
                tag = "more_sessions_card",
                onClick = onOpenSessions
            )
        }
        item {
            HubCard(
                title = "Safe Optimization Center",
                subtitle = "Reversible OS settings guidance & before/after comparisons.",
                icon = Icons.Outlined.Build,
                status = DiagnosticStatus.EXCELLENT,
                tag = "more_optimization_card",
                onClick = onOpenOptimization
            )
        }
        item {
            HubCard(
                title = "Shizuku Manager",
                subtitle = "Status: ${shizukuState.label}. Strict allowlist, ADB vs ROOT honesty.",
                icon = Icons.Outlined.DeveloperBoard,
                status = shizukuStatus,
                tag = "more_shizuku_card",
                onClick = onOpenShizuku
            )
        }
        item {
            HubCard(
                title = "Device Information",
                subtitle = "Hardware specs, display modes & HONOR X9b / X6c compatibility.",
                icon = Icons.Outlined.PhoneAndroid,
                status = DiagnosticStatus.GOOD,
                tag = "more_device_card",
                onClick = onOpenDeviceInfo
            )
        }
        item {
            HubCard(
                title = "Reports & Exports",
                subtitle = "Export local Room sessions & network logs as JSON / CSV.",
                icon = Icons.Outlined.Assessment,
                status = DiagnosticStatus.GOOD,
                tag = "more_reports_card",
                onClick = onOpenReports
            )
        }
        item {
            HubCard(
                title = "Settings & Permissions",
                subtitle = "Arabic RTL / English LTR, Dark/Light theme, permissions & audit log.",
                icon = Icons.Outlined.Settings,
                status = DiagnosticStatus.GOOD,
                tag = "more_settings_card",
                onClick = onOpenSettings
            )
        }
        item {
            HubCard(
                title = "About MT MAN",
                subtitle = "Apache 2.0 license, engineering honesty rules & open-source credits.",
                icon = Icons.Outlined.Info,
                status = DiagnosticStatus.GOOD,
                tag = "more_about_card",
                onClick = onOpenAbout
            )
        }
    }
}
