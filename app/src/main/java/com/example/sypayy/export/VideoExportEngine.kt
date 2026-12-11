package com.example.sypayy.export

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.example.sypayy.audio.VolumeAndFadeAudioProcessor
import com.example.sypayy.domain.BitratePreset
import com.example.sypayy.domain.ExportConfig
import com.example.sypayy.domain.TimelineState
import com.example.sypayy.domain.VideoCodecOption
import com.example.sypayy.filters.CapabilityChecker
import com.example.sypayy.filters.Media3ClipEffectsBuilder
import com.example.sypayy.utils.StorageUtils
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.io.File
import java.io.FileInputStream

sealed interface ExportEvent {
    data class Progress(val percent: Int, val stage: String) : ExportEvent
    data class Completed(
        val outputFile: File,
        val fileSizeBytes: Long,
        val durationMs: Long,
        val warnings: List<String> = emptyList()
    ) : ExportEvent
    data class Failed(val message: String) : ExportEvent
    data object Cancelled : ExportEvent
}

@OptIn(UnstableApi::class)
class VideoExportEngine(private val context: Context) {

    private var activeTransformer: Transformer? = null
    private var cancelledByUser = false

    fun checkCompatibilityWarnings(timeline: TimelineState, config: ExportConfig): List<String> {
        val warnings = mutableListOf<String>()
        if (config.codec == VideoCodecOption.H265 && !CapabilityChecker.isCodecSupported(MimeTypes.VIDEO_H265)) {
            warnings.add("H.265/HEVC encoder unavailable on this device; will fall back to H.264.")
        }
        if (!CapabilityChecker.isResolutionSupported(config.resolution, config.codec.mimeType)) {
            warnings.add("${config.resolution.label} exceeds device encoder caps; Transformer may clamp resolution.")
        }
        if (!CapabilityChecker.isFrameRateSupported(config.frameRate)) {
            warnings.add("${config.frameRate} FPS is unsupported by hardware encoder; falling back to 30 FPS.")
        }
        if (timeline.mainClips.any { it.isReversed }) {
            warnings.add("Reverse video playback uses hardware decode order fallback on devices without native reverse decode.")
        }
        if (timeline.videoOverlays.isNotEmpty()) {
            warnings.add("Video-in-video overlay tracks render in live preview; image overlays, stickers, texts, subtitles, LUTs, chroma key & masks burn directly into MP4.")
        }
        if (StorageUtils.isLowStorageForExport(context)) {
            warnings.add("Low internal storage detected (<150 MB free). Consider freeing space before exporting.")
        }
        return warnings
    }

    fun exportTimeline(
        projectName: String,
        timeline: TimelineState,
        config: ExportConfig
    ): Flow<ExportEvent> = callbackFlow {
        cancelledByUser = false
        if (timeline.mainClips.isEmpty()) {
            trySend(ExportEvent.Failed("Cannot export an empty timeline. Add at least one video or image clip."))
            close()
            return@callbackFlow
        }

        val safeName = projectName.replace(Regex("[^A-Za-z0-9_\\-]"), "_").ifBlank { "sypayy_export" }
        val outputFile = File(
            StorageUtils.getExportsDir(context),
            "${safeName}_${System.currentTimeMillis()}.mp4"
        )
        val warnings = checkCompatibilityWarnings(timeline, config)
        val useHevc = config.codec == VideoCodecOption.H265 &&
            CapabilityChecker.isCodecSupported(MimeTypes.VIDEO_H265)
        val targetMime = if (useHevc) MimeTypes.VIDEO_H265 else MimeTypes.VIDEO_H264

        val ratio = timeline.aspectRatio.asFloat(timeline.customAspectWidth, timeline.customAspectHeight)
        val (outW, outH) = computeOutputDimensions(config.resolution.shortSidePx, ratio)

        val mainItems = timeline.mainClips.map { clip ->
            val mediaBuilder = MediaItem.Builder().setUri(Uri.parse(clip.uriString))
            if (clip.isImage || clip.isFreezeFrame) {
                mediaBuilder.setImageDurationMs(clip.timelineDurationMs)
            } else {
                mediaBuilder.setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.trimStartMs)
                        .setEndPositionMs(clip.trimEndMs)
                        .build()
                )
            }
            val activeTexts = timeline.textOverlays.filter {
                it.timelineStartMs < clip.timelineEndMs && it.timelineEndMs > clip.timelineStartMs
            }
            val activeSubtitles = timeline.subtitles.filter {
                it.startTimeMs < clip.timelineEndMs && it.endTimeMs > clip.timelineStartMs
            }
            val activeStickers = timeline.stickers.filter {
                it.timelineStartMs < clip.timelineEndMs && it.timelineEndMs > clip.timelineStartMs
            }
            val activeOverlays = timeline.imageOverlays.filter {
                it.timelineStartMs < clip.timelineEndMs && it.timelineEndMs > clip.timelineStartMs
            }
            val itemEffects = Media3ClipEffectsBuilder.buildClipEffects(
                context = context,
                clip = clip,
                outputWidth = outW,
                outputHeight = outH,
                activeTexts = activeTexts,
                activeSubtitles = activeSubtitles,
                activeStickers = activeStickers,
                activeOverlays = activeOverlays,
                motionTracks = timeline.motionTracks
            )
            // The MediaItem clipping configuration (or imageDurationMs above) is the
            // authoritative source duration. Overriding it here with sourceDurationMs
            // breaks trimmed clips and can bypass image clip timing.
            EditedMediaItem.Builder(mediaBuilder.build())
                .setFrameRate(config.frameRate)
                .setRemoveAudio(clip.isMuted || clip.isImage || clip.isFreezeFrame)
                .setEffects(itemEffects)
                .build()
        }

        val sequences = mutableListOf<EditedMediaItemSequence>()
        sequences.add(EditedMediaItemSequence.withAudioAndVideoFrom(mainItems))

        if (timeline.audioClips.isNotEmpty()) {
            // Each audio clip gets its own parallel sequence. A single sequence would
            // concatenate clips, losing timelineStartMs and preventing overlapping tracks.
            timeline.audioClips.forEach { audio ->
                val item = MediaItem.Builder()
                    .setUri(Uri.parse(audio.uriString))
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(audio.trimStartMs)
                            .setEndPositionMs(audio.trimEndMs)
                            .build()
                    )
                    .build()
                val proc = VolumeAndFadeAudioProcessor(
                    gain = if (audio.isMuted) 0f else audio.volume,
                    fadeInMs = audio.fadeInMs,
                    fadeOutMs = audio.fadeOutMs,
                    clipDurationMs = audio.durationMs,
                    keyframeTracks = if (audio.isMuted) emptyList() else audio.keyframeTracks
                )
                val audioSpeed = audio.speed.coerceIn(0.5f, 2.0f)
                val editedAudio = EditedMediaItem.Builder(item)
                    .setRemoveVideo(true)
                    .setSpeed(object : SpeedProvider {
                        override fun getSpeed(timeUs: Long): Float = audioSpeed
                        override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
                    })
                    .setEffects(Effects(listOf(proc), emptyList()))
                    .build()

                val startUs = audio.timelineStartMs.coerceAtLeast(0L) * 1_000L
                val audioSequenceBuilder = EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO))
                if (startUs > 0L) {
                    // Media3 requires an audio track to be forced when a sequence
                    // begins with a silent gap.
                    audioSequenceBuilder.experimentalSetForceAudioTrack(true)
                    audioSequenceBuilder.addGap(startUs)
                }
                audioSequenceBuilder.addItem(editedAudio)
                sequences.add(audioSequenceBuilder.build())
            }
        }

        val composition = Composition.Builder(sequences)
            .setEffects(
                Effects(
                    emptyList(),
                    listOf(Presentation.createForWidthAndHeight(outW, outH, Presentation.LAYOUT_SCALE_TO_FIT))
                )
            )
            .build()

        val encoderFactoryBuilder = DefaultEncoderFactory.Builder(context)
            .setEnableFallback(true)

        val targetBitrate = when (config.bitratePreset) {
            BitratePreset.AUTO -> null
            BitratePreset.CUSTOM -> config.customBitrateMbps.coerceIn(1, 60) * 1_000_000
            else -> config.bitratePreset.bitsPerSecond
        }
        if (targetBitrate != null) {
            encoderFactoryBuilder.setRequestedVideoEncoderSettings(
                VideoEncoderSettings.Builder()
                    .setBitrate(targetBitrate)
                    .build()
            )
        }

        val mainHandler = Handler(Looper.getMainLooper())
        val progressHolder = ProgressHolder()
        var pollingActive = true

        val listener = object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                pollingActive = false
                activeTransformer = null
                val size = outputFile.length().coerceAtLeast(exportResult.fileSizeBytes)
                val duration = exportResult.durationMs.takeIf { it > 0 } ?: timeline.totalDurationMs
                trySend(ExportEvent.Completed(outputFile, size, duration, warnings))
                close()
            }

            override fun onError(
                composition: Composition,
                exportResult: ExportResult,
                exception: ExportException
            ) {
                pollingActive = false
                activeTransformer = null
                outputFile.delete()
                if (cancelledByUser) {
                    trySend(ExportEvent.Cancelled)
                } else {
                    trySend(ExportEvent.Failed(exception.localizedMessage ?: "Export failed (${exception.errorCodeName})"))
                }
                close()
            }
        }

        mainHandler.post {
            try {
                val transformer = Transformer.Builder(context)
                    .setVideoMimeType(targetMime)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .setEncoderFactory(encoderFactoryBuilder.build())
                    .addListener(listener)
                    .build()
                activeTransformer = transformer
                trySend(ExportEvent.Progress(0, "Initializing MediaCodec & GL pipeline..."))
                transformer.start(composition, outputFile.absolutePath)

                val pollRunnable = object : Runnable {
                    override fun run() {
                        if (!pollingActive || cancelledByUser) return
                        val state = transformer.getProgress(progressHolder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            trySend(ExportEvent.Progress(progressHolder.progress.coerceIn(0, 99), "Rendering MP4 frames..."))
                        }
                        if (pollingActive && state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                            mainHandler.postDelayed(this, 200L)
                        }
                    }
                }
                mainHandler.postDelayed(pollRunnable, 200L)
            } catch (e: Exception) {
                outputFile.delete()
                trySend(ExportEvent.Failed(e.localizedMessage ?: "Unable to start Media3 Transformer"))
                close()
            }
        }

        awaitClose {
            pollingActive = false
            mainHandler.post {
                if (activeTransformer != null) {
                    cancelledByUser = true
                    runCatching { activeTransformer?.cancel() }
                    activeTransformer = null
                }
            }
        }
    }

    fun cancelExport() {
        cancelledByUser = true
        Handler(Looper.getMainLooper()).post {
            runCatching { activeTransformer?.cancel() }
            activeTransformer = null
        }
    }

    fun copyToUserSelectedUri(sourceFile: File, destinationUri: Uri): Boolean {
        return try {
            context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out)
                }
            } != null
        } catch (_: Exception) {
            false
        }
    }

    private fun computeOutputDimensions(shortSide: Int, aspectRatio: Float): Pair<Int, Int> {
        val (rawW, rawH) = if (aspectRatio >= 1f) {
            (shortSide * aspectRatio).toInt() to shortSide
        } else {
            shortSide to (shortSide / aspectRatio).toInt()
        }
        // Align to multiples of 2 for hardware video encoders
        val alignedW = ((rawW + 1) / 2) * 2
        val alignedH = ((rawH + 1) / 2) * 2
        return alignedW.coerceAtLeast(360) to alignedH.coerceAtLeast(360)
    }
}
