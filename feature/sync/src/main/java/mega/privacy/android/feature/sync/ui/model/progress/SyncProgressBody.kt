package mega.privacy.android.feature.sync.ui.model.progress

import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEnginePauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineWork

/** What a pending tab shows; "no information yet" is always [Loading]. */
@Stable
internal sealed interface SyncProgressBody {

    /** The status, the store or the root node is not known yet. */
    data object Loading : SyncProgressBody

    /** The pending rows in the order of the projection, with an optional trailing footer. */
    data class Transfers(val items: ImmutableList<SyncActiveListItem>) : SyncProgressBody

    /**
     * Files are pending but none has a transfer and the engine is idle (copy, clone, throttled or
     * metadata-only work).
     */
    data class Preparing(val filesLeft: Int) : SyncProgressBody

    /**
     * The engine is busy and this tab has no row. When several kinds of work apply, [work] is the first of
     * Scanning, Syncing, Waiting and Transferring.
     */
    data class Busy(val work: SyncEngineWork) : SyncProgressBody

    /**
     * Transfers or syncs are paused and this tab has no row; [filesLeft] are the files interrupted or
     * pending.
     */
    data class Paused(val cause: SyncEnginePauseCause, val filesLeft: Int) : SyncProgressBody

    /**
     * A run that finished at least one file has ended. The status phase stays Completed for
     * ResolveSyncProgressStatusUseCase.COMPLETED_HOLD (4 seconds).
     */
    data object Completed : SyncProgressBody

    /** Nothing to do; [isAccountFull] means desktop's "Account full" instead of "Up to date". */
    data class UpToDate(val isAccountFull: Boolean) : SyncProgressBody

    /** No sync is configured. */
    data object NoSyncs : SyncProgressBody
}

/** What the Completed tab shows; "no information yet" is always [Loading]. */
@Stable
internal sealed interface SyncProgressCompletedBody {

    /** The store or the root node is not known yet. */
    data object Loading : SyncProgressCompletedBody

    /** The store is known and holds no completed row. */
    data object Empty : SyncProgressCompletedBody

    /** The completed rows, newest first. */
    data class Transfers(val items: ImmutableList<SyncCompletedTransferUiModel>) :
        SyncProgressCompletedBody
}
