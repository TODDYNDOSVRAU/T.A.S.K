package com.tal.task

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskTrackpadHelperTest {

    @Test
    fun verticalThreshold_isLargerThanHorizontalStep() {
        val stepX = 30
        val stepY = TaskTrackpadHelper.computeVerticalStepThreshold(stepX)
        assertTrue("Vertical threshold must exceed horizontal step", stepY > stepX)
        assertEquals(46, stepY)
    }

    @Test
    fun resolveVerticalSteps_respectsHoldGuardBeforeSwipeStarts() {
        val stepX = 30
        // Before 250 ms hold, vertical swipe does not activate from idle
        assertEquals(
            0,
            TaskTrackpadHelper.resolveVerticalSteps(
                dX = 4, dY = -60, horizontalStepPx = stepX,
                inHorizontalSwipe = false, inVerticalSwipe = false,
                elapsedSinceDownMs = 120L, is2dCursorMode = true
            )
        )
        // After 250 ms hold, vertical swipe activates cleanly
        assertEquals(
            -1,
            TaskTrackpadHelper.resolveVerticalSteps(
                dX = 4, dY = -60, horizontalStepPx = stepX,
                inHorizontalSwipe = false, inVerticalSwipe = false,
                elapsedSinceDownMs = 260L, is2dCursorMode = true
            )
        )
    }

    @Test
    fun resolve2dCursor_allowsSeamlessAxisSwitchingWithoutLifting() {
        val stepX = 30
        // Already gliding horizontally -> deliberate vertical move switches cleanly to vertical
        assertEquals(
            1,
            TaskTrackpadHelper.resolveVerticalSteps(
                dX = 10, dY = 55, horizontalStepPx = stepX,
                inHorizontalSwipe = true, inVerticalSwipe = false,
                elapsedSinceDownMs = 180L, is2dCursorMode = true
            )
        )
        // Already moving vertically -> deliberate horizontal move switches cleanly to horizontal
        assertEquals(
            -2,
            TaskTrackpadHelper.resolveHorizontalSteps(
                dX = -65, dY = 12, horizontalStepPx = stepX,
                inVerticalSwipe = true, is2dCursorMode = true
            )
        )
    }

    @Test
    fun resolveVerticalSteps_rejectsThumbArcWhenHorizontalDominates() {
        val stepX = 30
        assertEquals(
            0,
            TaskTrackpadHelper.resolveVerticalSteps(
                dX = 60, dY = 50, horizontalStepPx = stepX,
                inHorizontalSwipe = true, inVerticalSwipe = false,
                elapsedSinceDownMs = 400L, is2dCursorMode = true
            )
        )
    }

    @Test
    fun non2dMode_keepsAxesLockedAsBefore() {
        val stepX = 30
        assertEquals(
            0,
            TaskTrackpadHelper.resolveVerticalSteps(
                dX = 0, dY = -60, horizontalStepPx = stepX,
                inHorizontalSwipe = true, inVerticalSwipe = false,
                elapsedSinceDownMs = 400L, is2dCursorMode = false
            )
        )
        assertEquals(
            0,
            TaskTrackpadHelper.resolveHorizontalSteps(
                dX = 60, dY = 0, horizontalStepPx = stepX,
                inVerticalSwipe = true, is2dCursorMode = false
            )
        )
    }
}
