package mega.privacy.android.feature.sync.ui.model.progress

import androidx.annotation.StringRes
import androidx.compose.runtime.Stable
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason

/**
 * The one banner that explains why syncing is not moving; SyncProgressBannerMapper decides the order, and
 * SyncItemProgressBannerMapper decides it for one sync.
 */
@Stable
internal sealed interface SyncProgressBanner {

    /** No connectivity. */
    data object Offline : SyncProgressBanner

    /** The account storage is full. */
    data object StorageOverQuota : SyncProgressBanner

    /** The account transfer quota is used up. */
    data object TransferOverQuota : SyncProgressBanner

    /** A device condition paused every sync. */
    data class Paused(val reason: SyncPauseReason) : SyncProgressBanner

    /** The app-wide transfer pause. */
    data object TransfersPaused : SyncProgressBanner

    /** The user paused the sync; only SyncItemProgressBannerMapper returns it. */
    data object PausedByUser : SyncProgressBanner

    /**
     * An SDK error stopped the sync; only SyncItemProgressBannerMapper returns it.
     *
     * @property messageRes The error text, the same as on the sync card
     */
    data class SyncError(@StringRes val messageRes: Int) : SyncProgressBanner
}
