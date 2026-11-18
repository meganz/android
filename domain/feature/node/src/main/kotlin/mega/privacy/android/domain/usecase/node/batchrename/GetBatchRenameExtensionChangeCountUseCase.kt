package mega.privacy.android.domain.usecase.node.batchrename

import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameRule
import javax.inject.Inject

/**
 * Counts the files whose extension a batch rename changes, so that the user can confirm the
 * change before the rename starts. The comparison ignores case.
 */
class GetBatchRenameExtensionChangeCountUseCase @Inject constructor(
    private val getBatchRenameNameUseCase: GetBatchRenameNameUseCase,
) {

    /**
     * Invoke
     *
     * @param nodes Nodes to rename
     * @param rule The rule that creates the new names
     * @return Number of files that get a different extension
     */
    operator fun invoke(nodes: List<Node>, rule: BatchRenameRule): Int =
        nodes.filterIsInstance<FileNode>().count { node ->
            val newName = getBatchRenameNameUseCase(name = node.name, isFolder = false, rule = rule)
            val (_, oldExtension) = splitBatchRenameName(node.name, isFolder = false)
            val (_, newExtension) = splitBatchRenameName(newName, isFolder = false)
            !oldExtension.equals(newExtension, ignoreCase = true)
        }
}
