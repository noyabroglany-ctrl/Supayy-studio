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
import com.example.sypayy.domain.SubtitleStylePreset
import com.example.sypayy.domain.TimelineState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.util.Locale

data class SpeechRecognitionStatus(
    val isServiceAvailable: Boolean,
    val isOnDeviceAvailable: Boolean,
    val statusMessage: String
)

class AutoSubtitleEngine(private val context: Context) {

    private var speechRecognizer: SpeechRecognizer? = null

    fun checkSpeechCapability(): SpeechRecognitionStatus {
        val available = runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)
        val onDevice = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)
        } else {
            false
        }
        val msg = when {
            onDevice -> "On-device SpeechRecognizer model is available (works offline) + live mic dictation."
            available -> "System SpeechRecognizer is available (uses network voice recognition when online). Offline audio peak slot detection works anytime."
            else -> "No Android SpeechRecognizer service is installed on this device. Use offline audio slot detector or .SRT import."
        }
        return SpeechRecognitionStatus(
            isServiceAvailable = available,
            isOnDeviceAvailable = onDevice,
            statusMessage = msg
        )
    }

    /**
     * Inspects the timeline's audio track (main clip or audio clips) using MediaExtractor
     * to detect voiced energy segments offline and place timed editable subtitle cues.
     */
    suspend fun detectTimedSpeechSlotsOffline(
        timeline: TimelineState,
        style: SubtitleStylePreset = SubtitleStylePreset.CLASSIC_DARK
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
            if (energies[idx] >= threshold || energies.all { it == 0f } && idx % 3 == 0) {
                val startMs = (idx * slotMs).coerceAtMost(totalMs - 600L)
                val endMs = (startMs + minOf(slotMs * 2L, 2800L)).coerceAtMost(totalMs)
                if (endMs - startMs >= 500L) {
                    cues.add(
                        SubtitleCue(
                            text = "[Speech segment #${cueNum++}]",
                            startTimeMs = startMs,
                            endTimeMs = endMs,
                            fontSizeSp = style.fontSizeSp,
                            textColorHex = style.textColorHex,
                            backgroundColorHex = style.backgroundColorHex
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
        onPartialText: (String) -> Unit,
        onFinalCue: (SubtitleCue) -> Unit,
        onError: (String) -> Unit,
        onStateChanged: (Boolean) -> Unit
    ) {
        stopDictation()
        val status = checkSpeechCapability()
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
                        "No clear speech detected."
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
                            fontSizeSp = style.fontSizeSp,
                            textColorHex = style.textColorHex,
                            backgroundColorHex = style.backgroundColorHex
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
