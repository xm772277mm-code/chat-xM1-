package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ChatModelTier(
    val displayName: String,
    val description: String,
    val underlyingModelId: String
) {
    XM1(
        displayName = "chat xM1",
        description = "متوازن للاستدلال والتحليل والمصادر",
        underlyingModelId = "gemini-4-hydrogen"
    ),
    XM1_FAST(
        displayName = "chat xM1 Fast",
        description = "فائق السرعة للردود اليومية والمباشرة",
        underlyingModelId = "gemini-3.5-flash-lite"
    );

    companion object {
        fun fromRaw(raw: String): ChatModelTier =
            entries.firstOrNull { it.name == raw } ?: XM1
    }
}

enum class KnowledgeCategory(val labelResName: String, val arabicLabel: String) {
    TECH("cat_tech", "تقنية"),
    SCIENCE("cat_science", "علوم"),
    HISTORY("cat_history", "تاريخ"),
    NEWS("cat_news", "أخبار"),
    GENERAL("cat_general", "عام");

    companion object {
        fun fromRaw(raw: String): KnowledgeCategory =
            entries.firstOrNull { it.name == raw } ?: GENERAL
    }
}

enum class EntryStatus(val arabicLabel: String) {
    PENDING("قيد المراجعة"),
    APPROVED("معتمدة"),
    REJECTED("مرفوضة");

    companion object {
        fun fromRaw(raw: String): EntryStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class VerificationStatus(val arabicLabel: String) {
    UNVERIFIED("بانتظار الفحص"),
    VERIFIED("موثوق آليًا"),
    NEEDS_REVIEW("يحتاج مراجعة"),
    CONTRADICTED("متعارض مع المصادر");

    companion object {
        fun fromRaw(raw: String): VerificationStatus =
            entries.firstOrNull { it.name == raw } ?: UNVERIFIED
    }
}

enum class ApiKeyScope(val key: String, val arabicLabel: String) {
    CHAT("chat", "محادثة chat xM1"),
    WEB_SEARCH("web_search", "البحث الحي بالويب"),
    KNOWLEDGE_READ("knowledge_read", "قراءة المعرفة المعتمدة"),
    KNOWLEDGE_VERIFY("knowledge_verify", "تشغيل التحقق الآلي");

    companion object {
        fun fromKey(raw: String): ApiKeyScope? = entries.firstOrNull { it.key == raw }
    }
}

enum class ApiKeyStatus(val arabicLabel: String) {
    ACTIVE("نشط"),
    REVOKED("ملغى");

    companion object {
        fun fromRaw(raw: String): ApiKeyStatus =
            entries.firstOrNull { it.name == raw } ?: REVOKED
    }
}

@Keep
@IgnoreExtraProperties
data class KnowledgeEntry(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorName: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = KnowledgeCategory.GENERAL.name,
    val sourceUrl: String = "",
    val status: String = EntryStatus.PENDING.name,
    val verificationStatus: String = VerificationStatus.UNVERIFIED.name,
    val confidenceScore: Long = 0L,
    val evidenceSummary: String = "",
    val verificationSources: List<String> = emptyList(),
    val reviewNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val verifiedAt: Timestamp? = null
) {
    val parsedCategory: KnowledgeCategory get() = KnowledgeCategory.fromRaw(category)
    val parsedStatus: EntryStatus get() = EntryStatus.fromRaw(status)
    val parsedVerification: VerificationStatus get() = VerificationStatus.fromRaw(verificationStatus)
}

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val title: String = "محادثة جديدة",
    val modelTier: String = ChatModelTier.XM1.name,
    val lastPreview: String = "",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedModelTier: ChatModelTier get() = ChatModelTier.fromRaw(modelTier)
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val role: String = "user",
    val text: String = "",
    val modelUsed: String = "",
    val ttftMs: Long = 0L,
    val durationMs: Long = 0L,
    val outputTokens: Long = 0L,
    val promptTokens: Long = 0L,
    val tokensPerSecond: Double = 0.0,
    val exactTokenCount: Boolean = false,
    val usedWebSearch: Boolean = false,
    val knowledgeCount: Long = 0L,
    val sourceTitles: List<String> = emptyList(),
    val sourceUrls: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ApiKeyRecord(
    @DocumentId val id: String = "",
    val name: String = "",
    val keyPrefix: String = "",
    val keyHash: String = "",
    val scopes: List<String> = emptyList(),
    val status: String = ApiKeyStatus.ACTIVE.name,
    val usageCount: Long = 0L,
    val lastUsedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: ApiKeyStatus get() = ApiKeyStatus.fromRaw(status)
}

data class GeneratedApiKey(
    val plaintextKey: String,
    val keyPrefix: String,
    val keyHash: String
)

data class WebSource(
    val title: String,
    val snippet: String,
    val url: String,
    val origin: String
)

data class VerificationResult(
    val verificationStatus: VerificationStatus,
    val confidenceScore: Int,
    val evidenceSummary: String,
    val sources: List<String>,
    val modelUsed: String
)

data class StreamMetrics(
    val modelUsed: String = "",
    val ttftMs: Long = 0L,
    val durationMs: Long = 0L,
    val outputTokens: Long = 0L,
    val promptTokens: Long = 0L,
    val tokensPerSecond: Double = 0.0,
    val exactTokenCount: Boolean = false
)

data class CitedSource(
    val title: String,
    val url: String,
    val kind: String // "kb", "web", "google"
)

data class GmailSummary(
    val id: String,
    val from: String,
    val subject: String,
    val snippet: String,
    val date: String
)

data class CalendarEventItem(
    val id: String,
    val summary: String,
    val startTime: String,
    val location: String,
    val htmlLink: String
)

data class DriveFileItem(
    val id: String,
    val name: String,
    val mimeType: String,
    val modifiedTime: String,
    val webViewLink: String
) {
    val kindLabel: String
        get() = when {
            mimeType.contains("document") -> "Docs"
            mimeType.contains("spreadsheet") -> "Sheets"
            mimeType.contains("presentation") -> "Slides"
            mimeType.contains("folder") -> "Folder"
            mimeType.contains("pdf") -> "PDF"
            else -> "Drive"
        }
}

data class ContactItem(
    val name: String,
    val email: String
)

data class GoogleWorkspaceSnapshot(
    val isConnected: Boolean = false,
    val emails: List<GmailSummary> = emptyList(),
    val events: List<CalendarEventItem> = emptyList(),
    val files: List<DriveFileItem> = emptyList(),
    val contacts: List<ContactItem> = emptyList(),
    val lastSyncedMillis: Long = 0L,
    val errorMessage: String? = null
)
