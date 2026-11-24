package mega.privacy.android.domain.repository

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLatenessEvent
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunStart
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunTiming
import kotlin.time.Duration

/**
 * Stores when background work was scheduled and when it ran, to find runs that the system delayed.
 */
interface BackgroundWorkRunTimingRepository {

    /**
     * Records that a new request for [kind] was enqueued now.
     */
    suspend fun recordScheduled(kind: BackgroundWorkKind, firstRunDelay: Duration, interval: Duration)

    /**
     * Records that the work of [kind] was cancelled.
     */
    suspend fun recordCancelled(kind: BackgroundWorkKind)

    /**
     * Writes the start values of a run and marks the work as scheduled, in one write. Without a
     * record nothing is written, because the schedule values that the next run needs are unknown.
     *
     * @return The record as it was before this write, or null if there was no record.
     */
    suspend fun recordRunStart(
        kind: BackgroundWorkKind,
        start: BackgroundWorkRunStart,
    ): BackgroundWorkRunTiming?

    /**
     * Writes the end values of the current run, if a record exists.
     */
    suspend fun recordRunEnd(
        kind: BackgroundWorkKind,
        finishedAt: Long,
        finishedElapsedRealtime: Long,
    )

    /**
     * Removes the record of [kind].
     */
    suspend fun clearRunTiming(kind: BackgroundWorkKind)

    /**
     * Removes every stored value: the record of each kind, the long-late count and the time the
     * prompt was dismissed.
     */
    suspend fun clearAll()

    /**
     * Counts one more long-late run in the current 7-day window and returns the new count.
     * A new window starts when the current one has ended.
     */
    suspend fun incrementLongLateCount(now: Long): Int

    /**
     * Returns the number of long-late runs in the current 7-day window, or 0 if it has ended.
     */
    suspend fun getLongLateCount(now: Long): Int

    /**
     * Monitors when the user last dismissed the background restriction prompt.
     */
    fun monitorPromptDismissedAt(): Flow<Long?>

    /**
     * Sets when the user dismissed the background restriction prompt.
     */
    suspend fun setPromptDismissedAt(timestamp: Long)

    /**
     * Stores [event] until it is taken. The oldest events are dropped above the limit.
     */
    suspend fun addPendingLatenessEvent(event: BackgroundWorkLatenessEvent)

    /**
     * Returns the stored events and removes them in one edit.
     */
    suspend fun takePendingLatenessEvents(): List<BackgroundWorkLatenessEvent>

    /**
     * Monitors the stored events. It emits the current events on collection.
     */
    fun monitorPendingLatenessEvents(): Flow<List<BackgroundWorkLatenessEvent>>
}
