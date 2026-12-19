package com.example.operator

enum class PhoneActionType {
    TAP_ELEMENT,
    TYPE_TEXT,
    SCROLL,
    BACK,
    HOME,
    RECENTS,
    NOTIFICATIONS,
    OPEN_APP,
    OPEN_SYSTEM_SETTING,
    SET_ALARM,
    OPEN_URL,
    WAIT,
    DONE;

    companion object {
        fun fromRaw(raw: String): PhoneActionType =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: DONE
    }
}

data class ScreenElementNode(
    val index: Int,
    val label: String,
    val viewId: String,
    val className: String,
    val isClickable: Boolean,
    val isEditable: Boolean,
    val isScrollable: Boolean,
    val centerX: Int,
    val centerY: Int
)

data class PhoneScreenSnapshot(
    val packageName: String = "",
    val windowTitle: String = "",
    val accessibilityConnected: Boolean = false,
    val elements: List<ScreenElementNode> = emptyList()
)

data class PhoneAgentDecision(
    val action: PhoneActionType,
    val elementIndex: Int = -1,
    val text: String = "",
    val direction: String = "down",
    val target: String = "",
    val hour: Int = -1,
    val minute: Int = 0,
    val reason: String = "",
    val finalMessage: String = "",
    val requiresConfirmation: Boolean = false
)

data class OperatorStepLog(
    val index: Int,
    val action: PhoneActionType,
    val description: String,
    val isSensitive: Boolean = false,
    val isError: Boolean = false
)

data class QuickOperatorMission(
    val label: String,
    val command: String
)

object OperatorSafety {
    val quickMissions = listOf(
        QuickOperatorMission("إعدادات Wi-Fi", "افتح إعدادات الواي فاي"),
        QuickOperatorMission("إعدادات البلوتوث", "افتح إعدادات البلوتوث"),
        QuickOperatorMission("ضبط منبه", "اضبط منبه الساعة 7:30 صباحًا باسم عمل"),
        QuickOperatorMission("فتح YouTube", "افتح تطبيق YouTube"),
        QuickOperatorMission("فتح Chrome", "افتح موقع https://ar.wikipedia.org في المتصفح الآمن"),
        QuickOperatorMission("إظهار الإشعارات", "افتح لوحة الإشعارات")
    )

    private val SENSITIVE_KEYWORDS = listOf(
        "إرسال", "ارسال", "دفع", "شراء", "تحويل", "حذف", "إزالة", "مسح نهائي",
        "موافقة على الدفع", "تأكيد الطلب", "send", "pay", "purchase", "buy now",
        "transfer", "delete", "remove permanently", "checkout", "confirm payment"
    )

    fun isSensitiveLabel(label: String): Boolean {
        val lower = label.trim().lowercase()
        return SENSITIVE_KEYWORDS.any { it in lower }
    }
}
