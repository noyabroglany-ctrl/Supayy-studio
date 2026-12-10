package com.example.sypayy.director

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.sypayy.domain.MediaAsset
import com.example.sypayy.domain.MediaType
import com.example.sypayy.domain.SubtitleLanguageOption
import com.example.sypayy.media.MediaInspector
import com.example.sypayy.utils.StorageUtils
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

data class TtsVoiceDescriptor(
    val id: String,
    val displayName: String,
    val localeTag: String,
    val isOfflineCapable: Boolean
)

data class TtsEngineState(
    val isReady: Boolean = false,
    val statusMessage: String = "Initializing Android Text-to-Speech...",
    val voices: List<TtsVoiceDescriptor> = emptyList()
)

class VoiceNarrationEngine(
    private val context: Context,
    private val mediaInspector: MediaInspector
) {
    private var tts: TextToSpeech? = null
    private var mediaPlayer: MediaPlayer? = null

    private val _state = MutableStateFlow(TtsEngineState())
    val state: StateFlow<TtsEngineState> = _state.asStateFlow()

    fun ensureInitialized() {
        if (tts != null) return
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val loadedVoices = runCatching {
                    tts?.voices.orEmpty()
                        .sortedBy { it.locale.displayName }
                        .take(40)
                        .map { v ->
                            TtsVoiceDescriptor(
                                id = v.name,
                                displayName = "${v.locale.displayLanguage} (${v.name.take(18)})",
                                localeTag = v.locale.toLanguageTag(),
                                isOfflineCapable = !v.isNetworkConnectionRequired
                            )
                        }
                }.getOrDefault(emptyList())
                _state.value = TtsEngineState(
                    isReady = true,
                    statusMessage = "Android TextToSpeech ready (${loadedVoices.size} voice(s), works offline).",
                    voices = loadedVoices
                )
            } else {
                _state.value = TtsEngineState(
                    isReady = false,
                    statusMessage = "No active Android TTS engine detected. Install Google Speech Services or record voice-over manually."
                )
            }
        }
    }

    fun checkLanguageAvailability(language: SubtitleLanguageOption): String {
        val engine = tts ?: return "TTS engine not initialized yet."
        val locale = Locale.forLanguageTag(language.bcp47Tag)
        val res = runCatching { engine.isLanguageAvailable(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        return when (res) {
            TextToSpeech.LANG_AVAILABLE, TextToSpeech.LANG_COUNTRY_AVAILABLE, TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE ->
                "${language.label} voice is available on this device."
            TextToSpeech.LANG_MISSING_DATA ->
                "${language.label} voice pack is not downloaded yet; fallback voice or manual voice-over can be used."
            else ->
                "${language.label} is not natively supported by this device's TTS engine; falls back to system voice."
        }
    }

    fun speakPreview(
        text: String,
        language: SubtitleLanguageOption,
        speed: Float = 1.0f,
        pitch: Float = 1.0f,
        voiceId: String? = null
    ) {
        ensureInitialized()
        val engine = tts ?: return
        applyParams(engine, language, speed, pitch, voiceId)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "preview_${System.currentTimeMillis()}")
    }

    suspend fun synthesizeToAudioAsset(
        text: String,
        language: SubtitleLanguageOption,
        speed: Float = 1.0f,
        pitch: Float = 1.0f,
        voiceId: String? = null
    ): Result<MediaAsset> = withContext(Dispatchers.IO) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Enter narration text first."))
        }
        ensureInitialized()
        val engine = tts
        if (engine == null || !_state.value.isReady) {
            return@withContext Result.failure(IllegalStateException(_state.value.statusMessage))
        }

        val outFile = File(
            StorageUtils.getVoiceoversDir(context),
            "narration_${System.currentTimeMillis()}.wav"
        )
        val utteranceId = UUID.randomUUID().toString()
        val completion = CompletableDeferred<Boolean>()

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) {
                if (id == utteranceId) completion.complete(true)
            }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId) completion.complete(false)
            }
            override fun onError(id: String?, errorCode: Int) {
                if (id == utteranceId) completion.complete(false)
            }
        })

        withContext(Dispatchers.Main) {
            applyParams(engine, language, speed, pitch, voiceId)
            val result = engine.synthesizeToFile(cleanText, Bundle(), outFile, utteranceId)
            if (result != TextToSpeech.SUCCESS) {
                completion.complete(false)
            }
        }

        val ok = completion.await()
        if (!ok || !outFile.exists() || outFile.length() <= 44L) {
            outFile.delete()
            return@withContext Result.failure(IllegalStateException("Device TTS failed to synthesize audio file."))
        }

        val uri = Uri.fromFile(outFile)
        val inspected = mediaInspector.inspectUri(uri)
        Result.success(
            inspected ?: MediaAsset(
                uriString = uri.toString(),
                displayName = "AI Narration",
                mimeType = "audio/wav",
                mediaType = MediaType.AUDIO,
                durationMs = estimateDurationMs(cleanText, speed),
                fileSizeBytes = outFile.length(),
                hasAudio = true
            )
        )
    }

    fun playAssetFile(uriString: String) {
        stopPreviewPlayback()
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(context, Uri.parse(uriString))
                prepare()
                start()
            }
            mp.setOnCompletionListener { it.release() }
            mediaPlayer = mp
        }
    }

    fun stopPreviewPlayback() {
        runCatching { tts?.stop() }
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    fun release() {
        stopPreviewPlayback()
        runCatching { tts?.shutdown() }
        tts = null
    }

    private fun applyParams(
        engine: TextToSpeech,
        language: SubtitleLanguageOption,
        speed: Float,
        pitch: Float,
        voiceId: String?
    ) {
        engine.setSpeechRate(speed.coerceIn(0.5f, 2.0f))
        engine.setPitch(pitch.coerceIn(0.5f, 2.0f))
        val targetVoice = if (voiceId != null) {
            runCatching { engine.voices.firstOrNull { it.name == voiceId } }.getOrNull()
        } else null
        if (targetVoice != null) {
            engine.voice = targetVoice
        } else {
            val locale = Locale.forLanguageTag(language.bcp47Tag)
            val res = engine.isLanguageAvailable(locale)
            if (res >= TextToSpeech.LANG_AVAILABLE) {
                engine.language = locale
            } else {
                engine.language = Locale.getDefault()
            }
        }
    }

    companion object {
        fun estimateDurationMs(text: String, speed: Float): Long {
            val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.size.coerceAtLeast(1)
            val sec = (words / 2.4f) / speed.coerceIn(0.5f, 2.0f)
            return (sec * 1000L).toLong().coerceAtLeast(1200L)
        }
    }
}
