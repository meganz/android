package mega.privacy.android.data.mapper.home

import mega.privacy.android.data.mapper.node.TypedNodeMapper
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.node.NodeId
import nz.mega.sdk.MegaPinnedItem
import javax.inject.Inject

/**
 * Mapper to convert [MegaPinnedItem] to [PinnedHomeItem]
 */
internal class PinnedHomeItemMapper @Inject constructor(
    private val typedNodeMapper: TypedNodeMapper,
) {

    /**
     * Invoke
     *
     * @param pinnedItem an owned copy of the SDK item
     */
    suspend operator fun invoke(pinnedItem: MegaPinnedItem): PinnedHomeItem =
        PinnedHomeItem(
            nodeId = NodeId(pinnedItem.nodeHandle),
            position = pinnedItem.position,
            pinnedAt = pinnedItem.timestamp,
            isAccessible = pinnedItem.isAccessible,
            node = pinnedItem.megaNode?.let { typedNodeMapper(megaNode = it, folderTypeData = null) },
        )
}
