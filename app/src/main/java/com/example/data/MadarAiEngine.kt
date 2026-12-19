package com.example.data

import android.util.Log
import com.example.operator.OperatorStepLog
import com.example.operator.PhoneActionType
import com.example.operator.PhoneAgentDecision
import com.example.operator.PhoneScreenSnapshot
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToLong

private const val TAG = "MadarAiEngine"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val CHAT_SYSTEM_PROMPT = """أنت النموذج "chat xM1" داخل تطبيق "chat xM1".
أسلوبك: هادئ، مباشر، احترافي، واضح باللغة العربية دون مبالغة أو بهرجة أو إطالة فارغة.
قواعدك:
1. إذا أُرفقت لك "معارف معتمدة" أو "مصادر إنترنت حية" أو "سياق Google Workspace"، اعتمد عليها أولًا واذكر عناوينها بوضوح، ولا تخترع روابط أو رسائل أو مواعيد غير مرفقة.
2. إذا لم تكفِ المصادر أو لم تكن خدمة Google متصلة، وضّح ذلك بهدوء وصدق.
3. إذا سُئلت عن حقيقتك التقنية، كن شفافًا أن واجهة chat xM1 تعمل سحابيًا على نماذج Gemini عبر Firebase AI Logic وليست شبكة 10B مدربة محليًا على الهاتف."""

private const val VERIFY_SYSTEM_PROMPT = """أنت مدقق حقائق تقني صارم داخل قاعدة معرفة "chat xM1".
قارن ادعاء المستخدم مع مصادر الإنترنت الحية المرفقة فقط:
- VERIFIED: المصادر الحية تدعم الادعاء بوضوح (ثقة 75-100).
- NEEDS_REVIEW: الأدلة غير كافية أو جزئية (ثقة 35-74).
- CONTRADICTED: المصادر الحية تنقض الادعاء بوضوح (ثقة 0-34).
اكتب ملخص الأدلة بالعربية الموجزة والدقيقة."""

private const val BROWSER_AGENT_SYSTEM_PROMPT = """أنت وكيل تصفح ويب ذكي داخل "chat xM1 Browser" في تطبيق "chat xM1".
تتحكم بمتصفح Chromium حقيقي نيابة عن المستخدم خطوة بخطوة:
الإجراءات المسموحة فقط:
- SEARCH: للبحث في Google عندما لا يكون هناك رابط محدد أو للعثور على نتائج جديدة (ضع نص البحث في query).
- NAVIGATE: لفتح رابط https:// أو http:// مباشر (ضع الرابط في url).
- CLICK_LINK: للضغط على أحد الروابط المرقمة في الصفحة الحالية (ضع رقم index في linkIndex).
- SCROLL: للتمرير في الصفحة الحالية (direction: "down" أو "up" أو "top" أو "bottom").
- BACK / FORWARD / RELOAD: للتنقل في سجل المتصفح.
- ANSWER: عندما تصبح لديك معلومات كافية للإجابة عن طلب المستخدم أو تلخيص الصفحة الحالية (اكتب الإجابة النهائية الواضحة بالعربية في message).
قواعد مهمة:
1. اعتمد فقط على محتوى الصفحة الحالية وروابطها الحقيقية، ولا تخترع معلومات أو روابط غير موجودة.
2. إذا كانت الصفحة الحالية فارغة وطلب المستخدم معلومة أو موقعًا، ابدأ بـ SEARCH أو NAVIGATE فورًا.
3. إذا كانت الصفحة الحالية تحتوي بالفعل على الإجابة المطلوبة (مثل التلخيص أو استخراج النقاط)، أعد ANSWER مباشرة ولا تُكثر من الخطوات.
4. لا تدخل روابط خطرة أو غير https/http."""

private const val PHONE_OPERATOR_SYSTEM_PROMPT = """أنت "chat xM1 Operator" — وكيل ذكاء اصطناعي أصيل لنظام Android يحاكي التحكم بالحاسوب (Computer Use) لكن على الهاتف، بموافقة المستخدم الكاملة.
تقرأ شجرة عناصر الشاشة الفعلية عبر خدمة إمكانية الوصول (AccessibilityService) وتنفذ أوامر صوتية أو نصية حقيقية خطوة بخطوة:
الإجراءات المسموحة:
- OPEN_SYSTEM_SETTING: لفتح إعدادات Android مباشرة (target: wifi / bluetooth / display / sound / battery / location / apps / accessibility / settings).
- OPEN_APP: لفتح تطبيق مثبت (target مثل: youtube, chrome, gmail, maps, calendar, drive, whatsapp, telegram, settings).
- SET_ALARM: لضبط منبه فعلي (hour: 0..23, minute: 0..59, text: عنوان المنبه).
- OPEN_URL: لفتح رابط https:// أو بحث في المتصفح الآمن (target: الرابط أو عبارة البحث).
- TAP_ELEMENT: للضغط على عنصر فعلي على الشاشة (elementIndex من قائمة العناصر الحالية). يتطلب تفعيل خدمة إمكانية الوصول.
- TYPE_TEXT: لكتابة نص في حقل إدخال على الشاشة (elementIndex, text). يتطلب تفعيل خدمة إمكانية الوصول.
- SCROLL: للتمرير (direction: down / up). يتطلب تفعيل خدمة إمكانية الوصول.
- BACK / HOME / RECENTS / NOTIFICATIONS: أزرار النظام العامة. تتطلب تفعيل خدمة إمكانية الوصول.
- WAIT: للانتظار لحظة حتى يفتح تطبيق آخر.
- DONE: عند اكتمال المهمة أو إذا تعذر التنفيذ (اكتب ملخصًا عربيًا واضحًا وموجزًا في finalMessage).
قواعد أمان صارمة:
1. إذا كانت المهمة تتضمن ضغط زر حساس (إرسال، دفع، شراء، تحويل، حذف)، اجعل requiresConfirmation = true.
2. لا تحاول قراءة أو إدخال كلمات المرور أبدًا.
3. إذا لم تكن خدمة إمكانية الوصول مفعّلة وكانت المهمة تتطلب لمس عناصر داخل تطبيق آخر، استخدم الإجراءات المباشرة المتاحة (OPEN_APP / OPEN_SYSTEM_SETTING / SET_ALARM / OPEN_URL) أو أرجع DONE موضحًا للمستخدم تفعيل إمكانية الوصول.
4. كن صادقًا ودقيقًا وموجزًا في reason وfinalMessage باللغة العربية."""

class MadarAiEngine {

    private fun createChatModel(
        modelName: String,
        level: ThinkingLevel,
        temp: Float = 0.4f,
        extraSystemInstruction: String = ""
    ): GenerativeModel {
        val mergedPrompt = buildString {
            append(CHAT_SYSTEM_PROMPT)
            if (extraSystemInstruction.isNotBlank()) {
                appendLine()
                appendLine()
                appendLine("=== تعليمات إضافية مخصّصة من المستخدم ===")
                append(extraSystemInstruction.trim().take(1500))
            }
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                temperature = temp.coerceIn(0f, 1f)
                maxOutputTokens = 4096
            },
            systemInstruction = content { text(mergedPrompt) }
        )
    }

    private val verificationSchema = Schema.obj(
        properties = mapOf(
            "verdict" to Schema.enumeration(
                values = listOf("VERIFIED", "NEEDS_REVIEW", "CONTRADICTED"),
                description = "Automated fact-check outcome based on live web sources."
            ),
            "confidenceScore" to Schema.integer(
                description = "Confidence percentage from 0 to 100."
            ),
            "evidenceSummary" to Schema.string(
                description = "Concise Arabic explanation summarizing supporting or contradicting evidence."
            )
        )
    )

    private fun createVerificationModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = verificationSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(VERIFY_SYSTEM_PROMPT) }
        )

    private val browserActionSchema = Schema.obj(
        properties = mapOf(
            "action" to Schema.enumeration(
                values = listOf("NAVIGATE", "SEARCH", "CLICK_LINK", "SCROLL", "BACK", "FORWARD", "RELOAD", "ANSWER"),
                description = "Next browser action to execute."
            ),
            "url" to Schema.string(
                description = "Target https:// or http:// URL when action is NAVIGATE."
            ),
            "query" to Schema.string(
                description = "Search query text when action is SEARCH."
            ),
            "linkIndex" to Schema.integer(
                description = "Zero-based link index from current page links when action is CLICK_LINK, or -1."
            ),
            "direction" to Schema.enumeration(
                values = listOf("down", "up", "top", "bottom"),
                description = "Scroll direction when action is SCROLL."
            ),
            "thoughtSummary" to Schema.string(
                description = "Short Arabic description (max 10 words) of why this step is taken."
            ),
            "message" to Schema.string(
                description = "Final Arabic response or summary when action is ANSWER."
            )
        )
    )

    private fun createBrowserAgentModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = browserActionSchema
                maxOutputTokens = 4096
                temperature = 0.25f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(BROWSER_AGENT_SYSTEM_PROMPT) }
        )

    private val phoneActionSchema = Schema.obj(
        properties = mapOf(
            "action" to Schema.enumeration(
                values = listOf(
                    "TAP_ELEMENT", "TYPE_TEXT", "SCROLL", "BACK", "HOME", "RECENTS",
                    "NOTIFICATIONS", "OPEN_APP", "OPEN_SYSTEM_SETTING", "SET_ALARM",
                    "OPEN_URL", "WAIT", "DONE"
                ),
                description = "Next Android phone operator action."
            ),
            "elementIndex" to Schema.integer(
                description = "Element index from active Accessibility screen nodes, or -1."
            ),
            "text" to Schema.string(
                description = "Text to type for TYPE_TEXT or alarm label for SET_ALARM."
            ),
            "direction" to Schema.enumeration(
                values = listOf("down", "up"),
                description = "Scroll direction."
            ),
            "target" to Schema.string(
                description = "App name, system setting key, or https URL."
            ),
            "hour" to Schema.integer(
                description = "Hour 0..23 for SET_ALARM, or -1."
            ),
            "minute" to Schema.integer(
                description = "Minute 0..59 for SET_ALARM."
            ),
            "reason" to Schema.string(
                description = "Short Arabic explanation (max 10 words) for this step."
            ),
            "finalMessage" to Schema.string(
                description = "Clear concise Arabic final reply when action is DONE."
            ),
            "requiresConfirmation" to Schema.boolean(
                description = "True if the action is sensitive (send, pay, buy, delete, transfer)."
            )
        )
    )

    private fun createPhoneOperatorModel(
        modelName: String,
        level: ThinkingLevel,
        maxTokens: Int = 360
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = phoneActionSchema
                maxOutputTokens = maxTokens
                temperature = 0.15f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(PHONE_OPERATOR_SYSTEM_PROMPT) }
        )

    private val xm1PrimaryModel by lazy { createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val xm1FastModel by lazy { createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }
    private val primaryVerifyModel by lazy { createVerificationModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackVerifyModel by lazy { createVerificationModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }
    private val primaryBrowserModel by lazy { createBrowserAgentModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackBrowserModel by lazy { createBrowserAgentModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }
    // Operator uses fast flash-lite model as primary for real-time sub-second phone control latency
    private val primaryOperatorModel by lazy { createPhoneOperatorModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, maxTokens = 320) }
    private val fallbackOperatorModel by lazy { createPhoneOperatorModel(PRIMARY_MODEL, ThinkingLevel.LOW, maxTokens = 512) }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryLabel: String,
        fallbackLabel: String,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, primaryLabel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, fallbackLabel) }
    }

    data class ChatAttachment(
        val displayName: String,
        val mimeType: String,
        val bytes: ByteArray
    )

    suspend fun streamGroundedChat(
        modelTier: ChatModelTier,
        history: List<ChatMessage>,
        userPrompt: String,
        knowledgeMatches: List<KnowledgeEntry>,
        webSources: List<WebSource>,
        googleContext: String,
        attachments: List<ChatAttachment> = emptyList(),
        onChunk: (partialText: String, liveMetrics: StreamMetrics) -> Unit
    ): Pair<String, StreamMetrics> {
        val chatHistory: List<Content> = history.takeLast(12).map { msg ->
            content(if (msg.role == "model") "model" else "user") { text(msg.text) }
        }

        val groundedPrompt = buildString {
            if (knowledgeMatches.isNotEmpty()) {
                appendLine("=== معارف معتمدة من قاعدة بيانات chat xM1 ===")
                knowledgeMatches.forEachIndexed { idx, entry ->
                    appendLine("[KB-${idx + 1}] ${entry.title} (ثقة: ${entry.confidenceScore}%)")
                    appendLine(entry.content)
                    if (entry.sourceUrl.isNotBlank()) appendLine("المصدر: ${entry.sourceUrl}")
                    appendLine()
                }
            }
            if (googleContext.isNotBlank()) {
                appendLine("=== سياق Google Workspace المتصل ===")
                appendLine(googleContext)
                appendLine()
            }
            if (webSources.isNotEmpty()) {
                appendLine("=== مصادر إنترنت حية مسترجعة الآن ===")
                webSources.forEachIndexed { idx, src ->
                    appendLine("[WEB-${idx + 1}] ${src.title} (${src.origin})")
                    appendLine(src.snippet)
                    appendLine("الرابط: ${src.url}")
                    appendLine()
                }
            }
            appendLine("=== رسالة المستخدم ===")
            append(userPrompt)
        }

        val streamBlock: suspend (GenerativeModel, String) -> Pair<String, StreamMetrics> = { model, label ->
            val startNano = System.nanoTime()
            var firstTokenNano = 0L
            var exactCandidatesTokens = 0L
            var exactPromptTokens = 0L
            var hasExactTokens = false
            val buffer = StringBuilder()

            val chat = model.startChat(history = chatHistory)
            val flow = if (attachments.isEmpty()) {
                chat.sendMessageStream(groundedPrompt)
            } else {
                val multimodalContent = content("user") {
                    attachments.forEach { att ->
                        part(InlineDataPart(att.bytes, att.mimeType, att.displayName))
                    }
                    text(groundedPrompt)
                }
                chat.sendMessageStream(multimodalContent)
            }
            flow.collect { chunk ->
                val meta = chunk.usageMetadata
                if (meta != null) {
                    val candCount = meta.candidatesTokenCount
                    if (candCount != null && candCount > 0) {
                        exactCandidatesTokens = candCount.toLong()
                        hasExactTokens = true
                    }
                    if (meta.promptTokenCount > 0) {
                        exactPromptTokens = meta.promptTokenCount.toLong()
                    }
                }

                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    val nowNano = System.nanoTime()
                    if (firstTokenNano == 0L) firstTokenNano = nowNano
                    buffer.append(delta)

                    val elapsedMs = max(1L, (nowNano - startNano) / 1_000_000L)
                    val ttftMs = max(0L, (firstTokenNano - startNano) / 1_000_000L)
                    val streamedTokens = if (hasExactTokens && exactCandidatesTokens > 0L) {
                        exactCandidatesTokens
                    } else {
                        estimateTokens(buffer.toString())
                    }
                    val genSeconds = max(0.05, (nowNano - firstTokenNano) / 1_000_000_000.0)
                    val tps = (streamedTokens / genSeconds).coerceIn(0.0, 9999.0)

                    onChunk(
                        buffer.toString(),
                        StreamMetrics(
                            modelUsed = label,
                            ttftMs = ttftMs,
                            durationMs = elapsedMs,
                            outputTokens = streamedTokens,
                            promptTokens = exactPromptTokens,
                            tokensPerSecond = tps,
                            exactTokenCount = hasExactTokens
                        )
                    )
                }
            }

            val endNano = System.nanoTime()
            val finalDurationMs = max(1L, (endNano - startNano) / 1_000_000L)
            val finalTtftMs = if (firstTokenNano > 0L) max(0L, (firstTokenNano - startNano) / 1_000_000L) else finalDurationMs
            val finalText = buffer.toString().trim()
            val finalTokens = if (hasExactTokens && exactCandidatesTokens > 0L) {
                exactCandidatesTokens
            } else {
                estimateTokens(finalText)
            }
            val genSec = max(0.05, finalDurationMs / 1000.0)
            val finalTps = ((finalTokens / genSec) * 10.0).roundToLong() / 10.0

            finalText to StreamMetrics(
                modelUsed = label,
                ttftMs = finalTtftMs,
                durationMs = finalDurationMs,
                outputTokens = finalTokens,
                promptTokens = exactPromptTokens,
                tokensPerSecond = finalTps.coerceIn(0.0, 9999.0),
                exactTokenCount = hasExactTokens
            )
        }

        val modelCfg = AppPreferences.modelConfig.value
        val desiredLevel = when (modelCfg.thinkingLevel.uppercase()) {
            "MINIMAL" -> ThinkingLevel.MINIMAL
            "MEDIUM" -> ThinkingLevel.MEDIUM
            else -> ThinkingLevel.LOW
        }
        val activePrimary = createChatModel(
            modelName = PRIMARY_MODEL,
            level = desiredLevel,
            temp = modelCfg.temperature,
            extraSystemInstruction = modelCfg.customSystemPrompt
        )
        val activeFast = createChatModel(
            modelName = FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL,
            temp = modelCfg.temperature,
            extraSystemInstruction = modelCfg.customSystemPrompt
        )

        return when (modelTier) {
            ChatModelTier.XM1 -> runWithFallback(
                primary = activePrimary,
                fallback = activeFast,
                primaryLabel = ChatModelTier.XM1.displayName,
                fallbackLabel = ChatModelTier.XM1_FAST.displayName,
                block = streamBlock
            )
            ChatModelTier.XM1_FAST -> withTimeout(FALLBACK_TIMEOUT_MS) {
                streamBlock(activeFast, ChatModelTier.XM1_FAST.displayName)
            }
        }
    }

    suspend fun verifyKnowledgeClaim(
        entry: KnowledgeEntry,
        webSources: List<WebSource>
    ): VerificationResult {
        val prompt = buildString {
            appendLine("عنوان المعلومة: ${entry.title}")
            appendLine("التصنيف: ${entry.parsedCategory.arabicLabel}")
            appendLine("نص الادعاء المراد التحقق منه:")
            appendLine(entry.content)
            if (entry.sourceUrl.isNotBlank()) appendLine("الرابط المرفق: ${entry.sourceUrl}")
            appendLine()
            if (webSources.isEmpty()) {
                appendLine("ملاحظة: لم تُرجع واجهات الإنترنت الحية مصادر مطابقة كافية؛ اجعل النتيجة NEEDS_REVIEW بثقة منخفضة أو متوسطة ووضّح ذلك بصدق.")
            } else {
                appendLine("=== المصادر الحية التي تم جلبها الآن ===")
                webSources.forEachIndexed { i, src ->
                    appendLine("[${i + 1}] ${src.title} (${src.origin})")
                    appendLine(src.snippet)
                    appendLine("الرابط: ${src.url}")
                    appendLine()
                }
            }
        }

        return runWithFallback(
            primary = primaryVerifyModel,
            fallback = fallbackVerifyModel,
            primaryLabel = ChatModelTier.XM1.displayName,
            fallbackLabel = ChatModelTier.XM1_FAST.displayName
        ) { model, label ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            val jsonString = buffer.toString()
            if (jsonString.isBlank()) throw IllegalStateException("لم يُرجع محرك التحقق نتيجة صالحة.")
            val json = JSONObject(jsonString)
            VerificationResult(
                verificationStatus = VerificationStatus.fromRaw(json.optString("verdict", "NEEDS_REVIEW")),
                confidenceScore = json.optInt("confidenceScore", 50).coerceIn(0, 100),
                evidenceSummary = json.optString("evidenceSummary", "لم تتوفر أدلة كافية.").take(1150),
                sources = webSources.map { it.url }.distinct().take(8),
                modelUsed = label
            )
        }
    }

    suspend fun decideBrowserAction(
        userGoal: String,
        snapshot: BrowserPageSnapshot,
        completedSteps: List<BrowserAgentStep>,
        stepNumber: Int,
        maxSteps: Int
    ): BrowserAgentDecision {
        val prompt = buildString {
            appendLine("=== طلب المستخدم ===")
            appendLine(userGoal)
            appendLine("الخطوة الحالية: $stepNumber من $maxSteps")
            if (stepNumber >= maxSteps) {
                appendLine("مهم: هذه آخر خطوة متاحة — أعد ANSWER الآن بما وصلت إليه من معلومات.")
            }
            if (completedSteps.isNotEmpty()) {
                appendLine()
                appendLine("=== الخطوات السابقة ===")
                completedSteps.forEach { st ->
                    appendLine("${st.index}. [${st.actionType.name}] ${st.description}")
                }
            }
            appendLine()
            appendLine("=== حالة المتصفح الآن ===")
            appendLine("الرابط: ${snapshot.url.ifBlank { "(صفحة جديدة فارغة)" }}")
            appendLine("العنوان: ${snapshot.title.ifBlank { "(بدون عنوان)" }}")
            if (snapshot.textExcerpt.isNotBlank()) {
                appendLine("--- مقتطف نص الصفحة ---")
                appendLine(snapshot.textExcerpt.take(10_000))
            }
            if (snapshot.links.isNotEmpty()) {
                appendLine("--- الروابط الظاهرة (مرقمة للاستخدام مع CLICK_LINK) ---")
                snapshot.links.take(35).forEach { link ->
                    appendLine("[${link.index}] ${link.text.take(80)} -> ${link.url.take(140)}")
                }
            }
        }

        return runWithFallback(
            primary = primaryBrowserModel,
            fallback = fallbackBrowserModel,
            primaryLabel = ChatModelTier.XM1.displayName,
            fallbackLabel = ChatModelTier.XM1_FAST.displayName
        ) { model, _ ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            val rawJson = buffer.toString()
            if (rawJson.isBlank()) throw IllegalStateException("لم يُرجع وكيل المتصفح قرارًا صالحًا.")
            val obj = JSONObject(rawJson)
            BrowserAgentDecision(
                action = BrowserAgentActionType.fromRaw(obj.optString("action", "ANSWER")),
                url = obj.optString("url", "").trim(),
                query = obj.optString("query", "").trim(),
                linkIndex = obj.optInt("linkIndex", -1),
                direction = obj.optString("direction", "down").trim().lowercase(),
                message = obj.optString("message", "").trim(),
                thoughtSummary = obj.optString("thoughtSummary", "").trim()
            )
        }
    }

    suspend fun decidePhoneAction(
        userCommand: String,
        snapshot: PhoneScreenSnapshot,
        completedSteps: List<OperatorStepLog>,
        stepNumber: Int,
        maxSteps: Int
    ): PhoneAgentDecision {
        val prompt = buildString {
            appendLine("=== أمر المستخدم ===")
            appendLine(userCommand)
            appendLine("الخطوة الحالية: $stepNumber من $maxSteps")
            if (stepNumber >= maxSteps) {
                appendLine("مهم: هذه آخر خطوة — أرجع DONE الآن بملخص عربي واضح لما تم.")
            }
            if (completedSteps.isNotEmpty()) {
                appendLine()
                appendLine("=== الخطوات المنفذة سابقًا ===")
                completedSteps.forEach { st ->
                    appendLine("${st.index}. [${st.action.name}] ${st.description}")
                }
            }
            appendLine()
            appendLine("=== حالة خدمة إمكانية الوصول والشاشة ===")
            appendLine("مفعّلة: ${if (snapshot.accessibilityConnected) "نعم" else "لا"}")
            if (snapshot.accessibilityConnected) {
                appendLine("التطبيق النشط: ${snapshot.packageName}")
                if (snapshot.windowTitle.isNotBlank()) appendLine("العنوان الظاهر: ${snapshot.windowTitle}")
                if (snapshot.elements.isNotEmpty()) {
                    appendLine("--- عناصر الشاشة ---")
                    snapshot.elements.take(35).forEach { el ->
                        val flags = buildList {
                            if (el.isClickable) add("c")
                            if (el.isEditable) add("e")
                            if (el.isScrollable) add("s")
                        }.joinToString(",")
                        appendLine("[${el.index}] ${el.label.take(55)} (${el.className.take(18)}${if (flags.isNotBlank()) ":$flags" else ""})")
                    }
                }
            } else {
                appendLine("ملاحظة: خدمة إمكانية الوصول غير مفعّلة حاليًا؛ استخدم الإجراءات المباشرة المتاحة أو وضّح للمستخدم تفعيلها.")
            }
        }

        val fastBlock: suspend (GenerativeModel, String) -> PhoneAgentDecision = { model, _ ->
            val response = model.generateContent(prompt)
            val rawJson = response.text.orEmpty()
            if (rawJson.isBlank()) throw IllegalStateException("لم يُرجع مشغّل الهاتف قرارًا صالحًا.")
            val obj = JSONObject(rawJson)
            PhoneAgentDecision(
                action = PhoneActionType.fromRaw(obj.optString("action", "DONE")),
                elementIndex = obj.optInt("elementIndex", -1),
                text = obj.optString("text", "").trim(),
                direction = obj.optString("direction", "down").trim().lowercase(),
                target = obj.optString("target", "").trim(),
                hour = obj.optInt("hour", -1),
                minute = obj.optInt("minute", 0),
                reason = obj.optString("reason", "").trim(),
                finalMessage = obj.optString("finalMessage", "").trim(),
                requiresConfirmation = obj.optBoolean("requiresConfirmation", false)
            )
        }

        return try {
            withTimeout(8_000L) { fastBlock(primaryOperatorModel, ChatModelTier.XM1_FAST.displayName) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Fast operator model timed out; falling back to primary", e)
            withTimeout(18_000L) { fastBlock(fallbackOperatorModel, ChatModelTier.XM1.displayName) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Fast operator model hit transient error; falling back", e)
            withTimeout(18_000L) { fastBlock(fallbackOperatorModel, ChatModelTier.XM1.displayName) }
        }
    }

    private fun estimateTokens(text: String): Long {
        if (text.isBlank()) return 0L
        val wordCount = text.trim().split(Regex("\\s+")).size
        val charEstimate = (text.length / 3.8).toLong()
        return max(1L, max(wordCount.toLong(), charEstimate))
    }
}
