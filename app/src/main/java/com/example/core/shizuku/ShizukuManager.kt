package com.example.core.shizuku

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku

enum class ShizukuConnectionState(val label: String) {
    CONNECTED("Connected"),
    PERMISSION_REQUIRED("Permission Required"),
    SERVICE_STOPPED("Service Stopped"),
    DISCONNECTED("Not Installed"),
    UNSUPPORTED("Unsupported")
}

enum class ShizukuPrivilegeMode(val label: String) {
    ROOT("ROOT (UID 0)"),
    ADB("ADB Shell (UID 2000 — NOT Root)"),
    UNKNOWN("Unknown")
}

enum class ShizukuCapabilityStatus(val label: String) {
    AVAILABLE("Available"),
    UNAVAILABLE("Unavailable"),
    PERMISSION_DENIED("Permission Denied")
}

data class ShizukuCapability(
    val id: String,
    val title: String,
    val description: String,
    val minSdk: Int,
    val status: ShizukuCapabilityStatus,
    val requiresConfirmation: Boolean = false
)

data class ShizukuState(
    val isPackageInstalled: Boolean = false,
    val connectionState: ShizukuConnectionState = ShizukuConnectionState.DISCONNECTED,
    val privilegeMode: ShizukuPrivilegeMode = ShizukuPrivilegeMode.UNKNOWN,
    val shizukuVersion: Int? = null,
    val serverUid: Int? = null,
    val capabilities: List<ShizukuCapability> = emptyList(),
    val lastStatusMessage: String = "Tap Refresh to verify Shizuku status."
)

/**
 * Safe official Shizuku API integration.
 * Strictly read-only / allowlisted capability checks. Never executes arbitrary shell commands,
 * never accesses private game files, and never advertises ADB mode as ROOT.
 */
class ShizukuManager(
    private val context: Context,
    private val onAuditEvent: (action: String, result: String, details: String) -> Unit
) {
    private val _state = MutableStateFlow(ShizukuState())
    val state: StateFlow<ShizukuState> = _state.asStateFlow()

    private val requestCode = 4042

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshState("Shizuku binder connected.")
        onAuditEvent("BINDER_RECEIVED", "OK", "Shizuku service binder became available")
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        refreshState("Shizuku binder disconnected (service stopped).")
        onAuditEvent("BINDER_DEAD", "WARN", "Shizuku service binder died")
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { code, grantResult ->
        if (code == requestCode) {
            val granted = grantResult == PackageManager.PERMISSION_GRANTED
            refreshState(if (granted) "Shizuku permission granted." else "Shizuku permission denied by user.")
            onAuditEvent(
                "PERMISSION_RESULT",
                if (granted) "GRANTED" else "DENIED",
                "User responded to Shizuku permission dialog"
            )
        }
    }

    private var listenersRegistered = false

    fun registerListeners() {
        if (listenersRegistered) return
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
            listenersRegistered = true
        }.onFailure {
            _state.value = _state.value.copy(
                connectionState = ShizukuConnectionState.UNSUPPORTED,
                lastStatusMessage = "Shizuku listener init failed: ${it.javaClass.simpleName}"
            )
        }
        refreshState()
    }

    fun unregisterListeners() {
        if (!listenersRegistered) return
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        }
        listenersRegistered = false
    }

    fun refreshState(statusMessageOverride: String? = null) {
        val installed = isShizukuAppInstalled()
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

        if (!binderAlive) {
            val conn = if (installed) {
                ShizukuConnectionState.SERVICE_STOPPED
            } else {
                ShizukuConnectionState.DISCONNECTED
            }
            val msg = statusMessageOverride ?: if (installed) {
                "Shizuku is installed but the service is not running. Start it via Wireless Debugging (ADB) or root."
            } else {
                "Shizuku app (moe.shizuku.privileged.api) is not installed. MT MAN still works normally with public Android APIs."
            }
            _state.value = ShizukuState(
                isPackageInstalled = installed,
                connectionState = conn,
                privilegeMode = ShizukuPrivilegeMode.UNKNOWN,
                shizukuVersion = null,
                serverUid = null,
                capabilities = buildCapabilities(conn, ShizukuPrivilegeMode.UNKNOWN),
                lastStatusMessage = msg
            )
            return
        }

        val version = runCatching { Shizuku.getVersion() }.getOrNull()
        val preV11 = runCatching { Shizuku.isPreV11() }.getOrDefault(false)
        if (preV11) {
            _state.value = ShizukuState(
                isPackageInstalled = installed,
                connectionState = ShizukuConnectionState.UNSUPPORTED,
                privilegeMode = ShizukuPrivilegeMode.UNKNOWN,
                shizukuVersion = version,
                serverUid = null,
                capabilities = buildCapabilities(ShizukuConnectionState.UNSUPPORTED, ShizukuPrivilegeMode.UNKNOWN),
                lastStatusMessage = "Detected legacy pre-v11 Shizuku. Please update Shizuku."
            )
            return
        }

        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        if (!granted) {
            _state.value = ShizukuState(
                isPackageInstalled = installed,
                connectionState = ShizukuConnectionState.PERMISSION_REQUIRED,
                privilegeMode = ShizukuPrivilegeMode.UNKNOWN,
                shizukuVersion = version,
                serverUid = null,
                capabilities = buildCapabilities(ShizukuConnectionState.PERMISSION_REQUIRED, ShizukuPrivilegeMode.UNKNOWN),
                lastStatusMessage = statusMessageOverride ?: "Shizuku service is running. Grant permission to MT MAN to inspect privileged read-only capabilities."
            )
            return
        }

        val uid = runCatching { Shizuku.getUid() }.getOrNull()
        val mode = when (uid) {
            0 -> ShizukuPrivilegeMode.ROOT
            2000 -> ShizukuPrivilegeMode.ADB
            else -> ShizukuPrivilegeMode.UNKNOWN
        }
        val msg = statusMessageOverride ?: when (mode) {
            ShizukuPrivilegeMode.ROOT -> "Connected with ROOT UID 0. Still restricted to MT MAN allowlisted diagnostics."
            ShizukuPrivilegeMode.ADB -> "Connected in ADB mode (UID 2000). Note: ADB is NOT root access."
            ShizukuPrivilegeMode.UNKNOWN -> "Connected to Shizuku (UID ${uid ?: "?"})."
        }

        _state.value = ShizukuState(
            isPackageInstalled = installed,
            connectionState = ShizukuConnectionState.CONNECTED,
            privilegeMode = mode,
            shizukuVersion = version,
            serverUid = uid,
            capabilities = buildCapabilities(ShizukuConnectionState.CONNECTED, mode),
            lastStatusMessage = msg
        )
    }

    fun requestPermission() {
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!alive) {
            refreshState("Cannot request permission: Shizuku service is not running.")
            onAuditEvent("REQUEST_PERMISSION", "SKIPPED", "Binder not alive")
            return
        }
        runCatching {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                refreshState("Permission already granted.")
            } else {
                Shizuku.requestPermission(requestCode)
                onAuditEvent("REQUEST_PERMISSION", "PROMPTED", "Opened Shizuku consent dialog")
            }
        }.onFailure {
            refreshState("Permission request failed: ${it.javaClass.simpleName}")
            onAuditEvent("REQUEST_PERMISSION", "ERROR", it.message ?: it.javaClass.simpleName)
        }
    }

    /**
     * Allowlisted read-only verification check demonstrating pre-flight validation.
     * Executes zero arbitrary shell commands.
     */
    fun verifyAllowlistedOperation(operationId: String): Pair<Boolean, String> {
        val current = _state.value
        if (current.connectionState != ShizukuConnectionState.CONNECTED) {
            val msg = "Blocked: Shizuku is ${current.connectionState.label}."
            onAuditEvent("ALLOWLIST_CHECK:$operationId", "DENIED", msg)
            return false to msg
        }
        val cap = current.capabilities.firstOrNull { it.id == operationId }
            ?: run {
                val msg = "Blocked: Operation '$operationId' is not in MT MAN's allowlist."
                onAuditEvent("ALLOWLIST_CHECK:$operationId", "BLOCKED", msg)
                return false to msg
            }
        if (Build.VERSION.SDK_INT < cap.minSdk) {
            val msg = "Blocked: Requires Android API ${cap.minSdk}+ (device is API ${Build.VERSION.SDK_INT})."
            onAuditEvent("ALLOWLIST_CHECK:$operationId", "UNSUPPORTED", msg)
            return false to msg
        }
        val msg = "Verified: ${cap.title} (${current.privilegeMode.label}, API ${Build.VERSION.SDK_INT})."
        onAuditEvent("ALLOWLIST_CHECK:$operationId", "VERIFIED", msg)
        return true to msg
    }

    private fun isShizukuAppInstalled(): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        }.getOrDefault(false)
    }

    private fun buildCapabilities(
        conn: ShizukuConnectionState,
        mode: ShizukuPrivilegeMode
    ): List<ShizukuCapability> {
        fun capStatus(minSdk: Int, requiresRoot: Boolean = false): ShizukuCapabilityStatus {
            if (Build.VERSION.SDK_INT < minSdk) return ShizukuCapabilityStatus.UNAVAILABLE
            return when (conn) {
                ShizukuConnectionState.CONNECTED ->
                    if (requiresRoot && mode != ShizukuPrivilegeMode.ROOT) {
                        ShizukuCapabilityStatus.UNAVAILABLE
                    } else {
                        ShizukuCapabilityStatus.AVAILABLE
                    }
                ShizukuConnectionState.PERMISSION_REQUIRED -> ShizukuCapabilityStatus.PERMISSION_DENIED
                else -> ShizukuCapabilityStatus.UNAVAILABLE
            }
        }

        return listOf(
            ShizukuCapability(
                id = "read_binder_info",
                title = "Read Binder & Server UID",
                description = "Verifies whether Shizuku runs under ADB (UID 2000) or ROOT (UID 0).",
                minSdk = Build.VERSION_CODES.N,
                status = capStatus(Build.VERSION_CODES.N)
            ),
            ShizukuCapability(
                id = "display_metrics_verify",
                title = "Extended Display Mode Check",
                description = "Read-only verification of active display refresh modes and limits.",
                minSdk = Build.VERSION_CODES.O,
                status = capStatus(Build.VERSION_CODES.O)
            ),
            ShizukuCapability(
                id = "thermal_headroom_inspect",
                title = "Extended Thermal API Check",
                description = "Cross-checks system thermal throttling state on supported API 29+ devices.",
                minSdk = Build.VERSION_CODES.Q,
                status = capStatus(Build.VERSION_CODES.Q)
            ),
            ShizukuCapability(
                id = "root_only_diagnostics",
                title = "Root-Only Diagnostics",
                description = "Explicitly unavailable in ADB mode. Never bypassed or spoofed.",
                minSdk = Build.VERSION_CODES.N,
                status = capStatus(Build.VERSION_CODES.N, requiresRoot = true),
                requiresConfirmation = true
            )
        )
    }

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    }
}
