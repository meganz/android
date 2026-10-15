package mega.privacy.android.feature.sync.ui.mapper.progress

import kotlinx.collections.immutable.toImmutableList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressBlockers
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferListItem
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRowState
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressFilteredBody
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressFilteredItem
import javax.inject.Inject

/**
 * Maps the projection of the filter beside the tabs (media type or search) to UI models.
 */
internal class SyncProgressFilteredBodyMapper @Inject constructor(
    private val activeMapper: SyncActiveTransferUiModelMapper,
    private val completedMapper: SyncCompletedTransferUiModelMapper,
) {

    /**
     * Maps every item in the projection's order, active rows first. [rowStates] and [bands] are keyed
     * by tag and hold one entry for every active item of [list].
     */
    operator fun invoke(
        list: SyncTransferList,
        blockers: SyncProgressBlockers,
        rowStates: Map<Int, SyncTransferRowState>,
        bands: Map<Int, Int>,
        isRetryingTransferOverQuota: Boolean,
    ): SyncProgressFilteredBody = SyncProgressFilteredBody(
        items = list.items.map { item ->
            when (item) {
                is SyncTransferListItem.Active -> SyncProgressFilteredItem.Active(
                    activeMapper(
                        item,
                        rowStates.getValue(item.tag),
                        blockers,
                        bands.getValue(item.tag),
                        isRetryingTransferOverQuota,
                    )
                )

                is SyncTransferListItem.Finished -> SyncProgressFilteredItem.Completed(
                    completedMapper(item.transfer)
                )
            }
        }.toImmutableList(),
        totalCount = list.totalCount,
        counts = list.counts,
    )
}
