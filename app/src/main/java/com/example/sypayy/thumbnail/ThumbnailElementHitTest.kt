package com.example.sypayy.thumbnail

import com.example.sypayy.domain.ThumbnailElement
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Finds the topmost visible layer under a normalized canvas point.
 * Bounds are estimated from each element's editable geometry; final rendering
 * remains owned by ThumbnailEngine.
 */
object ThumbnailElementHitTest {

    fun findTopmostElementAt(
        elements: List<ThumbnailElement>,
        xFraction: Float,
        yFraction: Float,
        canvasWidth: Int,
        canvasHeight: Int
    ): String? {
        if (canvasWidth <= 0 || canvasHeight <= 0) return null
        val px = xFraction.coerceIn(0f, 1f) * canvasWidth
        val py = yFraction.coerceIn(0f, 1f) * canvasHeight

        return elements.asReversed().firstOrNull { element ->
            if (!element.visible) return@firstOrNull false
            val centerX = element.normX.coerceIn(0f, 1f) * canvasWidth
            val centerY = element.normY.coerceIn(0f, 1f) * canvasHeight
            val dx = px - centerX
            val dy = py - centerY
            val radians = Math.toRadians(element.rotationDegrees.toDouble())
            val localX = dx * cos(radians) + dy * sin(radians)
            val localY = -dx * sin(radians) + dy * cos(radians)
            val (halfWidth, halfHeight) = bounds(element, canvasWidth, canvasHeight)
            abs(localX) <= halfWidth && abs(localY) <= halfHeight
        }?.id
    }

    private fun bounds(
        element: ThumbnailElement,
        canvasWidth: Int,
        canvasHeight: Int
    ): Pair<Float, Float> = when (element) {
        is ThumbnailElement.TextElement -> {
            val fontSize = element.fontSizePx.coerceIn(28f, 240f)
            val lines = element.text.ifBlank { " " }.lines()
            val longestLine = lines.maxOfOrNull { it.length } ?: 1
            val padding = if (element.backgroundEnabled) {
                element.backgroundPaddingPx.coerceIn(0f, 64f)
            } else {
                0f
            }
            val width = min(
                canvasWidth * 0.88f,
                max(fontSize, longestLine * fontSize * 0.62f) + padding * 2f
            )
            val height = max(fontSize, lines.size * fontSize * 1.3f) + padding * 2f
            (width / 2f) to (height / 2f)
        }
        is ThumbnailElement.ShapeElement ->
            (element.widthFraction.coerceIn(0.02f, 1f) * canvasWidth / 2f) to
                (element.heightFraction.coerceIn(0.02f, 1f) * canvasHeight / 2f)
        is ThumbnailElement.StickerElement -> {
            val size = element.sizePx.coerceIn(16f, 512f)
            (size / 2f) to (size / 2f)
        }
    }
}
