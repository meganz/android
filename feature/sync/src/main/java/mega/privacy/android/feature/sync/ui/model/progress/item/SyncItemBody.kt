package mega.privacy.android.feature.sync.ui.model.progress.item

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.feature.sync.domain.entity.SolvedIssue
import mega.privacy.android.feature.sync.domain.entity.StalledIssue
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedDay
import mega.privacy.android.feature.sync.ui.model.progress.SyncCompletedTransferUiModel

/** What the Completed tab of one sync shows; "no information yet" is always [Loading]. */
@Stable
internal sealed interface SyncItemCompletedBody {

    /** The completed rows or the root node are not known yet. */
    data object Loading : SyncItemCompletedBody

    /** The rows are known and the sync has no completed row. */
    data object Empty : SyncItemCompletedBody

    /** The completed rows grouped by calendar day, in the order of the input. */
    data class Days(val days: ImmutableList<SyncItemCompletedDay>) : SyncItemCompletedBody
}

/** The completed rows of one [day], in the order of the input. */
@Immutable
internal data class SyncItemCompletedDay(
    val day: SyncCompletedDay,
    val items: ImmutableList<SyncCompletedTransferUiModel>,
)

/** What the Issues tab of one sync shows; "no information yet" is always [Loading]. */
@Stable
internal sealed interface SyncItemIssuesBody {

    /** The stalled issues or the solved issues are not known yet. */
    data object Loading : SyncItemIssuesBody

    /** Both lists are known and both are empty. */
    data object Empty : SyncItemIssuesBody

    /**
     * The raw rows of the two sections; the UI phase builds the text. [needsAttention] can be empty
     * when only [resolved] rows exist, and [resolved] keeps the order of the input (newest first).
     */
    data class Issues(
        val needsAttention: ImmutableList<StalledIssue>,
        val resolved: ImmutableList<SolvedIssue>,
    ) : SyncItemIssuesBody
}
