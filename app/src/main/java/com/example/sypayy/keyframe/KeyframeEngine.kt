package com.example.sypayy.keyframe

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.example.sypayy.domain.KeyframeInterpolation
import com.example.sypayy.domain.KeyframePoint
import com.example.sypayy.domain.KeyframeProperty
import com.example.sypayy.domain.KeyframeTrack
import com.example.sypayy.domain.MotionTrackPath
import com.example.sypayy.domain.MotionTrackPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.abs
import kotlin.math.pow

object KeyframeEvaluator {

    fun evaluate(
        tracks: List<KeyframeTrack>,
        property: KeyframeProperty,
        clipLocalMs: Long,
        defaultValue: Float
    ): Float {
        val track = tracks.firstOrNull { it.property == property } ?: return defaultValue
        val points = track.keyframes.sortedBy { it.timeMs }
        if (points.isEmpty()) return defaultValue
        if (clipLocalMs <= points.first().timeMs) return points.first().value
        if (clipLocalMs >= points.last().timeMs) return points.last().value

        val rightIndex = points.indexOfFirst { it.timeMs >= clipLocalMs }
        if (rightIndex <= 0) return points.first().value
        val left = points[rightIndex - 1]
        val right = points[rightIndex]
        val span = (right.timeMs - left.timeMs).coerceAtLeast(1L)
        val rawT = ((clipLocalMs - left.timeMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        val easedT = applyInterpolation(rawT, left.interpolation)
        return left.value + (right.value - left.value) * easedT
    }

    fun applyInterpolation(t: Float, mode: KeyframeInterpolation): Float {
        val x = t.coerceIn(0f, 1f)
        return when (mode) {
            KeyframeInterpolation.LINEAR -> x
            KeyframeInterpolation.EASE_IN -> x * x * x
            KeyframeInterpolation.EASE_OUT -> 1f - (1f - x).pow(3)
            KeyframeInterpolation.EASE_IN_OUT -> {
                if (x < 0.5f) 4f * x * x * x
                else 1f - (-2f * x + 2f).pow(3) / 2f
            }
        }
    }

    fun upsertKeyframe(
        tracks: List<KeyframeTrack>,
        property: KeyframeProperty,
        timeMs: Long,
        value: Float,
        interpolation: KeyframeInterpolation = KeyframeInterpolation.LINEAR
    ): List<KeyframeTrack> {
        val safeTime = timeMs.coerceAtLeast(0L)
        val clampedVal = value.coerceIn(property.minVal, property.maxVal)
        val existingTrack = tracks.firstOrNull { it.property == property }
        val updatedPoints = if (existingTrack == null) {
            listOf(KeyframePoint(timeMs = safeTime, value = clampedVal, interpolation = interpolation))
        } else {
            val nearIdx = existingTrack.keyframes.indexOfFirst { abs(it.timeMs - safeTime) <= 45L }
            val mutable = existingTrack.keyframes.toMutableList()
            if (nearIdx >= 0) {
                val old = mutable[nearIdx]
                mutable[nearIdx] = old.copy(
                    timeMs = safeTime,
                    value = clampedVal,
                    interpolation = interpolation
                )
            } else {
                mutable.add(
                    KeyframePoint(
                        timeMs = safeTime,
                        value = clampedVal,
                        interpolation = interpolation
                    )
                )
            }
            mutable.sortedBy { it.timeMs }
        }
        val otherTracks = tracks.filterNot { it.property == property }
        return otherTracks + KeyframeTrack(property = property, keyframes = updatedPoints)
    }

    fun deleteKeyframe(
        tracks: List<KeyframeTrack>,
        property: KeyframeProperty,
        keyframeId: String
    ): List<KeyframeTrack> {
        return tracks.mapNotNull { track ->
            if (track.property != property) {
                track
            } else {
                val remaining = track.keyframes.filterNot { it.id == keyframeId }
                if (remaining.isEmpty()) null else track.copy(keyframes = remaining)
            }
        }
    }

    fun moveKeyframe(
        tracks: List<KeyframeTrack>,
        property: KeyframeProperty,
        keyframeId: String,
        newTimeMs: Long,
        newValue: Float? = null
    ): List<KeyframeTrack> {
        val safeTime = newTimeMs.coerceAtLeast(0L)
        return tracks.map { track ->
            if (track.property != property) track
            else track.copy(
                keyframes = track.keyframes.map { pt ->
                    if (pt.id == keyframeId) {
                        pt.copy(
                            timeMs = safeTime,
                            value = (newValue ?: pt.value).coerceIn(property.minVal, property.maxVal)
                        )
                    } else pt
                }.sortedBy { it.timeMs }
            )
        }
    }

    fun updateKeyframeInterpolation(
        tracks: List<KeyframeTrack>,
        property: KeyframeProperty,
        keyframeId: String,
        interpolation: KeyframeInterpolation
    ): List<KeyframeTrack> {
        return tracks.map { track ->
            if (track.property != property) track
            else track.copy(
                keyframes = track.keyframes.map { pt ->
                    if (pt.id == keyframeId) pt.copy(interpolation = interpolation) else pt
                }
            )
        }
    }

    fun pasteKeyframeTrack(
        targetTracks: List<KeyframeTrack>,
        copied: KeyframeTrack,
        timeOffsetMs: Long = 0L
    ): List<KeyframeTrack> {
        val shifted = copied.keyframes.map {
            it.copy(
                id = UUID.randomUUID().toString(),
                timeMs = (it.timeMs + timeOffsetMs).coerceAtLeast(0L)
            )
        }.sortedBy { it.timeMs }
        val without = targetTracks.filterNot { it.property == copied.property }
        return if (shifted.isEmpty()) without else without + KeyframeTrack(copied.property, shifted)
    }
}

object MotionTrackerEngine {

    fun evaluatePosition(path: MotionTrackPath?, timelineMs: Long): Pair<Float, Float>? {
        if (path == null || path.points.isEmpty()) return null
        val sorted = path.points.sortedBy { it.timeMs }
        if (timelineMs <= sorted.first().timeMs) return sorted.first().normX to sorted.first().normY
        if (timelineMs >= sorted.last().timeMs) return sorted.last().normX to sorted.last().normY

        val rightIdx = sorted.indexOfFirst { it.timeMs >= timelineMs }
        if (rightIdx <= 0) return sorted.first().normX to sorted.first().normY
        val left = sorted[rightIdx - 1]
        val right = sorted[rightIdx]
        val span = (right.timeMs - left.timeMs).coerceAtLeast(1L)
        val t = ((timelineMs - left.timeMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        val x = left.normX + (right.normX - left.normX) * t
        val y = left.normY + (right.normY - left.normY) * t
        return x.coerceIn(0.05f, 0.95f) to y.coerceIn(0.05f, 0.95f)
    }

    /**
     * Real patch-matching object tracker using MediaMetadataRetriever low-resolution sampled frames
     * (160x90) and Sum of Absolute Differences (SAD) luminance template matching across frames.
     * Supports falling back gracefully for single images or unreadable sources.
     */
    suspend fun trackObjectAcrossFrames(
        context: Context,
        uriString: String,
        isImage: Boolean,
        clipId: String,
        clipTimelineStartMs: Long,
        sourceTrimStartMs: Long,
        sourceTrimEndMs: Long,
        seedNormX: Float,
        seedNormY: Float,
        boxFraction: Float = 0.16f,
        stepMs: Long = 250L
    ): MotionTrackPath = withContext(Dispatchers.IO) {
        val clampedSeedX = seedNormX.coerceIn(0.1f, 0.9f)
        val clampedSeedY = seedNormY.coerceIn(0.1f, 0.9f)
        if (isImage) {
            return@withContext MotionTrackPath(
                clipId = clipId,
                targetLabel = "Tracked Target",
                points = listOf(
                    MotionTrackPoint(
                        timeMs = clipTimelineStartMs,
                        normX = clampedSeedX,
                        normY = clampedSeedY,
                        boxWidth = boxFraction,
                        boxHeight = boxFraction
                    )
                )
            )
        }

        val retriever = MediaMetadataRetriever()
        val points = mutableListOf<MotionTrackPoint>()
        try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file" && uri.path != null) {
                retriever.setDataSource(uri.path)
            } else {
                retriever.setDataSource(context, uri)
            }

            val sampleW = 160
            val sampleH = 90
            val patchW = (sampleW * boxFraction).toInt().coerceIn(10, 36)
            val patchH = (sampleH * boxFraction).toInt().coerceIn(8, 28)

            var curCenterX = (clampedSeedX * sampleW).toInt()
            var curCenterY = (clampedSeedY * sampleH).toInt()
            var refPatch: IntArray? = null

            val totalSamples = (((sourceTrimEndMs - sourceTrimStartMs) / stepMs) + 1L).toInt().coerceIn(1, 80)
            val actualStep = ((sourceTrimEndMs - sourceTrimStartMs) / totalSamples.coerceAtLeast(1)).coerceAtLeast(120L)

            var srcTime = sourceTrimStartMs
            var index = 0
            while (srcTime <= sourceTrimEndMs && index < 80) {
                val frameBmp = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        srcTime * 1000L,
                        MediaMetadataRetriever.OPTION_CLOSEST,
                        sampleW,
                        sampleH
                    )
                } else {
                    retriever.getFrameAtTime(srcTime * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)?.let {
                        val s = Bitmap.createScaledBitmap(it, sampleW, sampleH, false)
                        if (s != it) it.recycle()
                        s
                    }
                }

                if (frameBmp != null) {
                    val luma = bitmapToLuma(frameBmp)
                    val w = frameBmp.width
                    val h = frameBmp.height
                    frameBmp.recycle()

                    if (refPatch == null) {
                        refPatch = extractPatch(luma, w, h, curCenterX, curCenterY, patchW, patchH)
                    } else {
                        val best = findBestPatchMatch(
                            luma = luma,
                            w = w,
                            h = h,
                            refPatch = refPatch,
                            patchW = patchW,
                            patchH = patchH,
                            prevCx = curCenterX,
                            prevCy = curCenterY,
                            searchRadius = 18
                        )
                        curCenterX = best.first
                        curCenterY = best.second
                        refPatch = extractPatch(luma, w, h, curCenterX, curCenterY, patchW, patchH)
                    }

                    val timelineMs = clipTimelineStartMs + (srcTime - sourceTrimStartMs)
                    points.add(
                        MotionTrackPoint(
                            timeMs = timelineMs,
                            normX = (curCenterX.toFloat() / w.toFloat()).coerceIn(0.05f, 0.95f),
                            normY = (curCenterY.toFloat() / h.toFloat()).coerceIn(0.05f, 0.95f),
                            boxWidth = boxFraction,
                            boxHeight = boxFraction
                        )
                    )
                }
                srcTime += actualStep
                index++
            }
        } catch (_: Exception) {
        } finally {
            runCatching { retriever.release() }
        }

        if (points.isEmpty()) {
            points.add(
                MotionTrackPoint(
                    timeMs = clipTimelineStartMs,
                    normX = clampedSeedX,
                    normY = clampedSeedY,
                    boxWidth = boxFraction,
                    boxHeight = boxFraction
                )
            )
        }
        MotionTrackPath(
            clipId = clipId,
            targetLabel = "Tracked Target",
            points = points.sortedBy { it.timeMs }
        )
    }

    private fun bitmapToLuma(bmp: Bitmap): IntArray {
        val w = bmp.width
        val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        return IntArray(px.size) { i ->
            val c = px[i]
            (Color.red(c) * 30 + Color.green(c) * 59 + Color.blue(c) * 11) / 100
        }
    }

    private fun extractPatch(luma: IntArray, w: Int, h: Int, cx: Int, cy: Int, pw: Int, ph: Int): IntArray {
        val out = IntArray(pw * ph)
        val halfW = pw / 2
        val halfH = ph / 2
        for (py in 0 until ph) {
            val y = (cy - halfH + py).coerceIn(0, h - 1)
            for (px in 0 until pw) {
                val x = (cx - halfW + px).coerceIn(0, w - 1)
                out[py * pw + px] = luma[y * w + x]
            }
        }
        return out
    }

    private fun findBestPatchMatch(
        luma: IntArray,
        w: Int,
        h: Int,
        refPatch: IntArray,
        patchW: Int,
        patchH: Int,
        prevCx: Int,
        prevCy: Int,
        searchRadius: Int
    ): Pair<Int, Int> {
        var bestX = prevCx
        var bestY = prevCy
        var bestSad = Long.MAX_VALUE
        val halfW = patchW / 2
        val halfH = patchH / 2
        val minCx = halfW.coerceAtLeast(1)
        val maxCx = (w - halfW - 1).coerceAtLeast(minCx)
        val minCy = halfH.coerceAtLeast(1)
        val maxCy = (h - halfH - 1).coerceAtLeast(minCy)

        for (cy in (prevCy - searchRadius).coerceIn(minCy, maxCy)..(prevCy + searchRadius).coerceIn(minCy, maxCy) step 2) {
            for (cx in (prevCx - searchRadius).coerceIn(minCx, maxCx)..(prevCx + searchRadius).coerceIn(minCx, maxCx) step 2) {
                var sad = 0L
                for (py in 0 until patchH step 2) {
                    val y = cy - halfH + py
                    val rowOffset = y * w
                    val patchRow = py * patchW
                    for (px in 0 until patchW step 2) {
                        val x = cx - halfW + px
                        sad += abs(luma[rowOffset + x] - refPatch[patchRow + px])
                    }
                }
                if (sad < bestSad) {
                    bestSad = sad
                    bestX = cx
                    bestY = cy
                }
            }
        }
        return bestX to bestY
    }
}
