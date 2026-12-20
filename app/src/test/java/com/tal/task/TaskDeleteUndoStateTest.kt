package com.tal.task

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskDeleteUndoStateTest {

    @Test
    fun captureAndConsume_restoresExactDeletedTextOnce() {
        val state = TaskDeleteUndoState()
        assertFalse(state.hasPendingUndo)

        assertTrue(state.capture("palavra apagada "))
        assertTrue(state.hasPendingUndo)
        assertEquals("palavra apagada ", state.pendingText)

        assertEquals("palavra apagada ", state.consume())
        assertFalse(state.hasPendingUndo)
        assertNull(state.consume())
    }

    @Test
    fun dismiss_clearsPendingSnapshot() {
        val state = TaskDeleteUndoState()
        assertTrue(state.capture("texto"))
        state.dismiss()
        assertFalse(state.hasPendingUndo)
        assertNull(state.consume())
    }

    @Test
    fun capture_ignoresNullOrEmptyAndClearsPreviousSnapshot() {
        val state = TaskDeleteUndoState()
        assertTrue(state.capture("primeiro"))
        assertFalse(state.capture(""))
        assertFalse(state.hasPendingUndo)

        assertTrue(state.capture("segundo"))
        assertFalse(state.capture(null))
        assertFalse(state.hasPendingUndo)
    }

    @Test
    fun capture_rejectsOversizedPayload() {
        val state = TaskDeleteUndoState(maxChars = 16)
        assertFalse(state.capture("0123456789abcdefg"))
        assertFalse(state.hasPendingUndo)
        assertTrue(state.capture("0123456789abcdef"))
        assertEquals("0123456789abcdef", state.consume())
    }

    @Test
    fun repeatedDeleteSwipe_overwritesWithLatestDeletedText() {
        val state = TaskDeleteUndoState()
        assertTrue(state.capture("antigo"))
        assertTrue(state.capture("recente"))
        assertEquals("recente", state.consume())
    }
}
