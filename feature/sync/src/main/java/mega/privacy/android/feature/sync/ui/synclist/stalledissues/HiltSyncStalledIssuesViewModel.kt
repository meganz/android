package mega.privacy.android.feature.sync.ui.synclist.stalledissues

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModelStoreOwner

/**
 * Key of the [SyncStalledIssuesViewModel] kept for one sync in a shared store owner.
 *
 * Returns null for the instance that lists every sync, which uses the default key. A per-sync
 * instance under the default key would silently be that shared instance.
 */
internal fun syncStalledIssuesViewModelKey(syncId: Long?): String? =
    syncId?.let { "SyncStalledIssues-$it" }

/**
 * Returns the [SyncStalledIssuesViewModel] of [syncId], or the one shared by every sync when it
 * is null. The key and the factory argument come from the same [syncId] so they cannot disagree.
 */
@Composable
internal fun hiltSyncStalledIssuesViewModel(
    viewModelStoreOwner: ViewModelStoreOwner,
    syncId: Long? = null,
): SyncStalledIssuesViewModel =
    hiltViewModel<SyncStalledIssuesViewModel, SyncStalledIssuesViewModel.Factory>(
        viewModelStoreOwner = viewModelStoreOwner,
        key = syncStalledIssuesViewModelKey(syncId),
    ) { factory -> factory.create(syncId) }
