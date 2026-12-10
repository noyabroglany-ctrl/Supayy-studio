package com.example.sypayy.director

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import com.example.sypayy.ai.AiProviderRegistry
import com.example.sypayy.ai.AiProviderType
import com.example.sypayy.ai.FirebaseGeminiVisionAnalysisProvider
import com.example.sypayy.domain.ClipAnalysisReport
import com.example.sypayy.domain.DetectedScene
import com.example.sypayy.domain.MediaAsset
import com.example.sypayy.domain.MediaType
import com.example.sypayy.domain.TimeRangeMs
import com.example.sypayy.domain.TimelineState
import com.example.sypayy.domain.VideoOrientation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure-pixel frame metrics computed from sampled frames.
 * Exposed for fast unit testing as well as on-device MediaMetadataRetriever analysis.
 */
data class FrameVisualMetrics(
    val averageLuma: Float,
    val contrastStdDev: Float,
    val isBlackFrame: Boolean,
    val centerBrightness: Float,
    val edgeBrightness: Float,
    val signature16x16: FloatArray
) {
    fun compositionNote(): String = when {
        isBlackFrame -> "Near-black / fade frame"
        averageLuma < 0.22f -> "Low-key dark exposure"
        averageLuma > 0.82f -> "High-key bright exposure"
        centerBrightness > edgeBrightness + 0.08f -> "Center-weighted subject lighting"
        contrastStdDev < 0.08f -> "Flat / low-contrast lighting"
        else -> "Balanced exposure & contrast"
    }
}

class SmartVideoAnalyzer(
    private val context: Context,
    private val visionProvider: FirebaseGeminiVisionAnalysisProvider = FirebaseGeminiVisionAnalysisProvider(),
    private val providerRegistry: AiProviderRegistry? = null
) {

    suspend fun analyzeClips(assets: List<MediaAsset>): List<ClipAnalysisReport> = withContext(Dispatchers.IO) {
        val t0 = System.currentTimeMillis()
        val reports = assets.filter { it.mediaType != MediaType.AUDIO }.map { asset ->
            analyzeSingleClip(asset)
        }
        providerRegistry?.recordCall(
            type = AiProviderType.LOCAL_MEDIA_ANALYZER,
            latencyMs = (System.currentTimeMillis() - t0).coerceAtLeast(1L),
            success = true
        )
        reports
    }

    suspend fun analyzeSingleClip(asset: MediaAsset): ClipAnalysisReport = withContext(Dispatchers.IO) {
        val uri = Uri.parse(asset.uriString)
        val orientation = classifyOrientation(asset.width, asset.height)

        if (asset.mediaType == MediaType.IMAGE) {
            val scene = DetectedScene(
                clipUriString = asset.uriString,
                clipName = asset.displayName,
                sceneIndex = 0,
                startMs = 0L,
                endMs = asset.durationMs.coerceAtLeast(2500L),
                averageLuma = 0.52f,
                contrastScore = 0.45f,
                compositionNote = "Still image (${asset.width}x${asset.height})"
            )
            return@withContext ClipAnalysisReport(
                uriString = asset.uriString,
                displayName = asset.displayName,
                durationMs = asset.durationMs.coerceAtLeast(2500L),
                width = asset.width,
                height = asset.height,
                frameRate = 30,
                orientation = orientation,
                hasAudio = false,
                averageRmsVolume = 0f,
                peakVolume = 0f,
                detectedScenes = listOf(scene),
                compositionSummary = "Still image frame (${orientation.label})"
            )
        }

        val durationMs = asset.durationMs.coerceAtLeast(1000L)
        val sampleCount = ((durationMs / 1500L).toInt()).coerceIn(3, 10)
        val stepMs = (durationMs / sampleCount).coerceAtLeast(250L)
        val sampledMetrics = mutableListOf<Pair<Long, FrameVisualMetrics>>()

        val retriever = MediaMetadataRetriever()
        try {
            if (uri.scheme == "file" && uri.path != null) {
                retriever.setDataSource(uri.path)
            } else {
                retriever.setDataSource(context, uri)
            }
            for (i in 0 until sampleCount) {
                val timeMs = (i * stepMs + stepMs / 3L).coerceIn(0L, (durationMs - 100L).coerceAtLeast(0L))
                val bmp = extractSmallFrame(retriever, timeMs * 1000L)
                if (bmp != null) {
                    val metrics = computeBitmapMetrics(bmp)
                    sampledMetrics.add(timeMs to metrics)
                    bmp.recycle()
                }
            }
        } catch (_: Exception) {
        } finally {
            runCatching { retriever.release() }
        }

        val audioStats = if (asset.hasAudio) analyzeAudioLevels(uri, durationMs) else AudioStats(0f, 0f, emptyList())
        val blackFrames = sampledMetrics.filter { it.second.isBlackFrame }.map { it.first }
        val scenes = segmentScenesFromMetrics(
            clipUri = asset.uriString,
            clipName = asset.displayName,
            durationMs = durationMs,
            samples = sampledMetrics,
            silentRanges = audioStats.silentSegmentsMs,
            hasAudio = asset.hasAudio
        )

        val avgLuma = if (sampledMetrics.isEmpty()) 0.5f else sampledMetrics.map { it.second.averageLuma }.average().toFloat()
        val avgContrast = if (sampledMetrics.isEmpty()) 0.4f else sampledMetrics.map { it.second.contrastStdDev }.average().toFloat()
        val compSummary = buildString {
            append("${orientation.label} • ")
            append(sampledMetrics.firstOrNull()?.second?.compositionNote() ?: "Measured metadata")
            append(" (Luma ${(avgLuma * 100).toInt()}%, Contrast ${(avgContrast * 100).toInt()}%)")
        }

        ClipAnalysisReport(
            uriString = asset.uriString,
            displayName = asset.displayName,
            durationMs = durationMs,
            width = asset.width,
            height = asset.height,
            frameRate = asset.frameRate.coerceAtLeast(15),
            orientation = orientation,
            hasAudio = asset.hasAudio,
            averageRmsVolume = audioStats.averageRms,
            peakVolume = audioStats.peakVolume,
            silentSegmentsMs = audioStats.silentSegmentsMs,
            blackFrameTimestampsMs = blackFrames,
            detectedScenes = scenes,
            compositionSummary = compSummary,
            optionalVisionSummary = null
        )
    }

    /**
     * Explicit opt-in cloud vision summary. Never called automatically.
     */
    suspend fun requestOptionalVisionSummary(
        report: ClipAnalysisReport,
        timeline: TimelineState
    ): Result<String> = withContext(Dispatchers.IO) {
        val frames = extractSampleBitmaps(Uri.parse(report.uriString), report.durationMs, count = 3)
        if (frames.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Could not extract frames from ${report.displayName}."))
        }
        val t0 = System.currentTimeMillis()
        val res = visionProvider.summarizeFramesIfOptedIn(report, timeline, frames)
        frames.forEach { if (!it.isRecycled) it.recycle() }
        providerRegistry?.recordCall(
            type = AiProviderType.GEMINI_TEXT,
            latencyMs = System.currentTimeMillis() - t0,
            success = res.isSuccess,
            errorMessage = res.exceptionOrNull()?.localizedMessage
        )
        res
    }

    private fun extractSampleBitmaps(uri: Uri, durationMs: Long, count: Int): List<Bitmap> {
        val out = mutableListOf<Bitmap>()
        val retriever = MediaMetadataRetriever()
        try {
            if (uri.scheme == "file" && uri.path != null) {
                retriever.setDataSource(uri.path)
            } else {
                retriever.setDataSource(context, uri)
            }
            for (i in 0 until count) {
                val tUs = (((i + 0.5f) / count) * durationMs).toLong().coerceAtLeast(0L) * 1000L
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(tUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 320, 180)
                } else {
                    retriever.getFrameAtTime(tUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let {
                        val s = Bitmap.createScaledBitmap(it, 320, 180, true)
                        if (s != it) it.recycle()
                        s
                    }
                }
                if (bmp != null) out.add(bmp)
            }
        } catch (_: Exception) {
        } finally {
            runCatching { retriever.release() }
        }
        return out
    }

    private fun extractSmallFrame(retriever: MediaMetadataRetriever, timeUs: Long): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 64, 64)
            } else {
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { raw ->
                    val scaled = Bitmap.createScaledBitmap(raw, 64, 64, true)
                    if (scaled != raw) raw.recycle()
                    scaled
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private data class AudioStats(
        val averageRms: Float,
        val peakVolume: Float,
        val silentSegmentsMs: List<TimeRangeMs>
    )

    private fun analyzeAudioLevels(uri: Uri, durationMs: Long): AudioStats {
        val buckets = 16
        val peaks = FloatArray(buckets)
        var rmsAccum = 0.0
        var count = 0
        val extractor = MediaExtractor()
        try {
            if (uri.scheme == "file" && uri.path != null) {
                extractor.setDataSource(uri.path!!)
            } else {
                extractor.setDataSource(context, uri, null)
            }
            var audioIdx = -1
            for (i in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioIdx = i
                    break
                }
            }
            if (audioIdx >= 0) {
                extractor.selectTrack(audioIdx)
                val buf = ByteBuffer.allocate(8192)
                var readCount = 0
                while (readCount < 320) {
                    val size = extractor.readSampleData(buf, 0)
                    if (size < 0) break
                    val sampleMs = (extractor.sampleTime / 1000L).coerceAtLeast(0L)
                    val bIdx = ((sampleMs.toFloat() / durationMs.toFloat()) * buckets).toInt().coerceIn(0, buckets - 1)
                    var localPeak = 0f
                    var sqSum = 0.0
                    var items = 0
                    for (j in 0 until minOf(size, 512) step 2) {
                        val norm = abs(buf.get(j).toInt()) / 128f
                        if (norm > localPeak) localPeak = norm
                        sqSum += norm * norm
                        items++
                    }
                    if (items > 0) {
                        rmsAccum += sqrt(sqSum / items)
                        count++
                    }
                    peaks[bIdx] = maxOf(peaks[bIdx], localPeak)
                    extractor.advance()
                    readCount++
                }
            }
        } catch (_: Exception) {
        } finally {
            runCatching { extractor.release() }
        }

        val bucketMs = (durationMs / buckets).coerceAtLeast(250L)
        val silentRanges = mutableListOf<TimeRangeMs>()
        var openStart: Long? = null
        for (i in 0 until buckets) {
            val isSilent = peaks[i] < 0.05f
            val bStart = i * bucketMs
            val bEnd = ((i + 1) * bucketMs).coerceAtMost(durationMs)
            if (isSilent && openStart == null) {
                openStart = bStart
            } else if (!isSilent && openStart != null) {
                if (bStart - openStart >= 700L) silentRanges.add(TimeRangeMs(openStart, bStart))
                openStart = null
            }
        }
        if (openStart != null && durationMs - openStart >= 700L) {
            silentRanges.add(TimeRangeMs(openStart, durationMs))
        }
        val avgRms = if (count == 0) 0.25f else (rmsAccum / count).toFloat().coerceIn(0f, 1f)
        val maxPeak = peaks.maxOrNull()?.coerceIn(0f, 1f) ?: 0f
        return AudioStats(avgRms, maxPeak, silentRanges)
    }

    companion object {
        fun classifyOrientation(width: Int, height: Int): VideoOrientation = when {
            width <= 0 || height <= 0 -> VideoOrientation.PORTRAIT
            height > width * 1.08f -> VideoOrientation.PORTRAIT
            width > height * 1.08f -> VideoOrientation.LANDSCAPE
            else -> VideoOrientation.SQUARE
        }

        fun computeBitmapMetrics(bmp: Bitmap): FrameVisualMetrics {
            val gridW = 16
            val gridH = 16
            val scaled = if (bmp.width == gridW && bmp.height == gridH) bmp
            else Bitmap.createScaledBitmap(bmp, gridW, gridH, true)

            val pixels = IntArray(gridW * gridH)
            scaled.getPixels(pixels, 0, gridW, 0, 0, gridW, gridH)
            if (scaled != bmp) scaled.recycle()

            val lumas = FloatArray(pixels.size)
            var sum = 0.0
            var centerSum = 0.0
            var centerCount = 0
            var edgeSum = 0.0
            var edgeCount = 0

            for (y in 0 until gridH) {
                for (x in 0 until gridW) {
                    val c = pixels[y * gridW + x]
                    val r = ((c shr 16) and 0xFF) / 255f
                    val g = ((c shr 8) and 0xFF) / 255f
                    val b = (c and 0xFF) / 255f
                    val yVal = 0.299f * r + 0.587f * g + 0.114f * b
                    lumas[y * gridW + x] = yVal
                    sum += yVal
                    if (x in 5..10 && y in 5..10) {
                        centerSum += yVal
                        centerCount++
                    } else {
                        edgeSum += yVal
                        edgeCount++
                    }
                }
            }
            val mean = (sum / lumas.size).toFloat()
            var varSum = 0.0
            for (v in lumas) {
                val d = v - mean
                varSum += d * d
            }
            val stdDev = sqrt(varSum / lumas.size).toFloat()
            return FrameVisualMetrics(
                averageLuma = mean.coerceIn(0f, 1f),
                contrastStdDev = stdDev.coerceIn(0f, 1f),
                isBlackFrame = mean < 0.06f && stdDev < 0.04f,
                centerBrightness = if (centerCount > 0) (centerSum / centerCount).toFloat() else mean,
                edgeBrightness = if (edgeCount > 0) (edgeSum / edgeCount).toFloat() else mean,
                signature16x16 = lumas
            )
        }

        fun frameDelta(a: FrameVisualMetrics, b: FrameVisualMetrics): Float {
            if (a.signature16x16.size != b.signature16x16.size || a.signature16x16.isEmpty()) return 0f
            var diff = 0.0
            for (i in a.signature16x16.indices) {
                diff += abs(a.signature16x16[i] - b.signature16x16[i])
            }
            return (diff / a.signature16x16.size).toFloat()
        }

        fun segmentScenesFromMetrics(
            clipUri: String,
            clipName: String,
            durationMs: Long,
            samples: List<Pair<Long, FrameVisualMetrics>>,
            silentRanges: List<TimeRangeMs> = emptyList(),
            hasAudio: Boolean = true,
            sceneCutThreshold: Float = 0.14f
        ): List<DetectedScene> {
            if (samples.isEmpty()) {
                return listOf(
                    DetectedScene(
                        clipUriString = clipUri,
                        clipName = clipName,
                        sceneIndex = 0,
                        startMs = 0L,
                        endMs = durationMs.coerceAtLeast(1000L),
                        compositionNote = "Full clip"
                    )
                )
            }
            val splitPoints = mutableListOf(0L)
            for (i in 1 until samples.size) {
                val delta = frameDelta(samples[i - 1].second, samples[i].second)
                val ts = samples[i].first
                if (delta >= sceneCutThreshold && ts - splitPoints.last() >= 800L && durationMs - ts >= 600L) {
                    splitPoints.add(ts)
                }
            }
            splitPoints.add(durationMs)

            return splitPoints.zipWithNext().mapIndexed { idx, (start, end) ->
                val mid = (start + end) / 2L
                val sample = samples.minByOrNull { abs(it.first - mid) }?.second
                val lowAudio = hasAudio && silentRanges.any { r ->
                    val overlap = minOf(end, r.endMs) - maxOf(start, r.startMs)
                    overlap > (end - start) * 0.65f
                }
                DetectedScene(
                    clipUriString = clipUri,
                    clipName = clipName,
                    sceneIndex = idx,
                    startMs = start,
                    endMs = end,
                    averageLuma = sample?.averageLuma ?: 0.5f,
                    contrastScore = sample?.contrastStdDev ?: 0.4f,
                    isBlackFrame = sample?.isBlackFrame ?: false,
                    isLowAudio = lowAudio,
                    compositionNote = sample?.compositionNote() ?: "Measured scene",
                    selected = !(sample?.isBlackFrame ?: false),
                    orderIndex = idx
                )
            }
        }
    }
}
