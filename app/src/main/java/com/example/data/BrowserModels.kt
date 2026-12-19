package com.example.data

import android.net.Uri
import java.net.URLEncoder
import java.util.UUID

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val url: String = "",
    val title: String = "جاهز لمهمة جديدة",
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val errorMessage: String? = null
)

data class BrowserLink(
    val index: Int,
    val text: String,
    val url: String
)

data class BrowserPageSnapshot(
    val url: String = "",
    val title: String = "",
    val textExcerpt: String = "",
    val links: List<BrowserLink> = emptyList()
)

enum class BrowserAgentActionType {
    NAVIGATE,
    SEARCH,
    CLICK_LINK,
    SCROLL,
    BACK,
    FORWARD,
    RELOAD,
    ANSWER;

    companion object {
        fun fromRaw(raw: String): BrowserAgentActionType =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: ANSWER
    }
}

data class BrowserAgentStep(
    val index: Int,
    val actionType: BrowserAgentActionType,
    val description: String,
    val url: String = "",
    val isWarning: Boolean = false
)

data class BrowserAgentDecision(
    val action: BrowserAgentActionType,
    val url: String = "",
    val query: String = "",
    val linkIndex: Int = -1,
    val direction: String = "down",
    val message: String = "",
    val thoughtSummary: String = ""
)

data class BrowserSecuritySettings(
    val thirdPartyCookiesEnabled: Boolean = false,
    val autoOpenCustomTabOnBlock: Boolean = true,
    val safeBrowsingEnabled: Boolean = true
)

enum class SecurityBlockType(val arabicTitle: String, val allowChromeHandoff: Boolean) {
    SAFE_BROWSING("تم حظر موقع خطير (Safe Browsing)", allowChromeHandoff = false),
    SSL_ERROR("تم رفض شهادة أمان غير موثوقة (SSL)", allowChromeHandoff = false),
    LOGIN_PROTECTED("يتطلب متصفح Chrome الآمن لتسجيل الدخول", allowChromeHandoff = true),
    BOT_CHALLENGE("رصد تحقق بشري أو حماية ضد المتصفحات المدمجة", allowChromeHandoff = true),
    HTTP_FORBIDDEN("رفض الموقع الطلب من المتصفح المدمج", allowChromeHandoff = true)
}

data class SecurityBlockEvent(
    val url: String,
    val type: SecurityBlockType,
    val reason: String,
    val handedOffToChrome: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class PendingDownloadPrompt(
    val url: String,
    val fileName: String,
    val mimeType: String,
    val contentLength: Long,
    val userAgent: String
)

data class BrowserQuickMission(
    val label: String,
    val goal: String
)

object BrowserUrlHelper {

    val quickMissions = listOf(
        BrowserQuickMission(
            "أحدث أخبار الذكاء الاصطناعي",
            "ابحث عن أحدث أخبار الذكاء الاصطناعي وافتح أول نتيجة موثوقة ولخّص أهم النقاط"
        ),
        BrowserQuickMission(
            "مقال الحوسبة الكمومية",
            "افتح ويكيبيديا العربية عن الحوسبة الكمومية ولخّص المفهوم وتطبيقاته"
        ),
        BrowserQuickMission(
            "مشاريع GitHub الرائجة",
            "افتح github.com/trending واستخرج أبرز 5 مشاريع وظاهر وصف كل منها"
        ),
        BrowserQuickMission(
            "مراجع Android الرسمية",
            "افتح developer.android.com وابحث عن أحدث إرشادات Jetpack Compose"
        )
    )

    private val DOMAIN_LIKE_REGEX = Regex(
        """^(localhost|\d{1,3}(\.\d{1,3}){3}|([a-zA-Z0-9-]+\.)+[a-zA-Z]{2,})(:\d+)?(/.*)?$"""
    )

    fun isSafeWebUrl(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        val lower = raw.trim().lowercase()
        return lower.startsWith("https://") || lower.startsWith("http://")
    }

    fun buildSearchUrl(query: String): String {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return "https://www.google.com/search?q=$encoded"
    }

    fun normalizeInputToUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase()
        if (lower.startsWith("https://") || lower.startsWith("http://")) {
            return trimmed
        }
        if (!trimmed.contains(" ") && DOMAIN_LIKE_REGEX.matches(trimmed)) {
            return "https://$trimmed"
        }
        return buildSearchUrl(trimmed)
    }

    fun displayHost(rawUrl: String): String {
        if (rawUrl.isBlank()) return "جاهز للمهمة"
        return try {
            val host = Uri.parse(rawUrl).host
            if (host.isNullOrBlank()) rawUrl else host.removePrefix("www.")
        } catch (_: Exception) {
            rawUrl
        }
    }

    fun looksLikeDirectBrowseRequest(prompt: String): Boolean {
        val p = prompt.trim().lowercase()
        val triggers = listOf(
            "افتح موقع ", "افتح رابط ", "تصفح ", "ادخل على ", "ادخل موقع ",
            "افتح المتصفح", "في المتصفح", "open in browser", "browse to ", "navigate to "
        )
        return triggers.any { p.contains(it) }
    }
}

object BrowserProtectionDetector {

    private val LOGIN_PROTECTED_HOSTS = listOf(
        "accounts.google.com",
        "oauth2.googleapis.com",
        "login.microsoftonline.com",
        "appleid.apple.com",
        "signin.aws.amazon.com"
    )

    private val LOGIN_PROTECTED_URL_TOKENS = listOf(
        "disallowed_useragent",
        "/o/oauth2/auth",
        "/o/oauth2/v2/auth",
        "signin/v2/",
        "webauthn",
        "passkey"
    )

    private val CHALLENGE_TITLE_MARKERS = listOf(
        "just a moment",
        "attention required",
        "security check",
        "verify you are human",
        "checking your browser",
        "access denied",
        "bot verification",
        "please wait while we verify",
        "تأكيد أنك إنسان",
        "تحقق من أنك لست روبوت",
        "تم رفض الوصول"
    )

    private val CHALLENGE_BODY_MARKERS = listOf(
        "disallowed_useragent",
        "this browser or app may not be secure",
        "couldn’t sign you in",
        "couldn't sign you in",
        "enable javascript and cookies to continue",
        "verify you are human by completing",
        "checking if the site connection is secure",
        "ray id",
        "cf-chl-bypass",
        "perimeterx",
        "datadome",
        "المتصفح أو التطبيق قد لا يكون آمنًا",
        "المتصفح غير مدعوم"
    )

    fun inspectUrl(rawUrl: String): SecurityBlockEvent? {
        if (rawUrl.isBlank()) return null
        val lower = rawUrl.lowercase()
        val host = try {
            Uri.parse(rawUrl).host?.lowercase().orEmpty()
        } catch (_: Exception) {
            ""
        }

        if (LOGIN_PROTECTED_URL_TOKENS.any { it in lower }) {
            return SecurityBlockEvent(
                url = rawUrl,
                type = SecurityBlockType.LOGIN_PROTECTED,
                reason = "يرفض هذا الموقع تسجيل الدخول عبر المتصفحات المدمجة لحماية حسابك؛ يُفتح عبر Chrome الآمن."
            )
        }
        if (LOGIN_PROTECTED_HOSTS.any { host == it || host.endsWith(".$it") }) {
            return SecurityBlockEvent(
                url = rawUrl,
                type = SecurityBlockType.LOGIN_PROTECTED,
                reason = "صفحة تسجيل دخول حساسة (${host.removePrefix("www.")}) تتطلب محرك Chrome الرسمي الموثوق."
            )
        }
        return null
    }

    fun inspectPageContent(snapshot: BrowserPageSnapshot): SecurityBlockEvent? {
        inspectUrl(snapshot.url)?.let { return it }

        val titleLower = snapshot.title.lowercase()
        val bodyLower = snapshot.textExcerpt.take(2500).lowercase()

        if (CHALLENGE_TITLE_MARKERS.any { it in titleLower }) {
            return SecurityBlockEvent(
                url = snapshot.url,
                type = SecurityBlockType.BOT_CHALLENGE,
                reason = "يعرض الموقع صفحة تحقق بشري أو حماية (${snapshot.title.take(50)})، لذا حُوّلت إلى Chrome الآمن."
            )
        }

        val hasBodyMarker = CHALLENGE_BODY_MARKERS.any { it in bodyLower }
        if (hasBodyMarker) {
            val isLoginMsg = "sign you in" in bodyLower ||
                "not be secure" in bodyLower ||
                "disallowed_useragent" in bodyLower ||
                "قد لا يكون آمنًا" in bodyLower
            return SecurityBlockEvent(
                url = snapshot.url,
                type = if (isLoginMsg) SecurityBlockType.LOGIN_PROTECTED else SecurityBlockType.BOT_CHALLENGE,
                reason = if (isLoginMsg) {
                    "اكتُشف رفض تسجيل الدخول داخل المتصفح المدمج؛ تم التحويل إلى Chrome الآمن."
                } else {
                    "اكتُشف نظام تحقق أو حماية يرفض المتصفح المدمج؛ يُفضّل فتحه في Chrome الآمن."
                }
            )
        }

        return null
    }
}
