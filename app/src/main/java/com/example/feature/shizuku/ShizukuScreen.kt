package com.example.feature.shizuku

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
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.DiagnosticStatus
import com.example.core.shizuku.ShizukuCapability
import com.example.core.shizuku.ShizukuCapabilityStatus
import com.example.core.shizuku.ShizukuConnectionState
import com.example.core.shizuku.ShizukuManager
import com.example.core.shizuku.ShizukuState
import com.example.ui.components.HonestyNoticeBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenHeader
import com.example.ui.components.TacticalCard
import com.example.ui.theme.MonoFontFamily

@Composable
fun ShizukuScreen(
    state: ShizukuState,
    shizukuManager: ShizukuManager,
    onBack: () -> Unit,
    contentPadding: PaddingValues
) {
    BackHandler(onBack = onBack)
    var checkResult by remember { mutableStateOf<String?>(null) }
    var pendingConfirmCap by remember { mutableStateOf<ShizukuCapability?>(null) }

    val connStatus = when (state.connectionState) {
        ShizukuConnectionState.CONNECTED -> DiagnosticStatus.EXCELLENT
        ShizukuConnectionState.PERMISSION_REQUIRED -> DiagnosticStatus.WARNING
        ShizukuConnectionState.SERVICE_STOPPED -> DiagnosticStatus.WARNING
        ShizukuConnectionState.DISCONNECTED -> DiagnosticStatus.NOT_AVAILABLE
        ShizukuConnectionState.UNSUPPORTED -> DiagnosticStatus.CRITICAL
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = contentPadding.calculateTopPadding())
    ) {
        SubScreenHeader(
            title = stringResource(R.string.screen_shizuku),
            subtitle = "Official rikka.shizuku API v13.1.5",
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
                    text = stringResource(R.string.honesty_notice_shizuku),
                    accent = MaterialTheme.colorScheme.primary
                )
            }

            item {
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Connection: ${state.connectionState.label}", style = MaterialTheme.typography.titleMedium)
                            StatusPill(status = connStatus)
                        }
                        Text(
                            "Privilege Mode: ${state.privilegeMode.label}",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Installed: ${if (state.isPackageInstalled) "Yes" else "No"}  |  Version: ${state.shizukuVersion ?: "N/A"}  |  UID: ${state.serverUid ?: "N/A"}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(state.lastStatusMessage, style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { shizukuManager.refreshState() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("shizuku_refresh_button")
                            ) {
                                Icon(Icons.Outlined.Refresh, null)
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_refresh))
                            }
                            OutlinedButton(
                                onClick = { shizukuManager.requestPermission() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("shizuku_permission_button")
                            ) {
                                Icon(Icons.Outlined.Security, null)
                                Spacer(Modifier.width(6.dp))
                                Text("Authorize")
                            }
                        }
                    }
                }
            }

            if (checkResult != null) {
                item {
                    HonestyNoticeBanner(
                        text = checkResult!!,
                        accent = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            item {
                SectionHeader(
                    title = "Allowlisted Capabilities",
                    subtitle = "No arbitrary shell execution. All checks logged to audit history."
                )
            }

            items(state.capabilities) { cap ->
                val capDiagStatus = when (cap.status) {
                    ShizukuCapabilityStatus.AVAILABLE -> DiagnosticStatus.EXCELLENT
                    ShizukuCapabilityStatus.PERMISSION_DENIED -> DiagnosticStatus.WARNING
                    ShizukuCapabilityStatus.UNAVAILABLE -> DiagnosticStatus.NOT_AVAILABLE
                }
                TacticalCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(cap.title, style = MaterialTheme.typography.titleMedium)
                            StatusPill(status = capDiagStatus)
                        }
                        Text(cap.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Min API ${cap.minSdk}", style = MaterialTheme.typography.labelSmall)
                            OutlinedButton(
                                onClick = {
                                    if (cap.requiresConfirmation) {
                                        pendingConfirmCap = cap
                                    } else {
                                        val (_, msg) = shizukuManager.verifyAllowlistedOperation(cap.id)
                                        checkResult = msg
                                    }
                                }
                            ) {
                                Text("Verify")
                            }
                        }
                    }
                }
            }
        }
    }

    pendingConfirmCap?.let { cap ->
        AlertDialog(
            onDismissRequest = { pendingConfirmCap = null },
            title = { Text("Confirm Capability Check") },
            text = { Text("Verify '${cap.title}' under ${state.privilegeMode.label}? No system files or game data will be modified.") },
            confirmButton = {
                TextButton(onClick = {
                    val (_, msg) = shizukuManager.verifyAllowlistedOperation(cap.id)
                    checkResult = msg
                    pendingConfirmCap = null
                }) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmCap = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}
