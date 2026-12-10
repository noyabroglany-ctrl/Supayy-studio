package com.example.sypayy.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.sypayy.domain.ClipAnalysisReport
import com.example.sypayy.domain.SubtitleCue
import com.example.sypayy.domain.TimelineState
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeout

private const val TAG = "AiProviderArch"
private const val PRIMARY_TEXT_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_TEXT_MODEL = "gemini-3.5-flash-lite"
private const val IMAGE_MODEL = "gemini-nano-banana-2.1"

enum class AiProviderType(val label: String, val capability: String) {
    GEMINI_TEXT("Firebase AI Logic (Gemini Text/Director)", "Scripts, storyboards, command parsing"),
    GEMINI_IMAGE("Firebase AI Logic (Nano Banana Image)", "Optional storyboard & thumbnail artwork"),
    ANDROID_SPEECH("Android SpeechRecognizer", "Live subtitle dictation (EN/TK/RU/TR)"),
    ANDROID_TTS("Android TextToSpeech", "Offline device voice narration"),
    LOCAL_MEDIA_ANALYZER("Local MediaCodec / Frame Analyzer", "Scene cuts, black frames, RMS audio")
}

enum class ProviderStatus(val label: String) {
    CONNECTED("Connected / Ready"),
    OFFLINE("Offline Mode"),
    UNCONFIGURED("Not Available / Needs Cloud Setup"),
    ERROR("Error")
}

data class ProviderUsageInfo(
    val requestCount: Int = 0,
    val lastLatencyMs: Long = 0L,
    val lastSuccessAtMs: Long? = null,
    val lastError: String? = null
)

data class ProviderHealth(
    val type: AiProviderType,
    val status: ProviderStatus,
    val statusDetail: String,
    val requiresNetwork: Boolean,
    val usage: ProviderUsageInfo = ProviderUsageInfo()
)

interface TextGenerationProvider {
    val providerId: String
    suspend fun generateStructuredJson(
        prompt: String,
        schema: Schema,
        maxTokens: Int = 4096,
        onStreamChars: (Int) -> Unit = {}
    ): Result<String>
}

interface ImageGenerationProvider {
    val providerId: String
    suspend fun generateImage16x9(prompt: String): Result<Bitmap>
}

interface SpeechRecognitionProvider {
    val providerId: String
    fun isAvailable(languageTag: String): Boolean
}

interface TextToSpeechProvider {
    val providerId: String
    fun supportedLanguages(): List<String>
}

interface VideoAnalysisProvider {
    val providerId: String
    suspend fun summarizeFramesIfOptedIn(
        report: ClipAnalysisReport,
        timeline: TimelineState,
        sampledFrames: List<Bitmap>
    ): Result<String>
}

object GeminiErrorClassifier {
    private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_PHRASES = listOf(
        "unavailable", "overloaded", "high demand", "resource exhausted",
        "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
    )

    fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    fun friendlyMessage(e: Throwable, fallback: String): String {
        val raw = e.localizedMessage.orEmpty()
        val lower = raw.lowercase()
        return when {
            "app check" in lower -> "Firebase App Check verification failed on this build."
            "quota" in lower || "billing" in lower || "403" in lower ->
                "Cloud AI image/text quota is unavailable on the current Firebase tier ($raw)."
            "timeout" in lower -> "Cloud AI request timed out. Switching to offline studio tools."
            raw.isNotBlank() -> raw
            else -> fallback
        }
    }
}

class FirebaseGeminiTextProvider(
    private val primaryTimeoutMs: Long = 25_000L,
    private val fallbackTimeoutMs: Long = 35_000L
) : TextGenerationProvider {

    override val providerId: String = "firebase-ai-logic-text"

    private suspend fun executeStream(
        model: GenerativeModel,
        prompt: String,
        onStreamChars: (Int) -> Unit
    ): String {
        val sb = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                sb.append(delta)
                onStreamChars(sb.length)
            }
        }
        return sb.toString()
    }

    override suspend fun generateStructuredJson(
        prompt: String,
        schema: Schema,
        maxTokens: Int,
        onStreamChars: (Int) -> Unit
    ): Result<String> {
        val primary = Firebase.ai.generativeModel(
            modelName = PRIMARY_TEXT_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = FALLBACK_TEXT_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )

        return try {
            val raw = try {
                withTimeout(primaryTimeoutMs) { executeStream(primary, prompt, onStreamChars) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary Gemini text timed out; failing over to $FALLBACK_TEXT_MODEL", e)
                withTimeout(fallbackTimeoutMs) { executeStream(fallback, prompt, onStreamChars) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!GeminiErrorClassifier.isTransient(e)) throw e
                Log.w(TAG, "Primary Gemini transient error; failing over to $FALLBACK_TEXT_MODEL", e)
                withTimeout(fallbackTimeoutMs) { executeStream(fallback, prompt, onStreamChars) }
            }

            if (raw.isBlank()) {
                Result.failure(IllegalStateException("Gemini returned an empty structured response."))
            } else {
                Result.success(raw)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Cloud AI request timed out."))
        } catch (e: Exception) {
            Result.failure(Exception(GeminiErrorClassifier.friendlyMessage(e, "Gemini text generation failed."), e))
        }
    }
}

class FirebaseGeminiImageProvider(
    private val timeoutMs: Long = 60_000L
) : ImageGenerationProvider {

    override val providerId: String = "firebase-ai-logic-nano-banana"

    override suspend fun generateImage16x9(prompt: String): Result<Bitmap> {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) {
            return Result.failure(IllegalArgumentException("Image prompt cannot be empty."))
        }
        return try {
            val model = Firebase.ai.generativeModel(
                modelName = IMAGE_MODEL,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.IMAGE)
                    imageConfig = ImageConfig.builder()
                        .setAspectRatio(AspectRatio.LANDSCAPE_16x9)
                        .setImageSize(ImageSize.SIZE_1K)
                        .build()
                }
            )
            val response = withTimeout(timeoutMs) { model.generateContent(cleanPrompt) }
            val imageBytes = response.candidates
                .firstOrNull()
                ?.content
                ?.parts
                ?.filterIsInstance<com.google.firebase.ai.type.ImagePart>()
                ?.firstOrNull()
                ?.image
                ?.let { bmp -> return Result.success(bmp) }
            val inlineBytes = response.candidates
                .firstOrNull()
                ?.content
                ?.parts
                ?.filterIsInstance<com.google.firebase.ai.type.InlineDataPart>()
                ?.firstOrNull()
                ?.inlineData
            if (inlineBytes != null) {
                val decoded = BitmapFactory.decodeByteArray(inlineBytes, 0, inlineBytes.size)
                if (decoded != null) return Result.success(decoded)
            }
            val _unused = imageBytes
            Result.failure(IllegalStateException("No image returned by Firebase AI Logic."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("AI image generation timed out after ${timeoutMs / 1000}s."))
        } catch (e: Exception) {
            Result.failure(Exception(GeminiErrorClassifier.friendlyMessage(e, "AI image generation failed."), e))
        }
    }
}

class FirebaseGeminiVisionAnalysisProvider(
    private val timeoutMs: Long = 35_000L
) : VideoAnalysisProvider {
    override val providerId: String = "firebase-ai-logic-vision"

    override suspend fun summarizeFramesIfOptedIn(
        report: ClipAnalysisReport,
        timeline: TimelineState,
        sampledFrames: List<Bitmap>
    ): Result<String> {
        if (sampledFrames.isEmpty()) {
            return Result.failure(IllegalArgumentException("No sampled frames available for vision summary."))
        }
        return try {
            val model = Firebase.ai.generativeModel(
                modelName = PRIMARY_TEXT_MODEL,
                generationConfig = generationConfig {
                    maxOutputTokens = 1024
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
                }
            )
            val promptContent = content {
                sampledFrames.take(4).forEach { bmp -> image(bmp) }
                text(
                    """
                    Describe only what is clearly visible in these ${minOf(4, sampledFrames.size)} sampled video frames from "${report.displayName}".
                    Technical metadata already measured locally: ${report.width}x${report.height}, ${report.frameRate} FPS, ${report.detectedScenes.size} scene transitions.
                    Give a concise 2-sentence visual summary and 1 framing/lighting tip.
                    """.trimIndent()
                )
            }
            val resp = withTimeout(timeoutMs) { model.generateContent(promptContent) }
            val txt = resp.text?.trim().orEmpty()
            if (txt.isBlank()) Result.failure(IllegalStateException("Empty vision response."))
            else Result.success(txt)
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Cloud vision summary timed out."))
        } catch (e: Exception) {
            Result.failure(Exception(GeminiErrorClassifier.friendlyMessage(e, "Vision analysis failed."), e))
        }
    }
}

class AiProviderRegistry(private val context: Context) {
    private val _healthList = MutableStateFlow<List<ProviderHealth>>(emptyList())
    val healthList: StateFlow<List<ProviderHealth>> = _healthList.asStateFlow()

    private val usageMap = mutableMapOf<AiProviderType, ProviderUsageInfo>()

    fun isNetworkOnline(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            false
        }
    }

    fun refreshDiagnostics(
        cloudAiEnabled: Boolean,
        preferOffline: Boolean,
        speechAvailable: Boolean,
        speechOnDevice: Boolean,
        ttsReady: Boolean,
        ttsVoiceCount: Int
    ) {
        val online = isNetworkOnline()
        val geminiStatus = when {
            !cloudAiEnabled || preferOffline -> ProviderStatus.OFFLINE
            !online -> ProviderStatus.OFFLINE
            else -> ProviderStatus.CONNECTED
        }
        val geminiDetail = when (geminiStatus) {
            ProviderStatus.CONNECTED -> "Firebase AI Logic + App Check ready ($PRIMARY_TEXT_MODEL / $FALLBACK_TEXT_MODEL)"
            ProviderStatus.OFFLINE -> if (!online) "No internet connection; local offline studio active" else "Cloud AI paused in Settings (offline mode)"
            else -> "Unavailable"
        }

        _healthList.value = listOf(
            ProviderHealth(
                type = AiProviderType.LOCAL_MEDIA_ANALYZER,
                status = ProviderStatus.CONNECTED,
                statusDetail = "On-device MediaMetadataRetriever + MediaExtractor ready (0 network needed)",
                requiresNetwork = false,
                usage = usageMap[AiProviderType.LOCAL_MEDIA_ANALYZER] ?: ProviderUsageInfo()
            ),
            ProviderHealth(
                type = AiProviderType.GEMINI_TEXT,
                status = geminiStatus,
                statusDetail = geminiDetail,
                requiresNetwork = true,
                usage = usageMap[AiProviderType.GEMINI_TEXT] ?: ProviderUsageInfo()
            ),
            ProviderHealth(
                type = AiProviderType.GEMINI_IMAGE,
                status = geminiStatus,
                statusDetail = if (geminiStatus == ProviderStatus.CONNECTED) {
                    "Firebase AI Logic ($IMAGE_MODEL) — requires Blaze quota on Firebase project"
                } else geminiDetail,
                requiresNetwork = true,
                usage = usageMap[AiProviderType.GEMINI_IMAGE] ?: ProviderUsageInfo()
            ),
            ProviderHealth(
                type = AiProviderType.ANDROID_SPEECH,
                status = when {
                    speechOnDevice -> ProviderStatus.CONNECTED
                    speechAvailable && online -> ProviderStatus.CONNECTED
                    speechAvailable -> ProviderStatus.OFFLINE
                    else -> ProviderStatus.UNCONFIGURED
                },
                statusDetail = when {
                    speechOnDevice -> "On-device offline SpeechRecognizer installed"
                    speechAvailable -> "Android SpeechRecognizer available (network required unless offline voice pack installed)"
                    else -> "SpeechRecognizer service unavailable on device; audio peak slot & SRT supported"
                },
                requiresNetwork = !speechOnDevice,
                usage = usageMap[AiProviderType.ANDROID_SPEECH] ?: ProviderUsageInfo()
            ),
            ProviderHealth(
                type = AiProviderType.ANDROID_TTS,
                status = if (ttsReady) ProviderStatus.CONNECTED else ProviderStatus.UNCONFIGURED,
                statusDetail = if (ttsReady) {
                    "Device Android TTS ready ($ttsVoiceCount voice(s), works offline)"
                } else {
                    "Initializing or no Android TTS engine installed"
                },
                requiresNetwork = false,
                usage = usageMap[AiProviderType.ANDROID_TTS] ?: ProviderUsageInfo()
            )
        )
    }

    fun recordCall(type: AiProviderType, latencyMs: Long, success: Boolean, errorMessage: String? = null) {
        val prev = usageMap[type] ?: ProviderUsageInfo()
        usageMap[type] = prev.copy(
            requestCount = prev.requestCount + 1,
            lastLatencyMs = latencyMs,
            lastSuccessAtMs = if (success) System.currentTimeMillis() else prev.lastSuccessAtMs,
            lastError = if (success) null else errorMessage
        )
        _healthList.value = _healthList.value.map { item ->
            if (item.type != type) item
            else item.copy(
                status = if (success) ProviderStatus.CONNECTED else ProviderStatus.ERROR,
                statusDetail = errorMessage ?: item.statusDetail,
                usage = usageMap[type]!!
            )
        }
    }
}
