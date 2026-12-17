package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole {
    PARENT,
    CHILD
}

enum class ConnectionStatus {
    CONNECTED,
    DISCONNECT_REQUESTED,
    DISCONNECTED
}

enum class PairingStatus {
    PENDING,
    APPROVED,
    CANCELLED,
    EXPIRED
}

enum class SharedFileCategory {
    PHOTO,
    VIDEO,
    DOCUMENT
}

enum class UsagePeriodType {
    DAILY,
    WEEKLY,
    MONTHLY
}

enum class ActivityEventType {
    DEVICE_CONNECTED,
    PERMISSION_APPROVED,
    PERMISSION_REVOKED,
    FILE_SHARED,
    FILE_REMOVED,
    CONTACT_SHARED,
    CONTACT_REVOKED,
    LOCATION_SHARED,
    LOCATION_PAUSED,
    DISCONNECT_REQUESTED,
    DEVICE_DISCONNECTED
}

inline fun <reified T : Enum<T>> enumValueOrDefault(raw: String, default: T): T =
    enumValues<T>().firstOrNull { it.name == raw } ?: default

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = UserRole.PARENT.name,
    val displayName: String = "",
    val email: String = "",
    val familyName: String? = null,
    val linkedParentId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): UserRole = enumValueOrDefault(role, UserRole.PARENT)
}

@Keep
@IgnoreExtraProperties
data class ParentProfile(
    @DocumentId val id: String = "",
    val parentId: String = "",
    val displayName: String = "",
    val email: String = "",
    val familyName: String = "",
    val linkedChildIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChildDevice(
    @DocumentId val id: String = "",
    val childId: String = "",
    val parentId: String = "",
    val pairingCode: String = "",
    val childName: String = "",
    val deviceName: String = "",
    val deviceModel: String = "",
    val androidVersion: String = "",
    val connectionStatus: String = ConnectionStatus.CONNECTED.name,
    val locationSharingEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): ConnectionStatus = enumValueOrDefault(connectionStatus, ConnectionStatus.CONNECTED)
}

@Keep
@IgnoreExtraProperties
data class PairingRequest(
    @DocumentId val id: String = "",
    val code: String = "",
    val parentId: String = "",
    val parentName: String = "",
    val familyName: String = "",
    val status: String = PairingStatus.PENDING.name,
    val childId: String? = null,
    val childDeviceName: String? = null,
    val expiresAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): PairingStatus = enumValueOrDefault(status, PairingStatus.PENDING)
}

@Keep
@IgnoreExtraProperties
data class SharedFile(
    @DocumentId val id: String = "",
    val childId: String = "",
    val parentId: String = "",
    val fileName: String = "",
    val mimeType: String = "",
    val category: String = SharedFileCategory.DOCUMENT.name,
    val sizeBytes: Long = 0L,
    val storageBackend: String = "METADATA_ONLY",
    @ServerTimestamp val sharedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): SharedFileCategory = enumValueOrDefault(category, SharedFileCategory.DOCUMENT)
}

@Keep
@IgnoreExtraProperties
data class SharedContact(
    @DocumentId val id: String = "",
    val childId: String = "",
    val parentId: String = "",
    val displayName: String = "",
    val phoneNumber: String = "",
    val email: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LocationUpdate(
    @DocumentId val id: String = "",
    val childId: String = "",
    val parentId: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val providerName: String = "gps",
    val addressLabel: String? = null,
    val sharingActive: Boolean = false,
    @ServerTimestamp val recordedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DeviceStatus(
    @DocumentId val id: String = "",
    val childId: String = "",
    val parentId: String = "",
    val deviceModel: String = "",
    val manufacturer: String = "",
    val androidVersion: String = "",
    val sdkInt: Int = 0,
    val batteryPercent: Int = 0,
    val charging: Boolean = false,
    val online: Boolean = true,
    val lastSyncEpochMs: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppUsageEntry(
    @DocumentId val id: String = "",
    val childId: String = "",
    val parentId: String = "",
    val periodType: String = UsagePeriodType.DAILY.name,
    val packageName: String = "",
    val appLabel: String = "",
    val foregroundTimeMs: Long = 0L,
    val totalScreenTimeMs: Long = 0L,
    val dateKey: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun periodEnum(): UsagePeriodType = enumValueOrDefault(periodType, UsagePeriodType.DAILY)
}

@Keep
@IgnoreExtraProperties
data class PermissionStatusDoc(
    @DocumentId val id: String = "",
    val childId: String = "",
    val parentId: String = "",
    val cameraGranted: Boolean = false,
    val microphoneGranted: Boolean = false,
    val locationGranted: Boolean = false,
    val contactsGranted: Boolean = false,
    val notificationsGranted: Boolean = false,
    val selectedMediaMode: String = "PHOTO_PICKER",
    val usageAccessGranted: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val childId: String = "",
    val parentId: String = "",
    val actorUid: String = "",
    val actorRole: String = UserRole.CHILD.name,
    val eventType: String = ActivityEventType.DEVICE_CONNECTED.name,
    val title: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun eventEnum(): ActivityEventType = enumValueOrDefault(eventType, ActivityEventType.DEVICE_CONNECTED)
}

@Keep
@IgnoreExtraProperties
data class SosAlert(
    @DocumentId val id: String = "",
    val childId: String = "",
    val parentId: String = "",
    val childName: String = "",
    val message: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FamilyRule(
    @DocumentId val id: String = "",
    val parentId: String = "",
    val dailyLimitMinutes: Int = 180,
    val curfewHour: Int = 21,
    val curfewMinute: Int = 0,
    val curfewEnabled: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

