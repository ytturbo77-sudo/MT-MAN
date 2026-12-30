package com.example

import com.example.core.common.DiagnosticStatus
import com.example.core.common.DiagnosticThresholds
import com.example.core.common.formatBytesMb
import com.example.core.common.formatDuration
import com.example.core.network.ConnectionInfo
import com.example.core.network.NetworkEngine
import com.example.core.network.NetworkProbeResult
import com.example.core.network.PresetEndpoints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MtManDiagnosticUnitTest {

    @Test
    fun `temperature thresholds classify accurately`() {
        assertEquals(DiagnosticStatus.NOT_AVAILABLE, DiagnosticThresholds.evaluateTemperature(null).first)
        assertEquals(DiagnosticStatus.EXCELLENT, DiagnosticThresholds.evaluateTemperature(32.5f).first)
        assertEquals(DiagnosticStatus.GOOD, DiagnosticThresholds.evaluateTemperature(39.0f).first)
        assertEquals(DiagnosticStatus.WARNING, DiagnosticThresholds.evaluateTemperature(42.5f).first)
        assertEquals(DiagnosticStatus.CRITICAL, DiagnosticThresholds.evaluateTemperature(45.2f).first)
    }

    @Test
    fun `ram ratio thresholds classify accurately`() {
        assertEquals(DiagnosticStatus.NOT_AVAILABLE, DiagnosticThresholds.evaluateRamRatio(0, 0).first)
        assertEquals(DiagnosticStatus.EXCELLENT, DiagnosticThresholds.evaluateRamRatio(4500, 8000).first)
        assertEquals(DiagnosticStatus.GOOD, DiagnosticThresholds.evaluateRamRatio(2500, 8000).first)
        assertEquals(DiagnosticStatus.WARNING, DiagnosticThresholds.evaluateRamRatio(1500, 8000).first)
        assertEquals(DiagnosticStatus.CRITICAL, DiagnosticThresholds.evaluateRamRatio(800, 8000).first)
    }

    @Test
    fun `battery power saver triggers warning even when charged`() {
        assertEquals(DiagnosticStatus.WARNING, DiagnosticThresholds.evaluateBatteryLevel(90, isPowerSave = true).first)
        assertEquals(DiagnosticStatus.EXCELLENT, DiagnosticThresholds.evaluateBatteryLevel(90, isPowerSave = false).first)
        assertEquals(DiagnosticStatus.CRITICAL, DiagnosticThresholds.evaluateBatteryLevel(10, isPowerSave = false).first)
    }

    @Test
    fun `endpoint host validator rejects invalid input`() {
        assertTrue(PresetEndpoints.isValidHost("1.1.1.1"))
        assertTrue(PresetEndpoints.isValidHost("speed.cloudflare.com"))
        assertFalse(PresetEndpoints.isValidHost(""))
        assertFalse(PresetEndpoints.isValidHost("bad host; rm -rf"))
        assertFalse(PresetEndpoints.isValidHost("a..b.com"))
    }

    @Test
    fun `network stats calculate avg min max jitter and packet loss`() {
        val probes = listOf(
            NetworkProbeResult(endpointHost = "1.1.1.1", connectionType = "Wi-Fi", latencyMs = 20.0, dnsLookupMs = 5.0, success = true),
            NetworkProbeResult(endpointHost = "1.1.1.1", connectionType = "Wi-Fi", latencyMs = 40.0, dnsLookupMs = 4.0, success = true),
            NetworkProbeResult(endpointHost = "1.1.1.1", connectionType = "Wi-Fi", latencyMs = null, dnsLookupMs = null, success = false, errorReason = "Timeout"),
            NetworkProbeResult(endpointHost = "1.1.1.1", connectionType = "Wi-Fi", latencyMs = 30.0, dnsLookupMs = 3.0, success = true)
        )
        val stats = NetworkEngine.calculateStats(
            probes = probes,
            connection = ConnectionInfo(isConnected = true, typeLabel = "Wi-Fi"),
            downloadMbps = 50.0,
            uploadMbps = 15.0
        )
        assertEquals(30.0, stats.avgLatencyMs!!, 0.01)
        assertEquals(20.0, stats.minLatencyMs!!, 0.01)
        assertEquals(40.0, stats.maxLatencyMs!!, 0.01)
        // diffs: |40-20|=20, |30-40|=10 -> mean 15.0
        assertEquals(15.0, stats.jitterMs!!, 0.01)
        assertEquals(25.0, stats.packetLossPercent!!, 0.01)
        assertEquals(1, stats.interruptionsCount)
        assertEquals(50.0, stats.latestDownloadMbps!!, 0.01)
    }

    @Test
    fun `network stats return NA when no probes ran`() {
        val stats = NetworkEngine.calculateStats(emptyList(), ConnectionInfo(), null, null)
        assertNull(stats.latestLatencyMs)
        assertNull(stats.jitterMs)
        assertEquals(DiagnosticStatus.NOT_AVAILABLE, stats.pingStatus)
    }

    @Test
    fun `formatting helpers work cleanly`() {
        assertEquals("512 MB", formatBytesMb(512L * 1024L * 1024L))
        assertEquals("2.00 GB", formatBytesMb(2L * 1024L * 1024L * 1024L))
        assertEquals("02:05", formatDuration(125_000L))
        assertEquals("1:01:05", formatDuration(3_665_000L))
    }
}
