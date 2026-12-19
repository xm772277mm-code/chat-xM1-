package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApiKeyRecord
import com.example.data.ApiKeyRepository
import com.example.data.ApiKeyScope
import com.example.data.ChatMessage
import com.example.data.ChatModelTier
import com.example.data.ChatThread
import com.example.data.CitedSource
import com.example.data.EntryStatus
import com.example.data.GeneratedApiKey
import com.example.data.GoogleWorkspaceService
import com.example.data.GoogleWorkspaceSnapshot
import com.example.data.KnowledgeCategory
import com.example.data.KnowledgeEntry
import com.example.data.KnowledgeRepository
import com.example.data.MadarAiEngine
import com.example.data.StreamMetrics
import com.example.data.ThreadRepository
import com.example.data.WebSearchService
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val VM_TAG = "MadarViewModel"

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

sealed interface GenerationState {
    data object Idle : GenerationState
    data object MatchingKnowledge : GenerationState
    data object ReadingGoogle : GenerationState
    data object SearchingWeb : GenerationState
    data class Streaming(
        val partialText: String,
        val metrics: StreamMetrics,
        val sources: List<CitedSource>
    ) : GenerationState
    data class Error(val message: String, val lastPrompt: String) : GenerationState
}

data class QueuedChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val prompt: String,
    val attachments: List<MadarAiEngine.ChatAttachment> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class MadarViewModel(
    private val currentUserId: String,
    private val knowledgeRepo: KnowledgeRepository,
    private val threadRepo: ThreadRepository,
    private val apiKeyRepo: ApiKeyRepository,
    private val webSearchService: WebSearchService = WebSearchService(),
    private val googleService: GoogleWorkspaceService = GoogleWorkspaceService(),
    private val aiEngine: MadarAiEngine = MadarAiEngine()
) : ViewModel() {

    val approvedEntriesState: StateFlow<DataUiState<List<KnowledgeEntry>>> =
        knowledgeRepo.observeApprovedEntries()
            .map<List<KnowledgeEntry>, DataUiState<List<KnowledgeEntry>>> { DataUiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(DataUiState.Error(fsError?.message ?: error.message ?: "تعذر تحميل المعارف المعتمدة."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val myEntriesState: StateFlow<DataUiState<List<KnowledgeEntry>>> =
        knowledgeRepo.observeMyEntries()
            .map<List<KnowledgeEntry>, DataUiState<List<KnowledgeEntry>>> { DataUiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(DataUiState.Error(fsError?.message ?: error.message ?: "تعذر تحميل مساهماتك."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val threadsState: StateFlow<DataUiState<List<ChatThread>>> =
        threadRepo.observeThreads()
            .map<List<ChatThread>, DataUiState<List<ChatThread>>> { DataUiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(DataUiState.Error(fsError?.message ?: error.message ?: "تعذر تحميل المحادثات."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    private val _activeThreadId = MutableStateFlow<String?>(null)
    val activeThreadId: StateFlow<String?> = _activeThreadId.asStateFlow()

    val messagesState: StateFlow<DataUiState<List<ChatMessage>>> =
        _activeThreadId.flatMapLatest { tid ->
            if (tid.isNullOrBlank()) {
                flowOf(DataUiState.Success(emptyList()))
            } else {
                threadRepo.observeThreadMessages(tid)
                    .map<List<ChatMessage>, DataUiState<List<ChatMessage>>> { DataUiState.Success(it) }
                    .catch { error ->
                        val fsError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                        if (fsError == null && error is CancellationException) throw error
                        emit(DataUiState.Error(fsError?.message ?: error.message ?: "تعذر تحميل الرسائل."))
                    }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Success(emptyList()))

    val apiKeysState: StateFlow<DataUiState<List<ApiKeyRecord>>> =
        apiKeyRepo.observeKeys()
            .map<List<ApiKeyRecord>, DataUiState<List<ApiKeyRecord>>> { DataUiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(DataUiState.Error(fsError?.message ?: error.message ?: "تعذر تحميل مفاتيح API."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    private val _selectedModelTier = MutableStateFlow(ChatModelTier.XM1)
    val selectedModelTier: StateFlow<ChatModelTier> = _selectedModelTier.asStateFlow()

    private val _generationState = MutableStateFlow<GenerationState>(GenerationState.Idle)
    val generationState: StateFlow<GenerationState> = _generationState.asStateFlow()

    private val _useWebSearch = MutableStateFlow(true)
    val useWebSearch: StateFlow<Boolean> = _useWebSearch.asStateFlow()

    private val _useKnowledgeBase = MutableStateFlow(true)
    val useKnowledgeBase: StateFlow<Boolean> = _useKnowledgeBase.asStateFlow()

    private val _useGoogleContext = MutableStateFlow(true)
    val useGoogleContext: StateFlow<Boolean> = _useGoogleContext.asStateFlow()

    private val _googleAccessToken = MutableStateFlow<String?>(null)
    private val _googleSnapshot = MutableStateFlow(GoogleWorkspaceSnapshot())
    val googleSnapshot: StateFlow<GoogleWorkspaceSnapshot> = _googleSnapshot.asStateFlow()

    private val _isGoogleSyncing = MutableStateFlow(false)
    val isGoogleSyncing: StateFlow<Boolean> = _isGoogleSyncing.asStateFlow()

    private val _newlyGeneratedKey = MutableStateFlow<GeneratedApiKey?>(null)
    val newlyGeneratedKey: StateFlow<GeneratedApiKey?> = _newlyGeneratedKey.asStateFlow()

    private val _verifyingIds = MutableStateFlow<Set<String>>(emptySet())
    val verifyingIds: StateFlow<Set<String>> = _verifyingIds.asStateFlow()

    private val _busyEntryIds = MutableStateFlow<Set<String>>(emptySet())
    val busyEntryIds: StateFlow<Set<String>> = _busyEntryIds.asStateFlow()

    private val _sessionMetricsHistory = MutableStateFlow<List<StreamMetrics>>(emptyList())
    val sessionMetricsHistory: StateFlow<List<StreamMetrics>> = _sessionMetricsHistory.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _queuedMessages = MutableStateFlow<List<QueuedChatMessage>>(emptyList())
    val queuedMessages: StateFlow<List<QueuedChatMessage>> = _queuedMessages.asStateFlow()

    private var activeGenerationJob: Job? = null

    fun selectModelTier(tier: ChatModelTier) {
        _selectedModelTier.value = tier
        val tid = _activeThreadId.value ?: return
        viewModelScope.launch {
            threadRepo.updateThreadMeta(threadId = tid, modelTier = tier)
        }
    }

    fun selectThread(thread: ChatThread) {
        _activeThreadId.value = thread.id
        _selectedModelTier.value = thread.parsedModelTier
    }

    fun startNewThread() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _queuedMessages.value = emptyList()
        _generationState.value = GenerationState.Idle
        _activeThreadId.value = null
    }

    fun deleteThread(threadId: String) {
        val currentMsgs = if (_activeThreadId.value == threadId) {
            (messagesState.value as? DataUiState.Success)?.data?.map { it.id }.orEmpty()
        } else emptyList()
        viewModelScope.launch {
            val res = threadRepo.deleteThread(threadId, currentMsgs)
            if (res.isSuccess) {
                if (_activeThreadId.value == threadId) _activeThreadId.value = null
                _feedbackMessage.value = "تم حذف المحادثة."
            } else {
                _feedbackMessage.value = "تعذر حذف المحادثة: ${res.exceptionOrNull()?.localizedMessage.orEmpty()}"
            }
        }
    }

    fun toggleWebSearch() = _useWebSearch.update { !it }
    fun toggleKnowledgeBase() = _useKnowledgeBase.update { !it }
    fun toggleGoogleContext() = _useGoogleContext.update { !it }
    fun clearFeedback() { _feedbackMessage.value = null }
    fun dismissRevealedKey() { _newlyGeneratedKey.value = null }

    fun stopGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _generationState.value = GenerationState.Idle
    }

    fun removeQueuedMessage(id: String) {
        _queuedMessages.update { list -> list.filterNot { it.id == id } }
    }

    fun sendNextQueuedIfIdle() {
        if (activeGenerationJob?.isActive == true) return
        val next = _queuedMessages.value.firstOrNull() ?: return
        _queuedMessages.update { it.drop(1) }
        sendChatMessage(next.prompt, next.attachments)
    }

    fun onGoogleTokenAcquired(token: String) {
        _googleAccessToken.value = token
        syncGoogleWorkspace()
    }

    fun syncGoogleWorkspace(driveQuery: String = "") {
        val token = _googleAccessToken.value ?: return
        if (_isGoogleSyncing.value) return
        viewModelScope.launch {
            _isGoogleSyncing.value = true
            try {
                val snapshot = googleService.syncAll(token, driveQuery)
                _googleSnapshot.value = snapshot
                if (snapshot.errorMessage != null) {
                    _feedbackMessage.value = "تنبيه مزامنة Google: ${snapshot.errorMessage}"
                }
            } finally {
                _isGoogleSyncing.value = false
            }
        }
    }

    fun searchDriveFiles(query: String) {
        val token = _googleAccessToken.value ?: return
        viewModelScope.launch {
            _isGoogleSyncing.value = true
            try {
                val res = googleService.searchDriveFiles(token, query)
                res.onSuccess { files ->
                    _googleSnapshot.update { it.copy(files = files, lastSyncedMillis = System.currentTimeMillis()) }
                }.onFailure { err ->
                    _feedbackMessage.value = "تعذر البحث في Drive: ${err.localizedMessage.orEmpty()}"
                }
            } finally {
                _isGoogleSyncing.value = false
            }
        }
    }

    fun sendGmailApproved(to: String, subject: String, body: String) {
        val token = _googleAccessToken.value ?: run {
            _feedbackMessage.value = "اربط حساب Google Workspace أولًا."
            return
        }
        viewModelScope.launch {
            val res = googleService.sendEmail(token, to, subject, body)
            _feedbackMessage.value = if (res.isSuccess) {
                "تم إرسال البريد الإلكتروني عبر Gmail."
            } else {
                "فشل إرسال البريد: ${res.exceptionOrNull()?.localizedMessage.orEmpty()}"
            }
            if (res.isSuccess) syncGoogleWorkspace()
        }
    }

    fun createCalendarEventApproved(title: String, startIso: String, endIso: String, description: String) {
        val token = _googleAccessToken.value ?: run {
            _feedbackMessage.value = "اربط حساب Google Workspace أولًا."
            return
        }
        viewModelScope.launch {
            val res = googleService.createCalendarEvent(token, title, startIso, endIso, description)
            _feedbackMessage.value = if (res.isSuccess) {
                "تم إنشاء الموعد في Google Calendar."
            } else {
                "فشل إنشاء الموعد: ${res.exceptionOrNull()?.localizedMessage.orEmpty()}"
            }
            if (res.isSuccess) syncGoogleWorkspace()
        }
    }

    fun createApiKey(name: String, scopes: Set<ApiKeyScope>) {
        viewModelScope.launch {
            val res = apiKeyRepo.createKey(name, scopes)
            res.onSuccess { generated ->
                _newlyGeneratedKey.value = generated
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "تعذر إنشاء المفتاح."
            }
        }
    }

    fun testApiKey(record: ApiKeyRecord) {
        if (record.id.isBlank()) return
        viewModelScope.launch {
            val res = apiKeyRepo.recordUsage(record.id)
            _feedbackMessage.value = if (res.isSuccess) {
                "المفتاح ${record.keyPrefix} نشط وتم تسجيل طلب اختبار في الخزنة."
            } else {
                "تعذر اختبار المفتاح: ${res.exceptionOrNull()?.localizedMessage.orEmpty()}"
            }
        }
    }

    fun revokeApiKey(record: ApiKeyRecord) {
        viewModelScope.launch {
            val res = apiKeyRepo.revokeKey(record.id)
            _feedbackMessage.value = if (res.isSuccess) "تم إلغاء تفعيل المفتاح." else "تعذر إلغاء المفتاح."
        }
    }

    fun deleteApiKey(record: ApiKeyRecord) {
        viewModelScope.launch {
            val res = apiKeyRepo.deleteKey(record.id)
            _feedbackMessage.value = if (res.isSuccess) "تم حذف المفتاح من الخزنة." else "تعذر حذف المفتاح."
        }
    }

    fun sendChatMessage(
        rawPrompt: String,
        attachments: List<MadarAiEngine.ChatAttachment> = emptyList()
    ) {
        val prompt = rawPrompt.trim().ifBlank {
            if (attachments.isNotEmpty()) "حلّل هذه المرفقات واشرح محتواها بوضوح." else ""
        }
        if (prompt.isEmpty()) return

        // Queue/hold the message while the model is still generating, then run it automatically once done.
        if (activeGenerationJob?.isActive == true) {
            _queuedMessages.update {
                it + QueuedChatMessage(prompt = prompt, attachments = attachments)
            }
            return
        }

        val displayPrompt = if (attachments.isNotEmpty()) {
            "$prompt\n[مرفقات: ${attachments.joinToString(", ") { it.displayName }}]"
        } else prompt

        activeGenerationJob = viewModelScope.launch {
            var shouldDispatchNext = false
            try {
                // Ensure an active thread exists
                val threadId = _activeThreadId.value ?: run {
                    val title = prompt.take(44).ifBlank { "محادثة جديدة" }
                    val created = threadRepo.createThread(title, _selectedModelTier.value)
                    val newId = created.getOrThrow()
                    _activeThreadId.value = newId
                    newId
                }

                val historySnapshot = (messagesState.value as? DataUiState.Success)?.data.orEmpty()
                threadRepo.saveMessage(threadId = threadId, role = "user", text = displayPrompt)
                threadRepo.updateThreadMeta(
                    threadId = threadId,
                    lastPreview = displayPrompt.take(120),
                    incrementMessages = true
                )

                // Stage 1: Knowledge Base RAG
                val kbMatches = if (_useKnowledgeBase.value) {
                    _generationState.value = GenerationState.MatchingKnowledge
                    val approved = (approvedEntriesState.value as? DataUiState.Success)?.data.orEmpty()
                    findRelevantKnowledge(prompt, approved)
                } else emptyList()

                // Stage 2: Live Google Workspace context if authorized
                val googleCtx = if (_useGoogleContext.value && _googleSnapshot.value.isConnected) {
                    _generationState.value = GenerationState.ReadingGoogle
                    googleService.buildContextSnippet(_googleSnapshot.value)
                } else ""

                // Stage 3: Live Web search
                val directUrl = webSearchService.extractFirstHttpsUrl(prompt)
                val webSources = if (_useWebSearch.value || directUrl != null) {
                    _generationState.value = GenerationState.SearchingWeb
                    webSearchService.searchLive(prompt, directUrl = directUrl)
                } else emptyList()

                val citedSources = buildList {
                    kbMatches.forEach { entry ->
                        add(CitedSource(entry.title, entry.sourceUrl.ifBlank { "kb://${entry.id}" }, "kb"))
                    }
                    if (googleCtx.isNotBlank()) {
                        add(CitedSource("Google Workspace", "https://mail.google.com", "google"))
                    }
                    webSources.forEach { src ->
                        add(CitedSource("${src.title} (${src.origin})", src.url, "web"))
                    }
                }.take(10)

                _generationState.value = GenerationState.Streaming("", StreamMetrics(), citedSources)

                val (finalText, finalMetrics) = aiEngine.streamGroundedChat(
                    modelTier = _selectedModelTier.value,
                    history = historySnapshot,
                    userPrompt = prompt,
                    knowledgeMatches = kbMatches,
                    webSources = webSources,
                    googleContext = googleCtx,
                    attachments = attachments
                ) { partial, liveMetrics ->
                    _generationState.value = GenerationState.Streaming(partial, liveMetrics, citedSources)
                }

                if (finalText.isBlank()) {
                    _generationState.value = GenerationState.Error("لم يُرجع النموذج ردًا.", prompt)
                    return@launch
                }

                _sessionMetricsHistory.update { (it + finalMetrics).takeLast(20) }
                threadRepo.saveMessage(
                    threadId = threadId,
                    role = "model",
                    text = finalText,
                    metrics = finalMetrics,
                    usedWebSearch = webSources.isNotEmpty(),
                    knowledgeCount = kbMatches.size,
                    citedSources = citedSources
                )
                threadRepo.updateThreadMeta(
                    threadId = threadId,
                    lastPreview = finalText.take(120),
                    incrementMessages = true
                )
                _generationState.value = GenerationState.Idle
                shouldDispatchNext = true
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Chat timed out", e)
                _generationState.value = GenerationState.Error("انتهت مهلة الاتصال بالنموذج.", prompt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Chat failed", e)
                _generationState.value = GenerationState.Error(e.localizedMessage ?: "حدث خطأ أثناء الرد.", prompt)
            } finally {
                activeGenerationJob = null
                if (shouldDispatchNext) {
                    val next = _queuedMessages.value.firstOrNull()
                    if (next != null) {
                        _queuedMessages.update { it.drop(1) }
                        viewModelScope.launch {
                            sendChatMessage(next.prompt, next.attachments)
                        }
                    }
                }
            }
        }
    }

    fun submitKnowledgeEntry(
        title: String,
        content: String,
        category: KnowledgeCategory,
        sourceUrl: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val result = knowledgeRepo.submitEntry(title, content, category, sourceUrl)
            if (result.isSuccess) {
                _feedbackMessage.value = "تم الحفظ في قائمة المراجعة."
                onSuccess()
            } else {
                _feedbackMessage.value = result.exceptionOrNull()?.localizedMessage ?: "تعذر الحفظ."
            }
        }
    }

    fun verifyEntry(entry: KnowledgeEntry) {
        if (entry.id.isBlank() || entry.id in _verifyingIds.value) return
        viewModelScope.launch {
            _verifyingIds.update { it + entry.id }
            try {
                val query = "${entry.title} ${entry.content.take(100)}"
                val directUrl = entry.sourceUrl.takeIf { it.startsWith("https://") }
                val liveSources = webSearchService.searchLive(query, directUrl = directUrl)
                val verdict = aiEngine.verifyKnowledgeClaim(entry, liveSources)
                val saveRes = knowledgeRepo.saveVerificationResult(entry.id, verdict)
                _feedbackMessage.value = if (saveRes.isSuccess) {
                    "اكتمل الفحص: ${verdict.verificationStatus.arabicLabel} (${verdict.confidenceScore}%)"
                } else {
                    "تعذر حفظ نتيجة الفحص."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Verify failed", e)
                _feedbackMessage.value = "فشل الفحص: ${e.localizedMessage.orEmpty()}"
            } finally {
                _verifyingIds.update { it - entry.id }
            }
        }
    }

    fun decideEntry(entry: KnowledgeEntry, decision: EntryStatus, note: String) {
        if (entry.id.isBlank() || entry.id in _busyEntryIds.value) return
        viewModelScope.launch {
            _busyEntryIds.update { it + entry.id }
            try {
                val res = knowledgeRepo.decideEntryStatus(entry.id, decision, note)
                _feedbackMessage.value = if (res.isSuccess) {
                    if (decision == EntryStatus.APPROVED) "تم اعتماد المعلومة." else "تم رفض المعلومة."
                } else "تعذر تحديث الحالة."
            } finally {
                _busyEntryIds.update { it - entry.id }
            }
        }
    }

    fun deleteEntry(entry: KnowledgeEntry) {
        if (entry.id.isBlank() || entry.id in _busyEntryIds.value) return
        viewModelScope.launch {
            _busyEntryIds.update { it + entry.id }
            try {
                val res = knowledgeRepo.deleteEntry(entry.id)
                _feedbackMessage.value = if (res.isSuccess) "تم حذف المدخل." else "تعذر الحذف."
            } finally {
                _busyEntryIds.update { it - entry.id }
            }
        }
    }

    private fun findRelevantKnowledge(prompt: String, approved: List<KnowledgeEntry>): List<KnowledgeEntry> {
        if (approved.isEmpty()) return emptyList()
        val stopWords = setOf(
            "في", "من", "على", "إلى", "عن", "ما", "هو", "هي", "هل", "كيف",
            "ماذا", "أين", "متى", "لماذا", "هذا", "هذه", "التي", "الذي", "مع", "أو"
        )
        val tokens = prompt.lowercase()
            .split(Regex("""[\s،.؟!:,;()\[\]{}"']+"""))
            .filter { it.length >= 2 && it !in stopWords }.toSet()
        if (tokens.isEmpty()) return approved.take(2)
        return approved.map { entry ->
            val haystack = "${entry.title} ${entry.content} ${entry.parsedCategory.arabicLabel}".lowercase()
            val score = tokens.count { it in haystack } +
                (entry.title.lowercase().split(" ").count { it in tokens } * 2)
            entry to score
        }.filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<KnowledgeEntry, Int>> { it.second }
                .thenByDescending { it.first.confidenceScore })
            .take(4)
            .map { it.first }
    }

    fun isCurrentUserOwner(entry: KnowledgeEntry): Boolean = entry.ownerId == currentUserId
}
