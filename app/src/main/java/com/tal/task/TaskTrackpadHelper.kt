package com.tal.task

import kotlin.math.abs

/**
 * Pure, zero-allocation decision helper for 2D spacebar trackpad cursor gliding.
 * Keeps horizontal scrubbing crisp without accidental line jumps caused by natural thumb arc,
 * while enabling intentional vertical line switching inside the same spacebar gesture.
 */
object TaskTrackpadHelper {
    const val TRACKPAD_DIMMED_LABEL_ALPHA = 0.08f
    const val TRACKPAD_FADE_DURATION_MS = 140L
    const val VERTICAL_STEP_RATIO = 1.55f

    @JvmStatic
    fun computeVerticalStepThreshold(horizontalStepPx: Int): Int {
        val base = horizontalStepPx.coerceAtLeast(1)
        return (base * VERTICAL_STEP_RATIO).toInt().coerceAtLeast(base + 1)
    }

    /**
     * Evaluates whether a vertical cursor move should fire during spacebar glide.
     *
     * @param dX horizontal delta from anchor
     * @param dY vertical delta from anchor
     * @param horizontalStepPx base horizontal pointer step in px
     * @param inHorizontalSwipe whether horizontal cursor swipe is already active
     * @param inVerticalSwipe whether vertical cursor swipe is already active
     * @param elapsedSinceDownMs elapsed ms since ACTION_DOWN on spacebar
     * @param is2dCursorMode true when both horizontal and vertical space swipes map to MOVE_CURSOR
     * @return non-zero vertical steps to emit, or 0 if vertical movement should not fire yet
     */
    @JvmStatic
    fun resolveVerticalSteps(
        dX: Int,
        dY: Int,
        horizontalStepPx: Int,
        inHorizontalSwipe: Boolean,
        inVerticalSwipe: Boolean,
        elapsedSinceDownMs: Long,
        is2dCursorMode: Boolean
    ): Int {
        val stepPx = if (is2dCursorMode) computeVerticalStepThreshold(horizontalStepPx) else horizontalStepPx.coerceAtLeast(1)
        val stepsY = dY / stepPx
        if (stepsY == 0) return 0
        // Require vertical motion to dominate horizontal motion so curved thumb arcs do not jump lines.
        if (abs(dX) >= abs(dY)) return 0

        if (is2dCursorMode) {
            // Once already gliding horizontally or vertically, allow seamless 2D switching without lifting.
            // Before gliding begins, keep the 250 ms hold guard to prevent accidental triggers during fast typing.
            if (inVerticalSwipe || inHorizontalSwipe || elapsedSinceDownMs >= 250L) {
                return stepsY
            }
            return 0
        }

        if (!inHorizontalSwipe && (inVerticalSwipe || elapsedSinceDownMs >= 250L)) {
            return stepsY
        }
        return 0
    }

    /**
     * Evaluates whether a horizontal cursor move should fire during spacebar glide.
     */
    @JvmStatic
    fun resolveHorizontalSteps(
        dX: Int,
        dY: Int,
        horizontalStepPx: Int,
        inVerticalSwipe: Boolean,
        is2dCursorMode: Boolean
    ): Int {
        val stepPx = horizontalStepPx.coerceAtLeast(1)
        val stepsX = dX / stepPx
        if (stepsX == 0) return 0
        if (is2dCursorMode) {
            // Allow returning to horizontal movement even after moving vertically, as long as X dominates.
            if (!inVerticalSwipe || abs(dX) >= abs(dY)) {
                return stepsX
            }
            return 0
        }
        return if (!inVerticalSwipe) stepsX else 0
    }
}
