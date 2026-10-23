package mega.privacy.android.domain.usecase.folderlink

import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodePage
import mega.privacy.android.domain.entity.node.PageRequest
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.repository.FolderLinkRepository
import javax.inject.Inject

/**
 * One page of a folder link folder's children, typed and in the given order
 *
 * @property folderLinkRepository
 */
class GetFolderLinkChildrenPageUseCase @Inject constructor(
    private val folderLinkRepository: FolderLinkRepository,
) {
    /**
     * Invoke
     *
     * @param parentId the folder
     * @param sortOrder the order the SDK applies before slicing the page
     * @param page the offset and size of the page
     */
    suspend operator fun invoke(
        parentId: NodeId,
        sortOrder: SortOrder,
        page: PageRequest,
    ): NodePage<TypedNode> = folderLinkRepository.getTypedChildrenPage(
        parentId = parentId,
        order = sortOrder,
        page = page,
    )
}
