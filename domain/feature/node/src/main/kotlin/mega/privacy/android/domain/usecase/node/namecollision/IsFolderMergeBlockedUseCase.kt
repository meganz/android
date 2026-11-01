package mega.privacy.android.domain.usecase.node.namecollision

import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.NodeRepository
import javax.inject.Inject

/**
 * Checks if a move that merges a source folder into a destination folder with the same name must
 * be blocked, because the merge would change who has access to the merged nodes.
 *
 * The merge is blocked if the source folder, the destination folder or one of their ancestors is
 * shared, or if a nested folder pair that is merged has a shared folder on either side. A shared
 * folder inside the source folder that is moved without a merge does not block the merge.
 */
class IsFolderMergeBlockedUseCase @Inject constructor(
    private val nodeRepository: NodeRepository,
) {
    /**
     * Invoke
     *
     * @param sourceFolderId The folder to merge.
     * @param destinationFolderId The folder with the same name that receives the merge.
     * @return True if the merge must be blocked, false otherwise.
     */
    suspend operator fun invoke(sourceFolderId: NodeId, destinationFolderId: NodeId): Boolean {
        if (isInSharedTree(sourceFolderId) || isInSharedTree(destinationFolderId)) return true

        val pendingFolders = ArrayDeque<Pair<NodeId, NodeId>>()
        pendingFolders.addLast(sourceFolderId to destinationFolderId)
        while (pendingFolders.isNotEmpty()) {
            val (sourceId, destinationId) = pendingFolders.removeLast()
            val destinationFolders = nodeRepository.getNodeChildren(destinationId)
                .filterIsInstance<FolderNode>()
                .groupBy { it.name }
            nodeRepository.getNodeChildren(sourceId)
                .filterIsInstance<FolderNode>()
                .forEach { sourceFolder ->
                    val match = destinationFolders[sourceFolder.name]?.first()
                        ?: return@forEach
                    if (sourceFolder.isShareRoot() || match.isShareRoot()) return true
                    pendingFolders.addLast(sourceFolder.id to match.id)
                }
        }
        return false
    }

    private suspend fun isInSharedTree(nodeId: NodeId): Boolean {
        var node: Node? = nodeRepository.getNodeById(nodeId)
        while (node != null) {
            if (node.isShareRoot()) return true
            node = nodeRepository.getParentNode(node.id)
        }
        return false
    }

    private fun Node.isShareRoot() =
        isIncomingShare || (this is FolderNode && (isShared || isPendingShare))
}
