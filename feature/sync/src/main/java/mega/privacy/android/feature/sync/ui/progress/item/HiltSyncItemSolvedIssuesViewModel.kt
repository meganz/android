package mega.privacy.android.feature.sync.ui.progress.item

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModelStoreOwner

/**
 * Returns the store key of the ViewModel for [syncId]. The key differs from the keys of the other
 * per-sync ViewModels, so that one store can hold all of them.
 */
internal fun syncItemSolvedIssuesViewModelKey(syncId: Long): String = "SyncItemSolvedIssues-$syncId"

@Composable
internal fun hiltSyncItemSolvedIssuesViewModel(
    viewModelStoreOwner: ViewModelStoreOwner,
    syncId: Long,
): SyncItemSolvedIssuesViewModel =
    hiltViewModel<SyncItemSolvedIssuesViewModel, SyncItemSolvedIssuesViewModel.Factory>(
        viewModelStoreOwner = viewModelStoreOwner,
        key = syncItemSolvedIssuesViewModelKey(syncId),
    ) { factory -> factory.create(syncId) }
