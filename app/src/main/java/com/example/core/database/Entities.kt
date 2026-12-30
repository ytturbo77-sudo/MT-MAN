package com.example.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "device_snapshots")
data class DeviceSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdkInt: Int,
    val abiList: String,
    val totalRamBytes: Long,
    val totalStorageBytes: Long,
    val displayResolution: String,
    val maxRefreshRateHz: Float,
    val hasGyroscope: Boolean,
    val sensorCount: Int,
    val recordedAtMs: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "gaming_sessions")
data class GamingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val gameName: String,
    val packageName: String,
    val startedAtMs: Long,
    val endedAtMs: Long = 0L,
    val durationMs: Long = 0L,
    val avgLatencyMs: Double? = null,
    val maxLatencyMs: Double? = null,
    val minLatencyMs: Double? = null,
    val avgJitterMs: Double? = null,
    val packetLossPercent: Double? = null,
    val avgTempCelsius: Float? = null,
    val maxTempCelsius: Float? = null,
    val avgAvailableRamBytes: Long = 0L,
    val minAvailableRamBytes: Long = 0L,
    val refreshRateHz: Float = 0f,
    val hasGyroscope: Boolean = false,
    val endpointLabel: String = "",
    val limitationsNote: String = "3rd-party game FPS unavailable via standard public Android APIs.",
    val status: String = "COMPLETED"
)

@Serializable
@Entity(tableName = "performance_records")
data class PerformanceRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long? = null,
    val timestampMs: Long = System.currentTimeMillis(),
    val availableRamBytes: Long,
    val totalRamBytes: Long,
    val batteryTempCelsius: Float?,
    val batteryPercent: Int?,
    val thermalStatusCode: Int,
    val refreshRateHz: Float,
    val appRenderFps: Float,
    val isPowerSaveMode: Boolean,
    val isCharging: Boolean
)

@Serializable
@Entity(tableName = "network_records")
data class NetworkRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long? = null,
    val timestampMs: Long = System.currentTimeMillis(),
    val endpointHost: String,
    val connectionType: String,
    val latencyMs: Double?,
    val jitterMs: Double?,
    val packetLossPercent: Double?,
    val dnsLookupMs: Double?,
    val downloadMbps: Double?,
    val uploadMbps: Double?,
    val success: Boolean,
    val errorReason: String? = null
)

@Serializable
@Entity(tableName = "sensor_diagnostics")
data class SensorDiagnosticEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long = System.currentTimeMillis(),
    val sensorTypeName: String,
    val sensorName: String,
    val vendor: String,
    val isAvailable: Boolean,
    val resolution: Float,
    val maxRange: Float,
    val noiseStdDev: Float? = null,
    val sampleRateHz: Float? = null,
    val status: String
)

@Serializable
@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileName: String,
    val gameTitle: String,
    val cameraSensitivity: Float = 100f,
    val adsSensitivity: Float = 80f,
    val scope2xSensitivity: Float = 55f,
    val scope4xSensitivity: Float = 35f,
    val scope8xSensitivity: Float = 18f,
    val gyroSensitivity: Float = 180f,
    val gyroEnabled: Boolean = false,
    val notes: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "optimization_history")
data class OptimizationHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long = System.currentTimeMillis(),
    val actionTitle: String,
    val beforeRamMb: Long,
    val afterRamMb: Long,
    val beforeTempC: Float?,
    val afterTempC: Float?,
    val beforeBatteryPct: Int?,
    val resultSummary: String
)

@Serializable
@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long = System.currentTimeMillis(),
    val category: String,
    val action: String,
    val result: String,
    val details: String
)
