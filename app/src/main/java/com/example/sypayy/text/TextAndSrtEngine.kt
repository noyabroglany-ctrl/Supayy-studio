package com.example.sypayy.text

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.sypayy.domain.OverlayClip
import com.example.sypayy.domain.SubtitleCue
import com.example.sypayy.domain.TextAlignOption
import com.example.sypayy.domain.TextAnimationType
import com.example.sypayy.domain.TextFontOption
import com.example.sypayy.domain.TextOverlayItem
import com.example.sypayy.utils.TimeFormatters
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

object SrtParser {
    fun parse(srtContent: String): List<SubtitleCue> {
        val blocks = srtContent
            .replace("\r\n", "\n")
            .trim()
            .split(Regex("\n\\s*\n"))
        val result = mutableListOf<SubtitleCue>()
        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.size < 2) continue
            val timingLineIndex = lines.indexOfFirst { it.contains("-->") }
            if (timingLineIndex == -1) continue
            val parts = lines[timingLineIndex].split("-->")
            if (parts.size != 2) continue
            val startMs = TimeFormatters.parseSrtTimestamp(parts[0]) ?: continue
            val endMs = TimeFormatters.parseSrtTimestamp(parts[1]) ?: continue
            val textLines = lines.drop(timingLineIndex + 1)
            if (textLines.isEmpty() || endMs <= startMs) continue
            result.add(
                SubtitleCue(
                    text = textLines.joinToString("\n"),
                    startTimeMs = startMs,
                    endTimeMs = endMs
                )
            )
        }
        return result.sortedBy { it.startTimeMs }
    }

    fun export(cues: List<SubtitleCue>): String {
        return cues.sortedBy { it.startTimeMs }
            .mapIndexed { idx, cue ->
                val start = TimeFormatters.formatSrtTimestamp(cue.startTimeMs)
                val end = TimeFormatters.formatSrtTimestamp(cue.endTimeMs.coerceAtLeast(cue.startTimeMs + 200L))
                "${idx + 1}\n$start --> $end\n${cue.text}"
            }
            .joinToString("\n\n")
    }
}

data class TextAnimFrame(
    val alpha: Float,
    val scale: Float,
    val offsetXFraction: Float,
    val offsetYFraction: Float,
    val visibleText: String
)

object TextAnimationEvaluator {
    fun evaluate(item: TextOverlayItem, playheadMs: Long): TextAnimFrame {
        if (playheadMs < item.timelineStartMs || playheadMs > item.timelineEndMs) {
            return TextAnimFrame(0f, 1f, 0f, 0f, "")
        }
        val elapsed = (playheadMs - item.timelineStartMs).coerceAtLeast(0L)
        val remaining = (item.timelineEndMs - playheadMs).coerceAtLeast(0L)
        val animMs = item.animationDurationMs.coerceIn(150L, item.durationMs)
        val pIn = (elapsed.toFloat() / animMs.toFloat()).coerceIn(0f, 1f)
        val pOut = (remaining.toFloat() / animMs.toFloat()).coerceIn(0f, 1f)

        return when (item.animation) {
            TextAnimationType.NONE -> TextAnimFrame(item.opacity, 1f, 0f, 0f, item.text)
            TextAnimationType.FADE_IN -> TextAnimFrame(item.opacity * pIn, 1f, 0f, 0f, item.text)
            TextAnimationType.FADE_OUT -> TextAnimFrame(item.opacity * pOut, 1f, 0f, 0f, item.text)
            TextAnimationType.TYPEWRITER, TextAnimationType.LETTER_BY_LETTER -> {
                val count = ((item.text.length * pIn).roundToInt()).coerceIn(0, item.text.length)
                TextAnimFrame(item.opacity, 1f, 0f, 0f, item.text.take(count))
            }
            TextAnimationType.WORD_BY_WORD -> {
                val words = item.text.split(Regex("\\s+")).filter { it.isNotEmpty() }
                if (words.isEmpty()) TextAnimFrame(item.opacity, 1f, 0f, 0f, item.text)
                else {
                    val count = ((words.size * pIn).roundToInt()).coerceIn(1, words.size)
                    TextAnimFrame(item.opacity, 1f, 0f, 0f, words.take(count).joinToString(" "))
                }
            }
            TextAnimationType.SLIDE_IN -> {
                val ease = 1f - (1f - pIn) * (1f - pIn)
                TextAnimFrame(item.opacity * pIn, 1f, 0f, (1f - ease) * 0.1f, item.text)
            }
            TextAnimationType.SLIDE_LEFT -> {
                val ease = 1f - (1f - pIn) * (1f - pIn)
                TextAnimFrame(item.opacity * pIn, 1f, (1f - ease) * 0.18f, 0f, item.text)
            }
            TextAnimationType.SLIDE_RIGHT -> {
                val ease = 1f - (1f - pIn) * (1f - pIn)
                TextAnimFrame(item.opacity * pIn, 1f, -(1f - ease) * 0.18f, 0f, item.text)
            }
            TextAnimationType.POP_UP -> {
                val scale = if (pIn < 0.7f) 0.4f + (pIn / 0.7f) * 0.72f else 1.12f - ((pIn - 0.7f) / 0.3f) * 0.12f
                TextAnimFrame(item.opacity * pIn, scale, 0f, 0f, item.text)
            }
            TextAnimationType.BOUNCE -> {
                val bounce = 1f + abs(sin(pIn * Math.PI * 2.5)).toFloat() * (1f - pIn) * 0.25f
                TextAnimFrame(item.opacity, bounce, 0f, 0f, item.text)
            }
            TextAnimationType.ELASTIC -> {
                val elastic = if (pIn == 0f || pIn == 1f) pIn else {
                    val decay = 2.0.pow(-8.0 * pIn).toFloat()
                    1f + decay * sin((pIn * 10f - 0.75f) * (2f * Math.PI / 3f)).toFloat() * 0.4f
                }
                TextAnimFrame(item.opacity * pIn.coerceAtMost(1f), elastic.coerceIn(0.4f, 1.5f), 0f, 0f, item.text)
            }
            TextAnimationType.ZOOM -> {
                val scale = 0.65f + 0.35f * pIn
                TextAnimFrame(item.opacity * pIn, scale, 0f, 0f, item.text)
            }
        }
    }
}

object OverlayBitmapRenderer {
    fun resolveTypeface(context: Context, font: TextFontOption): Typeface {
        val resId = when (font) {
            TextFontOption.SPACE_GROTESK -> R.font.space_grotesk
            TextFontOption.INTER -> R.font.inter
            TextFontOption.JETBRAINS_MONO -> R.font.jetbrains_mono
            TextFontOption.PLAYFAIR_DISPLAY -> R.font.playfair_display
            TextFontOption.BEBAS_NEUE -> R.font.bebas_neue
            TextFontOption.SANS_SERIF -> return Typeface.SANS_SERIF
            TextFontOption.SERIF -> return Typeface.SERIF
        }
        return runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull() ?: Typeface.DEFAULT_BOLD
    }

    fun renderTextToBitmap(
        context: Context,
        item: TextOverlayItem,
        frameWidth: Int,
        frameHeight: Int,
        playheadMs: Long = item.timelineStartMs + item.animationDurationMs,
        scaleOverride: Float? = null,
        opacityOverride: Float? = null
    ): Bitmap {
        val anim = TextAnimationEvaluator.evaluate(item, playheadMs)
        val displayString = anim.visibleText.ifEmpty { " " }
        val effectiveScale = scaleOverride ?: item.scale
        val effectiveAlpha = (opacityOverride ?: anim.alpha).coerceIn(0f, 1f)

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = resolveTypeface(context, item.font)
            textSize = (item.fontSizeSp * (frameWidth / 360f) * effectiveScale * anim.scale).coerceAtLeast(16f)
            color = item.textColorHex.toInt()
            alpha = (effectiveAlpha * 255).roundToInt().coerceIn(0, 255)
            letterSpacing = item.letterSpacingSp / 20f
            if (item.neonGlowEnabled) {
                setShadowLayer(22f, 0f, 0f, item.neonGlowColorHex.toInt())
            } else if (item.shadowEnabled) {
                setShadowLayer(8f, 3f, 3f, Color.argb(180, 0, 0, 0))
            }
        }
        val maxTextWidth = (frameWidth * 0.85f).roundToInt().coerceAtLeast(120)
        val align = when (item.alignment) {
            TextAlignOption.LEFT -> Layout.Alignment.ALIGN_NORMAL
            TextAlignOption.CENTER -> Layout.Alignment.ALIGN_CENTER
            TextAlignOption.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }
        val preLayout = StaticLayout.Builder
            .obtain(displayString, 0, displayString.length, textPaint, maxTextWidth)
            .setAlignment(align)
            .setLineSpacing(0f, item.lineHeightMultiplier)
            .build()

        val actualWidth = (0 until preLayout.lineCount)
            .maxOfOrNull { preLayout.getLineWidth(it) }
            ?.roundToInt()
            ?.coerceAtLeast(24) ?: 100
        val padX = 32
        val padY = 22
        val bmpW = (actualWidth + padX * 2).coerceAtLeast(72)
        val bmpH = (preLayout.height + padY * 2).coerceAtLeast(52)

        if (item.animatedGradientEnabled) {
            val phase = ((playheadMs % 2400L) / 2400f)
            val shift = phase * bmpW
            textPaint.shader = android.graphics.LinearGradient(
                shift,
                0f,
                shift + bmpW.toFloat(),
                bmpH * 0.4f,
                intArrayOf(
                    item.gradientStartColorHex.toInt(),
                    item.gradientEndColorHex.toInt(),
                    item.gradientStartColorHex.toInt()
                ),
                floatArrayOf(0f, 0.5f, 1f),
                android.graphics.Shader.TileMode.MIRROR
            )
        }

        val layout = StaticLayout.Builder
            .obtain(displayString, 0, displayString.length, textPaint, maxTextWidth)
            .setAlignment(align)
            .setLineSpacing(0f, item.lineHeightMultiplier)
            .build()

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgAlpha = Color.alpha(item.backgroundColorHex.toInt())
        if (bgAlpha > 0) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = item.backgroundColorHex.toInt()
                alpha = (bgAlpha * effectiveAlpha).roundToInt().coerceIn(0, 255)
            }
            canvas.drawRoundRect(RectF(0f, 0f, bmpW.toFloat(), bmpH.toFloat()), 16f, 16f, bgPaint)
        }

        canvas.save()
        val dx = when (item.alignment) {
            TextAlignOption.LEFT -> padX.toFloat()
            TextAlignOption.CENTER -> (bmpW - maxTextWidth) / 2f
            TextAlignOption.RIGHT -> bmpW - padX - maxTextWidth.toFloat()
        }
        canvas.translate(dx, padY.toFloat())
        if (item.outlineEnabled) {
            val strokePaint = TextPaint(textPaint).apply {
                shader = null
                style = Paint.Style.STROKE
                strokeWidth = (textPaint.textSize * 0.08f).coerceAtLeast(3f)
                color = item.outlineColorHex.toInt()
                alpha = (effectiveAlpha * 255).roundToInt().coerceIn(0, 255)
            }
            val strokeLayout = StaticLayout.Builder
                .obtain(displayString, 0, displayString.length, strokePaint, maxTextWidth)
                .setAlignment(align)
                .setLineSpacing(0f, item.lineHeightMultiplier)
                .build()
            strokeLayout.draw(canvas)
        }
        if (item.neonGlowEnabled) {
            val glowPaint = TextPaint(textPaint).apply {
                setShadowLayer(26f, 0f, 0f, item.neonGlowColorHex.toInt())
            }
            StaticLayout.Builder
                .obtain(displayString, 0, displayString.length, glowPaint, maxTextWidth)
                .setAlignment(align)
                .setLineSpacing(0f, item.lineHeightMultiplier)
                .build()
                .draw(canvas)
        }
        layout.draw(canvas)
        canvas.restore()
        return bitmap
    }

    fun renderSubtitleToBitmap(
        context: Context,
        cue: SubtitleCue,
        frameWidth: Int
    ): Bitmap {
        val item = TextOverlayItem(
            text = cue.text,
            font = TextFontOption.INTER,
            fontSizeSp = cue.fontSizeSp,
            textColorHex = cue.textColorHex,
            backgroundColorHex = cue.backgroundColorHex,
            outlineEnabled = true,
            shadowEnabled = true,
            animation = TextAnimationType.NONE
        )
        return renderTextToBitmap(context, item, frameWidth, frameWidth, 1000L)
    }

    fun loadStyledImageOverlay(
        context: Context,
        overlay: OverlayClip,
        outputWidth: Int
    ): Bitmap? {
        return try {
            val targetPx = (outputWidth * overlay.widthFraction).roundToInt().coerceIn(96, outputWidth)
            val uri = Uri.parse(overlay.uriString)
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            var sample = 1
            while (opts.outWidth / sample > targetPx * 2) sample *= 2
            opts.inSampleSize = sample
            opts.inJustDecodeBounds = false
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null

            val ratio = decoded.height.toFloat() / decoded.width.coerceAtLeast(1).toFloat()
            val outH = (targetPx * ratio).roundToInt().coerceAtLeast(48)
            val scaled = Bitmap.createScaledBitmap(decoded, targetPx, outH, true)
            if (scaled != decoded) decoded.recycle()

            val result = Bitmap.createBitmap(targetPx, outH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(result)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                alpha = (overlay.opacity * 255).roundToInt().coerceIn(0, 255)
            }
            val rect = RectF(0f, 0f, targetPx.toFloat(), outH.toFloat())
            val radius = overlay.cornerRadiusDp * (outputWidth / 360f)
            val path = android.graphics.Path().apply {
                addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(path)
            canvas.drawBitmap(scaled, 0f, 0f, paint)
            canvas.restore()
            scaled.recycle()

            if (overlay.borderWidthDp > 0f) {
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = overlay.borderWidthDp * (outputWidth / 360f)
                    color = overlay.borderColorHex.toInt()
                    alpha = (overlay.opacity * 255).roundToInt().coerceIn(0, 255)
                }
                canvas.drawRoundRect(rect, radius, radius, borderPaint)
            }
            result
        } catch (_: Exception) {
            null
        }
    }
}
