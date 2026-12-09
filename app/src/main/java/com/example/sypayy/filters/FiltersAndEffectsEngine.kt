package com.example.sypayy.filters

import android.content.Context
import android.graphics.Matrix
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import androidx.annotation.OptIn
import androidx.compose.ui.graphics.ColorMatrix
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SpeedChangingAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.Crop
import androidx.media3.effect.GaussianBlur
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.transformer.Effects
import com.example.sypayy.audio.VolumeAndFadeAudioProcessor
import com.example.sypayy.domain.ColorAdjustments
import com.example.sypayy.domain.FilterPreset
import com.example.sypayy.domain.ResolutionPreset
import com.example.sypayy.domain.SubtitleCue
import com.example.sypayy.domain.TextOverlayItem
import com.example.sypayy.domain.TransitionType
import com.example.sypayy.domain.VideoClip
import com.example.sypayy.domain.VideoCodecOption
import com.example.sypayy.domain.VisualEffectType
import com.example.sypayy.text.OverlayBitmapRenderer
import kotlin.math.cos
import kotlin.math.sin

object CapabilityChecker {
    fun isCodecSupported(mimeType: String): Boolean {
        return try {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            list.codecInfos.any { info ->
                info.isEncoder && info.supportedTypes.any { it.equals(mimeType, ignoreCase = true) }
            }
        } catch (_: Exception) {
            mimeType == VideoCodecOption.H264.mimeType
        }
    }

    fun isResolutionSupported(preset: ResolutionPreset, mimeType: String = "video/avc"): Boolean {
        if (preset == ResolutionPreset.RES_480P || preset == ResolutionPreset.RES_720P || preset == ResolutionPreset.RES_1080P) {
            return true
        }
        return try {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            list.codecInfos.any { info ->
                info.isEncoder && info.supportedTypes.any { it.equals(mimeType, ignoreCase = true) } &&
                    runCatching {
                        val caps = info.getCapabilitiesForType(mimeType).videoCapabilities
                        caps != null && caps.isSizeSupported(preset.longSidePx, preset.shortSidePx)
                    }.getOrDefault(false)
            }
        } catch (_: Exception) {
            false
        }
    }

    fun isFrameRateSupported(fps: Int): Boolean {
        if (fps <= 30) return true
        return try {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            list.codecInfos.any { info ->
                info.isEncoder && info.supportedTypes.any { it.equals("video/avc", ignoreCase = true) } &&
                    runCatching {
                        val caps = info.getCapabilitiesForType("video/avc").videoCapabilities
                        caps != null && caps.supportedFrameRates.upper >= fps
                    }.getOrDefault(false)
            }
        } catch (_: Exception) {
            fps <= 30
        }
    }
}

object ColorGradeEngine {
    fun buildComposeColorMatrix(
        filter: FilterPreset,
        adj: ColorAdjustments,
        effects: List<com.example.sypayy.domain.EffectSpec> = emptyList()
    ): ColorMatrix {
        val m = ColorMatrix()

        // Apply filter base grade
        when (filter) {
            FilterPreset.ORIGINAL -> Unit
            FilterPreset.CINEMATIC -> {
                m.setToSaturation(0.88f)
                multiplyScale(m, 0.96f, 1.02f, 1.08f, 1f)
            }
            FilterPreset.NATURE -> {
                m.setToSaturation(1.22f)
                multiplyScale(m, 0.98f, 1.06f, 0.96f, 1f)
            }
            FilterPreset.WARM -> multiplyScale(m, 1.12f, 1.02f, 0.88f, 1f)
            FilterPreset.COLD -> multiplyScale(m, 0.90f, 1.00f, 1.15f, 1f)
            FilterPreset.VINTAGE -> {
                m.setToSaturation(0.65f)
                multiplyScale(m, 1.08f, 1.02f, 0.86f, 1f)
            }
            FilterPreset.BW -> m.setToSaturation(0f)
            FilterPreset.PORTRAIT -> {
                m.setToSaturation(1.06f)
                multiplyScale(m, 1.05f, 1.01f, 0.98f, 1f)
            }
            FilterPreset.DRAMATIC -> {
                m.setToSaturation(0.85f)
                applyContrast(m, 1.25f)
            }
            FilterPreset.BRIGHT -> {
                applyBrightness(m, 24f)
                m.setToSaturation(1.1f)
            }
            FilterPreset.FILM -> {
                m.setToSaturation(0.9f)
                applyContrast(m, 1.12f)
                multiplyScale(m, 1.04f, 1.01f, 0.94f, 1f)
            }
        }

        // Apply manual adjustments
        val sat = (1f + adj.saturation).coerceIn(0f, 2f)
        if (sat != 1f) {
            val satM = ColorMatrix().apply { setToSaturation(sat) }
            m.timesAssign(satM)
        }
        val contrastScale = (1f + adj.contrast * 0.6f).coerceIn(0.4f, 1.8f)
        if (contrastScale != 1f) {
            applyContrast(m, contrastScale)
        }
        val brightnessOffset = (adj.brightness + adj.exposure * 0.7f + adj.highlights * 0.25f - adj.shadows * 0.15f) * 90f
        if (brightnessOffset != 0f) {
            applyBrightness(m, brightnessOffset)
        }
        if (adj.temperature != 0f || adj.tint != 0f) {
            val r = (1f + adj.temperature * 0.18f + adj.tint * 0.08f).coerceIn(0.6f, 1.4f)
            val g = (1f - adj.tint * 0.10f).coerceIn(0.6f, 1.4f)
            val b = (1f - adj.temperature * 0.18f + adj.tint * 0.08f).coerceIn(0.6f, 1.4f)
            multiplyScale(m, r, g, b, 1f)
        }

        val fadeEffect = effects.firstOrNull { it.enabled && it.type == VisualEffectType.FADE }
        if (fadeEffect != null) {
            applyBrightness(m, fadeEffect.intensity * 26f)
            applyContrast(m, 1f - fadeEffect.intensity * 0.25f)
        }
        val ccEffect = effects.firstOrNull { it.enabled && it.type == VisualEffectType.COLOR_CORRECTION }
        if (ccEffect != null) {
            val s = ColorMatrix().apply { setToSaturation(1f + ccEffect.intensity * 0.35f) }
            m.timesAssign(s)
        }

        return m
    }

    private fun multiplyScale(m: ColorMatrix, r: Float, g: Float, b: Float, a: Float) {
        val scale = ColorMatrix().apply { setToScale(r, g, b, a) }
        m.timesAssign(scale)
    }

    private fun applyContrast(m: ColorMatrix, scale: Float) {
        val t = (1f - scale) * 127.5f
        val c = ColorMatrix(
            floatArrayOf(
                scale, 0f, 0f, 0f, t,
                0f, scale, 0f, 0f, t,
                0f, 0f, scale, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
        m.timesAssign(c)
    }

    private fun applyBrightness(m: ColorMatrix, offset: Float) {
        val b = ColorMatrix(
            floatArrayOf(
                1f, 0f, 0f, 0f, offset,
                0f, 1f, 0f, 0f, offset,
                0f, 0f, 1f, 0f, offset,
                0f, 0f, 0f, 1f, 0f
            )
        )
        m.timesAssign(b)
    }
}

@OptIn(UnstableApi::class)
object Media3ClipEffectsBuilder {

    fun buildClipEffects(
        context: Context,
        clip: VideoClip,
        outputWidth: Int,
        outputHeight: Int,
        activeTexts: List<TextOverlayItem> = emptyList(),
        activeSubtitles: List<SubtitleCue> = emptyList()
    ): Effects {
        val videoEffects = mutableListOf<Effect>()
        val audioProcessors = mutableListOf<AudioProcessor>()

        // 1. Crop
        if (clip.crop.left > 0.01f || clip.crop.top > 0.01f ||
            clip.crop.right < 0.99f || clip.crop.bottom < 0.99f
        ) {
            val leftNdc = (clip.crop.left * 2f - 1f).coerceIn(-1f, 0.8f)
            val rightNdc = (clip.crop.right * 2f - 1f).coerceIn(leftNdc + 0.1f, 1f)
            val bottomNdc = (1f - clip.crop.bottom * 2f).coerceIn(-1f, 0.8f)
            val topNdc = (1f - clip.crop.top * 2f).coerceIn(bottomNdc + 0.1f, 1f)
            videoEffects.add(Crop(leftNdc, rightNdc, bottomNdc, topNdc))
        }

        // 2. Rotation & Flip & Scale
        if (clip.rotationDegrees != 0 || clip.flipHorizontal || clip.flipVertical || clip.scale != 1.0f) {
            val sx = (if (clip.flipHorizontal) -1f else 1f) * clip.scale
            val sy = (if (clip.flipVertical) -1f else 1f) * clip.scale
            videoEffects.add(
                ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(clip.rotationDegrees.toFloat())
                    .setScale(sx, sy)
                    .build()
            )
        }

        // 3. Filter & Color Adjustments via Media3 built-in effects + RgbMatrix
        if (clip.adjustments.brightness != 0f || clip.adjustments.exposure != 0f) {
            val b = (clip.adjustments.brightness * 0.5f + clip.adjustments.exposure * 0.4f).coerceIn(-0.9f, 0.9f)
            videoEffects.add(Brightness(b))
        }
        if (clip.adjustments.contrast != 0f) {
            videoEffects.add(Contrast(clip.adjustments.contrast.coerceIn(-0.9f, 0.9f)))
        }
        if (clip.adjustments.saturation != 0f || clip.filter == FilterPreset.BW || clip.filter == FilterPreset.NATURE) {
            val satAdjust = when (clip.filter) {
                FilterPreset.BW -> -100f
                FilterPreset.NATURE -> 25f + clip.adjustments.saturation * 80f
                else -> clip.adjustments.saturation * 80f
            }.coerceIn(-100f, 100f)
            videoEffects.add(HslAdjustment.Builder().adjustSaturation(satAdjust).build())
        }
        val composeMatrix = ColorGradeEngine.buildComposeColorMatrix(clip.filter, clip.adjustments, clip.effects)
        val matrix4x4 = composeColorMatrixToGl4x4(composeMatrix)
        if (clip.filter != FilterPreset.ORIGINAL || clip.adjustments.temperature != 0f || clip.adjustments.tint != 0f) {
            videoEffects.add(RgbMatrix { _, _ -> matrix4x4 })
        }

        // 4. Visual effects (Blur / Gaussian blur / Transition animations)
        val blurEffect = clip.effects.firstOrNull {
            it.enabled && (it.type == VisualEffectType.BLUR || it.type == VisualEffectType.GAUSSIAN_BLUR)
        }
        if (blurEffect != null) {
            val sigma = (blurEffect.intensity * 16f).coerceIn(1f, 20f)
            videoEffects.add(GaussianBlur(sigma))
        }

        // 5. Outgoing transition motion transform
        if (clip.transitionOut.type != TransitionType.NONE) {
            val clipDurUs = clip.timelineDurationMs * 1000L
            val transDurUs = (clip.transitionOut.durationMs * 1000L).coerceAtMost(clipDurUs / 2L)
            if (transDurUs > 0L) {
                videoEffects.add(buildTransitionMatrixEffect(clip.transitionOut.type, clipDurUs, transDurUs))
            }
        }

        // 6. Text & Subtitle bitmap overlays burned into exported frames
        val overlays = mutableListOf<androidx.media3.effect.TextureOverlay>()
        activeTexts.forEach { textItem ->
            val bmp = OverlayBitmapRenderer.renderTextToBitmap(context, textItem, outputWidth, outputHeight)
            val ndcX = (textItem.posX * 2f - 1f).coerceIn(-0.9f, 0.9f)
            val ndcY = (1f - textItem.posY * 2f).coerceIn(-0.9f, 0.9f)
            val settings = StaticOverlaySettings.Builder()
                .setOverlayFrameAnchor(0f, 0f)
                .setBackgroundFrameAnchor(ndcX, ndcY)
                .setAlphaScale(textItem.opacity)
                .setRotationDegrees(textItem.rotationDegrees)
                .build()
            overlays.add(BitmapOverlay.createStaticBitmapOverlay(bmp, settings))
        }
        activeSubtitles.forEach { cue ->
            val bmp = OverlayBitmapRenderer.renderSubtitleToBitmap(context, cue, outputWidth)
            val ndcY = (1f - cue.posY * 2f).coerceIn(-0.9f, 0.9f)
            val settings = StaticOverlaySettings.Builder()
                .setOverlayFrameAnchor(0f, 0f)
                .setBackgroundFrameAnchor(0f, ndcY)
                .build()
            overlays.add(BitmapOverlay.createStaticBitmapOverlay(bmp, settings))
        }
        if (overlays.isNotEmpty()) {
            videoEffects.add(OverlayEffect(overlays))
        }

        // 7. Audio volume & speed
        if (!clip.isImage && !clip.isFreezeFrame) {
            if (clip.speed != 1.0f) {
                val speedProvider = object : androidx.media3.common.audio.SpeedProvider {
                    override fun getSpeed(timeUs: Long): Float = clip.speed
                    override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
                }
                audioProcessors.add(SpeedChangingAudioProcessor(speedProvider))
            }
            val effectiveVol = if (clip.isMuted) 0f else clip.volume
            if (effectiveVol != 1.0f) {
                audioProcessors.add(
                    VolumeAndFadeAudioProcessor(
                        gain = effectiveVol,
                        clipDurationMs = clip.timelineDurationMs
                    )
                )
            }
        }

        return Effects(audioProcessors, videoEffects)
    }

    private fun buildTransitionMatrixEffect(
        type: TransitionType,
        clipDurUs: Long,
        transDurUs: Long
    ): MatrixTransformation {
        return MatrixTransformation { presentationTimeUs ->
            val m = Matrix()
            val startUs = (clipDurUs - transDurUs).coerceAtLeast(0L)
            if (presentationTimeUs >= startUs) {
                val p = ((presentationTimeUs - startUs).toFloat() / transDurUs.toFloat()).coerceIn(0f, 1f)
                when (type) {
                    TransitionType.ZOOM -> {
                        val s = 1f + p * 0.45f
                        m.postScale(s, s)
                    }
                    TransitionType.SLIDE_LEFT -> m.postTranslate(-p * 2f, 0f)
                    TransitionType.SLIDE_RIGHT -> m.postTranslate(p * 2f, 0f)
                    TransitionType.SLIDE_UP -> m.postTranslate(0f, p * 2f)
                    TransitionType.SLIDE_DOWN -> m.postTranslate(0f, -p * 2f)
                    TransitionType.SPIN -> {
                        val deg = p * 360f
                        m.postRotate(deg)
                        val s = 1f - p * 0.5f
                        m.postScale(s, s)
                    }
                    TransitionType.WIPE -> m.postScale(1f - p, 1f)
                    TransitionType.FADE, TransitionType.DISSOLVE, TransitionType.BLUR, TransitionType.NONE -> {
                        val s = 1f + p * 0.05f
                        m.postScale(s, s)
                    }
                }
            }
            m
        }
    }

    private fun composeColorMatrixToGl4x4(cm: ColorMatrix): FloatArray {
        val v = cm.values
        // Compose 4x5 row-major -> OpenGL 4x4 column-major
        return floatArrayOf(
            v[0], v[5], v[10], 0f,
            v[1], v[6], v[11], 0f,
            v[2], v[7], v[12], 0f,
            v[4] / 255f, v[9] / 255f, v[14] / 255f, 1f
        )
    }
}
