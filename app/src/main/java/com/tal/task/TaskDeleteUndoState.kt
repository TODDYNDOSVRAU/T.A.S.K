package com.tal.task

/**
 * Pure, single-shot undo buffer for text deleted via Backspace swipe.
 * Captures the exact selected text before deletion, restores it once on tap,
 * and discards itself immediately on the next regular key input or field change.
 */
class TaskDeleteUndoState(
    private val maxChars: Int = DEFAULT_MAX_CHARS
) {
    private var deletedText: String? = null

    val hasPendingUndo: Boolean
        get() = !deletedText.isNullOrEmpty()

    val pendingText: String?
        get() = deletedText

    /**
     * Captures deleted text from a Backspace swipe.
     * Returns true when undo should be offered.
     */
    fun capture(text: CharSequence?): Boolean {
        if (text.isNullOrEmpty()) {
            deletedText = null
            return false
        }
        val captured = text.toString()
        if (captured.length > maxChars) {
            deletedText = null
            return false
        }
        deletedText = captured
        return true
    }

    /**
     * Consumes and returns the captured text once; subsequent calls return null.
     */
    fun consume(): String? {
        val text = deletedText
        deletedText = null
        return text
    }

    /**
     * Discards any pending undo snapshot (e.g. when typing resumes or focus leaves).
     */
    fun dismiss() {
        deletedText = null
    }

    companion object {
        const val DEFAULT_MAX_CHARS = 4096
    }
}
