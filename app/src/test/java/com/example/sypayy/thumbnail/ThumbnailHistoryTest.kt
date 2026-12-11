package com.example.sypayy.thumbnail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
}
