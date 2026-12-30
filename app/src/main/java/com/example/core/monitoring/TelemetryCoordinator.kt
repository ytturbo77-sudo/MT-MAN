package com.example.core.monitoring

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.example.core.common.DiagnosticStatus
import com.example.core.common.UserPreferences
import com.example.core.database.DiagnosticRepository
import com.example.core.database.GamingSessionEntity
import com.example.core.database.NetworkRecordEntity
import com.example.core.database.OptimizationHistoryEntity
import com.example.core.database.PerformanceRecordEntity
import com.example.core.network.NetworkEngine
import com.example.core.network.NetworkProbeResult
import com.example.core.network.NetworkStatsSnapshot
import com.example.core.performance.PerformanceEngine
import com.example.core.performance.PerformanceSnapshot
import com.example.core.sensors.SensorEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class InstalledAppItem(
    val appName: String,
    val packageName: String,
    val isGameCategory: Boolean
)

data class ActiveSessionState(
    val sessionId: Long,
    val gameName: String,
    val packageName: String,
    val startedAtMs: Long,
    val elapsedMs: Long = 0L,
    val tempSamples: List<Float> = emptyList(),
    val ramSamples: List<Long> = emptyList(),
    val latencySamples: List<Double> = emptyList(),
    val jitterSamples: List<Double> = emptyList(),
    val failedProbes: Int = 0,
    val totalProbes: Int = 0
)

data class OptimizationRecommendation(
    val id: String,
    val title: String,
    val description: String,
    val severity: DiagnosticStatus,
    val actionLabel: String?,
    val targetSetting: OptimizationTarget
)

enum class OptimizationTarget {
    DISPLAY_REFRESH,
    BATTERY_SAVER,
    WIFI_SETTINGS,
    APP_INFO,
    COOL_DOWN_INFO
}

/**
 * Central real-time telemetry coordinator shared between UI screens and the floating Gaming HUD service.
 */
class TelemetryCoordinator(
    private val context: Context,
    private val performanceEngine: PerformanceEngine,
    private val networkEngine: NetworkEngine,
    private val sensorEngine: SensorEngine,
    private val repository: DiagnosticRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _performance = MutableStateFlow(performanceEngine.captureSnapshot())
    val performance: StateFlow<PerformanceSnapshot> = _performance.asStateFlow()

    private val _performanceHistory = MutableStateFlow<List<PerformanceSnapshot>>(emptyList())
    val performanceHistory: StateFlow<List<PerformanceSnapshot>> = _performanceHistory.asStateFlow()

    private val _networkStats = MutableStateFlow(
        NetworkEngine.calculateStats(emptyList(), networkEngine.getConnectionInfo(), null, null)
    )
    val networkStats: StateFlow<NetworkStatsSnapshot> = _networkStats.asStateFlow()

    private val _isProbing = MutableStateFlow(false)
    val isProbing: StateFlow<Boolean> = _isProbing.asStateFlow()

    private val _isSpeedTesting = MutableStateFlow(false)
    val isSpeedTesting: StateFlow<Boolean> = _isSpeedTesting.asStateFlow()

    private val _activeSession = MutableStateFlow<ActiveSessionState?>(null)
    val activeSession: StateFlow<ActiveSessionState?> = _activeSession.asStateFlow()

    private val _hudRunning = MutableStateFlow(false)
    val hudRunning: StateFlow<Boolean> = _hudRunning.asStateFlow()

    private val _appRenderFps = MutableStateFlow(0f)
    val appRenderFps: StateFlow<Float> = _appRenderFps.asStateFlow()

    private val probeBuffer = ArrayDeque<NetworkProbeResult>(60)
    private var lastDownloadMbps: Double? = null
    private var lastUploadMbps: Double? = null
    private var monitoringJob: Job? = null
    private var continuousNetJob: Job? = null

    private var currentPrefs = UserPreferences()
    private var persistCounter = 0

    fun updatePreferences(prefs: UserPreferences) {
        currentPrefs = prefs
    }

    fun updateAppRenderFps(fps: Float) {
        _appRenderFps.value = fps
    }

    fun setHudRunning(running: Boolean) {
        _hudRunning.value = running
    }

    fun startCoreMonitoring() {
        if (monitoringJob?.isActive == true) return
        monitoringJob = scope.launch {
            while (isActive) {
                val snap = performanceEngine.captureSnapshot(_appRenderFps.value)
                _performance.value = snap
                val hist = (_performanceHistory.value + snap).takeLast(60)
                _performanceHistory.value = hist

                // Refresh live connection info without spamming network sockets
                val conn = networkEngine.getConnectionInfo()
                _networkStats.value = NetworkEngine.calculateStats(
                    probeBuffer.toList(),
                    conn,
                    lastDownloadMbps,
                    lastUploadMbps
                )

                // Update active session counters & persist periodic samples
                val active = _activeSession.value
                if (active != null) {
                    val updated = active.copy(
                        elapsedMs = System.currentTimeMillis() - active.startedAtMs,
                        tempSamples = snap.batteryTempCelsius?.let { (active.tempSamples + it).takeLast(300) } ?: active.tempSamples,
                        ramSamples = (active.ramSamples + snap.availableRamBytes).takeLast(300)
                    )
                    _activeSession.value = updated
                }

                persistCounter++
                if (persistCounter % 5 == 0 || active != null) {
                    runCatching {
                        repository.recordPerformance(
                            PerformanceRecordEntity(
                                sessionId = active?.sessionId,
                                timestampMs = snap.timestampMs,
                                availableRamBytes = snap.availableRamBytes,
                                totalRamBytes = snap.totalRamBytes,
                                batteryTempCelsius = snap.batteryTempCelsius,
                                batteryPercent = snap.batteryPercent,
                                thermalStatusCode = snap.thermalStatusCode,
                                refreshRateHz = snap.currentRefreshRateHz,
                                appRenderFps = snap.appRenderFps,
                                isPowerSaveMode = snap.isPowerSaveMode,
                                isCharging = snap.isCharging
                            )
                        )
                    }
                }
                delay(currentPrefs.monitoringIntervalMs.coerceIn(500L, 10000L))
            }
        }
    }

    fun stopCoreMonitoring() {
        monitoringJob?.cancel()
        monitoringJob = null
    }

    fun toggleContinuousNetworkMonitor() {
        if (continuousNetJob?.isActive == true) {
            continuousNetJob?.cancel()
            continuousNetJob = null
            _isProbing.value = false
            return
        }
        continuousNetJob = scope.launch {
            _isProbing.value = true
            while (isActive) {
                executeProbeOnce()
                delay(2000L)
            }
            _isProbing.value = false
        }
    }

    fun stopContinuousNetworkMonitor() {
        continuousNetJob?.cancel()
        continuousNetJob = null
        _isProbing.value = false
    }

    fun runSingleNetworkProbe() {
        scope.launch {
            _isProbing.value = true
            executeProbeOnce()
            _isProbing.value = false
        }
    }

    private suspend fun executeProbeOnce() {
        val host = currentPrefs.selectedEndpointHost
        val port = currentPrefs.selectedEndpointPort
        val result = networkEngine.runSingleProbe(host, port)
        if (probeBuffer.size >= 60) probeBuffer.removeFirst()
        probeBuffer.addLast(result)

        val stats = NetworkEngine.calculateStats(
            probeBuffer.toList(),
            networkEngine.getConnectionInfo(),
            lastDownloadMbps,
            lastUploadMbps
        )
        _networkStats.value = stats

        val active = _activeSession.value
        if (active != null) {
            _activeSession.value = active.copy(
                latencySamples = result.latencyMs?.let { (active.latencySamples + it).takeLast(300) } ?: active.latencySamples,
                jitterSamples = stats.jitterMs?.let { (active.jitterSamples + it).takeLast(300) } ?: active.jitterSamples,
                failedProbes = active.failedProbes + if (!result.success) 1 else 0,
                totalProbes = active.totalProbes + 1
            )
        }

        runCatching {
            repository.recordNetwork(
                NetworkRecordEntity(
                    sessionId = active?.sessionId,
                    timestampMs = result.timestampMs,
                    endpointHost = result.endpointHost,
                    connectionType = result.connectionType,
                    latencyMs = result.latencyMs,
                    jitterMs = stats.jitterMs,
                    packetLossPercent = stats.packetLossPercent,
                    dnsLookupMs = result.dnsLookupMs,
                    downloadMbps = lastDownloadMbps,
                    uploadMbps = lastUploadMbps,
                    success = result.success,
                    errorReason = result.errorReason
                )
            )
        }
    }

    fun runSpeedTest(onResult: (String) -> Unit) {
        if (_isSpeedTesting.value) return
        scope.launch {
            _isSpeedTesting.value = true
            val downRes = networkEngine.measureDownloadMbps()
            downRes.onSuccess { lastDownloadMbps = it }
            val upRes = networkEngine.measureUploadMbps()
            upRes.onSuccess { lastUploadMbps = it }
            _networkStats.value = NetworkEngine.calculateStats(
                probeBuffer.toList(),
                networkEngine.getConnectionInfo(),
                lastDownloadMbps,
                lastUploadMbps
            )
            _isSpeedTesting.value = false
            val msg = buildString {
                append(downRes.fold({ String.format(java.util.Locale.US, "Down %.1f Mbps", it) }, { "Down failed (${it.message})" }))
                append(" • ")
                append(upRes.fold({ String.format(java.util.Locale.US, "Up %.1f Mbps", it) }, { "Up failed (${it.message})" }))
            }
            repository.logAudit("NETWORK", "SPEED_TEST", if (downRes.isSuccess || upRes.isSuccess) "OK" else "FAILED", msg)
            onResult(msg)
        }
    }

    fun resetNetworkBuffer() {
        probeBuffer.clear()
        lastDownloadMbps = null
        lastUploadMbps = null
        _networkStats.value = NetworkEngine.calculateStats(
            emptyList(),
            networkEngine.getConnectionInfo(),
            null,
            null
        )
    }

    suspend fun startGamingSession(app: InstalledAppItem): Long {
        val now = System.currentTimeMillis()
        val snap = performanceEngine.captureSnapshot(_appRenderFps.value)
        val hasGyro = sensorEngine.hasHardwareGyroscope()
        val id = repository.createSession(
            GamingSessionEntity(
                gameName = app.appName,
                packageName = app.packageName,
                startedAtMs = now,
                refreshRateHz = snap.currentRefreshRateHz,
                hasGyroscope = hasGyro,
                endpointLabel = "${currentPrefs.selectedEndpointName} (${currentPrefs.selectedEndpointHost})",
                status = "ACTIVE"
            )
        )
        _activeSession.value = ActiveSessionState(
            sessionId = id,
            gameName = app.appName,
            packageName = app.packageName,
            startedAtMs = now,
            tempSamples = listOfNotNull(snap.batteryTempCelsius),
            ramSamples = listOf(snap.availableRamBytes)
        )
        repository.logAudit("SESSION", "START", "OK", "Started session for ${app.appName}")
        return id
    }

    suspend fun stopGamingSession(): GamingSessionEntity? {
        val active = _activeSession.value ?: return null
        val end = System.currentTimeMillis()
        val snap = performanceEngine.captureSnapshot(_appRenderFps.value)
        val loss = if (active.totalProbes > 0) (active.failedProbes * 100.0) / active.totalProbes else null
        val completed = GamingSessionEntity(
            id = active.sessionId,
            gameName = active.gameName,
            packageName = active.packageName,
            startedAtMs = active.startedAtMs,
            endedAtMs = end,
            durationMs = (end - active.startedAtMs).coerceAtLeast(1000L),
            avgLatencyMs = active.latencySamples.takeIf { it.isNotEmpty() }?.average(),
            maxLatencyMs = active.latencySamples.maxOrNull(),
            minLatencyMs = active.latencySamples.minOrNull(),
            avgJitterMs = active.jitterSamples.takeIf { it.isNotEmpty() }?.average(),
            packetLossPercent = loss,
            avgTempCelsius = active.tempSamples.takeIf { it.isNotEmpty() }?.average()?.toFloat(),
            maxTempCelsius = active.tempSamples.maxOrNull(),
            avgAvailableRamBytes = active.ramSamples.takeIf { it.isNotEmpty() }?.average()?.toLong() ?: snap.availableRamBytes,
            minAvailableRamBytes = active.ramSamples.minOrNull() ?: snap.availableRamBytes,
            refreshRateHz = snap.currentRefreshRateHz,
            hasGyroscope = sensorEngine.hasHardwareGyroscope(),
            endpointLabel = "${currentPrefs.selectedEndpointName} (${currentPrefs.selectedEndpointHost})",
            status = "COMPLETED"
        )
        repository.updateSession(completed)
        repository.logAudit("SESSION", "STOP", "OK", "Completed session for ${active.gameName} (${completed.durationMs / 1000}s)")
        _activeSession.value = null
        return completed
    }

    fun getInstalledLaunchableApps(): List<InstalledAppItem> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
        }.getOrDefault(emptyList())

        return resolveInfos
            .mapNotNull { ri ->
                val ai = ri.activityInfo?.applicationInfo ?: return@mapNotNull null
                val pkg = ai.packageName
                if (pkg == context.packageName) return@mapNotNull null
                val label = ri.loadLabel(pm).toString().ifBlank { pkg }
                val isGame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ai.category == ApplicationInfo.CATEGORY_GAME
                } else {
                    @Suppress("DEPRECATION")
                    (ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                }
                InstalledAppItem(appName = label, packageName = pkg, isGameCategory = isGame)
            }
            .distinctBy { it.packageName }
            .sortedWith(compareByDescending<InstalledAppItem> { it.isGameCategory }.thenBy { it.appName.lowercase() })
    }

    fun buildOptimizationRecommendations(): List<OptimizationRecommendation> {
        val snap = _performance.value
        val net = _networkStats.value
        val list = mutableListOf<OptimizationRecommendation>()

        if (snap.isPowerSaveMode) {
            list.add(
                OptimizationRecommendation(
                    id = "power_save",
                    title = "Battery Saver Is Active",
                    description = "Android throttles background sync, CPU boost, and often caps display refresh rate to 60 Hz while Battery Saver is enabled.",
                    severity = DiagnosticStatus.WARNING,
                    actionLabel = "Open Battery Saver",
                    targetSetting = OptimizationTarget.BATTERY_SAVER
                )
            )
        }
        if ((snap.batteryTempCelsius ?: 0f) > 40f) {
            list.add(
                OptimizationRecommendation(
                    id = "thermal_cool",
                    title = "Elevated Device Temperature (${String.format(java.util.Locale.US, "%.1f°C", snap.batteryTempCelsius)})",
                    description = "Unplug fast charging during play, remove thick thermal cases, and lower screen brightness slightly to prevent thermal throttling.",
                    severity = if ((snap.batteryTempCelsius ?: 0f) > 44f) DiagnosticStatus.CRITICAL else DiagnosticStatus.WARNING,
                    actionLabel = null,
                    targetSetting = OptimizationTarget.COOL_DOWN_INFO
                )
            )
        }
        if (snap.currentRefreshRateHz < snap.maxSupportedRefreshRateHz - 2f && snap.maxSupportedRefreshRateHz > 60f) {
            list.add(
                OptimizationRecommendation(
                    id = "refresh_rate",
                    title = "Refresh Rate Below Panel Max (${snap.currentRefreshRateHz.toInt()} Hz / ${snap.maxSupportedRefreshRateHz.toInt()} Hz)",
                    description = "Your screen supports higher refresh modes. Enable High/Dynamic refresh rate in Display Settings if your game supports it.",
                    severity = DiagnosticStatus.GOOD,
                    actionLabel = "Display Settings",
                    targetSetting = OptimizationTarget.DISPLAY_REFRESH
                )
            )
        }
        if (snap.ramStatus == DiagnosticStatus.WARNING || snap.ramStatus == DiagnosticStatus.CRITICAL) {
            list.add(
                OptimizationRecommendation(
                    id = "ram_pressure",
                    title = "Low Available RAM (${String.format(java.util.Locale.US, "%.0f%%", snap.usedRamPercent)} used)",
                    description = "Manually close unused heavy apps via Recents. MT MAN never force-stops critical system services or promises artificial RAM boosts.",
                    severity = snap.ramStatus,
                    actionLabel = "App Info",
                    targetSetting = OptimizationTarget.APP_INFO
                )
            )
        }
        if (!net.connection.isConnected || net.pingStatus == DiagnosticStatus.WARNING || net.pingStatus == DiagnosticStatus.CRITICAL) {
            list.add(
                OptimizationRecommendation(
                    id = "network_stability",
                    title = "Network Latency or Connectivity Issue",
                    description = "Move closer to a 5 GHz Wi-Fi router or check background downloads. Apps cannot boost cellular RF signal strength.",
                    severity = if (!net.connection.isConnected) DiagnosticStatus.CRITICAL else net.pingStatus,
                    actionLabel = "Wi-Fi Settings",
                    targetSetting = OptimizationTarget.WIFI_SETTINGS
                )
            )
        }
        if (list.isEmpty()) {
            list.add(
                OptimizationRecommendation(
                    id = "all_clear",
                    title = "System Baseline Healthy",
                    description = "No thermal, battery saver, or memory warnings detected right now. You are ready to launch a monitored session.",
                    severity = DiagnosticStatus.EXCELLENT,
                    actionLabel = null,
                    targetSetting = OptimizationTarget.COOL_DOWN_INFO
                )
            )
        }
        return list
    }

    suspend fun recordOptimizationSnapshot(actionTitle: String, before: PerformanceSnapshot, note: String) {
        val after = performanceEngine.captureSnapshot(_appRenderFps.value)
        repository.recordOptimization(
            OptimizationHistoryEntity(
                actionTitle = actionTitle,
                beforeRamMb = before.availableRamBytes / (1024L * 1024L),
                afterRamMb = after.availableRamBytes / (1024L * 1024L),
                beforeTempC = before.batteryTempCelsius,
                afterTempC = after.batteryTempCelsius,
                beforeBatteryPct = before.batteryPercent,
                resultSummary = note
            )
        )
        repository.logAudit("OPTIMIZATION", actionTitle, "LOGGED", note)
    }
}
