package mega.privacy.android.domain.entity.backgroundwork

import kotlin.time.Duration

/**
 * How late a run started compared with [dueAt]. Both values are null when they cannot be
 * calculated. [reference] is the end of the previous run, or its start if [isPreviousRunUnfinished].
 * A run with any [skipReasons] is logged but never counted as late.
 */
data class BackgroundWorkLateness(
    val dueAt: Long?,
    val lateness: Duration?,
    val reference: Long?,
    val isPreviousRunUnfinished: Boolean,
    val skipReasons: Set<BackgroundWorkLatenessSkipReason>,
)
