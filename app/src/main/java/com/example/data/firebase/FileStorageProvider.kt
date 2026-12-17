package com.example.data.firebase

import com.example.data.model.SharedFileCategory

/**
 * Storage abstraction designed so Firebase Storage can be plugged in later
 * without changing UI or Repository contracts.
 * In the initial MVP, only verified user-selected metadata is stored in Firestore
 * and never pretends a Firestore field contains an uploaded file URL.
 */
data class PreparedShareFile(
    val fileName: String,
    val mimeType: String,
    val category: SharedFileCategory,
    val sizeBytes: Long,
    val storageBackend: String = "METADATA_ONLY"
)

interface FileStorageProvider {
    val backendId: String
    suspend fun prepareForSharing(
        fileName: String,
        mimeType: String,
        category: SharedFileCategory,
        sizeBytes: Long
    ): PreparedShareFile
}

class MetadataOnlyStorageProvider : FileStorageProvider {
    override val backendId: String = "METADATA_ONLY"

    override suspend fun prepareForSharing(
        fileName: String,
        mimeType: String,
        category: SharedFileCategory,
        sizeBytes: Long
    ): PreparedShareFile {
        return PreparedShareFile(
            fileName = fileName.take(200).ifBlank { "Shared Item" },
            mimeType = mimeType.take(120).ifBlank { "application/octet-stream" },
            category = category,
            sizeBytes = sizeBytes.coerceAtLeast(0L),
            storageBackend = backendId
        )
    }
}
