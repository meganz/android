package mega.privacy.android.domain.usecase.home

import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.PinnedItemsRepository
import javax.inject.Inject

/**
 * Remove an item pinned to the Home screen.
 */
class RemovePinnedHomeItemUseCase @Inject constructor(
    private val pinnedItemsRepository: PinnedItemsRepository,
) {
    suspend operator fun invoke(nodeId: NodeId) {
        pinnedItemsRepository.unpinNode(nodeId)
    }
}
