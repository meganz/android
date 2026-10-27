package mega.privacy.android.domain.usecase.home

import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.PinnedItemsRepository
import javax.inject.Inject

/**
 * Pin the given nodes to the Home screen, in the given order.
 */
class AddPinnedHomeItemsUseCase @Inject constructor(
    private val pinnedItemsRepository: PinnedItemsRepository,
) {
    suspend operator fun invoke(nodeIds: List<NodeId>) {
        nodeIds.forEach { pinnedItemsRepository.pinNode(it) }
    }
}
