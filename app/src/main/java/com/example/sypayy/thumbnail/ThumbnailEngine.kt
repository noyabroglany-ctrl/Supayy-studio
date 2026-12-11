package com.example.sypayy.thumbnail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.sypayy.domain.FilterPreset
import com.example.sypayy.domain.ThumbnailElement
import com.example.sypayy.domain.ThumbnailBrushStroke
import com.example.sypayy.domain.ThumbnailMaskStroke
import com.example.sypayy.domain.ThumbnailProject
import com.example.sypayy.domain.ThumbnailShapeType
import com.example.sypayy.domain.ThumbnailTextAlignment
import com.example.sypayy.text.OverlayBitmapRenderer
import com.example.sypayy.utils.StorageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

enum class ThumbnailExportFormat(val label: String, val ext: String, val mimeType: String) {
    PNG("PNG (Lossless)", "png", "image/png"),
    JPEG("JPEG (YouTube <2MB)", "jpg", "image/jpeg")
}

class ThumbnailEngine(private val context: Context) {

    companion object {
        const val THUMBNAIL_WIDTH = 1280
        const val THUMBNAIL_HEIGHT = 720
    }

    suspend fun extractFrameFromVideo(uriString: String, timeMs: Long): Bitmap? = withContext(Dispatchers.IO) {
        val uri = Uri.parse(uriString)
        val retriever = MediaMetadataRetriever()
        try {
            if (uri.scheme == "file" && uri.path != null) {
                retriever.setDataSource(uri.path)
            } else {
                retriever.setDataSource(context, uri)
            }
            val timeUs = (timeMs.coerceAtLeast(0L) * 1000L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    THUMBNAIL_WIDTH,
                    THUMBNAIL_HEIGHT
                )
            } else {
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun renderThumbnailBitmap(project: ThumbnailProject): Bitmap = withContext(Dispatchers.IO) {
        val output = Bitmap.createBitmap(THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        // 1. Draw the studio backdrop first. Masked photo pixels reveal this layer.
        val backdropPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, THUMBNAIL_WIDTH.toFloat(), THUMBNAIL_HEIGHT.toFloat(),
                intArrayOf(Color.parseColor("#18122B"), Color.parseColor("#2E1A47"), Color.parseColor("#0F2027")),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            colorFilter = ColorMatrixColorFilter(buildColorMatrix(project))
        }
        canvas.drawRect(0f, 0f, THUMBNAIL_WIDTH.toFloat(), THUMBNAIL_HEIGHT.toFloat(), backdropPaint)

        val bgBitmap = loadBackgroundBitmap(project)
        if (bgBitmap != null) {
            val srcAspect = bgBitmap.width.toFloat() / bgBitmap.height.coerceAtLeast(1)
            val dstAspect = THUMBNAIL_WIDTH.toFloat() / THUMBNAIL_HEIGHT
            val srcRect = if (srcAspect > dstAspect) {
                val cropW = (bgBitmap.height * dstAspect).toInt()
                val left = ((bgBitmap.width - cropW) / 2).coerceAtLeast(0)
                Rect(left, 0, left + cropW, bgBitmap.height)
            } else {
                val cropH = (bgBitmap.width / dstAspect).toInt()
                val top = ((bgBitmap.height - cropH) / 2).coerceAtLeast(0)
                Rect(0, top, bgBitmap.width, top + cropH)
            }
            val backgroundLayerSave = canvas.saveLayer(
                0f, 0f, THUMBNAIL_WIDTH.toFloat(), THUMBNAIL_HEIGHT.toFloat(), null
            )
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(buildColorMatrix(project))
            }
            canvas.save()
            canvas.translate(
                THUMBNAIL_WIDTH / 2f + project.backgroundOffsetX.coerceIn(-1f, 1f) * THUMBNAIL_WIDTH,
                THUMBNAIL_HEIGHT / 2f + project.backgroundOffsetY.coerceIn(-1f, 1f) * THUMBNAIL_HEIGHT
            )
            val rotation = ((project.backgroundRotationDegrees % 360f) + 360f) % 360f
            canvas.rotate(rotation)
            val isQuarterTurn = kotlin.math.abs(rotation - 90f) < 0.1f ||
                kotlin.math.abs(rotation - 270f) < 0.1f
            val rotationFill = if (isQuarterTurn) {
                THUMBNAIL_WIDTH.toFloat() / THUMBNAIL_HEIGHT
            } else {
                1f
            }
            val zoom = project.backgroundZoom.coerceIn(1f, 3f) * rotationFill
            canvas.scale(zoom, zoom)
            canvas.translate(-THUMBNAIL_WIDTH / 2f, -THUMBNAIL_HEIGHT / 2f)
            canvas.drawBitmap(bgBitmap, srcRect, Rect(0, 0, THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT), bgPaint)
            canvas.restore()

            // Clear only the photo layer; the studio backdrop remains underneath.
            project.backgroundMaskStrokes.forEach { stroke ->
                drawBackgroundMaskStroke(canvas, stroke)
            }
            canvas.restoreToCount(backgroundLayerSave)
            if (!bgBitmap.isRecycled) bgBitmap.recycle()
        }

        // Subtle dark vignette for text contrast
        val vignettePaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, THUMBNAIL_HEIGHT.toFloat(),
                intArrayOf(Color.argb(40, 0, 0, 0), Color.TRANSPARENT, Color.argb(120, 0, 0, 0)),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, THUMBNAIL_WIDTH.toFloat(), THUMBNAIL_HEIGHT.toFloat(), vignettePaint)

        // Draw brush strokes on an isolated transparent layer so the eraser
        // removes paint marks without cutting holes through the photo itself.
        if (project.brushStrokes.isNotEmpty()) {
            val paintLayer = Bitmap.createBitmap(THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT, Bitmap.Config.ARGB_8888)
            val paintCanvas = Canvas(paintLayer)
            project.brushStrokes.forEach { stroke ->
                drawBrushStroke(paintCanvas, stroke)
            }
            canvas.drawBitmap(paintLayer, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG))
            paintLayer.recycle()
        }

        // 2. Render Elements in Layer Order
        for (el in project.elements) {
            if (!el.visible) continue
            when (el) {
                is ThumbnailElement.ShapeElement -> drawShape(canvas, el)
                is ThumbnailElement.StickerElement -> drawSticker(canvas, el)
                is ThumbnailElement.TextElement -> drawText(canvas, el)
            }
        }

        output
    }

    suspend fun exportThumbnailToFile(
        project: ThumbnailProject,
        format: ThumbnailExportFormat
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val bmp = renderThumbnailBitmap(project)
            val safe = project.title.replace(Regex("[^A-Za-z0-9_\\-]"), "_").ifBlank { "thumbnail" }
            val dir = File(StorageUtils.getThumbnailsDir(context), "exports").apply { mkdirs() }
            val outFile = File(dir, "${safe}_${THUMBNAIL_WIDTH}x${THUMBNAIL_HEIGHT}.${format.ext}")
            FileOutputStream(outFile).use { out ->
                val compressFmt = if (format == ThumbnailExportFormat.PNG) {
                    Bitmap.CompressFormat.PNG
                } else {
                    Bitmap.CompressFormat.JPEG
                }
                bmp.compress(compressFmt, 92, out)
            }
            if (!bmp.isRecycled) bmp.recycle()
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun copyFileToUri(sourceFile: File, destUri: Uri): Boolean {
        return try {
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                FileInputStream(sourceFile).use { input -> input.copyTo(out) }
            } != null
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun loadBackgroundBitmap(project: ThumbnailProject): Bitmap? {
        val uriStr = project.backgroundUriString ?: return null
        if (project.backgroundIsVideo) {
            return extractFrameFromVideo(uriStr, project.backgroundFrameTimeMs)
        }
        val uri = Uri.parse(uriStr)
        return try {
            if (uri.scheme == "file" && uri.path != null) {
                BitmapFactory.decodeFile(uri.path)
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun buildColorMatrix(project: ThumbnailProject): ColorMatrix {
        val cm = ColorMatrix()
        when (project.backgroundFilter) {
            FilterPreset.ORIGINAL -> Unit
            FilterPreset.BW -> cm.setSaturation(0f)
            FilterPreset.WARM -> cm.postConcat(ColorMatrix().apply { setScale(1.12f, 1.02f, 0.88f, 1f) })
            FilterPreset.COLD -> cm.postConcat(ColorMatrix().apply { setScale(0.90f, 1.0f, 1.14f, 1f) })
            FilterPreset.CINEMATIC -> cm.postConcat(ColorMatrix().apply { setScale(0.95f, 1.02f, 1.08f, 1f) })
            FilterPreset.DRAMATIC -> cm.setSaturation(0.85f)
            else -> cm.setSaturation(1.1f)
        }
        val sat = (1f + project.saturation).coerceIn(0f, 2f)
        if (sat != 1f) {
            cm.postConcat(ColorMatrix().apply { setSaturation(sat) })
        }
        val cScale = (1f + project.contrast * 0.6f).coerceIn(0.4f, 1.8f)
        val cTrans = (1f - cScale) * 127.5f + project.brightness * 90f
        cm.postConcat(
            ColorMatrix(
                floatArrayOf(
                    cScale, 0f, 0f, 0f, cTrans,
                    0f, cScale, 0f, 0f, cTrans,
                    0f, 0f, cScale, 0f, cTrans,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        return cm
    }

    private fun drawBrushStroke(canvas: Canvas, stroke: ThumbnailBrushStroke) {
        if (stroke.points.isEmpty()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = (stroke.widthFraction.coerceIn(0.002f, 0.12f) * THUMBNAIL_WIDTH)
                .coerceAtLeast(2f)
            if (stroke.isEraser) {
                color = Color.TRANSPARENT
                xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            } else {
                color = stroke.colorHex.toInt()
            }
        }
        val path = Path()
        val first = stroke.points.first().clamped()
        path.moveTo(first.x * THUMBNAIL_WIDTH, first.y * THUMBNAIL_HEIGHT)
        if (stroke.points.size == 1) {
            val radius = paint.strokeWidth / 2f
            canvas.drawCircle(first.x * THUMBNAIL_WIDTH, first.y * THUMBNAIL_HEIGHT, radius, Paint(paint).apply {
                style = Paint.Style.FILL
            })
        } else {
            stroke.points.drop(1).forEach { point ->
                val p = point.clamped()
                path.lineTo(p.x * THUMBNAIL_WIDTH, p.y * THUMBNAIL_HEIGHT)
            }
            canvas.drawPath(path, paint)
        }
    }

    private fun drawBackgroundMaskStroke(canvas: Canvas, stroke: ThumbnailMaskStroke) {
        val normalized = stroke.normalized()
        if (normalized.points.isEmpty()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            color = Color.TRANSPARENT
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = (normalized.widthFraction * THUMBNAIL_WIDTH).coerceAtLeast(2f)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
        val first = normalized.points.first()
        val x = first.x * THUMBNAIL_WIDTH
        val y = first.y * THUMBNAIL_HEIGHT
        if (normalized.points.size == 1) {
            canvas.drawCircle(
                x, y, paint.strokeWidth / 2f,
                Paint(paint).apply { style = Paint.Style.FILL }
            )
            return
        }
        val path = Path().apply {
            moveTo(x, y)
            normalized.points.drop(1).forEach { point ->
                lineTo(point.x * THUMBNAIL_WIDTH, point.y * THUMBNAIL_HEIGHT)
            }
        }
        canvas.drawPath(path, paint)
    }

    private fun drawShape(canvas: Canvas, el: ThumbnailElement.ShapeElement) {
        val cx = el.normX.coerceIn(0f, 1f) * THUMBNAIL_WIDTH
        val cy = el.normY.coerceIn(0f, 1f) * THUMBNAIL_HEIGHT
        val w = el.widthFraction.coerceIn(0.05f, 0.95f) * THUMBNAIL_WIDTH
        val h = el.heightFraction.coerceIn(0.05f, 0.95f) * THUMBNAIL_HEIGHT
        val rect = RectF(-w / 2f, -h / 2f, w / 2f, h / 2f)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = el.fillColorHex.toInt()
            alpha = (Color.alpha(el.fillColorHex.toInt()) * el.opacity).toInt().coerceIn(0, 255)
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = el.borderWidthPx
            color = el.borderColorHex.toInt()
            alpha = (el.opacity * 255).toInt().coerceIn(0, 255)
        }

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(el.rotationDegrees)
        when (el.shapeType) {
            ThumbnailShapeType.RECTANGLE -> {
                canvas.drawRoundRect(rect, 18f, 18f, fillPaint)
                if (el.borderWidthPx > 0f) canvas.drawRoundRect(rect, 18f, 18f, strokePaint)
            }
            ThumbnailShapeType.PILL_BADGE -> {
                val radius = h / 2f
                canvas.drawRoundRect(rect, radius, radius, fillPaint)
                if (el.borderWidthPx > 0f) canvas.drawRoundRect(rect, radius, radius, strokePaint)
            }
            ThumbnailShapeType.CIRCLE -> {
                val r = minOf(w, h) / 2f
                canvas.drawCircle(0f, 0f, r, fillPaint)
                if (el.borderWidthPx > 0f) canvas.drawCircle(0f, 0f, r, strokePaint)
            }
            ThumbnailShapeType.ARROW_ACCENT -> {
                val path = Path().apply {
                    moveTo(-w * 0.45f, -h * 0.18f)
                    lineTo(w * 0.12f, -h * 0.18f)
                    lineTo(w * 0.12f, -h * 0.48f)
                    lineTo(w * 0.48f, 0f)
                    lineTo(w * 0.12f, h * 0.48f)
                    lineTo(w * 0.12f, h * 0.18f)
                    lineTo(-w * 0.45f, h * 0.18f)
                    close()
                }
                canvas.drawPath(path, fillPaint)
                if (el.borderWidthPx > 0f) canvas.drawPath(path, strokePaint)
            }
        }
        canvas.restore()
    }

    private fun drawSticker(canvas: Canvas, el: ThumbnailElement.StickerElement) {
        val cx = el.normX.coerceIn(0f, 1f) * THUMBNAIL_WIDTH
        val cy = el.normY.coerceIn(0f, 1f) * THUMBNAIL_HEIGHT
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = el.sizePx.coerceIn(48f, 360f)
            textAlign = Paint.Align.CENTER
            alpha = (el.opacity * 255).toInt().coerceIn(0, 255)
        }
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(el.rotationDegrees)
        val yOffset = (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(el.emoji, 0f, -yOffset, paint)
        canvas.restore()
    }

    private fun drawText(canvas: Canvas, el: ThumbnailElement.TextElement) {
        val cx = el.normX.coerceIn(0f, 1f) * THUMBNAIL_WIDTH
        val cy = el.normY.coerceIn(0f, 1f) * THUMBNAIL_HEIGHT
        val text = el.text.ifBlank { " " }
        val maxW = (THUMBNAIL_WIDTH * 0.88f).toInt()
        val typeface = OverlayBitmapRenderer.resolveTypeface(context, el.font)
        val alphaVal = (el.opacity * 255).toInt().coerceIn(0, 255)

        val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = el.fontSizePx.coerceIn(28f, 240f)
            color = el.colorHex.toInt()
            alpha = alphaVal
            if (el.shadowEnabled) setShadowLayer(12f, 5f, 5f, Color.argb(200, 0, 0, 0))
        }
        val layout = buildTextLayout(text, fillPaint, maxW, el)

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(el.rotationDegrees)
        canvas.translate(-maxW / 2f, -layout.height / 2f)

        if (el.backgroundEnabled) {
            val lineLeft = (0 until layout.lineCount).minOfOrNull { layout.getLineLeft(it) } ?: 0f
            val lineRight = (0 until layout.lineCount).maxOfOrNull { layout.getLineRight(it) } ?: 0f
            val padding = el.backgroundPaddingPx.coerceIn(0f, 64f)
            val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = el.backgroundColorHex.toInt()
                alpha = (Color.alpha(el.backgroundColorHex.toInt()) * el.opacity).toInt().coerceIn(0, 255)
                style = Paint.Style.FILL
            }
            val backgroundRect = RectF(
                lineLeft - padding,
                -padding,
                lineRight + padding,
                layout.height + padding
            )
            canvas.drawRoundRect(
                backgroundRect,
                el.backgroundCornerRadiusPx.coerceIn(0f, 96f),
                el.backgroundCornerRadiusPx.coerceIn(0f, 96f),
                backgroundPaint
            )
        }

        if (el.outlineWidthPx > 0f) {
            val strokePaint = TextPaint(fillPaint).apply {
                style = Paint.Style.STROKE
                strokeWidth = el.outlineWidthPx
                color = el.outlineColorHex.toInt()
                clearShadowLayer()
            }
            buildTextLayout(text, strokePaint, maxW, el).draw(canvas)
        }
        layout.draw(canvas)
        canvas.restore()
    }

    private fun buildTextLayout(
        text: String,
        paint: TextPaint,
        maxWidth: Int,
        element: ThumbnailElement.TextElement
    ): StaticLayout {
        paint.letterSpacing = element.letterSpacing.coerceIn(-0.1f, 0.3f)
        val alignment = when (element.textAlignment) {
            ThumbnailTextAlignment.START -> Layout.Alignment.ALIGN_NORMAL
            ThumbnailTextAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
            ThumbnailTextAlignment.END -> Layout.Alignment.ALIGN_OPPOSITE
        }
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, maxWidth)
            .setAlignment(alignment)
            .setLineSpacing(
                element.lineSpacingExtraPx.coerceIn(-20f, 80f),
                element.lineSpacingMultiplier.coerceIn(0.5f, 2.5f)
            )
            .build()
    }
}
