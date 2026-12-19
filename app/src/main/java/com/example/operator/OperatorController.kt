package com.example.operator

import android.content.Context
import android.util.Log
import com.example.data.AppPreferences
import com.example.data.MadarAiEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val OP_CTRL_TAG = "OperatorController"
private const val MAX_OPERATOR_STEPS = 8

data class PendingSensitiveConfirmation(
    val decision: PhoneAgentDecision,
    val description: String,
    val deferred: CompletableDeferred<Boolean>
)

/**
 * Shared singleton controller keeping OperatorScreen, FloatingOverlayService,
 * and LockScreenOperatorActivity perfectly synchronized with instant local fast-paths
 * and low-latency cloud Gemini fallback.
 */
object OperatorController {

    private val aiEngine by lazy { MadarAiEngine() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _statusText = MutableStateFlow("")
    val statusText: StateFlow<String> = _statusText.asStateFlow()

    private val _steps = MutableStateFlow<List<OperatorStepLog>>(emptyList())
    val steps: StateFlow<List<OperatorStepLog>> = _steps.asStateFlow()

    private val _finalMessage = MutableStateFlow<String?>(null)
    val finalMessage: StateFlow<String?> = _finalMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _speakReplies = MutableStateFlow(true)
    val speakReplies: StateFlow<Boolean> = _speakReplies.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingSensitiveConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingSensitiveConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _overlayRunning = MutableStateFlow(false)
    val overlayRunning: StateFlow<Boolean> = _overlayRunning.asStateFlow()

    private val _lastLatencyMs = MutableStateFlow<Long?>(null)
    val lastLatencyMs: StateFlow<Long?> = _lastLatencyMs.asStateFlow()

    private val _lastWasLocalFastPath = MutableStateFlow(false)
    val lastWasLocalFastPath: StateFlow<Boolean> = _lastWasLocalFastPath.asStateFlow()

    private var activeJob: Job? = null

    fun setOverlayRunning(running: Boolean) {
        _overlayRunning.value = running
    }

    fun toggleSpeakReplies() {
        val next = !_speakReplies.value
        _speakReplies.value = next
        AppPreferences.updateModel { it.copy(autoSpeakReplies = next) }
    }

    fun syncSpeakRepliesFromPrefs() {
        _speakReplies.value = AppPreferences.modelConfig.value.autoSpeakReplies
    }

    fun clearLogs() {
        _steps.value = emptyList()
        _finalMessage.value = null
        _errorMessage.value = null
        _statusText.value = ""
        _lastLatencyMs.value = null
        _lastWasLocalFastPath.value = false
    }

    fun resolveConfirmation(approved: Boolean) {
        val current = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        current.deferred.complete(approved)
    }

    fun stopExecution() {
        _pendingConfirmation.value?.deferred?.complete(false)
        _pendingConfirmation.value = null
        activeJob?.cancel()
        activeJob = null
        _isRunning.value = false
        _statusText.value = ""
    }

    fun executeCommand(
        context: Context,
        rawCommand: String,
        onSpeak: ((String) -> Unit)? = null
    ) {
        val command = rawCommand.trim()
        if (command.isEmpty() || _isRunning.value) return

        stopExecution()
        _isRunning.value = true
        _steps.value = emptyList()
        _finalMessage.value = null
        _errorMessage.value = null
        _lastLatencyMs.value = null
        _lastWasLocalFastPath.value = false
        _statusText.value = "تنفيذ فوري…"

        val appCtx = context.applicationContext
        val startMs = System.currentTimeMillis()

        activeJob = scope.launch {
            try {
                // 1) Instant on-device fast-path for common commands (zero cloud latency!)
                val fastDecision = tryFastLocalCommand(command)
                if (fastDecision != null) {
                    val a11yService = MadarAccessibilityService.activeInstance()
                    val (ok, note) = performAction(
                        appCtx,
                        a11yService,
                        PhoneScreenSnapshot(accessibilityConnected = a11yService != null),
                        fastDecision
                    )
                    val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                    _lastLatencyMs.value = elapsed
                    _lastWasLocalFastPath.value = true
                    _steps.value = listOf(
                        OperatorStepLog(
                            index = 1,
                            action = fastDecision.action,
                            description = if (note.isNotBlank()) "${fastDecision.reason} ($note)" else fastDecision.reason,
                            isError = !ok
                        )
                    )
                    val reply = if (ok) fastDecision.finalMessage.ifBlank { note } else note
                    _finalMessage.value = reply
                    if (_speakReplies.value && reply.isNotBlank()) onSpeak?.invoke(reply)
                    return@launch
                }

                // 2) Fast cloud multi-step agent loop (gemini-3.5-flash-lite primary)
                val maxSteps = AppPreferences.modelConfig.value.operatorMaxSteps.coerceIn(4, 12)
                val logs = mutableListOf<OperatorStepLog>()
                for (stepNum in 1..maxSteps) {
                    val a11yService = MadarAccessibilityService.activeInstance()
                    val snapshot = a11yService?.captureScreenSnapshot()
                        ?: PhoneScreenSnapshot(accessibilityConnected = false)

                    _statusText.value = "الخطوة $stepNum: تحليل الشاشة…"
                    val decision = aiEngine.decidePhoneAction(
                        userCommand = command,
                        snapshot = snapshot,
                        completedSteps = logs,
                        stepNumber = stepNum,
                        maxSteps = maxSteps
                    )

                    if (_lastLatencyMs.value == null) {
                        _lastLatencyMs.value = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                        _lastWasLocalFastPath.value = false
                    }

                    val stepDesc = decision.reason.ifBlank { decision.action.name }

                    if (decision.action == PhoneActionType.DONE) {
                        val reply = decision.finalMessage.ifBlank {
                            if (logs.isNotEmpty()) "تم تنفيذ الأمر بنجاح." else "لم يتم تنفيذ أي إجراء."
                        }
                        logs += OperatorStepLog(stepNum, PhoneActionType.DONE, stepDesc)
                        _steps.value = logs.toList()
                        _finalMessage.value = reply
                        if (_speakReplies.value) onSpeak?.invoke(reply)
                        return@launch
                    }

                    val targetElement = snapshot.elements.firstOrNull { it.index == decision.elementIndex }
                    val isSensitive = decision.requiresConfirmation ||
                        (decision.action == PhoneActionType.TAP_ELEMENT &&
                            targetElement != null && OperatorSafety.isSensitiveLabel(targetElement.label))

                    if (isSensitive) {
                        val confirmDesc = when (decision.action) {
                            PhoneActionType.TAP_ELEMENT -> "الضغط على «${targetElement?.label ?: "#${decision.elementIndex}"}»"
                            PhoneActionType.TYPE_TEXT -> "كتابة «${decision.text.take(40)}» داخل «${targetElement?.label ?: "حقل"}»"
                            else -> stepDesc
                        }
                        _statusText.value = "بانتظار موافقتك…"
                        val deferred = CompletableDeferred<Boolean>()
                        _pendingConfirmation.value = PendingSensitiveConfirmation(
                            decision = decision,
                            description = confirmDesc,
                            deferred = deferred
                        )
                        val approved = deferred.await()
                        if (!approved) {
                            val cancelMsg = "تم إلغاء الإجراء الحساس بناءً على طلبك."
                            logs += OperatorStepLog(stepNum, decision.action, cancelMsg, isSensitive = true)
                            _steps.value = logs.toList()
                            _finalMessage.value = cancelMsg
                            if (_speakReplies.value) onSpeak?.invoke(cancelMsg)
                            return@launch
                        }
                    }

                    _statusText.value = stepDesc
                    val (ok, execNote) = performAction(appCtx, a11yService, snapshot, decision)
                    logs += OperatorStepLog(
                        index = stepNum,
                        action = decision.action,
                        description = if (execNote.isNotBlank()) "$stepDesc ($execNote)" else stepDesc,
                        isSensitive = isSensitive,
                        isError = !ok
                    )
                    _steps.value = logs.toList()

                    if (!ok && decision.action in listOf(
                            PhoneActionType.TAP_ELEMENT,
                            PhoneActionType.TYPE_TEXT,
                            PhoneActionType.SCROLL
                        ) && a11yService == null
                    ) {
                        val hint = "يتطلب هذا الإجراء تفعيل خدمة إمكانية الوصول لمشغّل chat xM1 من الإعدادات."
                        _finalMessage.value = hint
                        if (_speakReplies.value) onSpeak?.invoke(hint)
                        return@launch
                    }

                    if (a11yService == null && decision.action in listOf(
                            PhoneActionType.OPEN_SYSTEM_SETTING,
                            PhoneActionType.OPEN_APP,
                            PhoneActionType.SET_ALARM,
                            PhoneActionType.OPEN_URL
                        )
                    ) {
                        val msg = decision.finalMessage.ifBlank { execNote.ifBlank { "تم تنفيذ الأمر." } }
                        _finalMessage.value = msg
                        if (_speakReplies.value) onSpeak?.invoke(msg)
                        return@launch
                    }

                    // Tightened delays for snappy operator responsiveness
                    delay(
                        when (decision.action) {
                            PhoneActionType.WAIT -> 800L
                            PhoneActionType.OPEN_APP,
                            PhoneActionType.OPEN_SYSTEM_SETTING,
                            PhoneActionType.OPEN_URL -> 950L
                            else -> 420L
                        }
                    )
                }

                val endMsg = "وصل الوكيل إلى الحد الأقصى للخطوات ($maxSteps)."
                _finalMessage.value = endMsg
                if (_speakReplies.value) onSpeak?.invoke(endMsg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(OP_CTRL_TAG, "Phone operator failed", e)
                _errorMessage.value = e.localizedMessage ?: "تعذر تنفيذ الأمر."
            } finally {
                _pendingConfirmation.value = null
                _isRunning.value = false
                _statusText.value = ""
                activeJob = null
            }
        }
    }

    /**
     * Zero-latency local pattern router for ultra-common single-step commands.
     * Complex or ambiguous multi-step commands return null and go to Gemini flash-lite.
     */
    private fun tryFastLocalCommand(raw: String): PhoneAgentDecision? {
        val text = raw.trim().lowercase()
        val words = text.split(Regex("\\s+"))
        // Only fast-path short direct commands (avoid intercepting compound requests like "افتح واتساب وأرسل...")
        if (words.size > 6 || " و" in text || " ثم " in text || " and " in text || " then " in text) {
            return null
        }

        return when {
            text in listOf("ارجع", "رجوع", "للخلف", "back", "go back") ->
                PhoneAgentDecision(PhoneActionType.BACK, reason = "رجوع للخلف", finalMessage = "تم الرجوع.")
            text in listOf("الرئيسية", "الشاشة الرئيسية", "هوم", "home") ->
                PhoneAgentDecision(PhoneActionType.HOME, reason = "العودة للرئيسية", finalMessage = "تم فتح الشاشة الرئيسية.")
            text in listOf("التطبيقات الأخيرة", "الاخيرة", "recents", "recent apps") ->
                PhoneAgentDecision(PhoneActionType.RECENTS, reason = "فتح التطبيقات الأخيرة", finalMessage = "تم عرض التطبيقات الأخيرة.")
            "إشعارات" in text || "اشعارات" in text || "notifications" in text ->
                PhoneAgentDecision(PhoneActionType.NOTIFICATIONS, reason = "فتح الإشعارات", finalMessage = "تم فتح لوحة الإشعارات.")
            text in listOf("انزل", "مرر للأسفل", "مرر للاسفل", "scroll down") ->
                PhoneAgentDecision(PhoneActionType.SCROLL, direction = "down", reason = "تمرير للأسفل", finalMessage = "تم التمرير للأسفل.")
            text in listOf("اصعد", "مرر للأعلى", "مرر للاعلى", "scroll up") ->
                PhoneAgentDecision(PhoneActionType.SCROLL, direction = "up", reason = "تمرير للأعلى", finalMessage = "تم التمرير للأعلى.")
            ("افتح" in text || "شغل" in text || "open" in text) && ("واي فاي" in text || "وايفاي" in text || "wifi" in text) ->
                PhoneAgentDecision(PhoneActionType.OPEN_SYSTEM_SETTING, target = "wifi", reason = "فتح إعدادات Wi-Fi", finalMessage = "تم فتح إعدادات الواي فاي.")
            ("افتح" in text || "open" in text) && ("بلوتوث" in text || "bluetooth" in text) ->
                PhoneAgentDecision(PhoneActionType.OPEN_SYSTEM_SETTING, target = "bluetooth", reason = "فتح إعدادات البلوتوث", finalMessage = "تم فتح إعدادات البلوتوث.")
            ("افتح" in text || "open" in text) && ("سطوع" in text || "الشاشة" in text || "display" in text) ->
                PhoneAgentDecision(PhoneActionType.OPEN_SYSTEM_SETTING, target = "display", reason = "فتح إعدادات الشاشة", finalMessage = "تم فتح إعدادات الشاشة.")
            ("افتح" in text || "open" in text) && ("الصوت" in text || "صوت" in text || "sound" in text) ->
                PhoneAgentDecision(PhoneActionType.OPEN_SYSTEM_SETTING, target = "sound", reason = "فتح إعدادات الصوت", finalMessage = "تم فتح إعدادات الصوت.")
            ("افتح" in text || "open" in text) && ("بطارية" in text || "battery" in text) ->
                PhoneAgentDecision(PhoneActionType.OPEN_SYSTEM_SETTING, target = "battery", reason = "فتح إعدادات البطارية", finalMessage = "تم فتح إعدادات البطارية.")
            ("افتح" in text || "open" in text) && ("إعدادات" in text || "اعدادات" in text || "settings" in text) && words.size <= 3 ->
                PhoneAgentDecision(PhoneActionType.OPEN_SYSTEM_SETTING, target = "settings", reason = "فتح الإعدادات", finalMessage = "تم فتح إعدادات الهاتف.")
            ("افتح" in text || "شغل" in text || "open" in text) && ("يوتيوب" in text || "youtube" in text) && words.size <= 4 ->
                PhoneAgentDecision(PhoneActionType.OPEN_APP, target = "youtube", reason = "فتح YouTube", finalMessage = "تم فتح YouTube.")
            ("افتح" in text || "شغل" in text || "open" in text) && ("واتساب" in text || "whatsapp" in text) && words.size <= 4 ->
                PhoneAgentDecision(PhoneActionType.OPEN_APP, target = "whatsapp", reason = "فتح WhatsApp", finalMessage = "تم فتح WhatsApp.")
            ("افتح" in text || "شغل" in text || "open" in text) && ("تيليجرام" in text || "telegram" in text) && words.size <= 4 ->
                PhoneAgentDecision(PhoneActionType.OPEN_APP, target = "telegram", reason = "فتح Telegram", finalMessage = "تم فتح Telegram.")
            ("افتح" in text || "شغل" in text || "open" in text) && ("جيميل" in text || "gmail" in text) && words.size <= 4 ->
                PhoneAgentDecision(PhoneActionType.OPEN_APP, target = "gmail", reason = "فتح Gmail", finalMessage = "تم فتح Gmail.")
            ("افتح" in text || "شغل" in text || "open" in text) && ("خرائط" in text || "maps" in text) && words.size <= 4 ->
                PhoneAgentDecision(PhoneActionType.OPEN_APP, target = "maps", reason = "فتح الخرائط", finalMessage = "تم فتح خرائط Google.")
            ("افتح" in text || "شغل" in text || "open" in text) && ("كروم" in text || "chrome" in text) && words.size <= 4 ->
                PhoneAgentDecision(PhoneActionType.OPEN_APP, target = "chrome", reason = "فتح Chrome", finalMessage = "تم فتح Chrome.")
            ("افتح" in text || "شغل" in text || "open" in text) && ("درايف" in text || "drive" in text) && words.size <= 4 ->
                PhoneAgentDecision(PhoneActionType.OPEN_APP, target = "drive", reason = "فتح Drive", finalMessage = "تم فتح Google Drive.")
            ("افتح" in text || "شغل" in text || "open" in text) && ("تقويم" in text || "calendar" in text) && words.size <= 4 ->
                PhoneAgentDecision(PhoneActionType.OPEN_APP, target = "calendar", reason = "فتح التقويم", finalMessage = "تم فتح Google Calendar.")
            else -> null
        }
    }

    private fun performAction(
        context: Context,
        a11y: MadarAccessibilityService?,
        snapshot: PhoneScreenSnapshot,
        decision: PhoneAgentDecision
    ): Pair<Boolean, String> = when (decision.action) {
        PhoneActionType.OPEN_SYSTEM_SETTING -> DeviceActionExecutor.openSystemSetting(context, decision.target)
        PhoneActionType.OPEN_APP -> DeviceActionExecutor.openApp(context, decision.target)
        PhoneActionType.SET_ALARM -> DeviceActionExecutor.setAlarm(context, decision.hour, decision.minute, decision.text)
        PhoneActionType.OPEN_URL -> DeviceActionExecutor.openUrl(context, decision.target)
        PhoneActionType.WAIT -> true to "انتظار"
        PhoneActionType.BACK,
        PhoneActionType.HOME,
        PhoneActionType.RECENTS,
        PhoneActionType.NOTIFICATIONS -> {
            if (a11y == null) false to "إمكانية الوصول غير مفعّلة"
            else a11y.performSystemAction(decision.action) to "إجراء نظام"
        }
        PhoneActionType.SCROLL -> {
            if (a11y == null) false to "إمكانية الوصول غير مفعّلة"
            else a11y.scrollScreen(decision.direction) to decision.direction
        }
        PhoneActionType.TAP_ELEMENT -> {
            if (a11y == null) return false to "إمكانية الوصول غير مفعّلة"
            val el = snapshot.elements.firstOrNull { it.index == decision.elementIndex }
                ?: return false to "لم يُعثر على العنصر"
            a11y.tapElement(el) to el.label.take(28)
        }
        PhoneActionType.TYPE_TEXT -> {
            if (a11y == null) return false to "إمكانية الوصول غير مفعّلة"
            val el = snapshot.elements.firstOrNull { it.index == decision.elementIndex }
                ?: snapshot.elements.firstOrNull { it.isEditable }
                ?: return false to "لم يُعثر على حقل إدخال"
            a11y.typeTextInElement(el, decision.text) to "كتابة نص"
        }
        PhoneActionType.DONE -> true to ""
    }
}
