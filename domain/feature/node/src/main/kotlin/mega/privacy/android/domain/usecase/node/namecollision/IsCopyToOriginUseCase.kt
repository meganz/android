package mega.privacy.android.domain.usecase.node.namecollision

import mega.privacy.android.domain.entity.node.NodeNameCollision
import mega.privacy.android.domain.entity.node.NodeNameCollisionType
import mega.privacy.android.domain.usecase.node.GetNodeByHandleUseCase
import javax.inject.Inject

/**
 * Checks whether a collided node is being copied into the folder it already lives in, in which
 * case the collision can only be resolved by creating a renamed duplicate.
 *
 * Only a node that is in the account tree can be copied into the folder that holds it. A node
 * imported from a chat or a file link is never in the account tree, so the user must always
 * resolve a [NodeNameCollision.Chat] or [NodeNameCollision.FileLink] collision, even when a node
 * with the same content is already in the target folder.
 */
class IsCopyToOriginUseCase @Inject constructor(
    private val getNodeByHandleUseCase: GetNodeByHandleUseCase,
) {
    /**
     * Invoke
     *
     * @param collision the [NodeNameCollision] to check
     * @return true if the collided node already lives in the target folder, false otherwise
     */
    suspend operator fun invoke(collision: NodeNameCollision): Boolean = when (collision) {
        is NodeNameCollision.Chat, is NodeNameCollision.FileLink -> false
        is NodeNameCollision.Default -> collision.type == NodeNameCollisionType.COPY
                && isNodeInParent(collision)
    }

    private suspend fun isNodeInParent(collision: NodeNameCollision.Default) = runCatching {
        getNodeByHandleUseCase(collision.nodeHandle, attemptFromFolderApi = true)
    }.getOrNull()?.let { it.parentId.longValue == collision.parentHandle } ?: false
}
