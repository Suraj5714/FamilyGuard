package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.device.DeviceTelemetryManager
import com.example.data.device.RealDeviceInfo
import com.example.data.firebase.FamilyGuardRepository
import com.example.data.firebase.friendlyErrorMessage
import com.example.data.firebase.sendFirebasePasswordReset
import com.example.data.model.ChildDevice
import com.example.data.model.PairingRequest
import com.example.data.model.ParentProfile
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.example.data.model.UserRole
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SessionViewModel(
    private val repository: FamilyGuardRepository,
    private val telemetryManager: DeviceTelemetryManager,
    val currentUserId: String,
    val currentEmail: String,
    val currentDisplayName: String
) : ViewModel() {

    val userAccountState: StateFlow<UiState<UserAccount?>> =
        repository.observeUserAccount(currentUserId)
            .toUiState("Failed to load account")

    val parentProfileState: StateFlow<UiState<ParentProfile?>> =
        repository.observeParentProfile(currentUserId)
            .toUiState("Failed to load parent profile")

    val childDeviceState: StateFlow<UiState<ChildDevice?>> =
        repository.observeChildDevice(currentUserId)
            .toUiState("Failed to load child device status")

    private val _busyMessage = MutableStateFlow<String?>(null)
    val busyMessage: StateFlow<String?> = _busyMessage.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _pendingPairingLookup = MutableStateFlow<PairingRequest?>(null)
    val pendingPairingLookup: StateFlow<PairingRequest?> = _pendingPairingLookup.asStateFlow()

    val localDeviceInfo: RealDeviceInfo = telemetryManager.readDeviceInfo()

    fun clearFeedback() {
        _statusMessage.value = null
        _errorMessage.value = null
    }

    fun clearPairingLookup() {
        _pendingPairingLookup.value = null
    }

    fun saveParentProfile(displayName: String, email: String, familyName: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _busyMessage.value = "Saving parent profile..."
            _errorMessage.value = null
            val res = repository.saveParentRegistration(displayName, email, familyName)
            _busyMessage.value = null
            res.onSuccess {
                _statusMessage.value = "Parent profile saved"
                onSuccess()
            }.onFailure { err ->
                _errorMessage.value = friendlyErrorMessage(err, "Unable to save parent profile")
            }
        }
    }

    fun ensureRole(role: UserRole, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _busyMessage.value = "Preparing workspace..."
            _errorMessage.value = null
            val res = repository.ensureUserRole(role, currentDisplayName, currentEmail)
            _busyMessage.value = null
            res.onSuccess { onSuccess() }
                .onFailure { err ->
                    _errorMessage.value = friendlyErrorMessage(err, "Unable to initialize role")
                }
        }
    }

    fun lookupPairingCode(code: String) {
        viewModelScope.launch {
            _busyMessage.value = "Verifying pairing code..."
            _errorMessage.value = null
            val res = repository.lookupPairingRequest(code)
            _busyMessage.value = null
            res.onSuccess { req ->
                if (req == null) {
                    _errorMessage.value = "No pairing request found for code ${code.trim().uppercase()}"
                } else {
                    _pendingPairingLookup.value = req
                }
            }.onFailure { err ->
                _errorMessage.value = friendlyErrorMessage(err, "Invalid pairing code")
            }
        }
    }

    fun approvePairing(pairingRequest: PairingRequest, childName: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _busyMessage.value = "Linking device securely..."
            _errorMessage.value = null
            val res = repository.approveAndLinkChild(pairingRequest, childName, localDeviceInfo)
            _busyMessage.value = null
            res.onSuccess {
                _pendingPairingLookup.value = null
                _statusMessage.value = "Device paired with ${pairingRequest.familyName}"
                onSuccess()
            }.onFailure { err ->
                _errorMessage.value = friendlyErrorMessage(err, "Could not pair device")
            }
        }
    }

    fun sendPasswordReset(email: String) {
        viewModelScope.launch {
            _busyMessage.value = "Sending password reset email..."
            _errorMessage.value = null
            val res = sendFirebasePasswordReset(email)
            _busyMessage.value = null
            res.onSuccess {
                _statusMessage.value = "Password reset email sent to $email"
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to send reset email"
            }
        }
    }

    private fun <T> Flow<T>.toUiState(fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackError, rootError)
                emit(UiState.Error(friendlyErrorMessage(rootError, fallbackError)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private companion object {
        const val TAG = "SessionVM"
    }
}
