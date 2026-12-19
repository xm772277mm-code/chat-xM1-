package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BrowserAgentActionType
import com.example.data.BrowserAgentDecision
import com.example.data.BrowserAgentStep
import com.example.data.BrowserPageSnapshot
import com.example.data.BrowserProtectionDetector
import com.example.data.BrowserSecuritySettings
import com.example.data.BrowserTab
import com.example.data.BrowserUrlHelper
import com.example.data.MadarAiEngine
import com.example.data.PendingDownloadPrompt
import com.example.data.SecurityBlockEvent
import com.example.data.SecurityBlockType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val BROWSER_VM_TAG = "BrowserViewModel"
private const val MAX_AGENT_STEPS = 5

data class PendingBrowserLoad(
    val tabId: String,
    val url: String,
    val nonce: Long = System.nanoTime()
)

data class QueuedBrowserGoal(
    val id: String = java.util.UUID.randomUUID().toString(),
    val goal: String
)

class BrowserViewModel(
    private val aiEngine: MadarAiEngine = MadarAiEngine()
) : ViewModel() {

    private val initialTab = BrowserTab()

    private val _tabs = MutableStateFlow(listOf(initialTab))
    val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(initialTab.id)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private val _pendingLoad = MutableStateFlow<PendingBrowserLoad?>(null)
    val pendingLoad: StateFlow<PendingBrowserLoad?> = _pendingLoad.asStateFlow()

    private val _pendingAgentGoal = MutableStateFlow<String?>(null)
    val pendingAgentGoal: StateFlow<String?> = _pendingAgentGoal.asStateFlow()

    private val _securitySettings = MutableStateFlow(BrowserSecuritySettings())
    val securitySettings: StateFlow<BrowserSecuritySettings> = _securitySettings.asStateFlow()

    private val _securityEvent = MutableStateFlow<SecurityBlockEvent?>(null)
    val securityEvent: StateFlow<SecurityBlockEvent?> = _securityEvent.asStateFlow()

    private val _pendingDownload = MutableStateFlow<PendingDownloadPrompt?>(null)
    val pendingDownload: StateFlow<PendingDownloadPrompt?> = _pendingDownload.asStateFlow()

    private val _autoChromeHandoffUrl = MutableStateFlow<Pair<String, Long>?>(null)
    val autoChromeHandoffUrl: StateFlow<Pair<String, Long>?> = _autoChromeHandoffUrl.asStateFlow()

    private val _agentRunning = MutableStateFlow(false)
    val agentRunning: StateFlow<Boolean> = _agentRunning.asStateFlow()

    private val _agentStatusText = MutableStateFlow("")
    val agentStatusText: StateFlow<String> = _agentStatusText.asStateFlow()

    private val _currentStepNumber = MutableStateFlow(0)
    val currentStepNumber: StateFlow<Int> = _currentStepNumber.asStateFlow()

    private val _currentActionType = MutableStateFlow<BrowserAgentActionType?>(null)
    val currentActionType: StateFlow<BrowserAgentActionType?> = _currentActionType.asStateFlow()

    private val _activeGoal = MutableStateFlow("")
    val activeGoal: StateFlow<String> = _activeGoal.asStateFlow()

    private val _queuedGoals = MutableStateFlow<List<QueuedBrowserGoal>>(emptyList())
    val queuedGoals: StateFlow<List<QueuedBrowserGoal>> = _queuedGoals.asStateFlow()

    private val _agentSteps = MutableStateFlow<List<BrowserAgentStep>>(emptyList())
    val agentSteps: StateFlow<List<BrowserAgentStep>> = _agentSteps.asStateFlow()

    private val _agentFinalAnswer = MutableStateFlow<String?>(null)
    val agentFinalAnswer: StateFlow<String?> = _agentFinalAnswer.asStateFlow()

    private val _agentError = MutableStateFlow<String?>(null)
    val agentError: StateFlow<String?> = _agentError.asStateFlow()

    private val _openAgentSheetSignal = MutableStateFlow(0L)
    val openAgentSheetSignal: StateFlow<Long> = _openAgentSheetSignal.asStateFlow()

    val maxAgentSteps: Int = MAX_AGENT_STEPS

    private var agentJob: Job? = null

    fun activeTab(): BrowserTab =
        _tabs.value.firstOrNull { it.id == _activeTabId.value } ?: _tabs.value.first()

    fun addNewTab(initialUrl: String = ""): BrowserTab {
        val safeUrl = if (initialUrl.isBlank()) "" else BrowserUrlHelper.normalizeInputToUrl(initialUrl)
        val tab = BrowserTab(
            url = safeUrl,
            title = if (safeUrl.isBlank()) "جاهز لمهمة جديدة" else BrowserUrlHelper.displayHost(safeUrl)
        )
        _tabs.update { it + tab }
        _activeTabId.value = tab.id
        if (safeUrl.isNotBlank()) {
            _pendingLoad.value = PendingBrowserLoad(tab.id, safeUrl)
        }
        return tab
    }

    fun selectTab(tabId: String) {
        if (_tabs.value.any { it.id == tabId }) {
            _activeTabId.value = tabId
        }
    }

    fun closeTab(tabId: String) {
        val current = _tabs.value
        if (current.size <= 1) {
            resetWorkspace()
            return
        }
        val idx = current.indexOfFirst { it.id == tabId }
        val updated = current.filterNot { it.id == tabId }
        _tabs.value = updated
        if (_activeTabId.value == tabId) {
            val fallback = updated.getOrElse((idx - 1).coerceAtLeast(0)) { updated.first() }
            _activeTabId.value = fallback.id
        }
    }

    fun resetWorkspace() {
        stopAgent()
        _securityEvent.value = null
        clearAgentOutput()
        val fresh = BrowserTab()
        _tabs.value = listOf(fresh)
        _activeTabId.value = fresh.id
    }

    fun openUrlInActiveOrNewTab(rawUrl: String, forceNewTab: Boolean = false) {
        val normalized = BrowserUrlHelper.normalizeInputToUrl(rawUrl)
        if (!BrowserUrlHelper.isSafeWebUrl(normalized)) return

        // Pre-check login-protected URLs before loading in embedded WebView
        val preBlock = BrowserProtectionDetector.inspectUrl(normalized)
        if (preBlock != null) {
            handleSecurityBlock(preBlock)
            return
        }

        _securityEvent.value = null
        val current = activeTab()
        if (forceNewTab && _tabs.value.size < 6) {
            addNewTab(normalized)
        } else {
            updateTabState(current.id) {
                it.copy(url = normalized, title = BrowserUrlHelper.displayHost(normalized), errorMessage = null)
            }
            _pendingLoad.value = PendingBrowserLoad(current.id, normalized)
        }
    }

    fun queueAgentGoalFromOutside(goal: String) {
        val trimmed = goal.trim()
        if (trimmed.isEmpty()) return
        _pendingAgentGoal.value = trimmed
        _openAgentSheetSignal.value = System.nanoTime()
    }

    fun consumePendingLoad(nonce: Long) {
        if (_pendingLoad.value?.nonce == nonce) {
            _pendingLoad.value = null
        }
    }

    fun consumePendingAgentGoal(): String? {
        val g = _pendingAgentGoal.value
        _pendingAgentGoal.value = null
        return g
    }

    fun consumeAutoChromeHandoff(nonce: Long) {
        if (_autoChromeHandoffUrl.value?.second == nonce) {
            _autoChromeHandoffUrl.value = null
        }
    }

    fun updateTabState(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        _tabs.update { list ->
            list.map { tab -> if (tab.id == tabId) transform(tab) else tab }
        }
    }

    fun toggleThirdPartyCookies() {
        _securitySettings.update { it.copy(thirdPartyCookiesEnabled = !it.thirdPartyCookiesEnabled) }
    }

    fun toggleAutoOpenCustomTab() {
        _securitySettings.update { it.copy(autoOpenCustomTabOnBlock = !it.autoOpenCustomTabOnBlock) }
    }

    fun requestDownload(prompt: PendingDownloadPrompt) {
        _pendingDownload.value = prompt
    }

    fun dismissDownload() {
        _pendingDownload.value = null
    }

    fun clearSecurityEvent() {
        _securityEvent.value = null
    }

    fun handleSecurityBlock(event: SecurityBlockEvent) {
        val shouldAutoOpen = event.type.allowChromeHandoff &&
            _securitySettings.value.autoOpenCustomTabOnBlock &&
            BrowserUrlHelper.isSafeWebUrl(event.url)

        val enriched = event.copy(handedOffToChrome = shouldAutoOpen)
        _securityEvent.value = enriched

        if (_agentRunning.value) {
            stopAgent()
            _agentSteps.update {
                it + BrowserAgentStep(
                    index = it.size + 1,
                    actionType = BrowserAgentActionType.ANSWER,
                    description = event.reason,
                    url = event.url,
                    isWarning = true
                )
            }
            _agentFinalAnswer.value = buildString {
                append(event.type.arabicTitle)
                append('\n')
                append(event.reason)
                if (shouldAutoOpen) {
                    append("\n\nتم فتح الصفحة تلقائيًا في Chrome الآمن لحماية حسابك وتجنب رفض المتصفح المدمج. لا يستطيع الوكيل قراءة محتوى الصفحات داخل Chrome الرسمي.")
                }
            }
        }

        if (shouldAutoOpen) {
            _autoChromeHandoffUrl.value = event.url to System.nanoTime()
        }
    }

    fun removeQueuedGoal(id: String) {
        _queuedGoals.update { list -> list.filterNot { it.id == id } }
    }

    fun clearAgentOutput() {
        _agentSteps.value = emptyList()
        _agentFinalAnswer.value = null
        _agentError.value = null
        _agentStatusText.value = ""
        _currentStepNumber.value = 0
        _currentActionType.value = null
        _activeGoal.value = ""
    }

    fun stopAgent() {
        agentJob?.cancel()
        agentJob = null
        _agentRunning.value = false
        _agentStatusText.value = ""
        _currentActionType.value = null
    }

    fun runBrowserAgent(
        rawGoal: String,
        readSnapshot: suspend () -> BrowserPageSnapshot,
        executeAction: suspend (BrowserAgentDecision, BrowserPageSnapshot) -> String
    ) {
        val goal = rawGoal.trim()
        if (goal.isEmpty()) return

        // If the browser agent is currently working, hold/queue the message until it finishes!
        if (_agentRunning.value) {
            _queuedGoals.update { it + QueuedBrowserGoal(goal = goal) }
            return
        }

        agentJob?.cancel()
        _agentRunning.value = true
        _securityEvent.value = null
        _agentSteps.value = emptyList()
        _agentFinalAnswer.value = null
        _agentError.value = null
        _activeGoal.value = goal
        _currentStepNumber.value = 0
        _currentActionType.value = null
        _agentStatusText.value = "قراءة حالة بيئة الوكيل…"

        agentJob = viewModelScope.launch {
            var completedNaturally = false
            try {
                val steps = mutableListOf<BrowserAgentStep>()

                for (stepNum in 1..MAX_AGENT_STEPS) {
                    _currentStepNumber.value = stepNum
                    _agentStatusText.value = "الخطوة $stepNum: فحص الصفحة وتحليل الطلب…"
                    val snapshot = readSnapshot()

                    // Detect anti-bot / login rejection before letting the model loop on a blocked page
                    val contentBlock = BrowserProtectionDetector.inspectPageContent(snapshot)
                    if (contentBlock != null) {
                        _agentSteps.value = steps.toList()
                        handleSecurityBlock(contentBlock)
                        return@launch
                    }

                    val decision = aiEngine.decideBrowserAction(
                        userGoal = goal,
                        snapshot = snapshot,
                        completedSteps = steps,
                        stepNumber = stepNum,
                        maxSteps = MAX_AGENT_STEPS
                    )

                    val stepLabel = decision.thoughtSummary.ifBlank {
                        when (decision.action) {
                            BrowserAgentActionType.SEARCH -> "البحث عن: ${decision.query}"
                            BrowserAgentActionType.NAVIGATE -> "فتح: ${BrowserUrlHelper.displayHost(decision.url)}"
                            BrowserAgentActionType.CLICK_LINK -> "الضغط على رابط #${decision.linkIndex}"
                            BrowserAgentActionType.SCROLL -> "تمرير الصفحة (${decision.direction})"
                            BrowserAgentActionType.BACK -> "العودة للصفحة السابقة"
                            BrowserAgentActionType.FORWARD -> "التقدم للصفحة التالية"
                            BrowserAgentActionType.RELOAD -> "إعادة تحميل الصفحة"
                            BrowserAgentActionType.ANSWER -> "صياغة النتيجة النهائية"
                        }
                    }

                    _currentActionType.value = decision.action
                    if (decision.action == BrowserAgentActionType.ANSWER) {
                        val answer = decision.message.ifBlank {
                            "اكتملت المهمة على الصفحة: ${snapshot.title.ifBlank { snapshot.url }}"
                        }
                        steps += BrowserAgentStep(stepNum, decision.action, stepLabel, snapshot.url)
                        _agentSteps.value = steps.toList()
                        _agentFinalAnswer.value = answer
                        completedNaturally = true
                        return@launch
                    }

                    // Pre-check target URL before NAVIGATE / CLICK_LINK
                    val candidateUrl = when (decision.action) {
                        BrowserAgentActionType.NAVIGATE -> BrowserUrlHelper.normalizeInputToUrl(decision.url)
                        BrowserAgentActionType.CLICK_LINK -> snapshot.links.firstOrNull { it.index == decision.linkIndex }?.url.orEmpty()
                        else -> ""
                    }
                    if (candidateUrl.isNotBlank()) {
                        val preBlock = BrowserProtectionDetector.inspectUrl(candidateUrl)
                        if (preBlock != null) {
                            _agentSteps.value = steps.toList()
                            handleSecurityBlock(preBlock)
                            return@launch
                        }
                    }

                    _agentStatusText.value = stepLabel
                    val execNote = executeAction(decision, snapshot)
                    steps += BrowserAgentStep(
                        index = stepNum,
                        actionType = decision.action,
                        description = if (execNote.isNotBlank()) "$stepLabel ($execNote)" else stepLabel,
                        url = candidateUrl.ifBlank {
                            if (decision.action == BrowserAgentActionType.SEARCH) {
                                BrowserUrlHelper.buildSearchUrl(decision.query)
                            } else snapshot.url
                        }
                    )
                    _agentSteps.value = steps.toList()

                    delay(
                        when (decision.action) {
                            BrowserAgentActionType.SCROLL -> 650L
                            BrowserAgentActionType.NAVIGATE,
                            BrowserAgentActionType.SEARCH,
                            BrowserAgentActionType.CLICK_LINK,
                            BrowserAgentActionType.BACK,
                            BrowserAgentActionType.FORWARD,
                            BrowserAgentActionType.RELOAD -> 1950L
                            BrowserAgentActionType.ANSWER -> 0L
                        }
                    )
                }

                if (_agentFinalAnswer.value == null) {
                    val lastTab = activeTab()
                    _agentFinalAnswer.value = "اكتملت خطوات الوكيل. الصفحة الحالية: ${lastTab.title} (${lastTab.url})"
                }
                completedNaturally = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(BROWSER_VM_TAG, "Agent browser failed", e)
                _agentError.value = e.localizedMessage ?: "تعذر إتمام مهمة التصفح."
            } finally {
                _agentRunning.value = false
                _agentStatusText.value = ""
                _currentActionType.value = null
                agentJob = null
                if (completedNaturally) {
                    val nextQueued = _queuedGoals.value.firstOrNull()
                    if (nextQueued != null) {
                        _queuedGoals.update { it.drop(1) }
                        viewModelScope.launch {
                            delay(450L)
                            runBrowserAgent(nextQueued.goal, readSnapshot, executeAction)
                        }
                    }
                }
            }
        }
    }
}
