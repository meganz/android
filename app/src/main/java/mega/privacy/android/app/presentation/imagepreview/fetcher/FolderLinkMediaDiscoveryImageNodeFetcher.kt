package mega.privacy.android.app.presentation.imagepreview.fetcher

import android.os.Bundle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.usecase.photos.MonitorFolderLinkMediaDiscoveryNodesUseCase
import javax.inject.Inject

internal class FolderLinkMediaDiscoveryImageNodeFetcher @Inject constructor(
    private val monitorFolderLinkMediaDiscoveryNodesUseCase: MonitorFolderLinkMediaDiscoveryNodesUseCase,
) : ImageNodeFetcher {
    override fun monitorImageNodes(bundle: Bundle): Flow<List<ImageNode>> {
        val imageNodes = monitorFolderLinkMediaDiscoveryNodesUseCase(
            parentId = NodeId(bundle.getLong(PARENT_ID)),
            recursive = true,
        )
        val nodeIds = bundle.getLongArray(NODE_IDS)?.distinct()?.map { NodeId(it) }
            ?: return imageNodes
        val isOrderPreserved = bundle.getBoolean(PRESERVE_ORDER, false)
        val positions = nodeIds.withIndex().associate { (index, nodeId) -> nodeId to index }
        return imageNodes.map { nodes ->
            val displayedNodes = nodes.filter { it.id in positions }
            if (isOrderPreserved) {
                displayedNodes.sortedBy { positions.getValue(it.id) }
            } else {
                displayedNodes
            }
        }
    }

    internal companion object {
        const val PARENT_ID = "parentId"

        /**
         * Limits the images to these node IDs, so that the viewer shows only the media that the
         * caller displays.
         */
        const val NODE_IDS = "nodeIds"

        /**
         * When true, the images are shown in the order of [NODE_IDS] instead of the order of
         * the folder link nodes, so that the viewer pages in the same order as the caller's grid.
         */
        const val PRESERVE_ORDER = "preserveOrder"
    }
}
