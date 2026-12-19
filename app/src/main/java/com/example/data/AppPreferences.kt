package com.example.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ThemePreset(
    val arabicName: String,
    val canvas: Color,
    val surface: Color,
    val layer1: Color,
    val layer2: Color,
    val layer3: Color,
    val hairline: Color,
    val strongBorder: Color,
    val inkPrimary: Color,
    val inkSecondary: Color
) {
    INSTINCT_MONOCHROME(
        arabicName = "أحادي هادئ",
        canvas = Color(0xFF111113),
        surface = Color(0xFF141416),
        layer1 = Color(0xFF18181B),
        layer2 = Color(0xFF222226),
        layer3 = Color(0xFF2B2B30),
        hairline = Color(0xFF2E2E33),
        strongBorder = Color(0xFF3F3F46),
        inkPrimary = Color(0xFFF4F4F5),
        inkSecondary = Color(0xFFA1A1AA)
    ),
    OLED_BLACK(
        arabicName = "أسود OLED",
        canvas = Color(0xFF000000),
        surface = Color(0xFF09090B),
        layer1 = Color(0xFF111113),
        layer2 = Color(0xFF1A1A1E),
        layer3 = Color(0xFF25252A),
        hairline = Color(0xFF242429),
        strongBorder = Color(0xFF383840),
        inkPrimary = Color(0xFFFAFAFA),
        inkSecondary = Color(0xFFA1A1AA)
    ),
    GRAPHITE_SLATE(
        arabicName = "غرافيت مزرق",
        canvas = Color(0xFF0F131A),
        surface = Color(0xFF121720),
        layer1 = Color(0xFF171E29),
        layer2 = Color(0xFF202938),
        layer3 = Color(0xFF2A3648),
        hairline = Color(0xFF2C3748),
        strongBorder = Color(0xFF415066),
        inkPrimary = Color(0xFFF1F5F9),
        inkSecondary = Color(0xFF94A3B8)
    ),
    WARM_CHARCOAL(
        arabicName = "فحم دافئ",
        canvas = Color(0xFF141210),
        surface = Color(0xFF181513),
        layer1 = Color(0xFF1F1B18),
        layer2 = Color(0xFF292420),
        layer3 = Color(0xFF352E29),
        hairline = Color(0xFF362F2A),
        strongBorder = Color(0xFF4A4039),
        inkPrimary = Color(0xFFF5F2EE),
        inkSecondary = Color(0xFFA89F95)
    ),
    FOREST_MATTE(
        arabicName = "أخضر داكن",
        canvas = Color(0xFF0D1412),
        surface = Color(0xFF101815),
        layer1 = Color(0xFF15201C),
        layer2 = Color(0xFF1D2C27),
        layer3 = Color(0xFF263832),
        hairline = Color(0xFF273933),
        strongBorder = Color(0xFF385148),
        inkPrimary = Color(0xFFECFDF5),
        inkSecondary = Color(0xFF94A8A0)
    ),
    MIDNIGHT_PLUM(
        arabicName = "ليلي عميق",
        canvas = Color(0xFF131018),
        surface = Color(0xFF17131D),
        layer1 = Color(0xFF1E1926),
        layer2 = Color(0xFF292233),
        layer3 = Color(0xFF342C41),
        hairline = Color(0xFF342B42),
        strongBorder = Color(0xFF4A3D5C),
        inkPrimary = Color(0xFFF5F3FF),
        inkSecondary = Color(0xFFA69CB5)
    )
}

enum class AccentPreset(
    val arabicName: String,
    val color: Color,
    val onColor: Color
) {
    ZINC_WHITE("أبيض نقي", Color(0xFFF4F4F5), Color(0xFF111113)),
    EMERALD("زمردي", Color(0xFF34D399), Color(0xFF052E1C)),
    CYAN("سماوي", Color(0xFF38BDF8), Color(0xFF082F49)),
    AMBER("ذهبي هادئ", Color(0xFFFBBF24), Color(0xFF271A03)),
    VIOLET("بنفسجي", Color(0xFFA78BFA), Color(0xFF1E1145)),
    ROSE("وردي هادئ", Color(0xFFFB7185), Color(0xFF380614))
}

data class ThemeConfig(
    val preset: ThemePreset = ThemePreset.INSTINCT_MONOCHROME,
    val accent: AccentPreset = AccentPreset.ZINC_WHITE,
    val fontScale: Float = 1.0f,
    val cornerRadiusDp: Int = 14,
    val compactMode: Boolean = false,
    val showMetricsBadges: Boolean = true
)

data class ModelConfig(
    val defaultTier: ChatModelTier = ChatModelTier.XM1,
    val customSystemPrompt: String = "",
    val temperature: Float = 0.4f,
    val thinkingLevel: String = "LOW",
    val autoSpeakReplies: Boolean = true,
    val operatorMaxSteps: Int = 8
)

data class AgentPermissionsConfig(
    val allowWorkspaceDownloads: Boolean = true,
    val allowSshBridge: Boolean = true,
    val allowAdbShizukuBridge: Boolean = true,
    val allowCloudProjectGen: Boolean = true,
    val allowMediaAttachments: Boolean = true,
    val allowGeminiVoiceNotes: Boolean = true
)

object AppPreferences {
    private const val PREFS_NAME = "madar_app_prefs"

    private var prefs: SharedPreferences? = null

    private val _themeConfig = MutableStateFlow(ThemeConfig())
    val themeConfig: StateFlow<ThemeConfig> = _themeConfig.asStateFlow()

    private val _modelConfig = MutableStateFlow(ModelConfig())
    val modelConfig: StateFlow<ModelConfig> = _modelConfig.asStateFlow()

    private val _agentPermissions = MutableStateFlow(AgentPermissionsConfig())
    val agentPermissions: StateFlow<AgentPermissionsConfig> = _agentPermissions.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp
        _themeConfig.value = ThemeConfig(
            preset = sp.getString("theme_preset", null)
                ?.let { runCatching { ThemePreset.valueOf(it) }.getOrNull() }
                ?: ThemePreset.INSTINCT_MONOCHROME,
            accent = sp.getString("theme_accent", null)
                ?.let { runCatching { AccentPreset.valueOf(it) }.getOrNull() }
                ?: AccentPreset.ZINC_WHITE,
            fontScale = sp.getFloat("font_scale", 1.0f).coerceIn(0.85f, 1.25f),
            cornerRadiusDp = sp.getInt("corner_radius", 14).coerceIn(6, 24),
            compactMode = sp.getBoolean("compact_mode", false),
            showMetricsBadges = sp.getBoolean("show_metrics", true)
        )
        _modelConfig.value = ModelConfig(
            defaultTier = sp.getString("model_tier", null)
                ?.let { runCatching { ChatModelTier.valueOf(it) }.getOrNull() }
                ?: ChatModelTier.XM1,
            customSystemPrompt = sp.getString("system_prompt", "").orEmpty(),
            temperature = sp.getFloat("temperature", 0.4f).coerceIn(0f, 1f),
            thinkingLevel = sp.getString("thinking_level", "LOW").orEmpty().ifBlank { "LOW" },
            autoSpeakReplies = sp.getBoolean("auto_speak", true),
            operatorMaxSteps = sp.getInt("operator_max_steps", 8).coerceIn(4, 12)
        )
        _agentPermissions.value = AgentPermissionsConfig(
            allowWorkspaceDownloads = sp.getBoolean("perm_workspace_downloads", true),
            allowSshBridge = sp.getBoolean("perm_ssh_bridge", true),
            allowAdbShizukuBridge = sp.getBoolean("perm_adb_shizuku", true),
            allowCloudProjectGen = sp.getBoolean("perm_cloud_project_gen", true),
            allowMediaAttachments = sp.getBoolean("perm_media_attachments", true),
            allowGeminiVoiceNotes = sp.getBoolean("perm_gemini_voice_notes", true)
        )
    }

    fun updateTheme(transform: (ThemeConfig) -> ThemeConfig) {
        val next = transform(_themeConfig.value)
        _themeConfig.value = next
        prefs?.edit()?.apply {
            putString("theme_preset", next.preset.name)
            putString("theme_accent", next.accent.name)
            putFloat("font_scale", next.fontScale)
            putInt("corner_radius", next.cornerRadiusDp)
            putBoolean("compact_mode", next.compactMode)
            putBoolean("show_metrics", next.showMetricsBadges)
            apply()
        }
    }

    fun resetTheme() = updateTheme { ThemeConfig() }

    fun updateModel(transform: (ModelConfig) -> ModelConfig) {
        val next = transform(_modelConfig.value)
        _modelConfig.value = next
        prefs?.edit()?.apply {
            putString("model_tier", next.defaultTier.name)
            putString("system_prompt", next.customSystemPrompt.take(1500))
            putFloat("temperature", next.temperature.coerceIn(0f, 1f))
            putString("thinking_level", next.thinkingLevel)
            putBoolean("auto_speak", next.autoSpeakReplies)
            putInt("operator_max_steps", next.operatorMaxSteps.coerceIn(4, 12))
            apply()
        }
    }

    fun resetModel() = updateModel { ModelConfig() }

    fun updateAgentPermissions(transform: (AgentPermissionsConfig) -> AgentPermissionsConfig) {
        val next = transform(_agentPermissions.value)
        _agentPermissions.value = next
        prefs?.edit()?.apply {
            putBoolean("perm_workspace_downloads", next.allowWorkspaceDownloads)
            putBoolean("perm_ssh_bridge", next.allowSshBridge)
            putBoolean("perm_adb_shizuku", next.allowAdbShizukuBridge)
            putBoolean("perm_cloud_project_gen", next.allowCloudProjectGen)
            putBoolean("perm_media_attachments", next.allowMediaAttachments)
            putBoolean("perm_gemini_voice_notes", next.allowGeminiVoiceNotes)
            apply()
        }
    }
}
