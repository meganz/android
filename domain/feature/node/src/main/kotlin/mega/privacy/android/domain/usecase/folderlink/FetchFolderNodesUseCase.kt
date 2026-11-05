package mega.privacy.android.domain.usecase.folderlink

import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.folderlink.FetchFolderNodesResult
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.exception.FetchFolderNodesException
import mega.privacy.android.domain.repository.FolderLinkRepository
import mega.privacy.android.domain.usecase.AddNodeType
import javax.inject.Inject

/**
 * Use case implementation for fetching folder nodes
 */
class FetchFolderNodesUseCase @Inject constructor(
    private val folderLinkRepository: FolderLinkRepository,
    private val addNodeType: AddNodeType,
    private val getFolderLinkChildrenNodesUseCase: GetFolderLinkChildrenNodesUseCase,
    private val getFolderParentNodeUseCase: GetFolderParentNodeUseCase,
) {

    /**
     * Invoke
     *
     * @param folderSubHandle   Base 64 handle of the folder node
     * @param order             Sort order
     * @param loadChildren      false to leave [FetchFolderNodesResult.childrenNodes] empty, for a
     * caller that reads the folder page by page
     * @return Folder nodes result
     */
    suspend operator fun invoke(
        folderSubHandle: String?,
        order: SortOrder? = null,
        loadChildren: Boolean = true,
    ): FetchFolderNodesResult {
        val folderNodesResult = FetchFolderNodesResult()
        runCatching { folderLinkRepository.fetchNodes() }
            .onSuccess { result ->
                folderNodesResult.currentNodeId = NodeId(result.nodeHandle)
                val rootNode = folderLinkRepository.getRootNode()
                if (rootNode != null) {
                    if (result.flag) {
                        throw FetchFolderNodesException.InvalidDecryptionKey()
                    } else {
                        runCatching { addNodeType(rootNode) as TypedFolderNode }
                            .onSuccess { typedFolderNode ->
                                folderNodesResult.rootNode = typedFolderNode
                                folderNodesResult.parentNode = typedFolderNode
                                var parentHandle = typedFolderNode.id.longValue

                                if (folderSubHandle != null) {
                                    runCatching {
                                        folderLinkRepository.getFolderLinkNode(
                                            folderSubHandle
                                        )
                                    }
                                        .onSuccess {
                                            runCatching { addNodeType(it) }
                                                .onSuccess { typedNode ->
                                                    if (typedNode is TypedFolderNode) {
                                                        folderNodesResult.parentNode = typedNode
                                                        parentHandle = typedNode.id.longValue
                                                    } else {
                                                        folderNodesResult.subHandleFileNode =
                                                            typedNode as? TypedFileNode
                                                        runCatching {
                                                            getFolderParentNodeUseCase(typedNode.id)
                                                        }.onSuccess { parentNode ->
                                                            folderNodesResult.parentNode =
                                                                parentNode
                                                            parentHandle = parentNode.id.longValue
                                                        }
                                                    }
                                                }
                                        }
                                        .onFailure { throw FetchFolderNodesException.GenericError() }
                                }

                                if (loadChildren) {
                                    runCatching {
                                        getFolderLinkChildrenNodesUseCase(
                                            parentHandle,
                                            order
                                        )
                                    }
                                        .onSuccess { folderNodesResult.childrenNodes = it }
                                        .onFailure { throw FetchFolderNodesException.GenericError() }
                                }
                            }
                            .onFailure { throw FetchFolderNodesException.GenericError() }
                    }
                } else {
                    throw FetchFolderNodesException.GenericError()
                }
            }.onFailure { throw it }

        return folderNodesResult
    }
}