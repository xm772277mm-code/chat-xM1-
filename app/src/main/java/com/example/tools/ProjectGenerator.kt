package com.example.tools

import android.content.Context
import android.util.Log
import com.example.data.AppPreferences
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val PROJ_TAG = "ProjectGenerator"

data class GeneratedProjectFile(
    val path: String,
    val content: String
)

data class GeneratedProjectResult(
    val projectName: String,
    val summary: String,
    val folderRelativePath: String,
    val files: List<GeneratedProjectFile>
)

/**
 * Generates real runnable multi-file software projects via chat xM1 (Firebase AI Logic)
 * and saves them safely inside AgentWorkspaceManager/projects/<name>/ for preview or export.
 */
object ProjectGenerator {

    private val projectSchema = Schema.obj(
        properties = mapOf(
            "projectName" to Schema.string(description = "Short lowercase slug name with hyphens or underscores."),
            "summary" to Schema.string(description = "Concise Arabic overview of the generated project."),
            "files" to Schema.array(
                description = "Up to 8 complete starter source/config files.",
                items = Schema.obj(
                    properties = mapOf(
                        "path" to Schema.string(description = "Relative file path inside project folder (e.g. README.md, src/main.py)."),
                        "content" to Schema.string(description = "Complete file contents.")
                    )
                )
            )
        )
    )

    private const val SYSTEM_PROMPT = """أنت مهندس برمجيات خبير داخل بيئة "chat xM1".
قم بتوليد مشروع برمجي متكامل قابل للتشغيل من وصف المستخدم (حتى 8 ملفات نظيفة ومكتملة تشمل README.md وملفات الكود والإعدادات).
لا تضع ملفات تنفيذية أو ثنائية."""

    suspend fun generateAndSaveProject(
        context: Context,
        promptText: String
    ): Result<GeneratedProjectResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(AppPreferences.agentPermissions.value.allowCloudProjectGen) {
                "صلاحية توليد المشاريع والبيئة السحابية معطّلة من قائمة الإعدادات ← الحساب والصلاحيات."
            }
            val cleanPrompt = promptText.trim()
            require(cleanPrompt.length >= 6) { "اكتب وصفًا أوضح للمشروع المطلوب (6 أحرف على الأقل)." }

            val model = Firebase.ai.generativeModel(
                modelName = "gemini-4-hydrogen",
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = projectSchema
                    maxOutputTokens = 8192
                    temperature = 0.25f
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = ThinkingLevel.LOW
                    }
                },
                systemInstruction = content { text(SYSTEM_PROMPT) }
            )

            val buffer = StringBuilder()
            try {
                withTimeout(30_000L) {
                    model.generateContentStream(cleanPrompt).collect { chunk ->
                        buffer.append(chunk.text.orEmpty())
                    }
                }
            } catch (e: Exception) {
                Log.w(PROJ_TAG, "Primary project model failed, trying fast fallback", e)
                val fallback = Firebase.ai.generativeModel(
                    modelName = "gemini-3.5-flash-lite",
                    generationConfig = generationConfig {
                        responseMimeType = "application/json"
                        responseSchema = projectSchema
                        maxOutputTokens = 8192
                        temperature = 0.25f
                        thinkingConfig = thinkingConfig {
                            thinkingLevel = ThinkingLevel.MINIMAL
                        }
                    },
                    systemInstruction = content { text(SYSTEM_PROMPT) }
                )
                buffer.clear()
                withTimeout(30_000L) {
                    fallback.generateContentStream(cleanPrompt).collect { chunk ->
                        buffer.append(chunk.text.orEmpty())
                    }
                }
            }

            val rawJson = buffer.toString()
            require(rawJson.isNotBlank()) { "لم يُرجع النموذج ملفات المشروع." }
            val obj = JSONObject(rawJson)
            val safeFolder = obj.optString("projectName", "madar_project")
                .lowercase()
                .replace(Regex("[^a-z0-9_-]"), "_")
                .trim('_')
                .ifBlank { "project_${System.currentTimeMillis()}" }
            val summary = obj.optString("summary", "تم توليد المشروع وحفظه داخل مساحة الوكيل.")
            val filesArr = obj.optJSONArray("files") ?: error("قائمة الملفات فارغة.")

            val savedFiles = mutableListOf<GeneratedProjectFile>()
            val folderRel = "projects/$safeFolder"
            for (i in 0 until filesArr.length()) {
                val fObj = filesArr.optJSONObject(i) ?: continue
                val relPath = fObj.optString("path").trim().trimStart('/')
                val fileContent = fObj.optString("content")
                if (relPath.isBlank()) continue
                AgentWorkspaceManager.saveTextFile(context, "$folderRel/$relPath", fileContent)
                savedFiles += GeneratedProjectFile(path = relPath, content = fileContent)
            }
            require(savedFiles.isNotEmpty()) { "لم يتم حفظ أي ملفات." }

            GeneratedProjectResult(
                projectName = safeFolder,
                summary = summary,
                folderRelativePath = folderRel,
                files = savedFiles
            )
        }.onFailure { e ->
            Log.e(PROJ_TAG, "Project generation failed", e)
        }
    }
}
