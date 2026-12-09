package com.example.sypayy.audio

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.sypayy.domain.AudioTrackCategory
import com.example.sypayy.domain.MediaAsset
import com.example.sypayy.domain.MediaType
import com.example.sypayy.utils.StorageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

@OptIn(UnstableApi::class)
class VolumeAndFadeAudioProcessor(
    private val gain: Float = 1.0f,
    private val fadeInMs: Long = 0L,
    private val fadeOutMs: Long = 0L,
    private val clipDurationMs: Long = 0L,
    private val keyframeTracks: List<com.example.sypayy.domain.KeyframeTrack> = emptyList()
) : BaseAudioProcessor() {

    private var processedFrames: Long = 0L

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            throw UnhandledAudioFormatException(inputAudioFormat)
        }
        return inputAudioFormat
    }

    override fun onFlush() {
        processedFrames = 0L
    }

    override fun onReset() {
        processedFrames = 0L
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outputBuffer = replaceOutputBuffer(remaining)
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(1)
        val totalFrames = (clipDurationMs * sampleRate) / 1000L
        val fadeInFrames = (fadeInMs * sampleRate) / 1000L
        val fadeOutFrames = (fadeOutMs * sampleRate) / 1000L
        val hasVolKeyframes = keyframeTracks.any { it.property == com.example.sypayy.domain.KeyframeProperty.VOLUME }

        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
            while (inputBuffer.remaining() >= 2 * channels) {
                val envelope = computeEnvelope(processedFrames, totalFrames, fadeInFrames, fadeOutFrames)
                val baseGain = if (hasVolKeyframes) {
                    val timeMs = (processedFrames * 1000L) / sampleRate
                    com.example.sypayy.keyframe.KeyframeEvaluator.evaluate(
                        keyframeTracks,
                        com.example.sypayy.domain.KeyframeProperty.VOLUME,
                        timeMs,
                        gain
                    )
                } else gain
                val effectiveGain = (baseGain * envelope).coerceIn(0f, 2.0f)
                repeat(channels) {
                    val sample = inputBuffer.short.toFloat()
                    val scaled = (sample * effectiveGain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    outputBuffer.putShort(scaled.toShort())
                }
                processedFrames++
            }
        } else {
            while (inputBuffer.remaining() >= 4 * channels) {
                val envelope = computeEnvelope(processedFrames, totalFrames, fadeInFrames, fadeOutFrames)
                val baseGain = if (hasVolKeyframes) {
                    val timeMs = (processedFrames * 1000L) / sampleRate
                    com.example.sypayy.keyframe.KeyframeEvaluator.evaluate(
                        keyframeTracks,
                        com.example.sypayy.domain.KeyframeProperty.VOLUME,
                        timeMs,
                        gain
                    )
                } else gain
                val effectiveGain = (baseGain * envelope).coerceIn(0f, 2.0f)
                repeat(channels) {
                    val sample = inputBuffer.float
                    outputBuffer.putFloat((sample * effectiveGain).coerceIn(-1.0f, 1.0f))
                }
                processedFrames++
            }
        }
        outputBuffer.flip()
    }

    private fun computeEnvelope(
        frame: Long,
        totalFrames: Long,
        fadeInFrames: Long,
        fadeOutFrames: Long
    ): Float {
        var factor = 1.0f
        if (fadeInFrames > 0L && frame < fadeInFrames) {
            factor *= (frame.toFloat() / fadeInFrames.toFloat()).coerceIn(0f, 1f)
        }
        if (fadeOutFrames > 0L && totalFrames > fadeOutFrames && frame > totalFrames - fadeOutFrames) {
            val remainingFrames = (totalFrames - frame).coerceAtLeast(0L)
            factor *= (remainingFrames.toFloat() / fadeOutFrames.toFloat()).coerceIn(0f, 1f)
        }
        return factor
    }
}

object AudioWaveformExtractor {
    suspend fun extractPeaks(
        context: Context,
        uriString: String,
        bucketCount: Int = 48
    ): List<Float> = withContext(Dispatchers.IO) {
        val uri = Uri.parse(uriString)
        val extractor = MediaExtractor()
        val rawMagnitudes = mutableListOf<Float>()
        try {
            if (uri.scheme == "file" && uri.path != null) {
                extractor.setDataSource(uri.path!!)
            } else {
                extractor.setDataSource(context, uri, null)
            }
            var audioTrackIndex = -1
            for (i in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(i).getString(android.media.MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    break
                }
            }
            if (audioTrackIndex >= 0) {
                extractor.selectTrack(audioTrackIndex)
                val buffer = ByteBuffer.allocate(8192)
                var samplesRead = 0
                while (samplesRead < 400) {
                    val size = extractor.readSampleData(buffer, 0)
                    if (size < 0) break
                    var peak = 0
                    for (idx in 0 until minOf(size, 512) step 2) {
                        val v = kotlin.math.abs(buffer.get(idx).toInt())
                        if (v > peak) peak = v
                    }
                    rawMagnitudes.add((peak / 128f).coerceIn(0.15f, 1.0f))
                    extractor.advance()
                    samplesRead++
                }
            }
        } catch (_: Exception) {
        } finally {
            runCatching { extractor.release() }
        }

        if (rawMagnitudes.isEmpty()) {
            return@withContext List(bucketCount) { i ->
                (0.28f + 0.55f * kotlin.math.abs(sin(i * 0.45))).toFloat()
            }
        }
        downsample(rawMagnitudes, bucketCount)
    }

    private fun downsample(values: List<Float>, targetCount: Int): List<Float> {
        if (values.size <= targetCount) {
            return List(targetCount) { idx -> values[idx % values.size] }
        }
        val step = values.size.toFloat() / targetCount
        return List(targetCount) { bucket ->
            val start = (bucket * step).toInt().coerceIn(0, values.lastIndex)
            val end = (((bucket + 1) * step).toInt()).coerceIn(start + 1, values.size)
            values.subList(start, end).average().toFloat().coerceIn(0.15f, 1.0f)
        }
    }
}

class VoiceOverRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var currentOutputFile: File? = null
    private var startedAtMs: Long = 0L

    fun startRecording(): File {
        stopAndDiscard()
        val outFile = File(
            StorageUtils.getVoiceoversDir(context),
            "voiceover_${System.currentTimeMillis()}.m4a"
        )
        val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        rec.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(44100)
            setAudioEncodingBitRate(128000)
            setOutputFile(outFile.absolutePath)
            prepare()
            start()
        }
        recorder = rec
        currentOutputFile = outFile
        startedAtMs = System.currentTimeMillis()
        return outFile
    }

    fun stopRecording(): MediaAsset? {
        val file = currentOutputFile
        val duration = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(500L)
        try {
            recorder?.stop()
        } catch (_: Exception) {
        } finally {
            runCatching { recorder?.release() }
            recorder = null
            currentOutputFile = null
        }
        if (file == null || !file.exists() || file.length() == 0L) return null
        return MediaAsset(
            uriString = Uri.fromFile(file).toString(),
            displayName = file.nameWithoutExtension,
            mimeType = "audio/mp4",
            mediaType = MediaType.AUDIO,
            durationMs = duration,
            fileSizeBytes = file.length(),
            hasAudio = true
        )
    }

    fun stopAndDiscard() {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        currentOutputFile?.delete()
        currentOutputFile = null
    }
}

data class BuiltInAudioTrack(
    val id: String,
    val title: String,
    val category: AudioTrackCategory,
    val durationMs: Long,
    val description: String
)

object StudioAudioLibrary {
    val builtInTracks: List<BuiltInAudioTrack> = listOf(
        BuiltInAudioTrack("bgm_midnight_synth", "Midnight Synth Pad", AudioTrackCategory.MUSIC, 12_000L, "Warm ambient chord bed"),
        BuiltInAudioTrack("bgm_lofi_pulse", "Lo-Fi Studio Pulse", AudioTrackCategory.MUSIC, 10_000L, "Soft rhythmic chill loop"),
        BuiltInAudioTrack("bgm_epic_horizon", "Cinematic Horizon", AudioTrackCategory.MUSIC, 14_000L, "Deep sub-pad & shimmer"),
        BuiltInAudioTrack("sfx_whoosh", "Cinema Whoosh", AudioTrackCategory.SFX, 1_200L, "Smooth transition sweep"),
        BuiltInAudioTrack("sfx_pop", "Crisp Pop UI", AudioTrackCategory.SFX, 600L, "Clean title pop accent"),
        BuiltInAudioTrack("sfx_sub_drop", "Sub Bass Impact", AudioTrackCategory.SFX, 1_500L, "Punchy low-end hit")
    )

    suspend fun ensureTrackFile(context: Context, track: BuiltInAudioTrack): MediaAsset =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "audio_library").apply { mkdirs() }
            val wavFile = File(dir, "${track.id}.wav")
            if (!wavFile.exists() || wavFile.length() <= 44L) {
                writeSynthesizedWav(wavFile, track)
            }
            MediaAsset(
                uriString = Uri.fromFile(wavFile).toString(),
                displayName = track.title,
                mimeType = "audio/wav",
                mediaType = MediaType.AUDIO,
                durationMs = track.durationMs,
                fileSizeBytes = wavFile.length(),
                hasAudio = true
            )
        }

    private fun writeSynthesizedWav(file: File, track: BuiltInAudioTrack) {
        val sampleRate = 22050
        val totalSamples = ((track.durationMs * sampleRate) / 1000L).toInt().coerceAtLeast(2048)
        val pcmBytes = ByteArray(totalSamples * 2)
        val buf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val sampleVal = when (track.id) {
                "bgm_midnight_synth" -> {
                    val env = sin(PI * t / (track.durationMs / 1000.0)).coerceAtLeast(0.2)
                    val s = sin(2.0 * PI * 220.0 * t) * 0.35 +
                        sin(2.0 * PI * 277.18 * t) * 0.25 +
                        sin(2.0 * PI * 329.63 * t) * 0.2
                    s * env
                }
                "bgm_lofi_pulse" -> {
                    val beat = ((t * 2.0) % 1.0)
                    val kick = exp(-beat * 12.0) * sin(2.0 * PI * 75.0 * beat) * 0.55
                    val chord = (sin(2.0 * PI * 261.63 * t) + sin(2.0 * PI * 392.0 * t)) * 0.18
                    kick + chord
                }
                "bgm_epic_horizon" -> {
                    sin(2.0 * PI * 110.0 * t) * 0.45 + sin(2.0 * PI * 164.81 * t) * 0.28
                }
                "sfx_whoosh" -> {
                    val p = i.toDouble() / totalSamples
                    val env = sin(PI * p)
                    val freq = 180.0 + 720.0 * p
                    sin(2.0 * PI * freq * t) * env * 0.65
                }
                "sfx_pop" -> {
                    val env = exp(-t * 18.0)
                    sin(2.0 * PI * (520.0 - 240.0 * t) * t) * env * 0.8
                }
                else -> {
                    val env = exp(-t * 4.5)
                    sin(2.0 * PI * (120.0 * exp(-t * 2.2) + 45.0) * t) * env * 0.85
                }
            }
            val pcm16 = (sampleVal * 26000.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            buf.putShort(pcm16.toShort())
        }

        val dataSize = pcmBytes.size
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVEfmt ".toByteArray())
            putInt(16)
            putShort(1.toShort()) // PCM
            putShort(1.toShort()) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2.toShort())
            putShort(16.toShort())
            put("data".toByteArray())
            putInt(dataSize)
        }.array()

        FileOutputStream(file).use { out ->
            out.write(header)
            out.write(pcmBytes)
        }
    }
}
