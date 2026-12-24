package com.example.data

import android.content.Context
import com.example.R
import com.example.ui.theme.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ShareAnyRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync SHARE ANY data.")

    fun observeTransfers(): Flow<List<TransferRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/transfers"
        emitAll(
            db.collection("users").document(uid).collection("transfers")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TransferRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    fun observeClips(): Flow<List<ClipboardItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/clips"
        emitAll(
            db.collection("users").document(uid).collection("clips")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ClipboardItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    fun observeShares(): Flow<List<OnlineShareSession>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/shares"
        emitAll(
            db.collection("users").document(uid).collection("shares")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(OnlineShareSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    suspend fun upsertUserProfile(
        displayName: String,
        deviceName: String,
        themeMode: ThemeMode,
        onlineEndpointUrl: String = "",
        defaultExpiryMinutes: Int = 60,
        defaultDownloadLimit: Int = 10,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val existing = ref.get().await()
            val safeName = displayName.trim().take(100).ifBlank { "SHARE ANY User" }
            val safeDevice = deviceName.trim().take(80).ifBlank { "Android Device" }
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "deviceName" to safeDevice,
                    "themeMode" to themeMode.name,
                    "defaultExpiryMinutes" to defaultExpiryMinutes.coerceIn(5, 10080),
                    "defaultDownloadLimit" to defaultDownloadLimit.coerceIn(0, 1000),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (onlineEndpointUrl.isNotBlank()) {
                    updates["onlineEndpointUrl"] = onlineEndpointUrl.trim().take(300)
                }
                ref.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "deviceName" to safeDevice,
                    "themeMode" to themeMode.name,
                    "defaultExpiryMinutes" to defaultExpiryMinutes.coerceIn(5, 10080),
                    "defaultDownloadLimit" to defaultDownloadLimit.coerceIn(0, 1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (onlineEndpointUrl.isNotBlank()) {
                    payload["onlineEndpointUrl"] = onlineEndpointUrl.trim().take(300)
                }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordTransfer(record: TransferRecord): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transfers"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("transfers").document()
            docPath = ref.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "fileName" to record.fileName.trim().take(255).ifBlank { "shared_file" },
                "fileSize" to record.fileSize.coerceAtLeast(0L),
                "mimeType" to record.mimeType.trim().take(120).ifBlank { "application/octet-stream" },
                "category" to record.parsedCategory.name,
                "mode" to record.parsedMode.name,
                "direction" to record.parsedDirection.name,
                "status" to record.parsedStatus.name,
                "downloadCount" to record.downloadCount.coerceAtLeast(0L),
                "downloadLimit" to record.downloadLimit.coerceAtLeast(0L),
                "passwordProtected" to record.passwordProtected,
                "favorite" to record.favorite,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (record.sha256.isNotBlank()) payload["sha256"] = record.sha256.take(64)
            if (record.peerDeviceName.isNotBlank()) payload["peerDeviceName"] = record.peerDeviceName.take(120)
            if (record.shareUrl.isNotBlank()) payload["shareUrl"] = record.shareUrl.take(500)
            if (record.localPath.isNotBlank()) payload["localPath"] = record.localPath.take(500)
            if (record.errorMessage.isNotBlank()) payload["errorMessage"] = record.errorMessage.take(400)
            if (record.expiresAtMillis > 0L) payload["expiresAtMillis"] = record.expiresAtMillis

            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleTransferFavorite(transferId: String, favorite: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transfers/$transferId"
        return try {
            val uid = requireUserId()
            require(transferId.isNotBlank())
            val ref = db.collection("users").document(uid).collection("transfers").document(transferId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "favorite" to favorite,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransfer(transferId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transfers/$transferId"
        return try {
            val uid = requireUserId()
            require(transferId.isNotBlank())
            val ref = db.collection("users").document(uid).collection("transfers").document(transferId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addClip(title: String, content: String, kind: ClipboardKind): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/clips"
        return try {
            val uid = requireUserId()
            val cleanContent = content.trim().take(10000)
            require(cleanContent.isNotEmpty()) { "Clipboard content cannot be empty." }
            val ref = db.collection("users").document(uid).collection("clips").document()
            docPath = ref.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "content" to cleanContent,
                "kind" to kind.name,
                "favorite" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (title.isNotBlank()) payload["title"] = title.trim().take(120)
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleClipFavorite(clipId: String, favorite: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/clips/$clipId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("clips").document(clipId)
            docPath = ref.path
            ref.update(mapOf("favorite" to favorite, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteClip(clipId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/clips/$clipId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("clips").document(clipId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordShareSession(session: OnlineShareSession): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/shares"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("shares").document()
            docPath = ref.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "shareCode" to session.shareCode.trim().take(64).ifBlank { "SA0000" },
                "summaryName" to session.summaryName.trim().take(255).ifBlank { "Shared batch" },
                "totalSize" to session.totalSize.coerceAtLeast(0L),
                "itemCount" to session.itemCount.coerceIn(1L, 500L),
                "expiresAtMillis" to session.expiresAtMillis.coerceAtLeast(0L),
                "downloadLimit" to session.downloadLimit.coerceAtLeast(0L),
                "downloadCount" to session.downloadCount.coerceAtLeast(0L),
                "passwordProtected" to session.passwordProtected,
                "storageMode" to session.storageMode.takeIf {
                    it in setOf("EXTERNAL_HTTPS", "LOCAL_LAN", "METADATA_ONLY")
                }.orEmpty().ifBlank { "LOCAL_LAN" },
                "active" to session.active,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (session.passwordHash.isNotBlank()) payload["passwordHash"] = session.passwordHash.take(128)
            if (session.shareUrl.isNotBlank()) payload["shareUrl"] = session.shareUrl.take(500)
            if (session.sha256Summary.isNotBlank()) payload["sha256Summary"] = session.sha256Summary.take(64)
            if (session.note.isNotBlank()) payload["note"] = session.note.take(400)
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deactivateShareSession(shareId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/shares/$shareId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("shares").document(shareId)
            docPath = ref.path
            ref.update(mapOf("active" to false, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
