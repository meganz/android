package mega.privacy.android.feature.sync.ui.model.progress

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferFilterCounts

/** One row of the filter beside the tabs (media type or search): an active or a completed transfer. */
internal sealed interface SyncProgressFilteredItem {

    /** A pending transfer. */
    data class Active(val model: SyncActiveTransferUiModel) : SyncProgressFilteredItem

    /** A completed transfer. */
    data class Completed(val model: SyncCompletedTransferUiModel) : SyncProgressFilteredItem
}

/**
 * The rows a filter shows, in desktop order, and how many match in total.
 *
 * @property counts The filter's own counters, which hold the search counts per direction
 */
@Immutable
internal data class SyncProgressFilteredBody(
    val items: ImmutableList<SyncProgressFilteredItem>,
    val totalCount: Int,
    val counts: SyncTransferFilterCounts = SyncTransferFilterCounts.Empty,
)
