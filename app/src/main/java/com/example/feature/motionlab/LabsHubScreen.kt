package com.example.feature.motionlab

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.common.DiagnosticStatus
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard

@Composable
fun LabsHubScreen(
    hasGyroscope: Boolean,
    hudRunning: Boolean,
    onOpenGyroLab: () -> Unit,
    onOpenMotionLab: () -> Unit,
    onOpenHudSettings: () -> Unit,
    contentPadding: PaddingValues
) {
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
                Text("Diagnostic Labs & HUD", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Sensors, Aim & Motion Practice, and Floating Overlay Controls",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            HubCard(
                title = "Gyroscope & Sensor Lab",
                subtitle = if (hasGyroscope) "Physical gyroscope detected. Inspect 6 sensors & live 3-axis waves." else "No physical gyroscope detected. Inspect remaining hardware sensors.",
                icon = Icons.Outlined.ScreenRotation,
                status = if (hasGyroscope) DiagnosticStatus.EXCELLENT else DiagnosticStatus.NOT_AVAILABLE,
                tag = "hub_gyro_card",
                onClick = onOpenGyroLab
            )
        }

        item {
            HubCard(
                title = "Aim & Motion Lab",
                subtitle = "Touch latency tap pad, drag/scope simulator, and saved game sensitivity profiles.",
                icon = Icons.Outlined.CenterFocusStrong,
                status = DiagnosticStatus.EXCELLENT,
                tag = "hub_motion_card",
                onClick = onOpenMotionLab
            )
        }

        item {
            HubCard(
                title = "Gaming HUD Overlay",
                subtitle = "Configure Mini, Pro, or Full floating overlay, transparency, scale, and metric visibility.",
                icon = Icons.Outlined.Layers,
                status = if (hudRunning) DiagnosticStatus.EXCELLENT else DiagnosticStatus.GOOD,
                tag = "hub_hud_card",
                onClick = onOpenHudSettings
            )
        }
    }
}

@Composable
internal fun HubCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    status: DiagnosticStatus,
    tag: String,
    onClick: () -> Unit
) {
    TacticalCard(
        modifier = Modifier.testTag(tag),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    StatusPill(status = status)
                }
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
