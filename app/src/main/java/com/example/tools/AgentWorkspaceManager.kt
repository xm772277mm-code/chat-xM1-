package com.example.tools

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class WorkspaceItem(
    val name: String,
    val relativePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val mimeType: String
)

/**
 * Sandboxed internal workspace for chat xM1 Agent.
 * Stores user-consented downloaded data/scripts, AI-generated project files,
 * media, and Gemini voice notes. Strictly forbids executable binaries (Play DCL compliant).
 */
object AgentWorkspaceManager {

    private val BLOCKED_EXTENSIONS = setOf(
        "apk", "dex", "so", "jar", "exe", "dll", "msi", "bat", "com", "bin", "oat", "vdex"
    )

    private const val MAX_DOWNLOAD_BYTES = 12L * 1024L * 1024L

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    fun rootDir(context: Context): File =
        File(context.filesDir, "agent_workspace").apply {
            if (!exists()) mkdirs()
            File(this, "projects").mkdirs()
            File(this, "tools").mkdirs()
            File(this, "voice_notes").mkdirs()
            File(this, "media").mkdirs()
        }

    fun subDir(context: Context, name: String): File {
        val safe = resolveSafeFile(context, name)
        if (!safe.exists()) safe.mkdirs()
        return safe
    }

    fun resolveSafeFile(context: Context, relativePath: String): File {
        val root = rootDir(context).canonicalFile
        val clean = relativePath.trim().trimStart('/').replace("\\", "/")
        val candidate = File(root, clean).canonicalFile
        require(candidate.path == root.path || candidate.path.startsWith(root.path + File.separator)) {
            "مسار غير مسموح خارج مساحة الوكيل."
        }
        return candidate
    }

    fun listItems(context: Context, subPath: String = ""): List<WorkspaceItem> {
        val root = rootDir(context).canonicalFile
        val target = if (subPath.isBlank()) root else resolveSafeFile(context, subPath)
        if (!target.exists() || !target.isDirectory) return emptyList()
        return target.listFiles()
            ?.sortedWith(compareByDescending<File> { it.isDirectory }.thenByDescending { it.lastModified() })
            ?.map { f ->
                val rel = f.canonicalPath.removePrefix(root.path).trimStart(File.separatorChar)
                WorkspaceItem(
                    name = f.name,
                    relativePath = rel,
                    isDirectory = f.isDirectory,
                    sizeBytes = if (f.isDirectory) f.listFiles()?.size?.toLong() ?: 0L else f.length(),
                    lastModifiedMs = f.lastModified(),
                    mimeType = guessMimeType(f.name)
                )
            }
            .orEmpty()
    }

    fun saveTextFile(context: Context, relativePath: String, content: String): File {
        val ext = relativePath.substringAfterLast('.', "").lowercase()
        require(ext !in BLOCKED_EXTENSIONS) {
            "لا يُسمح بحفظ ملفات تنفيذية (.$ext) داخل مساحة الوكيل لأسباب أمنية."
        }
        val file = resolveSafeFile(context, relativePath)
        file.parentFile?.mkdirs()
        file.writeText(content, Charsets.UTF_8)
        return file
    }

    fun readTextPreview(context: Context, relativePath: String, maxChars: Int = 16_000): String {
        val file = resolveSafeFile(context, relativePath)
        if (!file.exists() || file.isDirectory) return ""
        return file.readText(Charsets.UTF_8).take(maxChars)
    }

    fun deleteItem(context: Context, relativePath: String): Boolean {
        val file = resolveSafeFile(context, relativePath)
        val root = rootDir(context).canonicalFile
        if (file.canonicalPath == root.path) return false
        return if (file.isDirectory) file.deleteRecursively() else file.delete()
    }

    suspend fun downloadSafeFileWithConsent(
        context: Context,
        rawUrl: String,
        targetFolder: String = "tools"
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(AppPreferences.agentPermissions.value.allowWorkspaceDownloads) {
                "صلاحية تحميل الأدوات معطّلة من قائمة الإعدادات ← الحساب والصلاحيات."
            }
            val trimmed = rawUrl.trim()
            require(trimmed.startsWith("https://", ignoreCase = true)) {
                "يُسمح بالتحميل الآمن عبر روابط https:// فقط."
            }
            val uriPath = trimmed.substringBefore('?').substringBefore('#')
            val rawName = uriPath.substringAfterLast('/').ifBlank { "tool_${System.currentTimeMillis()}.txt" }
            val safeName = rawName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80)
            val ext = safeName.substringAfterLast('.', "").lowercase()
            require(ext !in BLOCKED_EXTENSIONS) {
                "تم رفض التحميل: الامتداد .$ext تنفيذي ومحظور وفق سياسة أمان Android."
            }

            val req = Request.Builder().url(trimmed).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("فشل التحميل (HTTP ${resp.code})")
                val body = resp.body ?: error("الاستجابة فارغة")
                val bytes = body.bytes()
                require(bytes.size <= MAX_DOWNLOAD_BYTES) {
                    "حجم الملف يتجاوز الحد الآمن (12 MB)."
                }
                val file = resolveSafeFile(context, "$targetFolder/$safeName")
                file.parentFile?.mkdirs()
                file.writeBytes(bytes)
                file
            }
        }
    }

    fun shareFile(context: Context, relativePath: String) {
        val file = resolveSafeFile(context, relativePath)
        if (!file.exists() || file.isDirectory) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = guessMimeType(file.name)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, file.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /**
     * Sandboxed local workspace shell — strictly confined to filesDir/agent_workspace/.
     * Executes real file/info commands without exposing root or arbitrary system binaries.
     */
    fun runSandboxedShell(context: Context, rawCommand: String): String {
        val cmd = rawCommand.trim()
        if (cmd.isEmpty()) return ""
        val parts = cmd.split(Regex("\\s+"))
        val verb = parts[0].lowercase()
        val arg1 = parts.getOrNull(1).orEmpty()
        val rest = if (parts.size > 2) cmd.substringAfter(arg1).trim() else ""
        val root = rootDir(context)

        return try {
            when (verb) {
                "help" -> "الأوامر المتاحة داخل مساحة الوكيل:\npwd | ls [مسار] | cat <ملف> | mkdir <مجلد> | touch <ملف> | echo <نص> | rm <عنصر> | date | uname"
                "pwd" -> "/agent_workspace"
                "ls" -> {
                    val items = listItems(context, arg1)
                    if (items.isEmpty()) "(المجلد فارغ)"
                    else items.joinToString("\n") {
                        if (it.isDirectory) "[DIR]  ${it.name}/" else "[FILE] ${it.name} (${formatBytes(it.sizeBytes)})"
                    }
                }
                "cat" -> {
                    if (arg1.isBlank()) "الاستخدام: cat <مسار_نسبي>"
                    else readTextPreview(context, arg1, 4_000).ifBlank { "(الملف غير موجود أو فارغ)" }
                }
                "mkdir" -> {
                    if (arg1.isBlank()) "الاستخدام: mkdir <اسم_المجلد>"
                    else {
                        val d = resolveSafeFile(context, arg1)
                        if (d.mkdirs() || d.exists()) "تم إنشاء المجلد: $arg1" else "تعذر إنشاء المجلد"
                    }
                }
                "touch" -> {
                    if (arg1.isBlank()) "الاستخدام: touch <اسم_الملف>"
                    else {
                        val f = saveTextFile(context, arg1, "")
                        "تم إنشاء الملف: ${f.name}"
                    }
                }
                "echo" -> {
                    val text = cmd.removePrefix(parts[0]).trim()
                    text.ifBlank { "" }
                }
                "rm" -> {
                    if (arg1.isBlank()) "الاستخدام: rm <مسار_نسبي>"
                    else if (deleteItem(context, arg1)) "تم الحذف: $arg1" else "لم يُعثر على العنصر"
                }
                "date" -> SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date())
                "uname" -> "Android ${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT}) · ${android.os.Build.SUPPORTED_ABIS.firstOrNull().orEmpty()}"
                "whoami" -> "madar-agent-sandbox"
                else -> "الأمر «$verb» غير متاح في الطرفية المعزولة. اكتب help لعرض الأوامر المسموحة، أو استخدم SSH/ADB للأجهزة الخارجية."
            }
        } catch (e: Exception) {
            "خطأ: ${e.message ?: "تعذر التنفيذ"}"
        }
    }

    fun formatBytes(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }

    fun guessMimeType(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "wav" -> "audio/wav"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "ogg" -> "audio/ogg"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "mp4" -> "video/mp4"
        "pdf" -> "application/pdf"
        "json" -> "application/json"
        "kt", "java", "py", "js", "ts", "html", "css", "xml", "md", "txt", "sh", "yaml", "yml", "gradle" -> "text/plain"
        else -> "application/octet-stream"
    }
}
