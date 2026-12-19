package com.example.tools

import android.content.Context
import android.media.MediaPlayer
import android.util.Log
import com.example.data.AppPreferences
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val TTS_TAG = "GeminiVoiceEngine"
private const val GEMINI_TTS_MODEL = "gemini-3.1-flash-tts-preview"

enum class GeminiVoiceOption(val voiceName: String, val arabicLabel: String) {
    KORE("Kore", "Kore · هادئ وواضح"),
    PUCK("Puck", "Puck · حيوي وودود"),
    CHARON("Charon", "Charon · عميق ورزين"),
    AOEDE("Aoede", "Aoede · ناعم وطبيعي"),
    FENRIR("Fenrir", "Fenrir · حازم وعملي")
}

data class GeneratedVoiceNote(
    val relativePath: String,
    val fileName: String,
    val voiceName: String,
    val textPreview: String,
    val sizeBytes: Long
)

/**
 * Generates real natural Gemini Voice Notes (NOT robotic Android TTS) using
 * gemini-3.1-flash-tts-preview via Firebase AI Logic (zero API key required),
 * wraps raw PCM L16 audio in a proper WAV header, saves inside Agent Workspace,
 * and plays it back via MediaPlayer.
 */
object GeminiVoiceEngine {

    private var mediaPlayer: MediaPlayer? = null

    private val _playingPath = MutableStateFlow<String?>(null)
    val playingPath: StateFlow<String?> = _playingPath.asStateFlow()

    @OptIn(PublicPreviewAPI::class)
    suspend fun generateVoiceNote(
        context: Context,
        text: String,
        voice: GeminiVoiceOption = GeminiVoiceOption.KORE
    ): Result<GeneratedVoiceNote> = withContext(Dispatchers.IO) {
        runCatching {
            require(AppPreferences.agentPermissions.value.allowGeminiVoiceNotes) {
                "صلاحية الفويس نوتس بصوت Gemini معطّلة من قائمة الإعدادات ← الحساب والصلاحيات."
            }
            val cleanText = text.trim().take(2_500)
            require(cleanText.isNotEmpty()) { "النص فارغ." }

            val model = Firebase.ai.generativeModel(
                modelName = GEMINI_TTS_MODEL,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(voice = Voice(voiceName = voice.voiceName))
                }
            )

            val response = withTimeout(35_000L) {
                model.generateContent(cleanText)
            }

            val audioPart = response.candidates.firstOrNull()
                ?.content?.parts
                ?.filterIsInstance<InlineDataPart>()
                ?.firstOrNull()
                ?: error("لم يُرجع نموذج صوت Gemini مقطعًا صوتيًا.")

            val rawBytes = audioPart.inlineData
            val mime = audioPart.mimeType.lowercase()
            require(rawBytes.isNotEmpty()) { "بيانات الصوت فارغة." }

            val wavBytes = if ("pcm" in mime || "l16" in mime || "raw" in mime) {
                val rateMatch = Regex("rate=(\\d+)").find(mime)
                val sampleRate = rateMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24_000
                wrapPcmAsWav(rawBytes, sampleRate = sampleRate, channels = 1, bitsPerSample = 16)
            } else {
                rawBytes
            }

            val ext = when {
                "mp3" in mime || "mpeg" in mime -> "mp3"
                "ogg" in mime -> "ogg"
                else -> "wav"
            }
            val fileName = "gemini_${voice.voiceName.lowercase()}_${System.currentTimeMillis()}.$ext"
            val relativePath = "voice_notes/$fileName"
            val outFile = AgentWorkspaceManager.resolveSafeFile(context, relativePath)
            outFile.parentFile?.mkdirs()
            outFile.writeBytes(wavBytes)

            GeneratedVoiceNote(
                relativePath = relativePath,
                fileName = fileName,
                voiceName = voice.voiceName,
                textPreview = cleanText.take(80),
                sizeBytes = outFile.length()
            )
        }.onFailure { e ->
            Log.e(TTS_TAG, "Gemini TTS voice note generation failed", e)
        }
    }

    fun playOrStop(context: Context, relativePath: String, onError: (String) -> Unit = {}) {
        if (_playingPath.value == relativePath) {
            stopPlayback()
            return
        }
        stopPlayback()
        try {
            val file: File = AgentWorkspaceManager.resolveSafeFile(context, relativePath)
            if (!file.exists()) {
                onError("ملف الصوت غير موجود.")
                return
            }
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stopPlayback()
                }
                setOnErrorListener { _, what, extra ->
                    Log.e(TTS_TAG, "MediaPlayer error $what/$extra")
                    stopPlayback()
                    onError("تعذر تشغيل المقطع الصوتي.")
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = mp
            _playingPath.value = relativePath
        } catch (e: Exception) {
            Log.e(TTS_TAG, "playOrStop failed", e)
            stopPlayback()
            onError(e.localizedMessage ?: "تعذر تشغيل الصوت.")
        }
    }

    fun stopPlayback() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        _playingPath.value = null
    }

    private fun wrapPcmAsWav(
        pcmData: ByteArray,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val dataSize = pcmData.size
        val chunkSize = 36 + dataSize

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(chunkSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1.toShort()) // AudioFormat = PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign)
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        return ByteArrayOutputStream(44 + dataSize).use { out ->
            out.write(header)
            out.write(pcmData)
            out.toByteArray()
        }
    }
}
