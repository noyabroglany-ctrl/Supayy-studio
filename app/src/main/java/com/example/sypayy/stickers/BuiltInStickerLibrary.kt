package com.example.sypayy.stickers

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import com.example.sypayy.domain.StickerAnimationType
import com.example.sypayy.domain.StickerOverlayItem
import com.example.sypayy.domain.StickerSourceType
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

data class StudioBadgePreset(
    val assetKey: String,
    val label: String,
    val badgeText: String,
    val startColorHex: Long,
    val endColorHex: Long
)

data class StickerAnimFrame(
    val scale: Float = 1f,
    val rotationOffsetDeg: Float = 0f,
    val offsetYFraction: Float = 0f,
    val alpha: Float = 1f
)

object StickerAnimationEvaluator {
    fun evaluate(item: StickerOverlayItem, playheadMs: Long): StickerAnimFrame {
        if (playheadMs < item.timelineStartMs || playheadMs > item.timelineEndMs) {
            return StickerAnimFrame(alpha = 0f)
        }
        val elapsed = (playheadMs - item.timelineStartMs).coerceAtLeast(0L)
        val pIn = (elapsed / 450f).coerceIn(0f, 1f)
        val cycleSec = elapsed / 1000f

        return when (item.animation) {
            StickerAnimationType.NONE -> StickerAnimFrame(alpha = item.opacity)
            StickerAnimationType.POP -> {
                val s = if (pIn < 0.7f) 0.35f + (pIn / 0.7f) * 0.8f else 1.15f - ((pIn - 0.7f) / 0.3f) * 0.15f
                StickerAnimFrame(scale = s, alpha = item.opacity * pIn)
            }
            StickerAnimationType.PULSE -> {
                val s = 1f + sin(cycleSec * Math.PI * 2.2).toFloat() * 0.10f
                StickerAnimFrame(scale = s, alpha = item.opacity)
            }
            StickerAnimationType.SPIN -> {
                val deg = (cycleSec * 90f) % 360f
                StickerAnimFrame(rotationOffsetDeg = deg, alpha = item.opacity)
            }
            StickerAnimationType.FLOAT -> {
                val dy = sin(cycleSec * Math.PI * 1.8).toFloat() * 0.035f
                StickerAnimFrame(offsetYFraction = dy, alpha = item.opacity)
            }
            StickerAnimationType.BOUNCE -> {
                val s = 1f + abs(sin(pIn * Math.PI * 2.5)).toFloat() * (1f - pIn) * 0.25f
                StickerAnimFrame(scale = s, alpha = item.opacity)
            }
            StickerAnimationType.FADE_IN -> {
                StickerAnimFrame(alpha = item.opacity * pIn)
            }
        }
    }
}

object BuiltInStickerLibrary {

    val badgePresets: List<StudioBadgePreset> = listOf(
        StudioBadgePreset("badge_rec", "REC Live", "● REC", 0xFFDC2626, 0xFFF97316),
        StudioBadgePreset("badge_new", "New Release", "NEW ✨", 0xFF8B5CF6, 0xFF22D3EE),
        StudioBadgePreset("badge_4k", "Ultra 4K", "4K UHD", 0xFF0EA5E9, 0xFF6366F1),
        StudioBadgePreset("badge_pro", "Studio Pro", "PRO ★", 0xFFF59E0B, 0xFFEF4444),
        StudioBadgePreset("badge_sub", "Subscribe", "SUBSCRIBE", 0xFFE11D48, 0xFFFB7185),
        StudioBadgePreset("badge_live", "On Air", "LIVE", 0xFF10B981, 0xFF06B6D4),
        StudioBadgePreset("badge_hot", "Trending", "HOT 🔥", 0xFFF97316, 0xFFEAB308),
        StudioBadgePreset("badge_cut", "Action", "ACTION 🎬", 0xFF7C3AED, 0xFFEC4899)
    )

    val emojis: List<String> = listOf(
        "🔥", "✨", "🎬", "❤️", "⚡", "🎵",
        "🚀", "⭐", "💥", "👏", "🎥", "💎"
    )

    fun findBadge(assetKey: String): StudioBadgePreset? {
        return badgePresets.firstOrNull { it.assetKey == assetKey }
    }

    fun renderStickerToBitmap(
        context: Context,
        item: StickerOverlayItem,
        targetSizePx: Int
    ): Bitmap {
        val size = targetSizePx.coerceIn(72, 512)
        return when (item.sourceType) {
            StickerSourceType.BUILT_IN_BADGE -> {
                val badge = findBadge(item.assetKey) ?: badgePresets.first()
                val w = (size * 1.65f).roundToInt().coerceAtLeast(140)
                val h = (size * 0.62f).roundToInt().coerceAtLeast(64)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                val rect = RectF(4f, 4f, w - 4f, h - 4f)
                val radius = h / 2f

                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, w.toFloat(), h.toFloat(),
                        badge.startColorHex.toInt(),
                        badge.endColorHex.toInt(),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRoundRect(rect, radius, radius, fillPaint)

                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                    color = Color.argb(180, 255, 255, 255)
                }
                canvas.drawRoundRect(rect, radius, radius, strokePaint)

                val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textSize = h * 0.42f
                    textAlign = Paint.Align.CENTER
                    setShadowLayer(4f, 0f, 2f, Color.argb(120, 0, 0, 0))
                }
                val fm = textPaint.fontMetrics
                val textY = h / 2f - (fm.ascent + fm.descent) / 2f
                canvas.drawText(badge.badgeText, w / 2f, textY, textPaint)
                bmp
            }
            StickerSourceType.EMOJI -> {
                val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = size * 0.72f
                    textAlign = Paint.Align.CENTER
                }
                val fm = paint.fontMetrics
                val cy = size / 2f - (fm.ascent + fm.descent) / 2f
                canvas.drawText(item.emoji.ifBlank { "✨" }, size / 2f, cy, paint)
                bmp
            }
            StickerSourceType.CUSTOM_IMAGE -> {
                loadCustomStickerBitmap(context, item.customUriString, size)
                    ?: Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            }
        }
    }

    private fun loadCustomStickerBitmap(
        context: Context,
        uriString: String?,
        targetPx: Int
    ): Bitmap? {
        if (uriString.isNullOrBlank()) return null
        return try {
            val uri = Uri.parse(uriString)
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            var sample = 1
            while (opts.outWidth / sample > targetPx * 2 || opts.outHeight / sample > targetPx * 2) {
                sample *= 2
            }
            opts.inSampleSize = sample
            opts.inJustDecodeBounds = false
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null

            val ratio = decoded.height.toFloat() / decoded.width.coerceAtLeast(1).toFloat()
            val outW = targetPx.coerceAtLeast(48)
            val outH = (outW * ratio).roundToInt().coerceIn(48, targetPx * 2)
            val scaled = Bitmap.createScaledBitmap(decoded, outW, outH, true)
            if (scaled != decoded) decoded.recycle()
            scaled
        } catch (_: Exception) {
            null
        }
    }
}
