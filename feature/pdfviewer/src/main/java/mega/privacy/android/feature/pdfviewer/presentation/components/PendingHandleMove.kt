package mega.privacy.android.feature.pdfviewer.presentation.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Keeps the last handle move that [send] could not deliver, because the page under its point is
 * not open yet, and delivers it on [retry], for example after the next draw pass. A newer move
 * replaces it, so that the selection ends at the last point of the finger.
 *
 * @param send Delivers a move, and returns false when its point maps to no open page yet
 */
internal class PendingHandleMove<T : Any>(private val send: (T) -> Boolean) {
    private var pending: T? = null

    /** Whether a move waits for its page, read by the text toolbar so that it does not show yet. */
    var isPending by mutableStateOf(false)
        private set

    fun offer(move: T) {
        update(move.takeUnless(send))
    }

    fun retry() {
        val move = pending ?: return
        if (send(move)) update(null)
    }

    fun clear() {
        update(null)
    }

    private fun update(move: T?) {
        pending = move
        isPending = move != null
    }
}
