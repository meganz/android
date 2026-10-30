package mega.privacy.android.feature.sync.ui.model.progress.item

import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.feature.sync.ui.model.SolvedIssueUiItem

/**
 * The solved issues of one sync, as rows of its Issues tab.
 */
@Stable
internal sealed interface SyncItemSolvedIssuesUiState {

    /** The first list of solved issues is not mapped yet. */
    data object Loading : SyncItemSolvedIssuesUiState

    /** The solved issues of the sync as rows, newest first. Empty when the sync has none. */
    data class Data(val items: ImmutableList<SolvedIssueUiItem>) : SyncItemSolvedIssuesUiState
}
