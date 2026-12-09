package com.example.sypayy.ai

import android.util.Log
import com.example.sypayy.domain.TimelineState
import com.example.sypayy.utils.TimeFormatters
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val TAG = "StudioAiAssistant"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

@Serializable
data class AiEditingPlan(
    val titleIdeas: List<String> = emptyList(),
    val recommendedAspectRatio: String = "9:16",
    val clipArrangementAdvice: String = "",
    val musicPlacementAdvice: String = "",
    val subtitleTimingAdvice: String = "",
    val transitionSuggestions: List<String> = emptyList(),
    val stepByStepInstructions: List<String> = emptyList()
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val partialChars: Int) : AiUiState
    data class Success(val plan: AiEditingPlan) : AiUiState
    data class Error(val message: String) : AiUiState
}

class StudioAiAssistant {
    private val json = Json { ignoreUnknownKeys = true }

    private val editingSchema = Schema.obj(
        properties = mapOf(
            "titleIdeas" to Schema.array(
                items = Schema.string(),
                description = "3 catchy video title ideas"
            ),
            "recommendedAspectRatio" to Schema.enumeration(
                values = listOf("9:16", "16:9", "1:1", "4:5", "3:4"),
                description = "Best social media aspect ratio for the project goal"
            ),
            "clipArrangementAdvice" to Schema.string(
                description = "Concrete suggestion for ordering and pacing the clips"
            ),
            "musicPlacementAdvice" to Schema.string(
                description = "Where to place background music, fade-ins, and volume ducking"
            ),
            "subtitleTimingAdvice" to Schema.string(
                description = "Recommended subtitle pacing and hook timing"
            ),
            "transitionSuggestions" to Schema.array(
                items = Schema.string(),
                description = "Recommended transitions between clips"
            ),
            "stepByStepInstructions" to Schema.array(
                items = Schema.string(),
                description = "Actionable editing steps inside Sypayy Studio"
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = editingSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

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

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateEditingPlan(
        projectName: String,
        timeline: TimelineState,
        userPrompt: String,
        onStreamProgress: (Int) -> Unit = {}
    ): Result<AiEditingPlan> {
        val clipSummary = if (timeline.mainClips.isEmpty()) {
            "No clips added yet."
        } else {
            timeline.mainClips.mapIndexed { idx, c ->
                "${idx + 1}. ${c.name} (${TimeFormatters.formatMs(c.timelineDurationMs)}, speed=${c.speed}x, filter=${c.filter.label})"
            }.joinToString("\n")
        }

        val prompt = """
            You are an expert mobile video editing assistant for Sypayy Studio.
            Project Name: "$projectName"
            Current Aspect Ratio: ${timeline.aspectRatio.label}, FPS: ${timeline.projectFps}
            Total Duration: ${TimeFormatters.formatMs(timeline.totalDurationMs)}
            Audio Tracks Count: ${timeline.audioClips.size}
            Text Overlays Count: ${timeline.textOverlays.size}, Subtitles Count: ${timeline.subtitles.size}
            Main Timeline Clips:
            $clipSummary

            Creator Request:
            "$userPrompt"

            Respond with practical editing advice covering clip arrangement, background music placement, subtitle timing, transitions (Fade, Dissolve, Zoom, Slide, Wipe, Spin), 3 title ideas, recommended social media aspect ratio, and simple editing instructions.
        """.trimIndent()

        return try {
            val rawJson = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onStreamProgress(buffer.length)
                    }
                }
                buffer.toString()
            }
            if (rawJson.isBlank()) {
                Result.failure(IllegalStateException("Gemini returned an empty response."))
            } else {
                val parsed = json.decodeFromString(AiEditingPlan.serializer(), rawJson)
                Result.success(parsed)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI request timed out", e)
            Result.failure(Exception("AI assistant request timed out. Check connection and try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI assistant failed", e)
            Result.failure(e)
        }
    }
}
