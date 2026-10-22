package mega.privacy.android.feature.sync.domain.entity.progress

/** What a sync card says about one sync. */
internal sealed interface SyncCardStatus {

    /** Nothing is left to do. */
    data object UpToDate : SyncCardStatus

    /** The sync scans, starts or waits for its first stats, with nothing pending. */
    data object Scanning : SyncCardStatus

    /** Files are pending. */
    data object Updating : SyncCardStatus

    /**
     * The sync is suspended.
     *
     * @property cause Why the sync is suspended
     */
    data class Paused(val cause: SyncPauseCause) : SyncCardStatus

    /**
     * The sync has stalled issues.
     *
     * @property issueCount The number of stalled issues of this sync
     */
    data class CantSync(val issueCount: Int) : SyncCardStatus

    /** The SDK reports an error for the sync. */
    data object Error : SyncCardStatus

    /** The sync is disabled. */
    data object Disabled : SyncCardStatus
}
