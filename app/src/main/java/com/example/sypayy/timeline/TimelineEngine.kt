package com.example.sypayy.timeline

import com.example.sypayy.domain.AudioClip
import com.example.sypayy.domain.AudioTrackCategory
import com.example.sypayy.domain.MediaAsset
import com.example.sypayy.domain.MediaType
import com.example.sypayy.domain.MotionTrackPath
import com.example.sypayy.domain.OverlayClip
import com.example.sypayy.domain.StickerOverlayItem
import com.example.sypayy.domain.TextOverlayItem
import com.example.sypayy.domain.TimelineState
import com.example.sypayy.domain.TransitionSpec
import com.example.sypayy.domain.VideoClip
import java.util.UUID
import kotlin.math.abs

sealed interface EditCommand {
    val description: String
    fun apply(state: TimelineState): TimelineState
}

class TimelineHistoryManager(initialState: TimelineState = TimelineState()) {
    private val undoStack = ArrayDeque<Pair<String, TimelineState>>()
    private val redoStack = ArrayDeque<Pair<String, TimelineState>>()

    var currentState: TimelineState = initialState
        private set

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val undoLabel: String? get() = undoStack.lastOrNull()?.first
    val redoLabel: String? get() = redoStack.lastOrNull()?.first

    fun reset(state: TimelineState) {
        undoStack.clear()
        redoStack.clear()
        currentState = state
    }

    fun execute(command: EditCommand): TimelineState {
        val next = command.apply(currentState)
        if (next == currentState) return currentState
        if (undoStack.size >= MAX_HISTORY_DEPTH) {
            undoStack.removeFirst()
        }
        undoStack.addLast(command.description to currentState)
        redoStack.clear()
        currentState = next
        return next
    }

    fun undo(): TimelineState {
        val previous = undoStack.removeLastOrNull() ?: return currentState
        redoStack.addLast(previous.first to currentState)
        currentState = previous.second
        return currentState
    }

    fun redo(): TimelineState {
        val next = redoStack.removeLastOrNull() ?: return currentState
        undoStack.addLast(next.first to currentState)
        currentState = next.second
        return next.second
    }

    companion object {
        private const val MAX_HISTORY_DEPTH = 60
    }
}

object TimelineEngine {

    fun reflowMainTrack(clips: List<VideoClip>): List<VideoClip> {
        var cursorMs = 0L
        return clips.map { clip ->
            val updated = clip.copy(timelineStartMs = cursorMs)
            cursorMs += updated.timelineDurationMs
            updated
        }
    }

    fun snapTimeMs(
        rawMs: Long,
        state: TimelineState,
        snapThresholdMs: Long = 220L,
        enabled: Boolean = true
    ): Long {
        if (!enabled) return rawMs.coerceAtLeast(0L)
        val targets = buildList {
            add(0L)
            state.mainClips.forEach {
                add(it.timelineStartMs)
                add(it.timelineEndMs)
            }
            state.videoOverlays.forEach {
                add(it.timelineStartMs)
                add(it.timelineEndMs)
            }
            state.imageOverlays.forEach {
                add(it.timelineStartMs)
                add(it.timelineEndMs)
            }
            state.stickers.forEach {
                add(it.timelineStartMs)
                add(it.timelineEndMs)
            }
            state.audioClips.forEach {
                add(it.timelineStartMs)
                add(it.timelineEndMs)
            }
            state.textOverlays.forEach {
                add(it.timelineStartMs)
                add(it.timelineEndMs)
            }
        }
        val closest = targets.minByOrNull { abs(it - rawMs) } ?: return rawMs.coerceAtLeast(0L)
        return if (abs(closest - rawMs) <= snapThresholdMs) closest else rawMs.coerceAtLeast(0L)
    }

    fun addAssetToTimeline(
        state: TimelineState,
        asset: MediaAsset,
        atMs: Long? = null,
        asOverlay: Boolean = false
    ): TimelineState {
        return when {
            asset.mediaType == MediaType.AUDIO -> {
                val clip = AudioClip(
                    uriString = asset.uriString,
                    name = asset.displayName,
                    category = AudioTrackCategory.MUSIC,
                    sourceDurationMs = asset.durationMs.coerceAtLeast(1000L),
                    trimStartMs = 0L,
                    trimEndMs = asset.durationMs.coerceAtLeast(1000L),
                    timelineStartMs = (atMs ?: 0L).coerceAtLeast(0L)
                )
                state.copy(audioClips = state.audioClips + clip)
            }

            asOverlay && asset.mediaType == MediaType.IMAGE -> {
                val overlay = OverlayClip(
                    uriString = asset.uriString,
                    name = asset.displayName,
                    isVideo = false,
                    sourceDurationMs = 5000L,
                    trimStartMs = 0L,
                    trimEndMs = 5000L,
                    timelineStartMs = (atMs ?: 0L).coerceAtLeast(0L)
                )
                state.copy(imageOverlays = state.imageOverlays + overlay)
            }

            asOverlay && asset.mediaType == MediaType.VIDEO -> {
                val dur = asset.durationMs.coerceAtLeast(1000L)
                val overlay = OverlayClip(
                    uriString = asset.uriString,
                    name = asset.displayName,
                    isVideo = true,
                    sourceDurationMs = dur,
                    trimStartMs = 0L,
                    trimEndMs = dur,
                    timelineStartMs = (atMs ?: 0L).coerceAtLeast(0L)
                )
                state.copy(videoOverlays = state.videoOverlays + overlay)
            }

            else -> {
                val isImage = asset.mediaType == MediaType.IMAGE
                val dur = if (isImage) 4000L else asset.durationMs.coerceAtLeast(1000L)
                val newClip = VideoClip(
                    uriString = asset.uriString,
                    name = asset.displayName,
                    isImage = isImage,
                    sourceDurationMs = dur,
                    trimStartMs = 0L,
                    trimEndMs = dur,
                    width = asset.width.takeIf { it > 0 } ?: 1080,
                    height = asset.height.takeIf { it > 0 } ?: 1920
                )
                state.copy(mainClips = reflowMainTrack(state.mainClips + newClip))
            }
        }
    }

    fun removeMainClip(state: TimelineState, clipIds: Set<String>): TimelineState {
        val remaining = state.mainClips.filterNot { it.id in clipIds }
        return state.copy(mainClips = reflowMainTrack(remaining))
    }

    fun reorderMainClip(state: TimelineState, clipId: String, toIndex: Int): TimelineState {
        val currentIdx = state.mainClips.indexOfFirst { it.id == clipId }
        if (currentIdx == -1 || toIndex !in state.mainClips.indices) return state
        val mutable = state.mainClips.toMutableList()
        val item = mutable.removeAt(currentIdx)
        mutable.add(toIndex, item)
        return state.copy(mainClips = reflowMainTrack(mutable))
    }

    fun trimMainClip(
        state: TimelineState,
        clipId: String,
        newTrimStartMs: Long,
        newTrimEndMs: Long
    ): TimelineState {
        val updated = state.mainClips.map { clip ->
            if (clip.id != clipId) {
                clip
            } else if (clip.isImage || clip.isFreezeFrame) {
                val clampedDur = (newTrimEndMs - newTrimStartMs).coerceIn(300L, 60_000L)
                clip.copy(
                    sourceDurationMs = clampedDur,
                    trimStartMs = 0L,
                    trimEndMs = clampedDur
                )
            } else {
                val safeStart = newTrimStartMs.coerceIn(0L, clip.sourceDurationMs - 200L)
                val safeEnd = newTrimEndMs.coerceIn(safeStart + 200L, clip.sourceDurationMs)
                clip.copy(trimStartMs = safeStart, trimEndMs = safeEnd)
            }
        }
        return state.copy(mainClips = reflowMainTrack(updated))
    }

    fun splitMainClipAtPlayhead(state: TimelineState, playheadMs: Long): TimelineState {
        val targetIndex = state.mainClips.indexOfFirst { clip ->
            playheadMs > clip.timelineStartMs + 120L && playheadMs < clip.timelineEndMs - 120L
        }
        if (targetIndex == -1) return state

        val clip = state.mainClips[targetIndex]
        val offsetTimelineMs = playheadMs - clip.timelineStartMs
        val offsetSourceMs = if (clip.isImage || clip.isFreezeFrame) {
            offsetTimelineMs
        } else {
            (offsetTimelineMs * clip.speed).toLong()
        }
        val splitSourceMs = (clip.trimStartMs + offsetSourceMs)
            .coerceIn(clip.trimStartMs + 100L, clip.trimEndMs - 100L)

        val firstHalf = clip.copy(
            trimEndMs = splitSourceMs,
            transitionOut = TransitionSpec()
        )
        val secondHalf = clip.copy(
            id = UUID.randomUUID().toString(),
            trimStartMs = splitSourceMs
        )

        val nextClips = state.mainClips.toMutableList().apply {
            removeAt(targetIndex)
            add(targetIndex, firstHalf)
            add(targetIndex + 1, secondHalf)
        }
        return state.copy(mainClips = reflowMainTrack(nextClips))
    }

    fun duplicateMainClip(state: TimelineState, clipId: String): TimelineState {
        val idx = state.mainClips.indexOfFirst { it.id == clipId }
        if (idx == -1) return state
        val copy = state.mainClips[idx].copy(id = UUID.randomUUID().toString())
        val next = state.mainClips.toMutableList().apply { add(idx + 1, copy) }
        return state.copy(mainClips = reflowMainTrack(next))
    }

    fun insertFreezeFrameAtPlayhead(state: TimelineState, playheadMs: Long, durationMs: Long = 2000L): TimelineState {
        val targetIndex = state.mainClips.indexOfFirst { clip ->
            playheadMs >= clip.timelineStartMs && playheadMs <= clip.timelineEndMs
        }
        if (targetIndex == -1) return state
        val clip = state.mainClips[targetIndex]
        val offsetSourceMs = ((playheadMs - clip.timelineStartMs) * clip.speed).toLong()
        val freezeSourcePointMs = (clip.trimStartMs + offsetSourceMs).coerceIn(clip.trimStartMs, clip.trimEndMs)

        val freezeClip = clip.copy(
            id = UUID.randomUUID().toString(),
            name = "${clip.name} (Freeze)",
            isFreezeFrame = true,
            freezeFrameAtMs = freezeSourcePointMs,
            sourceDurationMs = durationMs,
            trimStartMs = 0L,
            trimEndMs = durationMs,
            speed = 1.0f,
            volume = 0f,
            isMuted = true,
            transitionOut = TransitionSpec()
        )
        val next = state.mainClips.toMutableList()
        if (playheadMs > clip.timelineStartMs + 150L && playheadMs < clip.timelineEndMs - 150L) {
            val splitState = splitMainClipAtPlayhead(state, playheadMs)
            val splitList = splitState.mainClips.toMutableList()
            splitList.add(targetIndex + 1, freezeClip)
            return splitState.copy(mainClips = reflowMainTrack(splitList))
        } else {
            next.add(targetIndex + 1, freezeClip)
            return state.copy(mainClips = reflowMainTrack(next))
        }
    }

    fun updateMainClip(
        state: TimelineState,
        clipId: String,
        transform: (VideoClip) -> VideoClip
    ): TimelineState {
        val next = state.mainClips.map { if (it.id == clipId) transform(it) else it }
        return state.copy(mainClips = reflowMainTrack(next))
    }

    fun moveOverlayClip(
        state: TimelineState,
        overlayId: String,
        isVideoOverlay: Boolean,
        newStartMs: Long
    ): TimelineState {
        val safeStart = newStartMs.coerceAtLeast(0L)
        return if (isVideoOverlay) {
            state.copy(videoOverlays = state.videoOverlays.map {
                if (it.id == overlayId) it.copy(timelineStartMs = safeStart) else it
            })
        } else {
            state.copy(imageOverlays = state.imageOverlays.map {
                if (it.id == overlayId) it.copy(timelineStartMs = safeStart) else it
            })
        }
    }

    fun moveAudioClip(state: TimelineState, clipId: String, newStartMs: Long): TimelineState {
        val safeStart = newStartMs.coerceAtLeast(0L)
        return state.copy(audioClips = state.audioClips.map {
            if (it.id == clipId) it.copy(timelineStartMs = safeStart) else it
        })
    }

    fun splitAudioClipAtPlayhead(state: TimelineState, clipId: String, playheadMs: Long): TimelineState {
        val idx = state.audioClips.indexOfFirst { it.id == clipId }
        if (idx == -1) return state
        val clip = state.audioClips[idx]
        if (playheadMs <= clip.timelineStartMs + 100L || playheadMs >= clip.timelineEndMs - 100L) {
            return state
        }
        val offsetSource = ((playheadMs - clip.timelineStartMs) * clip.speed).toLong()
        val splitPoint = (clip.trimStartMs + offsetSource).coerceIn(clip.trimStartMs + 50L, clip.trimEndMs - 50L)

        val first = clip.copy(trimEndMs = splitPoint)
        val second = clip.copy(
            id = UUID.randomUUID().toString(),
            trimStartMs = splitPoint,
            timelineStartMs = playheadMs
        )
        val next = state.audioClips.toMutableList().apply {
            removeAt(idx)
            add(idx, first)
            add(idx + 1, second)
        }
        return state.copy(audioClips = next)
    }

    fun trimAudioClip(
        state: TimelineState,
        clipId: String,
        newTrimStartMs: Long,
        newTrimEndMs: Long
    ): TimelineState {
        return state.copy(audioClips = state.audioClips.map { clip ->
            if (clip.id != clipId) clip
            else {
                val s = newTrimStartMs.coerceIn(0L, clip.sourceDurationMs - 150L)
                val e = newTrimEndMs.coerceIn(s + 150L, clip.sourceDurationMs)
                clip.copy(trimStartMs = s, trimEndMs = e)
            }
        })
    }

    fun addSticker(state: TimelineState, item: StickerOverlayItem): TimelineState {
        return state.copy(stickers = state.stickers + item)
    }

    fun updateSticker(state: TimelineState, item: StickerOverlayItem): TimelineState {
        return state.copy(stickers = state.stickers.map { if (it.id == item.id) item else it })
    }

    fun removeSticker(state: TimelineState, stickerId: String): TimelineState {
        return state.copy(stickers = state.stickers.filterNot { it.id == stickerId })
    }

    fun upsertMotionTrack(state: TimelineState, track: MotionTrackPath): TimelineState {
        val without = state.motionTracks.filterNot { it.id == track.id }
        return state.copy(motionTracks = without + track)
    }

    fun removeMotionTrack(state: TimelineState, trackId: String): TimelineState {
        return state.copy(
            motionTracks = state.motionTracks.filterNot { it.id == trackId },
            textOverlays = state.textOverlays.map {
                if (it.attachedMotionTrackId == trackId) it.copy(attachedMotionTrackId = null) else it
            },
            stickers = state.stickers.map {
                if (it.attachedMotionTrackId == trackId) it.copy(attachedMotionTrackId = null) else it
            },
            videoOverlays = state.videoOverlays.map {
                if (it.attachedMotionTrackId == trackId) it.copy(attachedMotionTrackId = null) else it
            },
            imageOverlays = state.imageOverlays.map {
                if (it.attachedMotionTrackId == trackId) it.copy(attachedMotionTrackId = null) else it
            }
        )
    }
}

class LambdaEditCommand(
    override val description: String,
    private val reducer: (TimelineState) -> TimelineState
) : EditCommand {
    override fun apply(state: TimelineState): TimelineState = reducer(state)
}
