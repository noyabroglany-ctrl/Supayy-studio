package com.example.sypayy.speed

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import com.example.sypayy.domain.SpeedCurvePoint
import com.example.sypayy.domain.SpeedCurvePreset
import com.example.sypayy.domain.VideoClip
import kotlin.math.abs

object SpeedCurveEngine {

    fun presetPoints(preset: SpeedCurvePreset): List<SpeedCurvePoint> {
        return when (preset) {
            SpeedCurvePreset.NORMAL -> emptyList()
            SpeedCurvePreset.MONTAGE -> listOf(
                SpeedCurvePoint(normalizedTime = 0f, speed = 0.6f),
                SpeedCurvePoint(normalizedTime = 0.25f, speed = 2.5f),
                SpeedCurvePoint(normalizedTime = 0.5f, speed = 0.5f),
                SpeedCurvePoint(normalizedTime = 0.75f, speed = 2.4f),
                SpeedCurvePoint(normalizedTime = 1f, speed = 0.7f)
            )
            SpeedCurvePreset.HERO -> listOf(
                SpeedCurvePoint(normalizedTime = 0f, speed = 2.0f),
                SpeedCurvePoint(normalizedTime = 0.35f, speed = 0.35f),
                SpeedCurvePoint(normalizedTime = 0.65f, speed = 0.35f),
                SpeedCurvePoint(normalizedTime = 1f, speed = 2.2f)
            )
            SpeedCurvePreset.BULLET -> listOf(
                SpeedCurvePoint(normalizedTime = 0f, speed = 3.0f),
                SpeedCurvePoint(normalizedTime = 0.25f, speed = 0.3f),
                SpeedCurvePoint(normalizedTime = 0.75f, speed = 0.3f),
                SpeedCurvePoint(normalizedTime = 1f, speed = 3.0f)
            )
            SpeedCurvePreset.JUMP_CUT -> listOf(
                SpeedCurvePoint(normalizedTime = 0f, speed = 0.8f),
                SpeedCurvePoint(normalizedTime = 0.2f, speed = 3.2f),
                SpeedCurvePoint(normalizedTime = 0.4f, speed = 0.8f),
                SpeedCurvePoint(normalizedTime = 0.6f, speed = 3.2f),
                SpeedCurvePoint(normalizedTime = 0.8f, speed = 0.8f),
                SpeedCurvePoint(normalizedTime = 1f, speed = 1.0f)
            )
            SpeedCurvePreset.FLASH_IN -> listOf(
                SpeedCurvePoint(normalizedTime = 0f, speed = 3.2f),
                SpeedCurvePoint(normalizedTime = 0.35f, speed = 1.0f),
                SpeedCurvePoint(normalizedTime = 1f, speed = 1.0f)
            )
            SpeedCurvePreset.FLASH_OUT -> listOf(
                SpeedCurvePoint(normalizedTime = 0f, speed = 1.0f),
                SpeedCurvePoint(normalizedTime = 0.65f, speed = 1.0f),
                SpeedCurvePoint(normalizedTime = 1f, speed = 3.2f)
            )
            SpeedCurvePreset.CUSTOM -> listOf(
                SpeedCurvePoint(normalizedTime = 0f, speed = 1.0f),
                SpeedCurvePoint(normalizedTime = 0.5f, speed = 2.0f),
                SpeedCurvePoint(normalizedTime = 1f, speed = 0.5f)
            )
        }
    }

    fun evaluateSpeed(points: List<SpeedCurvePoint>, baseSpeed: Float, normalizedTime: Float): Float {
        if (points.size < 2) return baseSpeed.coerceIn(0.25f, 4.0f)
        val sorted = points.sortedBy { it.normalizedTime }
        val t = normalizedTime.coerceIn(0f, 1f)
        if (t <= sorted.first().normalizedTime) return sorted.first().speed.coerceIn(0.25f, 4.0f)
        if (t >= sorted.last().normalizedTime) return sorted.last().speed.coerceIn(0.25f, 4.0f)
        val rightIdx = sorted.indexOfFirst { it.normalizedTime >= t }
        if (rightIdx <= 0) return sorted.first().speed.coerceIn(0.25f, 4.0f)
        val left = sorted[rightIdx - 1]
        val right = sorted[rightIdx]
        val span = (right.normalizedTime - left.normalizedTime).coerceAtLeast(0.001f)
        val localT = ((t - left.normalizedTime) / span).coerceIn(0f, 1f)
        // Smoothstep ramp interpolation for silky speed transitions
        val smooth = localT * localT * (3f - 2f * localT)
        return (left.speed + (right.speed - left.speed) * smooth).coerceIn(0.25f, 4.0f)
    }

    fun moveOrAddPoint(
        existing: List<SpeedCurvePoint>,
        normalizedTime: Float,
        speed: Float
    ): List<SpeedCurvePoint> {
        val base = if (existing.size >= 2) existing else presetPoints(SpeedCurvePreset.CUSTOM)
        val clampedT = normalizedTime.coerceIn(0f, 1f)
        val clampedSpeed = speed.coerceIn(0.25f, 4.0f)
        val nearIdx = base.indexOfFirst { abs(it.normalizedTime - clampedT) <= 0.06f }
        val next = base.toMutableList()
        if (nearIdx >= 0) {
            next[nearIdx] = next[nearIdx].copy(normalizedTime = clampedT, speed = clampedSpeed)
        } else {
            next.add(SpeedCurvePoint(normalizedTime = clampedT, speed = clampedSpeed))
        }
        return next.sortedBy { it.normalizedTime }
    }

    fun removePoint(existing: List<SpeedCurvePoint>, pointId: String): List<SpeedCurvePoint> {
        if (existing.size <= 2) return existing
        return existing.filterNot { it.id == pointId }
    }

    fun buildMedia3SpeedProvider(clip: VideoClip): SpeedProvider? {
        val hasCurve = clip.speedCurve.size >= 2
        if (!hasCurve && clip.speed == 1.0f) return null
        val sourceDurUs = (clip.effectiveSourceDurationMs * 1000L).coerceAtLeast(100_000L)
        return ClipSpeedCurveProvider(
            sourceDurationUs = sourceDurUs,
            baseSpeed = clip.speed,
            points = clip.speedCurve
        )
    }
}

@OptIn(UnstableApi::class)
class ClipSpeedCurveProvider(
    private val sourceDurationUs: Long,
    private val baseSpeed: Float,
    private val points: List<SpeedCurvePoint>,
    private val stepUs: Long = 100_000L
) : SpeedProvider {

    override fun getSpeed(timeUs: Long): Float {
        if (points.size < 2) return baseSpeed.coerceIn(0.25f, 4.0f)
        val norm = (timeUs.toFloat() / sourceDurationUs.toFloat()).coerceIn(0f, 1f)
        return SpeedCurveEngine.evaluateSpeed(points, baseSpeed, norm)
    }

    override fun getNextSpeedChangeTimeUs(timeUs: Long): Long {
        if (points.size < 2) return C.TIME_UNSET
        val next = ((timeUs / stepUs) + 1L) * stepUs
        return if (next >= sourceDurationUs) C.TIME_UNSET else next
    }
}
