package mega.privacy.android.domain.usecase.node.namecollision

import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeNameCollision
import mega.privacy.android.domain.entity.node.NodeNameCollisionType
import mega.privacy.android.domain.entity.node.UnTypedNode
import mega.privacy.android.domain.entity.node.namecollision.FolderMergePlan
import mega.privacy.android.domain.entity.node.namecollision.FolderMergeTransfer
import mega.privacy.android.domain.exception.node.NodeDoesNotExistsException
import mega.privacy.android.domain.repository.FolderLinkRepository
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.usecase.node.createDefaultNodeNameCollision
import javax.inject.Inject

/**
 * Plans the merge of a source folder into a destination folder with the same name.
 *
 * The children of each source folder are compared by name with the children of the matching
 * destination folder, at every depth. A child without a match is transferred, a folder that matches
 * a folder is merged without a prompt, and any other match is a name collision for the user.
 */
class GetFolderMergePlanUseCase @Inject constructor(
    private val nodeRepository: NodeRepository,
    private val folderLinkRepository: FolderLinkRepository,
) {
    /**
     * Invoke
     *
     * @param sourceFolderId The folder to merge. It can be a folder-link node for a copy.
     * @param destinationFolderId The folder with the same name that receives the merge.
     * @param type The operation that the merge is part of.
     * @return The [FolderMergePlan].
     */
    suspend operator fun invoke(
        sourceFolderId: NodeId,
        destinationFolderId: NodeId,
        type: NodeNameCollisionType,
    ): FolderMergePlan {
        val destinationFolder = nodeRepository.getNodeById(destinationFolderId)
            ?: throw NodeDoesNotExistsException()
        // A node that is not in the account tree comes from a folder link, so its children are
        // only available from the folder link.
        val isSourceInAccount = nodeRepository.getNodeById(sourceFolderId) != null
        val transfers = mutableListOf<FolderMergeTransfer>()
        val collisions = mutableListOf<NodeNameCollision.Default>()
        val mergedSourceFolders = mutableListOf<NodeId>()
        val pendingFolders = ArrayDeque<Pair<NodeId, Node>>()
        pendingFolders.addLast(sourceFolderId to destinationFolder)

        while (pendingFolders.isNotEmpty()) {
            val (sourceId, destination) = pendingFolders.removeLast()
            mergedSourceFolders.add(sourceId)
            val destinationChildren = nodeRepository.getNodeChildren(destination.id)
                .groupBy { it.name }
            getSourceChildren(sourceId, isSourceInAccount).forEach { sourceChild ->
                val match = destinationChildren[sourceChild.name]?.let { candidates ->
                    candidates.firstOrNull { it.isFolder() == sourceChild.isFolder() }
                        ?: candidates.first()
                }
                when {
                    match == null -> transfers.add(
                        FolderMergeTransfer(
                            nodeId = sourceChild.id,
                            destinationParentId = destination.id,
                        )
                    )

                    sourceChild is FolderNode && match is FolderNode ->
                        pendingFolders.addLast(sourceChild.id to match)

                    else -> collisions.add(
                        createDefaultNodeNameCollision(
                            currentNode = sourceChild,
                            parent = destination,
                            conflictNode = match,
                            type = type,
                        )
                    )
                }
            }
        }

        return FolderMergePlan(
            transfers = transfers,
            collisions = collisions,
            mergedSourceFolders = mergedSourceFolders,
        )
    }

    private suspend fun getSourceChildren(
        sourceId: NodeId,
        isSourceInAccount: Boolean,
    ): List<UnTypedNode> =
        if (isSourceInAccount) {
            nodeRepository.getNodeChildren(sourceId)
        } else {
            folderLinkRepository.getNodeChildren(sourceId.longValue)
        }

    private fun UnTypedNode.isFolder() = this is FolderNode
}
