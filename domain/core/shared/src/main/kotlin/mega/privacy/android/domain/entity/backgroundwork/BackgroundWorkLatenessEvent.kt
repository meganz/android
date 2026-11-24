package mega.privacy.android.domain.entity.backgroundwork

import kotlin.time.Duration

/**
 * The lateness of one background work run, stored until the app reports it to analytics.
 *
 * @property lateness Null when it cannot be calculated, for example after a reboot.
 * @property isCounted True when the run counted towards the background restriction prompt.
 * @property longLateCount The number of counted runs in the current window, after this run.
 */
data class BackgroundWorkLatenessEvent(
    val kind: BackgroundWorkKind,
    val lateness: Duration?,
    val isCounted: Boolean,
    val longLateCount: Int,
    val conditions: BackgroundWorkRunConditions,
    val isReboot: Boolean,
    val isAppUpdate: Boolean,
    val isRetry: Boolean,
    val isPreviousRunUnfinished: Boolean,
)
