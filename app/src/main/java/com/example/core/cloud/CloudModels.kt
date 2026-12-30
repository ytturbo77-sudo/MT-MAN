package com.example.core.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudGamingSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val gameName: String = "",
    val packageName: String = "",
    val durationMs: Long = 0L,
    val avgLatencyMs: Double? = null,
    val maxLatencyMs: Double? = null,
    val packetLossPercent: Double? = null,
    val maxTempCelsius: Double? = null,
    val refreshRateHz: Double = 0.0,
    val gyroAvailable: Boolean = false,
    val endpointLabel: String? = null,
    val status: String = "COMPLETED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSensitivityProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val profileName: String = "",
    val gameTitle: String = "",
    val cameraSensitivity: Double = 100.0,
    val adsSensitivity: Double = 80.0,
    val scope2xSensitivity: Double = 55.0,
    val scope4xSensitivity: Double = 35.0,
    val scope8xSensitivity: Double = 18.0,
    val gyroSensitivity: Double = 180.0,
    val gyroEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudDeviceSnapshot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val manufacturer: String = "",
    val model: String = "",
    val androidVersion: String = "",
    val sdkInt: Long = 0L,
    val totalRamBytes: Long = 0L,
    val resolution: String = "",
    val maxRefreshRateHz: Double = 0.0,
    val gyroAvailable: Boolean = false,
    val sensorCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
