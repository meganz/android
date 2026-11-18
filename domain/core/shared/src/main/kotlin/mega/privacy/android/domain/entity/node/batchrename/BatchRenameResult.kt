package mega.privacy.android.domain.entity.node.batchrename

/**
 * Result of a batch rename.
 *
 * @property renamedCount Number of nodes that have a new name.
 * @property failedCount Number of nodes that the SDK did not rename.
 * @property unchangedCount Number of nodes that the rule did not change.
 */
data class BatchRenameResult(
    val renamedCount: Int,
    val failedCount: Int,
    val unchangedCount: Int,
)
