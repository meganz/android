package mega.privacy.android.data.gateway.preferences

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLatenessEvent
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunStart
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunTiming
import kotlin.time.Duration

/**
 * Stores the run timing of background work. Every method that reads and then writes a value does
 * both in one write, so that a run start and a cancel at the same time cannot lose a value.
 */
interface BackgroundWorkRunTimingPreferenceGateway {

    /**
     * Marks [kind] as scheduled and sets the time of the new request to the current time.
     */
    suspend fun recordScheduled(kind: BackgroundWorkKind, firstRunDelay: Duration, interval: Duration)

    /**
     * Marks [kind] as not scheduled, if a record exists.
     */
    suspend fun recordCancelled(kind: BackgroundWorkKind)

    /**
     * Writes the start values and marks [kind] as scheduled, if a record exists.
     * Returns the record from before.
     */
    suspend fun recordRunStart(
        kind: BackgroundWorkKind,
        start: BackgroundWorkRunStart,
    ): BackgroundWorkRunTiming?

    /**
     * Writes the end values, if a record exists.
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
     * Removes every stored value.
     */
    suspend fun clearAll()

    /**
     * Adds one to the count of the current [window], or starts a new window, and returns the count.
     */
    suspend fun incrementLongLateCount(now: Long, window: Duration): Int

    /**
     * Returns the count of the current [window], or 0 if the window has ended.
     */
    suspend fun getLongLateCount(now: Long, window: Duration): Int

    /**
     * Monitors when the background restriction prompt was last dismissed.
     */
    fun monitorPromptDismissedAt(): Flow<Long?>

    /**
     * Sets when the background restriction prompt was dismissed.
     */
    suspend fun setPromptDismissedAt(timestamp: Long)

    /**
     * Appends [event] and keeps at most the newest [limit] events, in one edit.
     */
    suspend fun addPendingLatenessEvent(event: BackgroundWorkLatenessEvent, limit: Int)

    /**
     * Returns the stored events and removes them in one edit.
     */
    suspend fun takePendingLatenessEvents(): List<BackgroundWorkLatenessEvent>

    /**
     * Monitors the stored events.
     */
    fun monitorPendingLatenessEvents(): Flow<List<BackgroundWorkLatenessEvent>>
}
