package com.example.sypayy.thumbnail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import com.example.sypayy.domain.ThumbnailBrushPoint
import com.example.sypayy.domain.ThumbnailBrushStroke
import com.example.sypayy.domain.ThumbnailMaskStroke
import org.junit.Test

class ThumbnailHistoryTest {
    @Test
    fun undoAndRedoRestorePreviousProjectSnapshots() {
        val history = ThumbnailHistory("original")
        history.push("text added")
        history.push("text moved")

        assertEquals("text moved", history.current)
        assertTrue(history.canUndo)
        assertEquals("text added", history.undo())
        assertEquals("original", history.undo())
        assertFalse(history.canUndo)
        assertEquals("text added", history.redo())
        assertEquals("text moved", history.redo())
        assertFalse(history.canRedo)
    }

    @Test
    fun pushingAfterUndoDiscardsTheRedoBranch() {
        val history = ThumbnailHistory(1)
        history.push(2)
        history.push(3)
        assertEquals(2, history.undo())
        history.push(4)
        assertEquals(4, history.current)
        assertFalse(history.canRedo)
        assertEquals(2, history.undo())
    }

    @Test
    fun historyIsBoundedToConfiguredCapacity() {
        val history = ThumbnailHistory(0, capacity = 3)
        history.push(1)
        history.push(2)
        history.push(3)
        assertEquals(3, history.current)
        assertEquals(2, history.undo())
        assertEquals(1, history.undo())
        assertFalse(history.canUndo)
    }
    @Test
    fun brushPointsAreClampedToTheCanvasBounds() {
        val point = ThumbnailBrushPoint(x = -0.4f, y = 1.7f).clamped()
        assertEquals(0f, point.x, 0f)
        assertEquals(1f, point.y, 0f)
    }

    @Test
    fun thumbnailBackgroundTransformDefaultsToUnmodifiedImage() {
        val project = com.example.sypayy.domain.ThumbnailProject()
        assertEquals(0f, project.backgroundRotationDegrees, 0f)
        assertEquals(1f, project.backgroundZoom, 0f)
        assertEquals(0f, project.backgroundOffsetX, 0f)
        assertEquals(0f, project.backgroundOffsetY, 0f)
    }

    @Test
    fun textBackgroundDefaultsToDisabledWithSafeStyleValues() {
        val text = com.example.sypayy.domain.ThumbnailElement.TextElement()
        assertFalse(text.backgroundEnabled)
        assertEquals(0xCC111827L, text.backgroundColorHex)
        assertEquals(24f, text.backgroundCornerRadiusPx, 0f)
        assertEquals(16f, text.backgroundPaddingPx, 0f)
    }

    @Test
    fun brushStrokeDefaultsToAPaintStrokeAndKeepsEraserModeExplicit() {
        val brush = ThumbnailBrushStroke(points = listOf(ThumbnailBrushPoint(0.2f, 0.4f)))
        val eraser = ThumbnailBrushStroke(
            points = listOf(ThumbnailBrushPoint(0.2f, 0.4f)),
            isEraser = true
        )
        assertFalse(brush.isEraser)
        assertTrue(eraser.isEraser)
        assertTrue(brush.widthFraction > 0f)
    }


    @Test
    fun textTypographyDefaultsToCenteredReadableLayout() {
        val text = com.example.sypayy.domain.ThumbnailElement.TextElement()
        assertEquals(com.example.sypayy.domain.ThumbnailTextAlignment.CENTER, text.textAlignment)
        assertEquals(0f, text.letterSpacing, 0f)
        assertEquals(1f, text.lineSpacingMultiplier, 0f)
        assertEquals(0f, text.lineSpacingExtraPx, 0f)
    }

    @Test
    fun textTypographyKeepsAlignmentAndSpacingSettingsInProjectModel() {
        val text = com.example.sypayy.domain.ThumbnailElement.TextElement(
            textAlignment = com.example.sypayy.domain.ThumbnailTextAlignment.END,
            letterSpacing = 0.08f,
            lineSpacingMultiplier = 1.25f,
            lineSpacingExtraPx = 6f
        )
        assertEquals(com.example.sypayy.domain.ThumbnailTextAlignment.END, text.textAlignment)
        assertEquals(0.08f, text.letterSpacing, 0f)
        assertEquals(1.25f, text.lineSpacingMultiplier, 0f)
        assertEquals(6f, text.lineSpacingExtraPx, 0f)
    }


    @Test
    fun canvasHitTestingSelectsTopmostVisibleElement() {
        val lower = com.example.sypayy.domain.ThumbnailElement.ShapeElement(
            id = "lower", normX = 0.5f, normY = 0.5f,
            widthFraction = 0.4f, heightFraction = 0.3f
        )
        val top = com.example.sypayy.domain.ThumbnailElement.StickerElement(
            id = "top", normX = 0.5f, normY = 0.5f, sizePx = 120f
        )
        val hidden = top.copy(id = "hidden", visible = false)
        assertEquals(
            "top",
            ThumbnailElementHitTest.findTopmostElementAt(
                listOf(lower, top, hidden), 0.5f, 0.5f, 1280, 720
            )
        )
    }

    @Test
    fun canvasHitTestingReturnsNullOutsideElementBounds() {
        val shape = com.example.sypayy.domain.ThumbnailElement.ShapeElement(
            id = "shape", normX = 0.5f, normY = 0.5f,
            widthFraction = 0.2f, heightFraction = 0.2f
        )
        assertEquals(
            null,
            ThumbnailElementHitTest.findTopmostElementAt(
                listOf(shape), 0.95f, 0.95f, 1280, 720
            )
        )
    }


    @Test
    fun canvasHitTestingAccountsForLayerRotation() {
        val shape = com.example.sypayy.domain.ThumbnailElement.ShapeElement(
            id = "rotated",
            normX = 0.5f,
            normY = 0.5f,
            widthFraction = 0.4f,
            heightFraction = 0.1f,
            rotationDegrees = 90f
        )
        assertEquals(
            "rotated",
            ThumbnailElementHitTest.findTopmostElementAt(
                listOf(shape), 0.5f, 0.6f, 1280, 720
            )
        )
    }

}
