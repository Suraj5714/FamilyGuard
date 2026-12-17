package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.device.RealAppUsageStat
import com.example.data.device.RealBatteryInfo
import com.example.data.device.RealDeviceInfo
import com.example.data.device.RealLocationReading
import com.example.data.device.RealPermissionSnapshot
import com.example.data.model.ActivityEventType
import com.example.data.model.ActivityLog
import com.example.data.model.AppUsageEntry
import com.example.data.model.ChildDevice
import com.example.data.model.ConnectionStatus
import com.example.data.model.DeviceStatus
import com.example.data.model.LocationUpdate
import com.example.data.model.PairingRequest
import com.example.data.model.PairingStatus
import com.example.data.model.ParentProfile
import com.example.data.model.PermissionStatusDoc
import com.example.data.model.SharedContact
import com.example.data.model.SharedFile
import com.example.data.model.SharedFileCategory
import com.example.data.model.UserAccount
import com.example.data.model.UserRole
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
import java.security.SecureRandom

class FamilyGuardRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val storageProvider: FileStorageProvider = MetadataOnlyStorageProvider()
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing FamilyGuard data.")
    }

    private fun sanitizeDocId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "item" }

    // --- REALTIME STREAMS ---

    fun observeUserAccount(userId: String): Flow<UserAccount?> = flow {
        if (userId.isBlank()) { emit(null); return@flow }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap -> snap.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logAndRethrowStreamError(error, OperationType.GET, path, userId); throw error }
        )
    }

    fun observeParentProfile(parentId: String): Flow<ParentProfile?> = flow {
        if (parentId.isBlank()) { emit(null); return@flow }
        val path = "parents/$parentId"
        emitAll(
            db.collection("parents").document(parentId)
                .snapshots()
                .map { snap -> snap.toObject(ParentProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logAndRethrowStreamError(error, OperationType.GET, path, parentId); throw error }
        )
    }

    fun observeChildDevice(childId: String): Flow<ChildDevice?> = flow {
        if (childId.isBlank()) { emit(null); return@flow }
        val path = "children/$childId"
        emitAll(
            db.collection("children").document(childId)
                .snapshots()
                .map { snap -> snap.toObject(ChildDevice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logAndRethrowStreamError(error, OperationType.GET, path, childId); throw error }
        )
    }

    fun observeChildrenForParent(parentId: String): Flow<List<ChildDevice>> =
        observeFilteredList("children", "parentId", parentId, ChildDevice::class.java)

    fun observePairingRequestsForParent(parentId: String): Flow<List<PairingRequest>> =
        observeFilteredList("pairingRequests", "parentId", parentId, PairingRequest::class.java)

    fun observeDeviceStatuses(role: UserRole, uid: String): Flow<List<DeviceStatus>> =
        observeRoleScopedList("deviceStatus", role, uid, DeviceStatus::class.java)

    fun observePermissions(role: UserRole, uid: String): Flow<List<PermissionStatusDoc>> =
        observeRoleScopedList("permissions", role, uid, PermissionStatusDoc::class.java)

    fun observeSharedFiles(role: UserRole, uid: String): Flow<List<SharedFile>> =
        observeRoleScopedList("sharedFiles", role, uid, SharedFile::class.java)

    fun observeSharedContacts(role: UserRole, uid: String): Flow<List<SharedContact>> =
        observeRoleScopedList("sharedContacts", role, uid, SharedContact::class.java)

    fun observeLocationUpdates(role: UserRole, uid: String): Flow<List<LocationUpdate>> =
        observeRoleScopedList("locationUpdates", role, uid, LocationUpdate::class.java)

    fun observeAppUsage(role: UserRole, uid: String): Flow<List<AppUsageEntry>> =
        observeRoleScopedList("appUsage", role, uid, AppUsageEntry::class.java)

    fun observeActivityLogs(role: UserRole, uid: String): Flow<List<ActivityLog>> =
        observeRoleScopedList("activityLogs", role, uid, ActivityLog::class.java)

    private fun <T : Any> observeRoleScopedList(
        collection: String,
        role: UserRole,
        uid: String,
        clazz: Class<T>
    ): Flow<List<T>> {
        val field = if (role == UserRole.PARENT) "parentId" else "childId"
        return observeFilteredList(collection, field, uid, clazz)
    }

    private fun <T : Any> observeFilteredList(
        collection: String,
        filterField: String,
        uid: String,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        if (uid.isBlank()) { emit(emptyList()); return@flow }
        emitAll(
            db.collection(collection)
                .whereEqualTo(filterField, uid)
                .snapshots()
                .map { snapshot -> snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logAndRethrowStreamError(error, OperationType.LIST, collection, uid)
                    throw error
                }
        )
    }

    private fun logAndRethrowStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    // --- ACCOUNT & PROFILE ---

    suspend fun saveParentRegistration(
        displayName: String,
        email: String,
        familyName: String
    ): Result<Unit> {
        var path = "parents"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(80).ifBlank { "Parent" }
            val cleanEmail = email.trim().take(160)
            val cleanFamily = familyName.trim().take(80).ifBlank { "$cleanName's Family" }

            val userRef = db.collection("users").document(uid)
            path = userRef.path
            val userSnap = userRef.get().await()
            if (userSnap.exists()) {
                userRef.update(
                    mapOf(
                        "role" to UserRole.PARENT.name,
                        "displayName" to cleanName,
                        "email" to cleanEmail,
                        "familyName" to cleanFamily,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                userRef.set(
                    mapOf(
                        "userId" to uid,
                        "role" to UserRole.PARENT.name,
                        "displayName" to cleanName,
                        "email" to cleanEmail,
                        "familyName" to cleanFamily,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val parentRef = db.collection("parents").document(uid)
            path = parentRef.path
            val parentSnap = parentRef.get().await()
            if (parentSnap.exists()) {
                parentRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "email" to cleanEmail,
                        "familyName" to cleanFamily,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                parentRef.set(
                    mapOf(
                        "parentId" to uid,
                        "displayName" to cleanName,
                        "email" to cleanEmail,
                        "familyName" to cleanFamily,
                        "linkedChildIds" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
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

    suspend fun ensureUserRole(role: UserRole, fallbackName: String, fallbackEmail: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            val snap = userRef.get().await()
            val cleanName = fallbackName.trim().take(80).ifBlank {
                if (role == UserRole.PARENT) "Parent" else "Child Device"
            }
            val cleanEmail = fallbackEmail.trim().take(160)
            if (snap.exists()) {
                userRef.update(
                    mapOf(
                        "role" to role.name,
                        "displayName" to cleanName,
                        "email" to cleanEmail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                userRef.set(
                    mapOf(
                        "userId" to uid,
                        "role" to role.name,
                        "displayName" to cleanName,
                        "email" to cleanEmail,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            if (role == UserRole.PARENT) {
                val parentRef = db.collection("parents").document(uid)
                if (!parentRef.get().await().exists()) {
                    parentRef.set(
                        mapOf(
                            "parentId" to uid,
                            "displayName" to cleanName,
                            "email" to cleanEmail,
                            "familyName" to "$cleanName's Family",
                            "linkedChildIds" to emptyList<String>(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- PAIRING FLOW ---

    suspend fun generatePairingCode(parentName: String, familyName: String): Result<PairingRequest> {
        var path = "pairingRequests"
        return try {
            val uid = requireUserId()
            val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
            val random = SecureRandom()
            val suffix = (1..6).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
            val code = "FG$suffix"
            val expiresAt = System.currentTimeMillis() + 15L * 60L * 1000L

            val docRef = db.collection("pairingRequests").document(code)
            path = docRef.path
            val payload = mapOf(
                "code" to code,
                "parentId" to uid,
                "parentName" to parentName.trim().take(80).ifBlank { "Parent" },
                "familyName" to familyName.trim().take(80).ifBlank { "FamilyGuard Home" },
                "status" to PairingStatus.PENDING.name,
                "expiresAtMillis" to expiresAt,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                PairingRequest(
                    id = code,
                    code = code,
                    parentId = uid,
                    parentName = payload["parentName"] as String,
                    familyName = payload["familyName"] as String,
                    status = PairingStatus.PENDING.name,
                    expiresAtMillis = expiresAt
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun lookupPairingRequest(code: String): Result<PairingRequest?> {
        val normalized = code.trim().uppercase()
        if (!normalized.matches(Regex("^[A-Z0-9\\-]{6,16}$"))) {
            return Result.failure(IllegalArgumentException("Pairing code must be 6-16 alphanumeric characters."))
        }
        val path = "pairingRequests/$normalized"
        return try {
            requireUserId()
            val snap = db.collection("pairingRequests").document(normalized).get().await()
            val req = snap.toObject(PairingRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(req)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun cancelPairingCode(code: String): Result<Unit> {
        val path = "pairingRequests/$code"
        return try {
            requireUserId()
            db.collection("pairingRequests").document(code).update(
                mapOf(
                    "status" to PairingStatus.CANCELLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun approveAndLinkChild(
        pairingRequest: PairingRequest,
        childName: String,
        deviceInfo: RealDeviceInfo
    ): Result<Unit> {
        var path = "pairingRequests/${pairingRequest.code}"
        return try {
            val uid = requireUserId()
            if (pairingRequest.parentId == uid) {
                return Result.failure(IllegalStateException("Parent and child accounts must be different devices/accounts."))
            }
            if (pairingRequest.statusEnum() != PairingStatus.PENDING) {
                return Result.failure(IllegalStateException("This pairing code has already been used or cancelled."))
            }
            if (pairingRequest.expiresAtMillis > 0L && System.currentTimeMillis() > pairingRequest.expiresAtMillis) {
                return Result.failure(IllegalStateException("This pairing code has expired. Ask your parent for a new code."))
            }

            // 1. Mark pairing request APPROVED
            db.collection("pairingRequests").document(pairingRequest.code).update(
                mapOf(
                    "status" to PairingStatus.APPROVED.name,
                    "childId" to uid,
                    "childDeviceName" to deviceInfo.deviceName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // 2. Create or update children/{uid}
            val childRef = db.collection("children").document(uid)
            path = childRef.path
            val cleanChildName = childName.trim().take(80).ifBlank { "Child Device" }
            val existingChild = childRef.get().await()
            if (existingChild.exists()) {
                childRef.update(
                    mapOf(
                        "parentId" to pairingRequest.parentId,
                        "pairingCode" to pairingRequest.code,
                        "childName" to cleanChildName,
                        "deviceName" to deviceInfo.deviceName,
                        "deviceModel" to deviceInfo.deviceModel,
                        "androidVersion" to deviceInfo.androidVersion,
                        "connectionStatus" to ConnectionStatus.CONNECTED.name,
                        "locationSharingEnabled" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                childRef.set(
                    mapOf(
                        "childId" to uid,
                        "parentId" to pairingRequest.parentId,
                        "pairingCode" to pairingRequest.code,
                        "childName" to cleanChildName,
                        "deviceName" to deviceInfo.deviceName,
                        "deviceModel" to deviceInfo.deviceModel,
                        "androidVersion" to deviceInfo.androidVersion,
                        "connectionStatus" to ConnectionStatus.CONNECTED.name,
                        "locationSharingEnabled" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // 3. Save user role & linkedParentId
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            val email = auth.currentUser?.email ?: ""
            if (userRef.get().await().exists()) {
                userRef.update(
                    mapOf(
                        "role" to UserRole.CHILD.name,
                        "displayName" to cleanChildName,
                        "linkedParentId" to pairingRequest.parentId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                userRef.set(
                    mapOf(
                        "userId" to uid,
                        "role" to UserRole.CHILD.name,
                        "displayName" to cleanChildName,
                        "email" to email,
                        "linkedParentId" to pairingRequest.parentId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // 4. Activity log
            addActivityLog(
                childId = uid,
                parentId = pairingRequest.parentId,
                actorRole = UserRole.CHILD,
                eventType = ActivityEventType.DEVICE_CONNECTED,
                title = "Device connected: ${deviceInfo.deviceName}",
                details = "Child approved pairing with ${pairingRequest.familyName}."
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- CHILD TELEMETRY, PERMISSIONS, USAGE, MEDIA, CONTACTS, LOCATION ---

    suspend fun syncChildDeviceStatusAndPermissions(
        parentId: String,
        deviceInfo: RealDeviceInfo,
        batteryInfo: RealBatteryInfo,
        permissions: RealPermissionSnapshot
    ): Result<Unit> {
        var path = "deviceStatus"
        return try {
            val uid = requireUserId()
            val statusRef = db.collection("deviceStatus").document(uid)
            path = statusRef.path
            val nowMs = System.currentTimeMillis()
            val statusPayload = mapOf(
                "childId" to uid,
                "parentId" to parentId,
                "deviceModel" to deviceInfo.deviceModel,
                "manufacturer" to deviceInfo.manufacturer,
                "androidVersion" to deviceInfo.androidVersion,
                "sdkInt" to deviceInfo.sdkInt,
                "batteryPercent" to batteryInfo.batteryPercent,
                "charging" to batteryInfo.isCharging,
                "online" to true,
                "lastSyncEpochMs" to nowMs,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (statusRef.get().await().exists()) {
                statusRef.update(statusPayload.filterKeys { it != "childId" }).await()
            } else {
                statusRef.set(statusPayload).await()
            }

            val permRef = db.collection("permissions").document(uid)
            path = permRef.path
            val permPayload = mapOf(
                "childId" to uid,
                "parentId" to parentId,
                "cameraGranted" to permissions.cameraGranted,
                "microphoneGranted" to permissions.microphoneGranted,
                "locationGranted" to permissions.locationGranted,
                "contactsGranted" to permissions.contactsGranted,
                "notificationsGranted" to permissions.notificationsGranted,
                "selectedMediaMode" to permissions.selectedMediaMode,
                "usageAccessGranted" to permissions.usageAccessGranted,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (permRef.get().await().exists()) {
                permRef.update(permPayload.filterKeys { it != "childId" }).await()
            } else {
                permRef.set(permPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncUsageStats(parentId: String, stats: List<RealAppUsageStat>): Result<Unit> {
        var path = "appUsage"
        return try {
            val uid = requireUserId()
            val totalMs = stats.sumOf { it.foregroundTimeMs }
            for (item in stats) {
                val docId = sanitizeDocId("${uid}_${item.periodType.name}_${item.packageName}")
                val docRef = db.collection("appUsage").document(docId)
                path = docRef.path
                val payload = mapOf(
                    "childId" to uid,
                    "parentId" to parentId,
                    "periodType" to item.periodType.name,
                    "packageName" to item.packageName,
                    "appLabel" to item.appLabel,
                    "foregroundTimeMs" to item.foregroundTimeMs,
                    "totalScreenTimeMs" to totalMs,
                    "dateKey" to item.dateKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (docRef.get().await().exists()) {
                    docRef.update(payload.filterKeys { it != "childId" && it != "parentId" }).await()
                } else {
                    docRef.set(payload).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun shareFileMetadata(
        parentId: String,
        fileName: String,
        mimeType: String,
        category: SharedFileCategory,
        sizeBytes: Long
    ): Result<Unit> {
        var path = "sharedFiles"
        return try {
            val uid = requireUserId()
            val prepared = storageProvider.prepareForSharing(fileName, mimeType, category, sizeBytes)
            val docRef = db.collection("sharedFiles").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "childId" to uid,
                    "parentId" to parentId,
                    "fileName" to prepared.fileName,
                    "mimeType" to prepared.mimeType,
                    "category" to prepared.category.name,
                    "sizeBytes" to prepared.sizeBytes,
                    "storageBackend" to prepared.storageBackend,
                    "sharedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            addActivityLog(
                childId = uid,
                parentId = parentId,
                actorRole = UserRole.CHILD,
                eventType = ActivityEventType.FILE_SHARED,
                title = "Shared ${prepared.fileName}",
                details = "${prepared.category.name} (${prepared.sizeBytes} bytes) metadata synced."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSharedFile(file: SharedFile, actorRole: UserRole): Result<Unit> {
        val path = "sharedFiles/${file.id}"
        return try {
            requireUserId()
            db.collection("sharedFiles").document(file.id).delete().await()
            addActivityLog(
                childId = file.childId,
                parentId = file.parentId,
                actorRole = actorRole,
                eventType = ActivityEventType.FILE_REMOVED,
                title = "Removed ${file.fileName}",
                details = "Shared file item deleted."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun shareSelectedContact(
        parentId: String,
        displayName: String,
        phoneNumber: String,
        email: String?
    ): Result<Unit> {
        var path = "sharedContacts"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("sharedContacts").document()
            path = docRef.path
            val payload = mapOf(
                "childId" to uid,
                "parentId" to parentId,
                "displayName" to displayName.trim().take(120).ifBlank { "Contact" },
                "phoneNumber" to phoneNumber.trim().take(40),
                "email" to email?.trim()?.take(160)?.ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()

            addActivityLog(
                childId = uid,
                parentId = parentId,
                actorRole = UserRole.CHILD,
                eventType = ActivityEventType.CONTACT_SHARED,
                title = "Shared contact: ${displayName.take(60)}",
                details = "Child explicitly selected and shared contact details."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeSharedContact(contact: SharedContact, actorRole: UserRole): Result<Unit> {
        val path = "sharedContacts/${contact.id}"
        return try {
            requireUserId()
            db.collection("sharedContacts").document(contact.id).delete().await()
            addActivityLog(
                childId = contact.childId,
                parentId = contact.parentId,
                actorRole = actorRole,
                eventType = ActivityEventType.CONTACT_REVOKED,
                title = "Revoked contact: ${contact.displayName}",
                details = "Contact sharing removed."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun publishLocationUpdate(parentId: String, reading: RealLocationReading): Result<Unit> {
        var path = "locationUpdates"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("locationUpdates").document()
            path = docRef.path
            val payload = mapOf(
                "childId" to uid,
                "parentId" to parentId,
                "latitude" to reading.latitude,
                "longitude" to reading.longitude,
                "accuracyMeters" to reading.accuracyMeters,
                "providerName" to reading.providerName,
                "addressLabel" to reading.addressLabel?.take(200),
                "sharingActive" to true,
                "recordedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()

            addActivityLog(
                childId = uid,
                parentId = parentId,
                actorRole = UserRole.CHILD,
                eventType = ActivityEventType.LOCATION_SHARED,
                title = "Location shared",
                details = reading.addressLabel ?: "Coordinates updated (${"%.4f".format(reading.latitude)}, ${"%.4f".format(reading.longitude)})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun setChildLocationSharing(parentId: String, enabled: Boolean): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "children/$uid"
        return try {
            db.collection("children").document(uid).update(
                mapOf(
                    "locationSharingEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            addActivityLog(
                childId = uid,
                parentId = parentId,
                actorRole = UserRole.CHILD,
                eventType = if (enabled) ActivityEventType.LOCATION_SHARED else ActivityEventType.LOCATION_PAUSED,
                title = if (enabled) "Location sharing resumed" else "Location sharing paused",
                details = if (enabled) "Child enabled location sharing." else "Child paused location sharing."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- DISCONNECT & ACTIVITY LOGGING ---

    suspend fun requestChildDisconnect(childId: String): Result<Unit> {
        val path = "children/$childId"
        return try {
            val uid = requireUserId()
            db.collection("children").document(childId).update(
                mapOf(
                    "connectionStatus" to ConnectionStatus.DISCONNECT_REQUESTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            addActivityLog(
                childId = childId,
                parentId = uid,
                actorRole = UserRole.PARENT,
                eventType = ActivityEventType.DISCONNECT_REQUESTED,
                title = "Disconnect requested by parent",
                details = "Child device notified of disconnect request."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun childDisconnectDevice(parentId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "children/$uid"
        return try {
            db.collection("children").document(uid).update(
                mapOf(
                    "connectionStatus" to ConnectionStatus.DISCONNECTED.name,
                    "locationSharingEnabled" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            addActivityLog(
                childId = uid,
                parentId = parentId,
                actorRole = UserRole.CHILD,
                eventType = ActivityEventType.DEVICE_DISCONNECTED,
                title = "Device disconnected",
                details = "Child device ended the FamilyGuard pairing."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun logPermissionChange(
        parentId: String,
        permissionLabel: String,
        granted: Boolean
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return addActivityLog(
            childId = uid,
            parentId = parentId,
            actorRole = UserRole.CHILD,
            eventType = if (granted) ActivityEventType.PERMISSION_APPROVED else ActivityEventType.PERMISSION_REVOKED,
            title = if (granted) "$permissionLabel approved" else "$permissionLabel revoked",
            details = "Permission state updated via Android system controls."
        )
    }

    suspend fun sendSosAlert(
        parentId: String,
        childName: String,
        message: String,
        lat: Double,
        lon: Double
    ): Result<Unit> {
        var path = "sosAlerts"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("sosAlerts").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "childId" to uid,
                    "parentId" to parentId,
                    "childName" to childName.take(80),
                    "message" to message.take(200),
                    "latitude" to lat,
                    "longitude" to lon,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            addActivityLog(
                childId = uid,
                parentId = parentId,
                actorRole = UserRole.CHILD,
                eventType = ActivityEventType.DISCONNECT_REQUESTED,
                title = "🚨 Emergency SOS Alert",
                details = message.take(200)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeSosAlerts(role: UserRole, uid: String): Flow<List<com.example.data.model.SosAlert>> =
        observeRoleScopedList("sosAlerts", role, uid, com.example.data.model.SosAlert::class.java)

    suspend fun saveFamilyRules(
        dailyLimitMinutes: Int,
        curfewHour: Int,
        curfewMinute: Int,
        curfewEnabled: Boolean
    ): Result<Unit> {
        var path = "familyRules"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("familyRules").document(uid)
            path = docRef.path
            docRef.set(
                mapOf(
                    "parentId" to uid,
                    "dailyLimitMinutes" to dailyLimitMinutes.coerceIn(10, 1440),
                    "curfewHour" to curfewHour.coerceIn(0, 23),
                    "curfewMinute" to curfewMinute.coerceIn(0, 59),
                    "curfewEnabled" to curfewEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeFamilyRules(parentId: String): Flow<com.example.data.model.FamilyRule?> = flow {
        if (parentId.isBlank()) { emit(null); return@flow }
        val path = "familyRules/$parentId"
        emitAll(
            db.collection("familyRules").document(parentId)
                .snapshots()
                .map { snap -> snap.toObject(com.example.data.model.FamilyRule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logAndRethrowStreamError(error, OperationType.GET, path, parentId); throw error }
        )
    }

    suspend fun addActivityLog(
        childId: String,
        parentId: String,
        actorRole: UserRole,
        eventType: ActivityEventType,
        title: String,
        details: String
    ): Result<Unit> {
        var path = "activityLogs"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("activityLogs").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "childId" to childId,
                    "parentId" to parentId,
                    "actorUid" to uid,
                    "actorRole" to actorRole.name,
                    "eventType" to eventType.name,
                    "title" to title.trim().take(120).ifBlank { eventType.name },
                    "details" to details.trim().take(300),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}


