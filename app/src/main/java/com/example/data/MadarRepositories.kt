package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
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

private const val KNOWLEDGE_COLLECTION = "knowledgeEntries"
private const val USERS_COLLECTION = "users"
private const val THREADS_SUBCOLLECTION = "threads"
private const val MESSAGES_SUBCOLLECTION = "messages"
private const val API_KEYS_SUBCOLLECTION = "apiKeys"

class KnowledgeRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولًا.")

    fun observeApprovedEntries(): Flow<List<KnowledgeEntry>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection(KNOWLEDGE_COLLECTION)
                .whereEqualTo("status", EntryStatus.APPROVED.name)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        KnowledgeEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, KNOWLEDGE_COLLECTION)
                    }
                    throw error
                }
        )
    }

    fun observeMyEntries(): Flow<List<KnowledgeEntry>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection(KNOWLEDGE_COLLECTION)
                .whereEqualTo("ownerId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        KnowledgeEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, KNOWLEDGE_COLLECTION)
                    }
                    throw error
                }
        )
    }

    suspend fun submitEntry(
        title: String,
        content: String,
        category: KnowledgeCategory,
        sourceUrl: String
    ): Result<String> {
        var docPath = KNOWLEDGE_COLLECTION
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanContent = content.trim()
            val cleanUrl = sourceUrl.trim()
            require(cleanTitle.length in 2..140) { "العنوان يجب أن يكون بين حرفين و140 حرفًا." }
            require(cleanContent.length in 10..2000) { "نص المعلومة يجب أن يكون بين 10 و2000 حرف." }
            require(cleanUrl.isEmpty() || (cleanUrl.startsWith("https://") && cleanUrl.length <= 500)) {
                "الرابط يجب أن يبدأ بـ https:// وألا يتجاوز 500 حرف."
            }

            val authorName = (auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "مستخدم chat xM1").take(80)
            val docRef = db.collection(KNOWLEDGE_COLLECTION).document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "ownerId" to uid,
                    "authorName" to authorName,
                    "title" to cleanTitle,
                    "content" to cleanContent,
                    "category" to category.name,
                    "sourceUrl" to cleanUrl,
                    "status" to EntryStatus.PENDING.name,
                    "verificationStatus" to VerificationStatus.UNVERIFIED.name,
                    "confidenceScore" to 0L,
                    "evidenceSummary" to "",
                    "verificationSources" to emptyList<String>(),
                    "reviewNote" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveVerificationResult(entryId: String, result: VerificationResult): Result<Unit> {
        val docPath = "$KNOWLEDGE_COLLECTION/$entryId"
        return try {
            requireUserId()
            require(entryId.isNotBlank())
            require(result.verificationStatus != VerificationStatus.UNVERIFIED)
            db.document(docPath).update(
                mapOf(
                    "verificationStatus" to result.verificationStatus.name,
                    "confidenceScore" to result.confidenceScore.coerceIn(0, 100).toLong(),
                    "evidenceSummary" to result.evidenceSummary.take(1200),
                    "verificationSources" to result.sources.filter { it.isNotBlank() }.take(8),
                    "verifiedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun decideEntryStatus(entryId: String, newStatus: EntryStatus, reviewNote: String): Result<Unit> {
        val docPath = "$KNOWLEDGE_COLLECTION/$entryId"
        return try {
            requireUserId()
            require(newStatus == EntryStatus.APPROVED || newStatus == EntryStatus.REJECTED)
            db.document(docPath).update(
                mapOf(
                    "status" to newStatus.name,
                    "reviewNote" to reviewNote.trim().take(400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteEntry(entryId: String): Result<Unit> {
        val docPath = "$KNOWLEDGE_COLLECTION/$entryId"
        return try {
            requireUserId()
            require(entryId.isNotBlank())
            db.document(docPath).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}

class ThreadRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولًا.")

    fun observeThreads(): Flow<List<ChatThread>> = flow {
        val uid = requireUserId()
        val path = "$USERS_COLLECTION/$uid/$THREADS_SUBCOLLECTION"
        emitAll(
            db.collection(USERS_COLLECTION)
                .document(uid)
                .collection(THREADS_SUBCOLLECTION)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatThread::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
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
                }
        )
    }

    fun observeThreadMessages(threadId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        require(threadId.isNotBlank())
        val path = "$USERS_COLLECTION/$uid/$THREADS_SUBCOLLECTION/$threadId/$MESSAGES_SUBCOLLECTION"
        emitAll(
            db.collection(USERS_COLLECTION)
                .document(uid)
                .collection(THREADS_SUBCOLLECTION)
                .document(threadId)
                .collection(MESSAGES_SUBCOLLECTION)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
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
                }
        )
    }

    suspend fun createThread(title: String, modelTier: ChatModelTier): Result<String> {
        var docPath = "$USERS_COLLECTION/${auth.currentUser?.uid ?: "unauth"}/$THREADS_SUBCOLLECTION"
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().ifBlank { "محادثة جديدة" }.take(120)
            val docRef = db.collection(USERS_COLLECTION)
                .document(uid)
                .collection(THREADS_SUBCOLLECTION)
                .document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "title" to safeTitle,
                    "modelTier" to modelTier.name,
                    "lastPreview" to "",
                    "messageCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateThreadMeta(
        threadId: String,
        title: String? = null,
        modelTier: ChatModelTier? = null,
        lastPreview: String? = null,
        incrementMessages: Boolean = false
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docPath = "$USERS_COLLECTION/$uid/$THREADS_SUBCOLLECTION/$threadId"
        return try {
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            title?.trim()?.takeIf { it.isNotEmpty() }?.let { updates["title"] = it.take(120) }
            modelTier?.let { updates["modelTier"] = it.name }
            lastPreview?.let { updates["lastPreview"] = it.take(240) }
            if (incrementMessages) updates["messageCount"] = FieldValue.increment(1L)
            db.document(docPath).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveMessage(
        threadId: String,
        role: String,
        text: String,
        metrics: StreamMetrics = StreamMetrics(),
        usedWebSearch: Boolean = false,
        knowledgeCount: Int = 0,
        citedSources: List<CitedSource> = emptyList()
    ): Result<String> {
        var docPath = "$USERS_COLLECTION/${auth.currentUser?.uid ?: "unauth"}/$THREADS_SUBCOLLECTION/$threadId/$MESSAGES_SUBCOLLECTION"
        return try {
            val uid = requireUserId()
            val safeRole = if (role == "model") "model" else "user"
            val safeText = text.trim().take(12000)
            require(safeText.isNotEmpty())
            val safeSources = citedSources.take(10)

            val docRef = db.collection(USERS_COLLECTION)
                .document(uid)
                .collection(THREADS_SUBCOLLECTION)
                .document(threadId)
                .collection(MESSAGES_SUBCOLLECTION)
                .document()
            docPath = docRef.path

            docRef.set(
                mapOf(
                    "role" to safeRole,
                    "text" to safeText,
                    "modelUsed" to metrics.modelUsed.take(80),
                    "ttftMs" to metrics.ttftMs.coerceIn(0L, 300_000L),
                    "durationMs" to metrics.durationMs.coerceIn(0L, 300_000L),
                    "outputTokens" to metrics.outputTokens.coerceIn(0L, 100_000L),
                    "promptTokens" to metrics.promptTokens.coerceIn(0L, 200_000L),
                    "tokensPerSecond" to metrics.tokensPerSecond.coerceIn(0.0, 10_000.0),
                    "exactTokenCount" to metrics.exactTokenCount,
                    "usedWebSearch" to usedWebSearch,
                    "knowledgeCount" to knowledgeCount.coerceIn(0, 50).toLong(),
                    "sourceTitles" to safeSources.map { it.title.take(120) },
                    "sourceUrls" to safeSources.map { it.url.take(500) },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteThread(threadId: String, messageIds: List<String>): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docPath = "$USERS_COLLECTION/$uid/$THREADS_SUBCOLLECTION/$threadId"
        return try {
            val batch = db.batch()
            val threadRef = db.collection(USERS_COLLECTION)
                .document(uid)
                .collection(THREADS_SUBCOLLECTION)
                .document(threadId)
            messageIds.take(400).forEach { mid ->
                if (mid.isNotBlank()) batch.delete(threadRef.collection(MESSAGES_SUBCOLLECTION).document(mid))
            }
            batch.delete(threadRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}

class ApiKeyRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولًا.")

    fun observeKeys(): Flow<List<ApiKeyRecord>> = flow {
        val uid = requireUserId()
        val path = "$USERS_COLLECTION/$uid/$API_KEYS_SUBCOLLECTION"
        emitAll(
            db.collection(USERS_COLLECTION)
                .document(uid)
                .collection(API_KEYS_SUBCOLLECTION)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ApiKeyRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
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
                }
        )
    }

    suspend fun createKey(name: String, scopes: Set<ApiKeyScope>): Result<GeneratedApiKey> {
        var docPath = "$USERS_COLLECTION/${auth.currentUser?.uid ?: "unauth"}/$API_KEYS_SUBCOLLECTION"
        return try {
            val uid = requireUserId()
            val safeName = name.trim()
            require(safeName.length in 1..80) { "اسم المفتاح يجب أن يكون بين حرف و80 حرفًا." }
            require(scopes.isNotEmpty()) { "اختر صلاحية واحدة على الأقل." }

            val generated = ApiKeyCrypto.generateKey()
            val docRef = db.collection(USERS_COLLECTION)
                .document(uid)
                .collection(API_KEYS_SUBCOLLECTION)
                .document()
            docPath = docRef.path

            docRef.set(
                mapOf(
                    "name" to safeName,
                    "keyPrefix" to generated.keyPrefix,
                    "keyHash" to generated.keyHash,
                    "scopes" to scopes.map { it.key }.distinct().take(4),
                    "status" to ApiKeyStatus.ACTIVE.name,
                    "usageCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(generated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordUsage(keyId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docPath = "$USERS_COLLECTION/$uid/$API_KEYS_SUBCOLLECTION/$keyId"
        return try {
            db.document(docPath).update(
                mapOf(
                    "usageCount" to FieldValue.increment(1L),
                    "lastUsedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun revokeKey(keyId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docPath = "$USERS_COLLECTION/$uid/$API_KEYS_SUBCOLLECTION/$keyId"
        return try {
            db.document(docPath).update(
                mapOf(
                    "status" to ApiKeyStatus.REVOKED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteKey(keyId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docPath = "$USERS_COLLECTION/$uid/$API_KEYS_SUBCOLLECTION/$keyId"
        return try {
            db.document(docPath).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
