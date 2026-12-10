package com.example.sypayy.subtitles

import android.content.Context
import android.content.Intent
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.sypayy.domain.SubtitleCue
import com.example.sypayy.domain.SubtitleLanguageOption
import com.example.sypayy.domain.SubtitlePositionPreset
import com.example.sypayy.domain.SubtitleStylePreset
import com.example.sypayy.domain.TextAnimationType
import com.example.sypayy.domain.TextFontOption
import com.example.sypayy.domain.TimelineState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.util.Locale

data class SpeechRecognitionStatus(
    val isServiceAvailable: Boolean,
    val isOnDeviceAvailable: Boolean,
    val statusMessage: String,
    val selectedLanguage: SubtitleLanguageOption = SubtitleLanguageOption.ENGLISH
)

class AutoSubtitleEngine(private val context: Context) {

    private var speechRecognizer: SpeechRecognizer? = null

    fun checkSpeechCapability(language: SubtitleLanguageOption = SubtitleLanguageOption.ENGLISH): SpeechRecognitionStatus {
        val available = runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)
        val onDevice = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)
        } else {
            false
        }
        val langNote = if (language == SubtitleLanguageOption.TURKMEN) {
            " Note: Turkmen (tk-TM) depends on device speech recognizer pack availability; offline slot detection & manual SRT work always."
        } else ""
        val msg = when {
            onDevice -> "On-device SpeechRecognizer ready (${language.label} / ${language.bcp47Tag}) + live mic dictation.$langNote"
            available -> "System SpeechRecognizer ready for ${language.label} (online voice recognition or installed offline pack).$langNote"
            else -> "No Android SpeechRecognizer service on this device. Use offline audio slot detector or .SRT import."
        }
        return SpeechRecognitionStatus(
            isServiceAvailable = available,
            isOnDeviceAvailable = onDevice,
            statusMessage = msg,
            selectedLanguage = language
        )
    }

    suspend fun detectTimedSpeechSlotsOffline(
        timeline: TimelineState,
        style: SubtitleStylePreset = SubtitleStylePreset.CLASSIC_DARK,
        language: SubtitleLanguageOption = SubtitleLanguageOption.ENGLISH,
        position: SubtitlePositionPreset = SubtitlePositionPreset.BOTTOM,
        wordHighlightEnabled: Boolean = false,
        highlightColorHex: Long = 0xFF22D3EE,
        font: TextFontOption = TextFontOption.INTER,
        animation: TextAnimationType = TextAnimationType.NONE
    ): List<SubtitleCue> = withContext(Dispatchers.IO) {
        val mainClip = timeline.mainClips.firstOrNull { !it.isImage && !it.isFreezeFrame }
        val audioSource = timeline.audioClips.firstOrNull()
        val uriString = audioSource?.uriString ?: mainClip?.uriString ?: return@withContext emptyList()
        val totalMs = timeline.totalDurationMs.coerceAtLeast(2000L)

        val buckets = 24
        val energies = FloatArray(buckets)
        val extractor = MediaExtractor()
        try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file" && uri.path != null) {
                extractor.setDataSource(uri.path!!)
            } else {
                extractor.setDataSource(context, uri, null)
            }
            var audioTrackIdx = -1
            for (i in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIdx = i
                    break
                }
            }
            if (audioTrackIdx >= 0) {
                extractor.selectTrack(audioTrackIdx)
                val buf = ByteBuffer.allocate(8192)
                var sampleCount = 0
                while (sampleCount < 480) {
                    val size = extractor.readSampleData(buf, 0)
                    if (size < 0) break
                    val sampleTimeMs = (extractor.sampleTime / 1000L).coerceAtLeast(0L)
                    val bucketIdx = ((sampleTimeMs.toFloat() / totalMs.toFloat()) * buckets).toInt()
                        .coerceIn(0, buckets - 1)
                    var peak = 0
                    for (j in 0 until minOf(size, 512) step 2) {
                        val v = kotlin.math.abs(buf.get(j).toInt())
                        if (v > peak) peak = v
                    }
                    energies[bucketIdx] = maxOf(energies[bucketIdx], peak / 128f)
                    extractor.advance()
                    sampleCount++
                }
            }
        } catch (_: Exception) {
        } finally {
            runCatching { extractor.release() }
        }

        val threshold = (energies.average().toFloat() * 0.72f).coerceIn(0.08f, 0.45f)
        val slotMs = (totalMs / buckets).coerceAtLeast(900L)
        val cues = mutableListOf<SubtitleCue>()
        var idx = 0
        var cueNum = 1
        while (idx < buckets) {
            if (energies[idx] >= threshold || (energies.all { it == 0f } && idx % 3 == 0)) {
                val startMs = (idx * slotMs).coerceAtMost(totalMs - 600L)
                val endMs = (startMs + minOf(slotMs * 2L, 2800L)).coerceAtMost(totalMs)
                if (endMs - startMs >= 500L) {
                    cues.add(
                        SubtitleCue(
                            text = "[${language.label} #${cueNum++}]",
                            startTimeMs = startMs,
                            endTimeMs = endMs,
                            posY = position.posY,
                            fontSizeSp = style.fontSizeSp,
                            textColorHex = style.textColorHex,
                            backgroundColorHex = style.backgroundColorHex,
                            wordHighlightEnabled = wordHighlightEnabled,
                            highlightColorHex = highlightColorHex,
                            font = font,
                            animation = animation,
                            languageTag = language.bcp47Tag
                        )
                    )
                }
                idx += 2
            } else {
                idx++
            }
        }
        cues
    }

    fun startLiveDictation(
        startPlayheadMs: Long,
        style: SubtitleStylePreset,
        languageTag: String = Locale.getDefault().toLanguageTag(),
        position: SubtitlePositionPreset = SubtitlePositionPreset.BOTTOM,
        wordHighlightEnabled: Boolean = false,
        highlightColorHex: Long = 0xFF22D3EE,
        font: TextFontOption = TextFontOption.INTER,
        animation: TextAnimationType = TextAnimationType.NONE,
        onPartialText: (String) -> Unit,
        onFinalCue: (SubtitleCue) -> Unit,
        onError: (String) -> Unit,
        onStateChanged: (Boolean) -> Unit
    ) {
        stopDictation()
        val langOpt = SubtitleLanguageOption.entries.firstOrNull { it.bcp47Tag == languageTag }
            ?: SubtitleLanguageOption.ENGLISH
        val status = checkSpeechCapability(langOpt)
        if (!status.isServiceAvailable) {
            onError(status.statusMessage)
            onStateChanged(false)
            return
        }

        val startedAtRealMs = System.currentTimeMillis()
        val recognizer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && status.isOnDeviceAvailable) {
            runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }
                .getOrElse { SpeechRecognizer.createSpeechRecognizer(context) }
        } else {
            SpeechRecognizer.createSpeechRecognizer(context)
        }
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                onStateChanged(true)
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                onStateChanged(false)
            }

            override fun onError(error: Int) {
                onStateChanged(false)
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Network unavailable for cloud speech recognizer. Install offline speech pack or use audio slot detection."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        "Microphone permission required for dictation."
                    SpeechRecognizer.ERROR_NO_MATCH ->
                        "No clear speech detected for $languageTag."
                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                        "$languageTag speech model is not installed on this device. Try English/Russian/Turkish or manual SRT."
                    else -> "Speech recognizer stopped (code $error)."
                }
                onError(msg)
            }

            override fun onResults(results: Bundle?) {
                onStateChanged(false)
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val text = matches.firstOrNull()?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    val elapsed = (System.currentTimeMillis() - startedAtRealMs).coerceIn(1200L, 12000L)
                    onFinalCue(
                        SubtitleCue(
                            text = text,
                            startTimeMs = startPlayheadMs,
                            endTimeMs = startPlayheadMs + elapsed,
                            posY = position.posY,
                            fontSizeSp = style.fontSizeSp,
                            textColorHex = style.textColorHex,
                            backgroundColorHex = style.backgroundColorHex,
                            wordHighlightEnabled = wordHighlightEnabled,
                            highlightColorHex = highlightColorHex,
                            font = font,
                            animation = animation,
                            languageTag = languageTag
                        )
                    )
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) onPartialText(partial)
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && status.isOnDeviceAvailable) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
        }
        runCatching {
            recognizer.startListening(intent)
        }.onFailure { err ->
            onStateChanged(false)
            onError(err.localizedMessage ?: "Failed to start SpeechRecognizer.")
        }
    }

    fun stopDictation() {
        runCatching { speechRecognizer?.stopListening() }
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
    }
}
