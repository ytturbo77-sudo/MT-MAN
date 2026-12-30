package com.example.core.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

data class PermissionStatusItem(
    val id: String,
    val title: String,
    val description: String,
    val isGranted: Boolean,
    val isRequired: Boolean,
    val kind: PermissionKind
)

enum class PermissionKind {
    NORMAL_INSTALL,
    RUNTIME_NOTIFICATION,
    SPECIAL_OVERLAY,
    OPTIONAL_SETTINGS
}

object PermissionHelper {

    fun canDrawOverlays(context: Context): Boolean =
        Settings.canDrawOverlays(context)

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun inspectAll(context: Context): List<PermissionStatusItem> {
        return listOf(
            PermissionStatusItem(
                id = "internet",
                title = "Internet & Network State",
                description = "Used exclusively to run user-initiated latency, DNS, jitter, and speed diagnostics to the selected endpoint.",
                isGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.INTERNET) == PackageManager.PERMISSION_GRANTED,
                isRequired = true,
                kind = PermissionKind.NORMAL_INSTALL
            ),
            PermissionStatusItem(
                id = "overlay",
                title = "Display Over Other Apps",
                description = "Required only to show the floating Gaming HUD above running games.",
                isGranted = canDrawOverlays(context),
                isRequired = false,
                kind = PermissionKind.SPECIAL_OVERLAY
            ),
            PermissionStatusItem(
                id = "notifications",
                title = "Notifications",
                description = "Displays the persistent foreground service control notification while the Gaming HUD is active.",
                isGranted = hasNotificationPermission(context),
                isRequired = false,
                kind = PermissionKind.RUNTIME_NOTIFICATION
            ),
            PermissionStatusItem(
                id = "wifi_state",
                title = "Wi-Fi State",
                description = "Reads link speed and signal RSSI when connected to Wi-Fi networks.",
                isGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_WIFI_STATE) == PackageManager.PERMISSION_GRANTED,
                isRequired = false,
                kind = PermissionKind.NORMAL_INSTALL
            )
        )
    }

    fun openOverlayPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openAppSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openDisplaySettings(context: Context) {
        val intent = Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openBatterySaverSettings(context: Context) {
        val intent = Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openWifiSettings(context: Context) {
        val intent = Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}
