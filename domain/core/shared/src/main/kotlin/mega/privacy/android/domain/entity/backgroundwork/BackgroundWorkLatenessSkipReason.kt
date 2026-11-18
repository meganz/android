package mega.privacy.android.domain.entity.backgroundwork

/**
 * Why a background work run is logged but not counted as late.
 */
enum class BackgroundWorkLatenessSkipReason {
    /**
     * No run timing was recorded before this run.
     */
    NoRecord,

    /**
     * The work was cancelled, so no run was due.
     */
    NotScheduled,

    /**
     * The device restarted after the previous run.
     */
    Reboot,

    /**
     * The app was updated after the previous run.
     */
    AppUpdate,

    /**
     * The user force-stopped the app, so the system did not run the work until the next launch.
     */
    ForceStop,

    /**
     * The run is a retry, so its start time follows the backoff policy and not the schedule.
     */
    Retry,

    /**
     * The run started before its due time.
     */
    Early,
}
