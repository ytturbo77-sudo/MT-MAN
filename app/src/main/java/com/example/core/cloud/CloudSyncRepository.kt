package com.example.core.cloud

import android.content.Context
import com.example.R
import com.example.core.database.DeviceSnapshotEntity
import com.example.core.database.GamingSessionEntity
import com.example.core.database.UserProfileEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun sanitizeDocId(prefix: String, rawId: Long): String {
        val candidate = "${prefix}_${rawId}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return candidate.take(128).ifBlank { "${prefix}_0" }
    }

    suspend fun ensureUserProfile(displayName: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().ifBlank { "MT Player" }.take(80)
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeSessions(userId: String): Flow<List<CloudGamingSession>> = flow {
        val path = "users/$userId/sessions"
        emitAll(
            db.collection("users").document(userId).collection("sessions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudGamingSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfiles(userId: String): Flow<List<CloudSensitivityProfile>> = flow {
        val path = "users/$userId/profiles"
        emitAll(
            db.collection("users").document(userId).collection("profiles")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudSensitivityProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeDeviceSnapshots(userId: String): Flow<List<CloudDeviceSnapshot>> = flow {
        val path = "users/$userId/device_snapshots"
        emitAll(
            db.collection("users").document(userId).collection("device_snapshots")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudDeviceSnapshot::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun uploadSession(userId: String, session: GamingSessionEntity): Result<Unit> {
        val docId = sanitizeDocId("session", session.id)
        val path = "users/$userId/sessions/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val safeStatus = if (session.status == "ACTIVE") "ACTIVE" else "COMPLETED"
            val docRef = db.collection("users").document(uid).collection("sessions").document(docId)
            val existing = docRef.get().await()
            if (existing.exists() && existing.getString("status") == "COMPLETED") {
                return Result.success(Unit)
            }
            val payload = mapOf(
                "userId" to uid,
                "gameName" to session.gameName.trim().ifBlank { "Game" }.take(100),
                "packageName" to session.packageName.trim().ifBlank { "unknown.pkg" }.take(160),
                "durationMs" to session.durationMs.coerceIn(0L, 864_000_000L),
                "avgLatencyMs" to session.avgLatencyMs?.coerceIn(0.0, 60_000.0),
                "maxLatencyMs" to session.maxLatencyMs?.coerceIn(0.0, 60_000.0),
                "packetLossPercent" to session.packetLossPercent?.coerceIn(0.0, 100.0),
                "maxTempCelsius" to session.maxTempCelsius?.toDouble()?.coerceIn(-40.0, 120.0),
                "refreshRateHz" to session.refreshRateHz.toDouble().coerceIn(0.0, 500.0),
                "gyroAvailable" to session.hasGyroscope,
                "endpointLabel" to session.endpointLabel.take(100).ifBlank { null },
                "status" to safeStatus,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            if (!existing.exists()) {
                docRef.set(payload).await()
            } else {
                val updatePayload = payload.toMutableMap().apply {
                    remove("userId")
                    remove("packageName")
                    remove("gyroAvailable")
                    remove("createdAt")
                }
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun uploadProfile(userId: String, profile: UserProfileEntity): Result<Unit> {
        val docId = sanitizeDocId("profile", profile.id)
        val path = "users/$userId/profiles/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val docRef = db.collection("users").document(uid).collection("profiles").document(docId)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "profileName" to profile.profileName.trim().ifBlank { "Profile" }.take(64),
                    "gameTitle" to profile.gameTitle.trim().ifBlank { "Game" }.take(64),
                    "cameraSensitivity" to profile.cameraSensitivity.toDouble().coerceIn(1.0, 400.0),
                    "adsSensitivity" to profile.adsSensitivity.toDouble().coerceIn(1.0, 400.0),
                    "scope2xSensitivity" to profile.scope2xSensitivity.toDouble().coerceIn(1.0, 400.0),
                    "scope4xSensitivity" to profile.scope4xSensitivity.toDouble().coerceIn(1.0, 400.0),
                    "scope8xSensitivity" to profile.scope8xSensitivity.toDouble().coerceIn(1.0, 400.0),
                    "gyroSensitivity" to profile.gyroSensitivity.toDouble().coerceIn(1.0, 500.0),
                    "gyroEnabled" to profile.gyroEnabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "profileName" to profile.profileName.trim().ifBlank { "Profile" }.take(64),
                        "gameTitle" to profile.gameTitle.trim().ifBlank { "Game" }.take(64),
                        "cameraSensitivity" to profile.cameraSensitivity.toDouble().coerceIn(1.0, 400.0),
                        "adsSensitivity" to profile.adsSensitivity.toDouble().coerceIn(1.0, 400.0),
                        "scope2xSensitivity" to profile.scope2xSensitivity.toDouble().coerceIn(1.0, 400.0),
                        "scope4xSensitivity" to profile.scope4xSensitivity.toDouble().coerceIn(1.0, 400.0),
                        "scope8xSensitivity" to profile.scope8xSensitivity.toDouble().coerceIn(1.0, 400.0),
                        "gyroSensitivity" to profile.gyroSensitivity.toDouble().coerceIn(1.0, 500.0),
                        "gyroEnabled" to profile.gyroEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun uploadDeviceSnapshot(userId: String, snapshot: DeviceSnapshotEntity): Result<Unit> {
        val docId = sanitizeDocId("device", snapshot.id)
        val path = "users/$userId/device_snapshots/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val docRef = db.collection("users").document(uid).collection("device_snapshots").document(docId)
            val existing = docRef.get().await()
            if (existing.exists()) return Result.success(Unit)
            val payload = mapOf(
                "userId" to uid,
                "manufacturer" to snapshot.manufacturer.trim().ifBlank { "Unknown" }.take(64),
                "model" to snapshot.model.trim().ifBlank { "Device" }.take(80),
                "androidVersion" to snapshot.androidVersion.trim().ifBlank { "Unknown" }.take(24),
                "sdkInt" to snapshot.sdkInt.coerceIn(21, 60),
                "totalRamBytes" to snapshot.totalRamBytes.coerceIn(0L, 549_755_813_888L),
                "resolution" to snapshot.displayResolution.trim().ifBlank { "Unknown" }.take(48),
                "maxRefreshRateHz" to snapshot.maxRefreshRateHz.toDouble().coerceIn(0.0, 500.0),
                "gyroAvailable" to snapshot.hasGyroscope,
                "sensorCount" to snapshot.sensorCount.coerceIn(0, 100),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudSession(userId: String, sessionId: String): Result<Unit> {
        val path = "users/$userId/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            require(sessionId.isNotBlank())
            db.collection("users").document(uid).collection("sessions").document(sessionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudProfile(userId: String, profileId: String): Result<Unit> {
        val path = "users/$userId/profiles/$profileId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            require(profileId.isNotBlank())
            db.collection("users").document(uid).collection("profiles").document(profileId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
