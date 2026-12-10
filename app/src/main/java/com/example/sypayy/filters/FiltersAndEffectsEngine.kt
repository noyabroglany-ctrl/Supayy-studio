package com.example.sypayy.filters

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.MediaCodecList
import android.util.Pair as AndroidPair
import androidx.annotation.OptIn
import androidx.compose.ui.graphics.ColorMatrix
import androidx.media3.common.Effect
import androidx.media3.common.OverlaySettings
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
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Effects
import com.example.sypayy.audio.VolumeAndFadeAudioProcessor
import com.example.sypayy.domain.ColorAdjustments
import com.example.sypayy.domain.EffectSpec
import com.example.sypayy.domain.FilterPreset
import com.example.sypayy.domain.KeyframeProperty
import com.example.sypayy.domain.KeyframeTrack
import com.example.sypayy.domain.MaskShape
import com.example.sypayy.domain.MotionTrackPath
import com.example.sypayy.domain.OverlayClip
import com.example.sypayy.domain.ResolutionPreset
import com.example.sypayy.domain.StickerOverlayItem
import com.example.sypayy.domain.SubtitleCue
import com.example.sypayy.domain.TextOverlayItem
import com.example.sypayy.domain.TransitionType
import com.example.sypayy.domain.VideoClip
import com.example.sypayy.domain.VideoCodecOption
import com.example.sypayy.domain.VisualEffectType
import com.example.sypayy.gl.ChromaKeyGlEffect
import com.example.sypayy.gl.ColorGradingCurveAndVignetteGlEffect
import com.example.sypayy.gl.CubeLutParser
import com.example.sypayy.gl.MaskGlEffect
import com.example.sypayy.keyframe.KeyframeEvaluator
import com.example.sypayy.keyframe.MotionTrackerEngine
import com.example.sypayy.speed.SpeedCurveEngine
import com.example.sypayy.stickers.BuiltInStickerLibrary
import com.example.sypayy.stickers.StickerAnimationEvaluator
import com.example.sypayy.text.OverlayBitmapRenderer
import com.example.sypayy.text.TextAnimationEvaluator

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
        effects: List<EffectSpec> = emptyList(),
        clipLocalMs: Long = 0L,
        keyframeTracks: List<KeyframeTrack> = emptyList()
    ): ColorMatrix {
        val m = ColorMatrix()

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

        val effSat = KeyframeEvaluator.evaluate(keyframeTracks, KeyframeProperty.SATURATION, clipLocalMs, adj.saturation)
        val effContrast = KeyframeEvaluator.evaluate(keyframeTracks, KeyframeProperty.CONTRAST, clipLocalMs, adj.contrast)
        val effBright = KeyframeEvaluator.evaluate(keyframeTracks, KeyframeProperty.BRIGHTNESS, clipLocalMs, adj.brightness)

        val sat = (1f + effSat).coerceIn(0f, 2f)
        if (sat != 1f) {
            val satM = ColorMatrix().apply { setToSaturation(sat) }
            m.timesAssign(satM)
        }
        val contrastScale = (1f + effContrast * 0.6f).coerceIn(0.4f, 1.8f)
        if (contrastScale != 1f) {
            applyContrast(m, contrastScale)
        }
        val midCurvePush = ((adj.rgbCurves.master.getOrNull(1)?.y ?: 0.5f) - 0.5f) * 45f
        val brightnessOffset = (effBright + adj.luminance * 0.65f + adj.exposure * 0.7f +
            adj.highlights * 0.25f + adj.midtones * 0.2f - adj.shadows * 0.15f) * 90f + midCurvePush
        if (brightnessOffset != 0f) {
            applyBrightness(m, brightnessOffset)
        }

        val rCurveShift = ((adj.rgbCurves.red.getOrNull(1)?.y ?: 0.5f) - 0.5f) * 0.45f
        val gCurveShift = ((adj.rgbCurves.green.getOrNull(1)?.y ?: 0.5f) - 0.5f) * 0.45f
        val bCurveShift = ((adj.rgbCurves.blue.getOrNull(1)?.y ?: 0.5f) - 0.5f) * 0.45f
        if (adj.temperature != 0f || adj.tint != 0f || rCurveShift != 0f || gCurveShift != 0f || bCurveShift != 0f) {
            val r = (1f + adj.temperature * 0.18f + adj.tint * 0.08f + rCurveShift).coerceIn(0.55f, 1.45f)
            val g = (1f - adj.tint * 0.10f + gCurveShift).coerceIn(0.55f, 1.45f)
            val b = (1f - adj.temperature * 0.18f + adj.tint * 0.08f + bCurveShift).coerceIn(0.55f, 1.45f)
            multiplyScale(m, r, g, b, 1f)
        }

        if (adj.hueShift != 0f) {
            val rot = ColorMatrix().apply { setToRotateRed(adj.hueShift * 0.35f) }
            m.timesAssign(rot)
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
        activeSubtitles: List<SubtitleCue> = emptyList(),
        activeStickers: List<StickerOverlayItem> = emptyList(),
        activeOverlays: List<OverlayClip> = emptyList(),
        motionTracks: List<MotionTrackPath> = emptyList()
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

        // 2. Transform (Static + Keyframed Pos X/Y, Scale, Rotation, Flip)
        val hasTransformKeyframes = clip.keyframeTracks.any {
            it.property == KeyframeProperty.POS_X ||
                it.property == KeyframeProperty.POS_Y ||
                it.property == KeyframeProperty.SCALE ||
                it.property == KeyframeProperty.ROTATION
        }
        if (hasTransformKeyframes || clip.posX != 0.5f || clip.posY != 0.5f) {
            videoEffects.add(
                MatrixTransformation { ptsUs ->
                    val localMs = ptsUs / 1000L
                    val px = KeyframeEvaluator.evaluate(clip.keyframeTracks, KeyframeProperty.POS_X, localMs, clip.posX)
                    val py = KeyframeEvaluator.evaluate(clip.keyframeTracks, KeyframeProperty.POS_Y, localMs, clip.posY)
                    val sc = KeyframeEvaluator.evaluate(clip.keyframeTracks, KeyframeProperty.SCALE, localMs, clip.scale)
                    val rot = KeyframeEvaluator.evaluate(
                        clip.keyframeTracks,
                        KeyframeProperty.ROTATION,
                        localMs,
                        clip.rotationDegrees.toFloat()
                    )
                    val sx = (if (clip.flipHorizontal) -1f else 1f) * sc
                    val sy = (if (clip.flipVertical) -1f else 1f) * sc
                    Matrix().apply {
                        postScale(sx, sy)
                        postRotate(rot)
                        postTranslate((px - 0.5f) * 2f, (0.5f - py) * 2f)
                    }
                }
            )
        } else if (clip.rotationDegrees != 0 || clip.flipHorizontal || clip.flipVertical || clip.scale != 1.0f) {
            val sx = (if (clip.flipHorizontal) -1f else 1f) * clip.scale
            val sy = (if (clip.flipVertical) -1f else 1f) * clip.scale
            videoEffects.add(
                ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(clip.rotationDegrees.toFloat())
                    .setScale(sx, sy)
                    .build()
            )
        }

        // 3. Speed curve / variable speed ramp
        val speedProvider = if (!clip.isImage && !clip.isFreezeFrame) {
            SpeedCurveEngine.buildMedia3SpeedProvider(clip)
        } else null
        if (speedProvider != null) {
            videoEffects.add(SpeedChangeEffect(speedProvider))
            audioProcessors.add(SpeedChangingAudioProcessor(speedProvider))
        }

        // 4. Color Grading (Media3 Brightness/Contrast/HSL + RGB Curves + Vignette GL + .cube 3D LUT)
        if (clip.adjustments.brightness != 0f || clip.adjustments.exposure != 0f) {
            val b = (clip.adjustments.brightness * 0.5f + clip.adjustments.exposure * 0.4f).coerceIn(-0.9f, 0.9f)
            videoEffects.add(Brightness(b))
        }
        if (clip.adjustments.contrast != 0f) {
            videoEffects.add(Contrast(clip.adjustments.contrast.coerceIn(-0.9f, 0.9f)))
        }
        if (clip.adjustments.saturation != 0f || clip.adjustments.hueShift != 0f ||
            clip.adjustments.luminance != 0f || clip.filter == FilterPreset.BW || clip.filter == FilterPreset.NATURE
        ) {
            val satAdjust = when (clip.filter) {
                FilterPreset.BW -> -100f
                FilterPreset.NATURE -> 25f + clip.adjustments.saturation * 80f
                else -> clip.adjustments.saturation * 80f
            }.coerceIn(-100f, 100f)
            val hslBuilder = HslAdjustment.Builder()
                .adjustSaturation(satAdjust)
                .adjustHue(clip.adjustments.hueShift.coerceIn(-180f, 180f))
                .adjustLightness((clip.adjustments.luminance * 60f).coerceIn(-100f, 100f))
            videoEffects.add(hslBuilder.build())
        }
        val composeMatrix = ColorGradeEngine.buildComposeColorMatrix(clip.filter, clip.adjustments, clip.effects)
        val matrix4x4 = composeColorMatrixToGl4x4(composeMatrix)
        if (clip.filter != FilterPreset.ORIGINAL || clip.adjustments.temperature != 0f || clip.adjustments.tint != 0f) {
            videoEffects.add(RgbMatrix { _, _ -> matrix4x4 })
        }

        val curveAndVignetteEffect = ColorGradingCurveAndVignetteGlEffect(clip.adjustments, clip.keyframeTracks)
        if (!curveAndVignetteEffect.isNoOp(outputWidth, outputHeight)) {
            videoEffects.add(curveAndVignetteEffect)
        }

        clip.adjustments.lutPath?.let { lutPath ->
            CubeLutParser.toMedia3SingleColorLut(context, lutPath)?.let { lutEffect ->
                videoEffects.add(lutEffect)
            }
        }

        // 5. Chroma Key & Masking Shaders
        if (clip.chromaKey.enabled) {
            videoEffects.add(ChromaKeyGlEffect(clip.chromaKey))
        }
        if (clip.mask.shape != MaskShape.NONE) {
            videoEffects.add(MaskGlEffect(clip.mask, clip.keyframeTracks))
        }

        // 6. Blur & Transitions
        val blurEffect = clip.effects.firstOrNull {
            it.enabled && (it.type == VisualEffectType.BLUR || it.type == VisualEffectType.GAUSSIAN_BLUR)
        }
        if (blurEffect != null) {
            val sigma = (blurEffect.intensity * 16f).coerceIn(1f, 20f)
            videoEffects.add(GaussianBlur(sigma))
        }
        if (clip.transitionOut.type != TransitionType.NONE) {
            val clipDurUs = clip.timelineDurationMs * 1000L
            val transDurUs = (clip.transitionOut.durationMs * 1000L).coerceAtMost(clipDurUs / 2L)
            if (transDurUs > 0L) {
                videoEffects.add(buildTransitionMatrixEffect(clip.transitionOut.type, clipDurUs, transDurUs))
            }
        }

        // 7. Dynamic Text, Subtitle, Sticker & Image Overlays (keyframed + motion-tracked + animated)
        val overlays = mutableListOf<TextureOverlay>()
        val trackMap = motionTracks.associateBy { it.id }

        activeOverlays.filter { !it.isVideo }.forEach { ov ->
            val baseBmp = OverlayBitmapRenderer.loadStyledImageOverlay(context, ov, outputWidth)
            if (baseBmp != null) {
                overlays.add(
                    DynamicClipOverlay(
                        clipStartMs = clip.timelineStartMs,
                        itemStartMs = ov.timelineStartMs,
                        itemEndMs = ov.timelineEndMs,
                        basePosX = ov.posX,
                        basePosY = ov.posY,
                        baseScale = 1f,
                        baseRotation = ov.rotationDegrees,
                        baseOpacity = ov.opacity,
                        tracks = ov.keyframeTracks,
                        motionTrack = ov.attachedMotionTrackId?.let { trackMap[it] },
                        bitmapProvider = { _ -> baseBmp }
                    )
                )
            }
        }

        activeStickers.forEach { st ->
            val baseBmp = BuiltInStickerLibrary.renderStickerToBitmap(
                context = context,
                item = st,
                targetSizePx = (outputWidth * 0.24f).toInt()
            )
            overlays.add(
                DynamicClipOverlay(
                    clipStartMs = clip.timelineStartMs,
                    itemStartMs = st.timelineStartMs,
                    itemEndMs = st.timelineEndMs,
                    basePosX = st.posX,
                    basePosY = st.posY,
                    baseScale = st.scale,
                    baseRotation = st.rotationDegrees,
                    baseOpacity = st.opacity,
                    tracks = st.keyframeTracks,
                    motionTrack = st.attachedMotionTrackId?.let { trackMap[it] },
                    bitmapProvider = { _ -> baseBmp },
                    extraAnimProvider = { timelineMs ->
                        val anim = StickerAnimationEvaluator.evaluate(st, timelineMs)
                        OverlayAnimDelta(
                            scaleMult = anim.scale,
                            rotOffsetDeg = anim.rotationOffsetDeg,
                            offsetY = anim.offsetYFraction,
                            alphaMult = if (st.opacity > 0f) anim.alpha / st.opacity else anim.alpha
                        )
                    }
                )
            )
        }

        activeTexts.forEach { textItem ->
            val fallbackBmp = OverlayBitmapRenderer.renderTextToBitmap(context, textItem, outputWidth, outputHeight)
            overlays.add(
                DynamicClipOverlay(
                    clipStartMs = clip.timelineStartMs,
                    itemStartMs = textItem.timelineStartMs,
                    itemEndMs = textItem.timelineEndMs,
                    basePosX = textItem.posX,
                    basePosY = textItem.posY,
                    baseScale = 1f,
                    baseRotation = textItem.rotationDegrees,
                    baseOpacity = textItem.opacity,
                    tracks = textItem.keyframeTracks,
                    motionTrack = textItem.attachedMotionTrackId?.let { trackMap[it] },
                    bitmapProvider = { timelineMs ->
                        val quantMs = (timelineMs / 100L) * 100L
                        OverlayBitmapRenderer.renderTextToBitmap(
                            context = context,
                            item = textItem,
                            frameWidth = outputWidth,
                            frameHeight = outputHeight,
                            playheadMs = quantMs
                        )
                    },
                    fallbackBitmap = fallbackBmp,
                    extraAnimProvider = { timelineMs ->
                        val anim = TextAnimationEvaluator.evaluate(textItem, timelineMs)
                        OverlayAnimDelta(
                            offsetX = anim.offsetXFraction,
                            offsetY = anim.offsetYFraction,
                            alphaMult = if (textItem.opacity > 0f) anim.alpha / textItem.opacity else anim.alpha
                        )
                    }
                )
            )
        }

        activeSubtitles.forEach { cue ->
            val fallbackBmp = OverlayBitmapRenderer.renderSubtitleToBitmap(context, cue, outputWidth)
            overlays.add(
                DynamicClipOverlay(
                    clipStartMs = clip.timelineStartMs,
                    itemStartMs = cue.startTimeMs,
                    itemEndMs = cue.endTimeMs,
                    basePosX = 0.5f,
                    basePosY = cue.posY,
                    baseScale = 1f,
                    baseRotation = 0f,
                    baseOpacity = 1f,
                    tracks = emptyList(),
                    motionTrack = null,
                    bitmapProvider = { timelineMs ->
                        val quantMs = (timelineMs / 100L) * 100L
                        OverlayBitmapRenderer.renderSubtitleToBitmap(context, cue, outputWidth, quantMs)
                    },
                    fallbackBitmap = fallbackBmp
                )
            )
        }

        if (overlays.isNotEmpty()) {
            videoEffects.add(OverlayEffect(overlays))
        }

        // 8. Audio volume + keyframes
        if (!clip.isImage && !clip.isFreezeFrame) {
            val effectiveVol = if (clip.isMuted) 0f else clip.volume
            val hasVolKf = clip.keyframeTracks.any { it.property == KeyframeProperty.VOLUME }
            if (effectiveVol != 1.0f || hasVolKf) {
                audioProcessors.add(
                    VolumeAndFadeAudioProcessor(
                        gain = effectiveVol,
                        clipDurationMs = clip.timelineDurationMs,
                        keyframeTracks = if (clip.isMuted) emptyList() else clip.keyframeTracks
                    )
                )
            }
        }

        return Effects(audioProcessors, videoEffects)
    }

    private data class OverlayAnimDelta(
        val offsetX: Float = 0f,
        val offsetY: Float = 0f,
        val scaleMult: Float = 1f,
        val rotOffsetDeg: Float = 0f,
        val alphaMult: Float = 1f
    )

    private class DynamicClipOverlay(
        private val clipStartMs: Long,
        private val itemStartMs: Long,
        private val itemEndMs: Long,
        private val basePosX: Float,
        private val basePosY: Float,
        private val baseScale: Float,
        private val baseRotation: Float,
        private val baseOpacity: Float,
        private val tracks: List<KeyframeTrack>,
        private val motionTrack: MotionTrackPath?,
        private val bitmapProvider: (Long) -> Bitmap,
        private val fallbackBitmap: Bitmap? = null,
        private val extraAnimProvider: ((Long) -> OverlayAnimDelta)? = null
    ) : BitmapOverlay() {

        private var lastBucketMs: Long = Long.MIN_VALUE
        private var cachedBitmap: Bitmap? = null

        override fun getBitmap(presentationTimeUs: Long): Bitmap {
            val timelineMs = clipStartMs + (presentationTimeUs / 1000L)
            val bucket = timelineMs / 100L
            val existing = cachedBitmap
            if (existing != null && !existing.isRecycled && bucket == lastBucketMs) {
                return existing
            }
            val next = runCatching { bitmapProvider(timelineMs) }.getOrNull()
                ?: fallbackBitmap
                ?: Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
            lastBucketMs = bucket
            cachedBitmap = next
            return next
        }

        override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
            val timelineMs = clipStartMs + (presentationTimeUs / 1000L)
            val active = timelineMs in itemStartMs..itemEndMs
            val itemLocalMs = (timelineMs - itemStartMs).coerceAtLeast(0L)
            val trackedPos = MotionTrackerEngine.evaluatePosition(motionTrack, timelineMs)
            val posX = KeyframeEvaluator.evaluate(
                tracks,
                KeyframeProperty.POS_X,
                itemLocalMs,
                trackedPos?.first ?: basePosX
            )
            val posY = KeyframeEvaluator.evaluate(
                tracks,
                KeyframeProperty.POS_Y,
                itemLocalMs,
                trackedPos?.second ?: basePosY
            )
            val kfScale = KeyframeEvaluator.evaluate(tracks, KeyframeProperty.SCALE, itemLocalMs, baseScale)
            val kfRot = KeyframeEvaluator.evaluate(tracks, KeyframeProperty.ROTATION, itemLocalMs, baseRotation)
            val kfAlpha = KeyframeEvaluator.evaluate(tracks, KeyframeProperty.OPACITY, itemLocalMs, baseOpacity)
            val extra = extraAnimProvider?.invoke(timelineMs) ?: OverlayAnimDelta()

            val finalX = ((posX + extra.offsetX) * 2f - 1f).coerceIn(-0.98f, 0.98f)
            val finalY = (1f - (posY + extra.offsetY) * 2f).coerceIn(-0.98f, 0.98f)
            val finalAlpha = if (active) (kfAlpha * extra.alphaMult).coerceIn(0f, 1f) else 0f
            val finalScale = (kfScale * extra.scaleMult).coerceIn(0.15f, 3.5f)
            val finalRot = kfRot + extra.rotOffsetDeg

            return object : OverlaySettings {
                override fun getAlphaScale(): Float = finalAlpha
                override fun getBackgroundFrameAnchor(): AndroidPair<Float, Float> = AndroidPair(finalX, finalY)
                override fun getOverlayFrameAnchor(): AndroidPair<Float, Float> = AndroidPair(0f, 0f)
                override fun getScale(): AndroidPair<Float, Float> = AndroidPair(finalScale, finalScale)
                override fun getRotationDegrees(): Float = finalRot
            }
        }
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
        return floatArrayOf(
            v[0], v[5], v[10], 0f,
            v[1], v[6], v[11], 0f,
            v[2], v[7], v[12], 0f,
            v[4] / 255f, v[9] / 255f, v[14] / 255f, 1f
        )
    }
}
