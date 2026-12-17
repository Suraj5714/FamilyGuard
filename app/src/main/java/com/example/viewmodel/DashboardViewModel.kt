package com.example.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.device.DeviceTelemetryManager
import com.example.data.device.RealBatteryInfo
import com.example.data.device.RealDeviceInfo
import com.example.data.device.RealPermissionSnapshot
import com.example.data.firebase.FamilyGuardRepository
import com.example.data.firebase.friendlyErrorMessage
import com.example.data.model.ActivityLog
import com.example.data.model.AppUsageEntry
import com.example.data.model.ChildDevice
import com.example.data.model.DeviceStatus
import com.example.data.model.LocationUpdate
import com.example.data.model.PairingRequest
import com.example.data.model.PermissionStatusDoc
import com.example.data.model.SharedContact
import com.example.data.model.SharedFile
import com.example.data.model.SharedFileCategory
import com.example.data.model.UiState
import com.example.data.model.UsagePeriodType
import com.example.data.model.UserRole
import com.google.firebase.Timestamp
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

class DashboardViewModel(
    private val repository: FamilyGuardRepository,
    private val telemetryManager: DeviceTelemetryManager,
    val currentUserId: String,
    val role: UserRole
) : ViewModel() {

    val childrenState: StateFlow<UiState<List<ChildDevice>>> =
        (if (role == UserRole.PARENT) {
            repository.observeChildrenForParent(currentUserId)
        } else {
            repository.observeChildDevice(currentUserId).map { listOfNotNull(it) }
        }).toUiState("Failed to load connected devices")

    val pairingRequestsState: StateFlow<UiState<List<PairingRequest>>> =
        (if (role == UserRole.PARENT) {
            repository.observePairingRequestsForParent(currentUserId)
                .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
        } else {
            kotlinx.coroutines.flow.flowOf(emptyList())
        }).toUiState("Failed to load pairing requests")

    val deviceStatusesState: StateFlow<UiState<List<DeviceStatus>>> =
        repository.observeDeviceStatuses(role, currentUserId)
            .toUiState("Failed to load device status")

    val permissionsState: StateFlow<UiState<List<PermissionStatusDoc>>> =
        repository.observePermissions(role, currentUserId)
            .toUiState("Failed to load permission states")

    val sharedFilesState: StateFlow<UiState<List<SharedFile>>> =
        repository.observeSharedFiles(role, currentUserId)
            .map { list -> list.sortedByDescending { it.sharedAt ?: Timestamp(0, 0) } }
            .toUiState("Failed to load shared files")

    val sharedContactsState: StateFlow<UiState<List<SharedContact>>> =
        repository.observeSharedContacts(role, currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("Failed to load shared contacts")

    val locationUpdatesState: StateFlow<UiState<List<LocationUpdate>>> =
        repository.observeLocationUpdates(role, currentUserId)
            .map { list -> list.sortedByDescending { it.recordedAt ?: Timestamp(0, 0) } }
            .toUiState("Failed to load shared locations")

    val appUsageState: StateFlow<UiState<List<AppUsageEntry>>> =
        repository.observeAppUsage(role, currentUserId)
            .map { list -> list.sortedByDescending { it.foregroundTimeMs } }
            .toUiState("Failed to load app usage")

    val activityLogsState: StateFlow<UiState<List<ActivityLog>>> =
        repository.observeActivityLogs(role, currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("Failed to load activity history")

    val sosAlertsState: StateFlow<UiState<List<com.example.data.model.SosAlert>>> =
        repository.observeSosAlerts(role, currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("Failed to load SOS alerts")

    val familyRulesState: StateFlow<UiState<com.example.data.model.FamilyRule?>> =
        repository.observeFamilyRules(if (role == UserRole.PARENT) currentUserId else "")
            .toUiState("Failed to load family rules")


    private val _selectedChildId = MutableStateFlow<String?>(null)
    val selectedChildId: StateFlow<String?> = _selectedChildId.asStateFlow()

    private val _selectedUsagePeriod = MutableStateFlow(UsagePeriodType.DAILY)
    val selectedUsagePeriod: StateFlow<UsagePeriodType> = _selectedUsagePeriod.asStateFlow()

    private val _localPermissions = MutableStateFlow(telemetryManager.readPermissionSnapshot())
    val localPermissions: StateFlow<RealPermissionSnapshot> = _localPermissions.asStateFlow()

    private val _localBattery = MutableStateFlow(telemetryManager.readBatteryInfo())
    val localBattery: StateFlow<RealBatteryInfo> = _localBattery.asStateFlow()

    val localDeviceInfo: RealDeviceInfo = telemetryManager.readDeviceInfo()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun clearFeedback() {
        _feedbackMessage.value = null
        _errorMessage.value = null
    }

    fun selectChild(childId: String) {
        _selectedChildId.value = childId
    }

    fun selectUsagePeriod(periodType: UsagePeriodType) {
        _selectedUsagePeriod.value = periodType
    }

    fun refreshLocalSnapshots() {
        _localPermissions.value = telemetryManager.readPermissionSnapshot()
        _localBattery.value = telemetryManager.readBatteryInfo()
    }

    fun generatePairingCode(parentName: String, familyName: String) {
        viewModelScope.launch {
            _isSyncing.value = true
            _errorMessage.value = null
            val res = repository.generatePairingCode(parentName, familyName)
            _isSyncing.value = false
            res.onSuccess { req ->
                _feedbackMessage.value = "Pairing code ${req.code} created (valid 15 min)"
            }.onFailure { err ->
                _errorMessage.value = friendlyErrorMessage(err, "Failed to generate pairing code")
            }
        }
    }

    fun cancelPairingCode(code: String) {
        viewModelScope.launch {
            val res = repository.cancelPairingCode(code)
            res.onSuccess {
                _feedbackMessage.value = "Pairing code $code cancelled"
            }.onFailure { err ->
                _errorMessage.value = friendlyErrorMessage(err, "Could not cancel pairing code")
            }
        }
    }

    fun requestDisconnectChild(childId: String) {
        viewModelScope.launch {
            _isSyncing.value = true
            val res = repository.requestChildDisconnect(childId)
            _isSyncing.value = false
            res.onSuccess {
                _feedbackMessage.value = "Disconnect request sent to child device"
            }.onFailure { err ->
                _errorMessage.value = friendlyErrorMessage(err, "Failed to send disconnect request")
            }
        }
    }

    fun childDisconnect(parentId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isSyncing.value = true
            val res = repository.childDisconnectDevice(parentId)
            _isSyncing.value = false
            res.onSuccess {
                _feedbackMessage.value = "Device disconnected from parent"
                onDone()
            }.onFailure { err ->
                _errorMessage.value = friendlyErrorMessage(err, "Could not disconnect device")
            }
        }
    }

    fun syncChildTelemetryAndUsage(parentId: String) {
        viewModelScope.launch {
            _isSyncing.value = true
            _errorMessage.value = null
            refreshLocalSnapshots()
            val statusRes = repository.syncChildDeviceStatusAndPermissions(
                parentId = parentId,
                deviceInfo = localDeviceInfo,
                batteryInfo = _localBattery.value,
                permissions = _localPermissions.value
            )
            if (statusRes.isFailure) {
                _isSyncing.value = false
                _errorMessage.value = friendlyErrorMessage(
                    statusRes.exceptionOrNull()!!,
                    "Failed to sync device telemetry"
                )
                return@launch
            }
            if (_localPermissions.value.usageAccessGranted) {
                val allStats = UsagePeriodType.entries.flatMap { period ->
                    telemetryManager.readUsageStats(period)
                }
                if (allStats.isNotEmpty()) {
                    val usageRes = repository.syncUsageStats(parentId, allStats)
                    if (usageRes.isFailure) {
                        _errorMessage.value = friendlyErrorMessage(
                            usageRes.exceptionOrNull()!!,
                            "Synced status, but usage sync failed"
                        )
                    }
                }
            }
            _isSyncing.value = false
            _feedbackMessage.value = "Device status & permissions synchronized"
        }
    }

    fun sharePickedMediaOrDocument(parentId: String, uri: Uri, forcedCategory: SharedFileCategory? = null) {
        viewModelScope.launch {
            _isSyncing.value = true
            val meta = telemetryManager.readFileMetadata(uri, forcedCategory)
            if (meta == null) {
                _isSyncing.value = false
                _errorMessage.value = "Unable to read selected file metadata"
                return@launch
            }
            val res = repository.shareFileMetadata(
                parentId = parentId,
                fileName = meta.fileName,
                mimeType = meta.mimeType,
                category = meta.category,
                sizeBytes = meta.sizeBytes
            )
            _isSyncing.value = false
            res.onSuccess {
                _feedbackMessage.value = "Shared ${meta.fileName} with parent"
            }.onFailure { err ->
                _errorMessage.value = friendlyErrorMessage(err, "Failed to share file metadata")
            }
        }
    }

    fun deleteSharedFile(file: SharedFile) {
        viewModelScope.launch {
            val res = repository.deleteSharedFile(file, role)
            res.onSuccess {
                _feedbackMessage.value = "Removed ${file.fileName}"
            }.onFailure { err ->
                _errorMessage.value = friendlyErrorMessage(err, "Could not delete file item")
            }
        }
    }

    fun sharePickedContact(parentId: String, contactUri: Uri) {
        viewModelScope.launch {
            _isSyncing.value = true
            val info = telemetryManager.readContactFromPickerUri(contactUri)
            if (info == null) {
                _isSyncing.value = false
                _errorMessage.value = "Could not read selected contact. Ensure Contacts permission is granted."
                return@launch
            }
            val res = repository.shareSelectedContact(
                parentId = parentId,
                displayName = info.displayName,
                phoneNumber = info.phoneNumber,
                email = info.email
            )
            _isSyncing.value = false
            res.onSuccess {
                _feedbackMessage.value = "Shared contact ${info.displayName}"
            }.onFailure { err ->
                _errorMessage.value = friendlyErrorMessage(err, "Failed to share contact")
            }
        }
    }

    fun revokeSharedContact(contact: SharedContact) {
        viewModelScope.launch {
            val res = repository.revokeSharedContact(contact, role)
            res.onSuccess {
                _feedbackMessage.value = "Revoked sharing for ${contact.displayName}"
            }.onFailure { err ->
                _errorMessage.value = friendlyErrorMessage(err, "Failed to revoke contact")
            }
        }
    }

    fun toggleLocationSharing(parentId: String, enabled: Boolean) {
        viewModelScope.launch {
            refreshLocalSnapshots()
            if (enabled && !_localPermissions.value.locationGranted) {
                _errorMessage.value = "Grant Android Location permission before enabling location sharing."
                return@launch
            }
            _isSyncing.value = true
            val res = repository.setChildLocationSharing(parentId, enabled)
            if (res.isSuccess && enabled) {
                val reading = telemetryManager.readCurrentLocation()
                if (reading != null) {
                    repository.publishLocationUpdate(parentId, reading)
                }
            }
            _isSyncing.value = false
            res.onSuccess {
                _feedbackMessage.value = if (enabled) "Location sharing active" else "Location sharing paused"
            }.onFailure { err ->
                _errorMessage.value = friendlyErrorMessage(err, "Could not update location sharing")
            }
        }
    }

    fun shareCurrentLocationOnce(parentId: String, sharingEnabled: Boolean) {
        viewModelScope.launch {
            refreshLocalSnapshots()
            if (!_localPermissions.value.locationGranted) {
                _errorMessage.value = "Location permission is not granted."
                return@launch
            }
            if (!sharingEnabled) {
                _errorMessage.value = "Location sharing is currently paused. Enable sharing first."
                return@launch
            }
            _isSyncing.value = true
            val reading = telemetryManager.readCurrentLocation()
            if (reading == null) {
                _isSyncing.value = false
                _errorMessage.value = "No recent GPS/network location fix available on device."
                return@launch
            }
            val res = repository.publishLocationUpdate(parentId, reading)
            _isSyncing.value = false
            res.onSuccess {
                _feedbackMessage.value = "Location snapshot shared"
            }.onFailure { err ->
                _errorMessage.value = friendlyErrorMessage(err, "Failed to share location")
            }
        }
    }

    fun recordPermissionUpdate(parentId: String, label: String, granted: Boolean) {
        viewModelScope.launch {
            refreshLocalSnapshots()
            repository.syncChildDeviceStatusAndPermissions(
                parentId = parentId,
                deviceInfo = localDeviceInfo,
                batteryInfo = _localBattery.value,
                permissions = _localPermissions.value
            )
            repository.logPermissionChange(parentId, label, granted)
        }
    }

    fun sendSosAlert(parentId: String, childName: String, message: String) {
        viewModelScope.launch {
            _isSyncing.value = true
            val reading = telemetryManager.readCurrentLocation()
            val lat = reading?.latitude ?: 0.0
            val lon = reading?.longitude ?: 0.0
            val res = repository.sendSosAlert(parentId, childName, message, lat, lon)
            _isSyncing.value = false
            res.onSuccess {
                _feedbackMessage.value = "🚨 Emergency SOS alert sent to parent!"
            }.onFailure { err ->
                _errorMessage.value = friendlyErrorMessage(err, "Failed to send SOS alert")
            }
        }
    }

    fun saveFamilyRules(dailyLimitMinutes: Int, curfewHour: Int, curfewMinute: Int, curfewEnabled: Boolean) {
        viewModelScope.launch {
            _isSyncing.value = true
            val res = repository.saveFamilyRules(dailyLimitMinutes, curfewHour, curfewMinute, curfewEnabled)
            _isSyncing.value = false
            res.onSuccess {
                _feedbackMessage.value = "Family safety rules saved"
            }.onFailure { err ->
                _errorMessage.value = friendlyErrorMessage(err, "Failed to save family rules")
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
        const val TAG = "DashboardVM"
    }
}
