package mega.privacy.android.domain.usecase.node.namecollision

import kotlinx.coroutines.CancellationException
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.usecase.filenode.MoveNodeToRubbishBinUseCase
import javax.inject.Inject

/**
 * Moves the source folders of a moved folder merge to the rubbish bin when they contain no files.
 *
 * A merged source folder can still contain files after the move, for example when the user did
 * not move a file that has a name collision. Such a folder and the merged folders above it stay
 * in the source.
 */
class RemoveEmptyMergedFoldersUseCase @Inject constructor(
    private val nodeRepository: NodeRepository,
    private val moveNodeToRubbishBinUseCase: MoveNodeToRubbishBinUseCase,
) {
    /**
     * Invoke
     *
     * A failure for one folder does not stop the others. The failure is not thrown, because the
     * merge itself is complete and an empty folder that stays in the source is harmless.
     *
     * @param mergedSourceFolders The merged source folders of the folder merge, in any order.
     * Nodes that no longer exist or are not folders are ignored.
     */
    suspend operator fun invoke(mergedSourceFolders: List<NodeId>) {
        val descendantFoldersOfEmptyFolders = mutableMapOf<NodeId, Set<NodeId>>()
        for (folderId in mergedSourceFolders.distinct()) {
            // A folder below an empty folder is also empty, so it is not necessary to check it.
            if (descendantFoldersOfEmptyFolders.values.any { folderId in it }) continue
            ignoreFailure {
                if (nodeRepository.getNodeById(folderId) is FolderNode) {
                    getDescendantFoldersWhenNoFile(folderId)?.let {
                        descendantFoldersOfEmptyFolders[folderId] = it
                    }
                }
            }
        }
        // The rubbish bin receives each top-most empty folder together with all its content.
        val nestedFolders = descendantFoldersOfEmptyFolders.values.flatten().toSet()
        descendantFoldersOfEmptyFolders.keys
            .filterNot { it in nestedFolders }
            .forEach { ignoreFailure { moveNodeToRubbishBinUseCase(it) } }
    }

    /**
     * @return All folders below [folderId], or null when there is a file at any depth below it.
     */
    private suspend fun getDescendantFoldersWhenNoFile(folderId: NodeId): Set<NodeId>? {
        val descendantFolders = mutableSetOf<NodeId>()
        val pendingFolders = ArrayDeque<NodeId>()
        pendingFolders.addLast(folderId)
        while (pendingFolders.isNotEmpty()) {
            nodeRepository.getNodeChildren(pendingFolders.removeLast()).forEach { child ->
                if (child !is FolderNode) return null
                descendantFolders.add(child.id)
                pendingFolders.addLast(child.id)
            }
        }
        return descendantFolders
    }

    private suspend fun ignoreFailure(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }
}
