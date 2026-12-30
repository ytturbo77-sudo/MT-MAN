package com.example.feature.cloud

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.cloud.CloudDeviceSnapshot
import com.example.core.cloud.CloudGamingSession
import com.example.core.cloud.CloudSensitivityProfile
import com.example.core.cloud.CloudSyncRepository
import com.example.core.cloud.CloudUiState
import com.example.core.database.DeviceSnapshotEntity
import com.example.core.database.GamingSessionEntity
import com.example.core.database.UserProfileEntity
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CloudSyncViewModel(
    private val repository: CloudSyncRepository,
    private val currentUserId: String,
    private val initialDisplayName: String
) : ViewModel() {

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(initialDisplayName)
        }
    }

    val cloudSessions: StateFlow<CloudUiState<List<CloudGamingSession>>> =
        repository.observeSessions(currentUserId)
            .map<List<CloudGamingSession>, CloudUiState<List<CloudGamingSession>>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(CloudUiState.Error(rootError.message ?: "Failed to load cloud sessions"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = CloudUiState.Loading
            )

    val cloudProfiles: StateFlow<CloudUiState<List<CloudSensitivityProfile>>> =
        repository.observeProfiles(currentUserId)
            .map<List<CloudSensitivityProfile>, CloudUiState<List<CloudSensitivityProfile>>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(CloudUiState.Error(rootError.message ?: "Failed to load cloud profiles"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = CloudUiState.Loading
            )

    val cloudDeviceSnapshots: StateFlow<CloudUiState<List<CloudDeviceSnapshot>>> =
        repository.observeDeviceSnapshots(currentUserId)
            .map<List<CloudDeviceSnapshot>, CloudUiState<List<CloudDeviceSnapshot>>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(CloudUiState.Error(rootError.message ?: "Failed to load cloud device snapshots"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = CloudUiState.Loading
            )

    fun syncAllLocalToCloud(
        sessions: List<GamingSessionEntity>,
        profiles: List<UserProfileEntity>,
        snapshots: List<DeviceSnapshotEntity>
    ) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            var ok = 0
            var fail = 0
            sessions.forEach { s ->
                if (repository.uploadSession(currentUserId, s).isSuccess) ok++ else fail++
            }
            profiles.forEach { p ->
                if (repository.uploadProfile(currentUserId, p).isSuccess) ok++ else fail++
            }
            snapshots.forEach { d ->
                if (repository.uploadDeviceSnapshot(currentUserId, d).isSuccess) ok++ else fail++
            }
            _isSyncing.value = false
            _syncMessage.value = if (fail == 0) {
                "Synced $ok record(s) securely to Firestore."
            } else {
                "Synced $ok record(s), $fail failed (see FirestoreError log)."
            }
        }
    }

    fun deleteCloudSession(sessionId: String) {
        viewModelScope.launch {
            repository.deleteCloudSession(currentUserId, sessionId)
                .onSuccess { _syncMessage.value = "Deleted session from cloud." }
                .onFailure { _syncMessage.value = "Delete failed: ${it.message}" }
        }
    }

    fun deleteCloudProfile(profileId: String) {
        viewModelScope.launch {
            repository.deleteCloudProfile(currentUserId, profileId)
                .onSuccess { _syncMessage.value = "Deleted profile from cloud." }
                .onFailure { _syncMessage.value = "Delete failed: ${it.message}" }
        }
    }
}
