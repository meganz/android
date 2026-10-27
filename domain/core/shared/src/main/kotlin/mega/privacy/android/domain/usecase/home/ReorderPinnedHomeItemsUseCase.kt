package mega.privacy.android.domain.usecase.home

import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.PinnedItemsRepository
import javax.inject.Inject

/**
 * Store a new order for the items pinned to the Home screen.
 *
 * Items missing from [nodeIds] are unpinned, so callers pass the full current list. If the SDK
 * rejects the order because its copy of the pinned items was stale, the exception propagates and
 * the order is not retried: it was built from stale state and could undo another session's change.
 */
class ReorderPinnedHomeItemsUseCase @Inject constructor(
    private val pinnedItemsRepository: PinnedItemsRepository,
) {
    suspend operator fun invoke(nodeIds: List<NodeId>) {
        pinnedItemsRepository.setPinnedItems(nodeIds)
    }
}
