package com.example.sypayy.preview

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.CompositionPlayer
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import com.example.sypayy.audio.VolumeAndFadeAudioProcessor
import com.example.sypayy.domain.TimelineState
import com.example.sypayy.filters.Media3ClipEffectsBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PreviewController(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private var compositionPlayer: CompositionPlayer? = null
    private var positionTickerJob: Job? = null
    private var lastTimelineSignature: Int = 0

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _playheadMs = MutableStateFlow(0L)
    val playheadMs: StateFlow<Long> = _playheadMs.asStateFlow()

    private val _playerError = MutableStateFlow<String?>(null)
    val playerError: StateFlow<String?> = _playerError.asStateFlow()

    private val _activePlayer = MutableStateFlow<Player?>(null)
    val activePlayer: StateFlow<Player?> = _activePlayer.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
            if (isPlaying) startTicker() else stopTicker()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                _isPlaying.value = false
                stopTicker()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _playerError.value = error.localizedMessage ?: "Preview playback error"
            _isPlaying.value = false
            stopTicker()
        }
    }

    fun ensurePlayer(): CompositionPlayer {
        val existing = compositionPlayer
        if (existing != null) return existing
        val created = CompositionPlayer.Builder(context).build().apply {
            addListener(playerListener)
        }
        compositionPlayer = created
        _activePlayer.value = created
        return created
    }

    fun syncTimeline(timeline: TimelineState, proxyPreview: Boolean = true) {
        if (timeline.mainClips.isEmpty()) {
            _isPlaying.value = false
            _playheadMs.value = 0L
            stopTicker()
            compositionPlayer?.stop()
            compositionPlayer?.clearMediaItems()
            lastTimelineSignature = 0
            return
        }

        val signature = timeline.mainClips.hashCode() * 31 +
            timeline.audioClips.hashCode() * 17 +
            timeline.aspectRatio.hashCode() * 13 +
            timeline.projectFps.hashCode()
        if (signature == lastTimelineSignature) return
        lastTimelineSignature = signature

        val targetHeight = if (proxyPreview) 720 else 1080
        val ratio = timeline.aspectRatio.asFloat(timeline.customAspectWidth, timeline.customAspectHeight)
        val targetWidth = ((targetHeight * ratio).toInt() / 2) * 2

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
            val itemEffects = Media3ClipEffectsBuilder.buildClipEffects(
                context = context,
                clip = clip,
                outputWidth = targetWidth.coerceAtLeast(360),
                outputHeight = targetHeight
            )
            EditedMediaItem.Builder(mediaBuilder.build())
                .setDurationUs(clip.sourceDurationMs * 1000L)
                .setFrameRate(timeline.projectFps)
                .setRemoveAudio(clip.isMuted || clip.isImage || clip.isFreezeFrame)
                .setEffects(itemEffects)
                .build()
        }

        val sequences = mutableListOf<EditedMediaItemSequence>()
        sequences.add(EditedMediaItemSequence.withAudioAndVideoFrom(mainItems))

        if (timeline.audioClips.isNotEmpty()) {
            val audioItems = timeline.audioClips.map { audio ->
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
                EditedMediaItem.Builder(item)
                    .setDurationUs(audio.sourceDurationMs * 1000L)
                    .setRemoveVideo(true)
                    .setEffects(Effects(listOf(proc), emptyList()))
                    .build()
            }
            sequences.add(EditedMediaItemSequence.withAudioFrom(audioItems))
        }

        val composition = Composition.Builder(sequences)
            .setEffects(
                Effects(
                    emptyList(),
                    listOf(
                        Presentation.createForWidthAndHeight(
                            targetWidth.coerceAtLeast(360),
                            targetHeight,
                            Presentation.LAYOUT_SCALE_TO_FIT
                        )
                    )
                )
            )
            .build()

        runCatching {
            val player = ensurePlayer()
            val savedPos = _playheadMs.value.coerceIn(0L, timeline.totalDurationMs.coerceAtLeast(0L))
            _playerError.value = null
            player.setComposition(composition)
            player.prepare()
            if (savedPos > 0L) {
                player.seekTo(savedPos)
            }
        }.onFailure { err ->
            _playerError.value = err.localizedMessage ?: "Failed to prepare composition preview"
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        _playheadMs.value = clamped
        compositionPlayer?.seekTo(clamped)
    }

    fun play() {
        val player = compositionPlayer ?: return
        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0L)
        }
        player.play()
    }

    fun pause() {
        compositionPlayer?.pause()
    }

    fun togglePlayPause() {
        val player = compositionPlayer ?: return
        if (player.isPlaying) pause() else play()
    }

    private fun startTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = scope.launch {
            while (isActive) {
                val player = compositionPlayer
                if (player != null && player.isPlaying) {
                    _playheadMs.value = player.currentPosition.coerceAtLeast(0L)
                }
                delay(33L)
            }
        }
    }

    private fun stopTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    fun release() {
        stopTicker()
        compositionPlayer?.removeListener(playerListener)
        compositionPlayer?.release()
        compositionPlayer = null
        _activePlayer.value = null
        _isPlaying.value = false
    }
}
