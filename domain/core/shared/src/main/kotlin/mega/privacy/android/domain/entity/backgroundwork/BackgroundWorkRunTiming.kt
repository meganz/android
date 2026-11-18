package mega.privacy.android.domain.entity.backgroundwork

import kotlin.time.Duration

/**
 * When the work of one [BackgroundWorkKind] was last scheduled, started and finished. Values ending
 * in `At` are wall-clock milliseconds; `ElapsedRealtime` values come from `elapsedRealtime`.
 * [firstRunDelay] counts from [lastScheduledAt], [interval] from the end of a run, and
 * [isScheduled] is false after a cancel.
 */
data class BackgroundWorkRunTiming(
    val isScheduled: Boolean,
    val lastScheduledAt: Long?,
    val firstRunDelay: Duration,
    val interval: Duration,
    val lastStartedAt: Long?,
    val lastStartedElapsedRealtime: Long?,
    val bootCount: Int?,
    val appVersionCode: Long?,
    val lastFinishedAt: Long?,
    val lastFinishedElapsedRealtime: Long?,
)
