package mega.privacy.android.shared.nodes.paging

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * What a screen tells its [NodeListPager] while a page query runs. The screen owns one of these
 * for as long as it is open and hands it to every [NodeListPager.run], so a pager that was
 * replaced by a new query cannot be addressed any more.
 *
 * Each input keeps only the latest signal and never suspends the caller, so reporting from a
 * fling or a repeated tap is free. They are separate flows because a burst of viewport reports
 * must not be able to swallow a pending retry.
 */
class NodeListPagerInputs {

    internal val visibleRanges = conflated<IntRange>()

    internal val retries = conflated<Unit>()

    /**
     * The item indices on screen. Rows up to the last one plus the prefetch distance are loaded;
     * only the latest range matters, so a fling may report as many as it likes.
     */
    fun onVisibleRangeChanged(range: IntRange) {
        visibleRanges.tryEmit(range)
    }

    /**
     * Asks for a failed page again. Nothing retries by itself: a larger visible range, a change
     * to the folder or this does.
     */
    fun retry() {
        retries.tryEmit(Unit)
    }

    private fun <T> conflated() = MutableSharedFlow<T>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
}
