package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.cloud.CloudSyncRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface CloudSyncStatus {
    data object Idle : CloudSyncStatus
    data object Syncing : CloudSyncStatus
    data class Synced(val uploaded: Int, val downloaded: Int) : CloudSyncStatus
    data class Error(val message: String) : CloudSyncStatus
}

data class CloudSyncUiState(
    val status: CloudSyncStatus = CloudSyncStatus.Idle,
    val lastSyncedAtMs: Long? = null
)

@OptIn(FlowPreview::class)
class CloudSyncViewModel(
    private val repository: CloudSyncRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CloudSyncUiState(
            lastSyncedAtMs = repository.getLastSyncedAtMs(currentUserId).takeIf { it > 0L }
        )
    )
    val uiState: StateFlow<CloudSyncUiState> = _uiState.asStateFlow()

    init {
        syncNow()
        observeRemoteChanges()
        observeLocalMutations()
    }

    @Volatile
    private var pendingResync = false

    fun syncNow() {
        if (_uiState.value.status is CloudSyncStatus.Syncing) {
            pendingResync = true
            return
        }
        _uiState.update { it.copy(status = CloudSyncStatus.Syncing) }
        viewModelScope.launch {
            repository.syncNow(currentUserId)
                .onSuccess { summary ->
                    _uiState.update {
                        it.copy(
                            status = CloudSyncStatus.Synced(
                                uploaded = summary.uploadedCount,
                                downloaded = summary.downloadedCount
                            ),
                            lastSyncedAtMs = summary.syncedAtMs
                        )
                    }
                }
                .onFailure { error ->
                    val message = error.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Could not sync with cloud. Changes stay saved on this device."
                    _uiState.update { it.copy(status = CloudSyncStatus.Error(message)) }
                }
            if (pendingResync) {
                pendingResync = false
                syncNow()
            }
        }
    }

    private fun observeRemoteChanges() {
        viewModelScope.launch {
            repository.observeRemoteRevision(currentUserId)
                .distinctUntilChanged()
                .drop(1)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError != null) {
                        _uiState.update {
                            it.copy(
                                status = CloudSyncStatus.Error(
                                    fsError.localizedMessage ?: "Cloud sync listener interrupted."
                                )
                            )
                        }
                    } else if (error is CancellationException) {
                        throw error
                    } else {
                        _uiState.update {
                            it.copy(
                                status = CloudSyncStatus.Error(
                                    error.localizedMessage ?: "Cloud sync listener interrupted."
                                )
                            )
                        }
                    }
                }
                .collect {
                    syncNow()
                }
        }
    }

    private fun observeLocalMutations() {
        viewModelScope.launch {
            repository.observeLocalDataSignature()
                .distinctUntilChanged()
                .drop(1)
                .debounce(2500L)
                .collect {
                    if (!repository.isApplyingRemoteChanges) {
                        syncNow()
                    }
                }
        }
    }
}
