package com.example.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.SystemClock
import com.example.core.common.DiagnosticStatus
import com.example.core.common.DiagnosticThresholds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class DiagnosticEndpoint(
    val name: String,
    val host: String,
    val port: Int,
    val region: String
)

object PresetEndpoints {
    val ALL = listOf(
        DiagnosticEndpoint("Cloudflare DNS", "1.1.1.1", 443, "Global Anycast"),
        DiagnosticEndpoint("Google DNS", "8.8.8.8", 443, "Global Anycast"),
        DiagnosticEndpoint("Quad9 DNS", "9.9.9.9", 443, "Global Anycast"),
        DiagnosticEndpoint("Cloudflare Speed", "speed.cloudflare.com", 443, "Global CDN")
    )

    private val HOST_PATTERN = Regex("^[a-zA-Z0-9.-]{1,128}$")

    fun isValidHost(host: String): Boolean {
        val trimmed = host.trim()
        return trimmed.isNotEmpty() && HOST_PATTERN.matches(trimmed) && !trimmed.contains("..")
    }
}

data class ConnectionInfo(
    val isConnected: Boolean = false,
    val typeLabel: String = "Offline",
    val downLinkKbps: Int = 0,
    val upLinkKbps: Int = 0,
    val wifiRssiDbm: Int? = null,
    val wifiLinkSpeedMbps: Int? = null,
    val isMetered: Boolean = false,
    val isValidated: Boolean = false
)

data class NetworkProbeResult(
    val timestampMs: Long = System.currentTimeMillis(),
    val endpointHost: String,
    val connectionType: String,
    val latencyMs: Double?,
    val dnsLookupMs: Double?,
    val success: Boolean,
    val errorReason: String? = null
)

data class NetworkStatsSnapshot(
    val connection: ConnectionInfo = ConnectionInfo(),
    val latestLatencyMs: Double? = null,
    val avgLatencyMs: Double? = null,
    val minLatencyMs: Double? = null,
    val maxLatencyMs: Double? = null,
    val jitterMs: Double? = null,
    val packetLossPercent: Double? = null,
    val latestDnsMs: Double? = null,
    val latestDownloadMbps: Double? = null,
    val latestUploadMbps: Double? = null,
    val samplesCount: Int = 0,
    val interruptionsCount: Int = 0,
    val latencyHistory: List<Double> = emptyList(),
    val pingStatus: DiagnosticStatus = DiagnosticStatus.NOT_AVAILABLE,
    val pingExplanation: String = "",
    val jitterStatus: DiagnosticStatus = DiagnosticStatus.NOT_AVAILABLE,
    val jitterExplanation: String = "",
    val lossStatus: DiagnosticStatus = DiagnosticStatus.NOT_AVAILABLE,
    val lossExplanation: String = ""
)

class NetworkEngine(private val context: Context) {

    private val connectivityManager = context.getSystemService(ConnectivityManager::class.java)
    private val wifiManager = context.applicationContext.getSystemService(WifiManager::class.java)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    fun getConnectionInfo(): ConnectionInfo {
        val cm = connectivityManager ?: return ConnectionInfo()
        val activeNetwork = cm.activeNetwork ?: return ConnectionInfo()
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return ConnectionInfo()

        val type = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) -> "Bluetooth"
            else -> "Other"
        }

        val isConnected = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val isMetered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)

        var rssi: Int? = null
        var linkSpeed: Int? = null
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            runCatching {
                @Suppress("DEPRECATION")
                val info = wifiManager?.connectionInfo
                if (info != null) {
                    if (info.rssi in -120..-1) rssi = info.rssi
                    if (info.linkSpeed > 0) linkSpeed = info.linkSpeed
                }
            }
        }

        return ConnectionInfo(
            isConnected = isConnected,
            typeLabel = if (isConnected) type else "Offline",
            downLinkKbps = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0),
            upLinkKbps = caps.linkUpstreamBandwidthKbps.coerceAtLeast(0),
            wifiRssiDbm = rssi,
            wifiLinkSpeedMbps = linkSpeed,
            isMetered = isMetered,
            isValidated = isValidated
        )
    }

    /**
     * Performs a real DNS lookup timing + TCP connect RTT probe against the specified host:port.
     * Note: Measures round-trip time to this diagnostic endpoint, NOT a game server's private IP.
     */
    suspend fun runSingleProbe(host: String, port: Int, timeoutMs: Int = 2500): NetworkProbeResult =
        withContext(Dispatchers.IO) {
            val safeHost = host.trim()
            val conn = getConnectionInfo()
            if (!PresetEndpoints.isValidHost(safeHost)) {
                return@withContext NetworkProbeResult(
                    endpointHost = safeHost,
                    connectionType = conn.typeLabel,
                    latencyMs = null,
                    dnsLookupMs = null,
                    success = false,
                    errorReason = "Invalid hostname or IP format"
                )
            }
            if (!conn.isConnected) {
                return@withContext NetworkProbeResult(
                    endpointHost = safeHost,
                    connectionType = "Offline",
                    latencyMs = null,
                    dnsLookupMs = null,
                    success = false,
                    errorReason = "No active internet connection"
                )
            }

            var dnsMs: Double? = null
            val resolvedAddress: InetAddress = try {
                val dnsStart = SystemClock.elapsedRealtimeNanos()
                val addr = InetAddress.getByName(safeHost)
                val dnsEnd = SystemClock.elapsedRealtimeNanos()
                dnsMs = (dnsEnd - dnsStart) / 1_000_000.0
                addr
            } catch (e: Exception) {
                return@withContext NetworkProbeResult(
                    endpointHost = safeHost,
                    connectionType = conn.typeLabel,
                    latencyMs = null,
                    dnsLookupMs = null,
                    success = false,
                    errorReason = "DNS lookup failed: ${e.javaClass.simpleName}"
                )
            }

            return@withContext try {
                Socket().use { socket ->
                    val start = SystemClock.elapsedRealtimeNanos()
                    socket.connect(InetSocketAddress(resolvedAddress, port.coerceIn(1, 65535)), timeoutMs)
                    val end = SystemClock.elapsedRealtimeNanos()
                    val rttMs = (end - start) / 1_000_000.0
                    NetworkProbeResult(
                        endpointHost = safeHost,
                        connectionType = conn.typeLabel,
                        latencyMs = rttMs,
                        dnsLookupMs = dnsMs,
                        success = true
                    )
                }
            } catch (e: Exception) {
                NetworkProbeResult(
                    endpointHost = safeHost,
                    connectionType = conn.typeLabel,
                    latencyMs = null,
                    dnsLookupMs = dnsMs,
                    success = false,
                    errorReason = e.message?.take(80) ?: e.javaClass.simpleName
                )
            }
        }

    /**
     * Bounded real HTTPS download speed measurement (~1 MB payload from Cloudflare Speed endpoint).
     * Returns Mbps or null on network error/offline.
     */
    suspend fun measureDownloadMbps(): Result<Double> = withContext(Dispatchers.IO) {
        if (!getConnectionInfo().isConnected) {
            return@withContext Result.failure(IllegalStateException("Device is offline"))
        }
        runCatching {
            val request = Request.Builder()
                .url("https://speed.cloudflare.com/__down?bytes=1048576")
                .header("Cache-Control", "no-cache")
                .build()
            val startNs = SystemClock.elapsedRealtimeNanos()
            var totalBytes = 0L
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val body = response.body ?: error("Empty response")
                val buffer = ByteArray(16 * 1024)
                body.byteStream().use { stream ->
                    while (true) {
                        val read = stream.read(buffer)
                        if (read == -1) break
                        totalBytes += read
                    }
                }
            }
            val elapsedSec = ((SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000_000.0).coerceAtLeast(0.001)
            (totalBytes * 8.0) / (elapsedSec * 1_000_000.0)
        }
    }

    /**
     * Bounded real HTTPS upload speed measurement (256 KB payload to Cloudflare Speed endpoint).
     */
    suspend fun measureUploadMbps(): Result<Double> = withContext(Dispatchers.IO) {
        if (!getConnectionInfo().isConnected) {
            return@withContext Result.failure(IllegalStateException("Device is offline"))
        }
        runCatching {
            val payload = ByteArray(256 * 1024) { 0x42 }
            val request = Request.Builder()
                .url("https://speed.cloudflare.com/__up")
                .post(payload.toRequestBody("application/octet-stream".toMediaType()))
                .build()
            val startNs = SystemClock.elapsedRealtimeNanos()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
            }
            val elapsedSec = ((SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000_000.0).coerceAtLeast(0.001)
            (payload.size * 8.0) / (elapsedSec * 1_000_000.0)
        }
    }

    companion object {
        fun calculateStats(
            probes: List<NetworkProbeResult>,
            connection: ConnectionInfo,
            downloadMbps: Double?,
            uploadMbps: Double?
        ): NetworkStatsSnapshot {
            if (probes.isEmpty()) {
                return NetworkStatsSnapshot(
                    connection = connection,
                    latestDownloadMbps = downloadMbps,
                    latestUploadMbps = uploadMbps,
                    pingStatus = DiagnosticStatus.NOT_AVAILABLE,
                    pingExplanation = "Run a diagnostic probe to measure RTT latency.",
                    jitterStatus = DiagnosticStatus.NOT_AVAILABLE,
                    jitterExplanation = "Jitter requires at least 2 valid samples.",
                    lossStatus = DiagnosticStatus.NOT_AVAILABLE,
                    lossExplanation = "No probe packets sent yet."
                )
            }
            val successful = probes.mapNotNull { it.latencyMs }
            val failedCount = probes.count { !it.success }
            val lossPct = (failedCount.toDouble() / probes.size.toDouble()) * 100.0
            val jitter = if (successful.size >= 2) {
                var diffSum = 0.0
                for (i in 1 until successful.size) {
                    diffSum += abs(successful[i] - successful[i - 1])
                }
                diffSum / (successful.size - 1)
            } else null

            val latestLatency = successful.lastOrNull()
            val avg = if (successful.isNotEmpty()) successful.average() else null
            val min = successful.minOrNull()
            val max = successful.maxOrNull()
            val latestDns = probes.lastOrNull { it.dnsLookupMs != null }?.dnsLookupMs

            val (pStatus, pReason) = DiagnosticThresholds.evaluatePing(latestLatency)
            val (jStatus, jReason) = DiagnosticThresholds.evaluateJitter(jitter)
            val (lStatus, lReason) = DiagnosticThresholds.evaluatePacketLoss(lossPct)

            return NetworkStatsSnapshot(
                connection = connection,
                latestLatencyMs = latestLatency,
                avgLatencyMs = avg,
                minLatencyMs = min,
                maxLatencyMs = max,
                jitterMs = jitter,
                packetLossPercent = lossPct,
                latestDnsMs = latestDns,
                latestDownloadMbps = downloadMbps,
                latestUploadMbps = uploadMbps,
                samplesCount = probes.size,
                interruptionsCount = failedCount,
                latencyHistory = successful.takeLast(40),
                pingStatus = pStatus,
                pingExplanation = pReason,
                jitterStatus = jStatus,
                jitterExplanation = jReason,
                lossStatus = lStatus,
                lossExplanation = lReason
            )
        }
    }
}
