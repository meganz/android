package mega.privacy.android.domain.usecase.node.namecollision

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import mega.privacy.android.domain.entity.node.MoveRequestResult
import mega.privacy.android.domain.entity.node.NodeNameCollisionType
import mega.privacy.android.domain.entity.node.namecollision.FolderMergePlan
import mega.privacy.android.domain.entity.node.namecollision.FolderMergeTransfer
import mega.privacy.android.domain.exception.extension.shouldEmitErrorForNodeMovement
import mega.privacy.android.domain.repository.AccountRepository
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.usecase.node.MoveNodeUseCase
import javax.inject.Inject

/**
 * Copies or moves the nodes of a [FolderMergePlan] that have no name collision in the destination
 * folder.
 */
class MergeCollidedFolderUseCase @Inject constructor(
    private val nodeRepository: NodeRepository,
    private val moveNodeUseCase: MoveNodeUseCase,
    private val accountRepository: AccountRepository,
) {
    /**
     * Invoke
     *
     * @param plan The merge plan whose [FolderMergePlan.transfers] to copy or move. The
     * [FolderMergePlan.collisions] are not changed.
     * @param type [NodeNameCollisionType.COPY] or [NodeNameCollisionType.MOVE].
     * @return A [MoveRequestResult.Copy] for a copy or a [MoveRequestResult.GeneralMovement] for a
     * move, with how many nodes were and were not transferred. A quota or foreign-node failure is
     * thrown instead of being counted, because it stops the whole batch.
     * @throws IllegalArgumentException If [type] is not a copy or a move.
     */
    suspend operator fun invoke(
        plan: FolderMergePlan,
        type: NodeNameCollisionType,
    ): MoveRequestResult = when (type) {
        NodeNameCollisionType.COPY -> {
            val results = transferAll(plan.transfers) {
                nodeRepository.copyNode(
                    nodeToCopy = it.nodeId,
                    newNodeParent = it.destinationParentId,
                    newNodeName = null,
                )
            }
            val successCount = results.count { it.isSuccess }
            if (successCount > 0) {
                accountRepository.resetAccountDetailsTimeStamp()
            }
            MoveRequestResult.Copy(
                count = results.size,
                errorCount = results.size - successCount,
            )
        }

        NodeNameCollisionType.MOVE -> {
            val results = transferAll(plan.transfers) {
                moveNodeUseCase(it.nodeId, it.destinationParentId, null)
            }
            MoveRequestResult.GeneralMovement(
                count = results.size,
                errorCount = results.count { it.isFailure },
            )
        }

        NodeNameCollisionType.RESTORE ->
            throw IllegalArgumentException("A folder merge is only possible for a copy or a move")
    }

    private suspend fun transferAll(
        transfers: List<FolderMergeTransfer>,
        transfer: suspend (FolderMergeTransfer) -> Unit,
    ): List<Result<Unit>> = coroutineScope {
        val semaphore = Semaphore(MAX_PARALLEL_REQUESTS)
        transfers.map { folderMergeTransfer ->
            async {
                semaphore.withPermit {
                    try {
                        transfer(folderMergeTransfer)
                        Result.success(Unit)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (e.shouldEmitErrorForNodeMovement()) throw e
                        Result.failure(e)
                    }
                }
            }
        }.awaitAll()
    }

    private companion object {
        const val MAX_PARALLEL_REQUESTS = 10
    }
}
