package mega.privacy.android.domain.usecase.node

import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodePage
import mega.privacy.android.domain.entity.node.NodeSourcePolicy
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.PageRequest
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.search.SearchParameters
import mega.privacy.android.domain.node.NodeSourcePolicyRegistry
import mega.privacy.android.domain.usecase.node.clouddrive.GetNodeChildrenPageUseCase
import mega.privacy.android.domain.usecase.search.SearchNodesPageUseCase
import javax.inject.Inject

/**
 * One page of the node list a source shows under a folder, typed and in the given order.
 *
 * Most sources list the children of the folder. A source with a [NodeSourcePolicy.listCategory],
 * such as Favourites, lists that category across the whole account at its root instead. The
 * children query cannot answer that, because it is one level deep and empty without a folder, so
 * the category goes through the recursive search. Below its root such a source lists children
 * like any other, so a folder never shows its whole subtree flattened.
 *
 * @property nodeSourcePolicyRegistry
 * @property getNodeChildrenPageUseCase
 * @property searchNodesPageUseCase
 */
class GetNodeListPageUseCase @Inject constructor(
    private val nodeSourcePolicyRegistry: NodeSourcePolicyRegistry,
    private val getNodeChildrenPageUseCase: GetNodeChildrenPageUseCase,
    private val searchNodesPageUseCase: SearchNodesPageUseCase,
) {
    /**
     * Invoke
     *
     * @param nodeSourceType the screen the list is shown in
     * @param parentId the folder, [NodeId.Invalid] for a category
     * @param sortOrder the order the SDK applies before it slices the page
     * @param excludeSensitives when true, the SDK filter leaves out sensitive (hidden) nodes
     * @param page the offset and size of the page
     */
    suspend operator fun invoke(
        nodeSourceType: NodeSourceType,
        parentId: NodeId,
        sortOrder: SortOrder,
        excludeSensitives: Boolean,
        page: PageRequest,
    ): NodePage<TypedNode> {
        val category = nodeSourcePolicyRegistry[nodeSourceType].listCategory
            ?.takeIf { parentId.isInvalid() }
        return if (category == null) {
            getNodeChildrenPageUseCase(
                nodeId = parentId,
                sortOrder = sortOrder,
                excludeSensitives = excludeSensitives,
                page = page,
            )
        } else {
            searchNodesPageUseCase(
                parentHandle = parentId,
                nodeSourceType = nodeSourceType,
                searchParameters = SearchParameters(query = "", searchCategory = category),
                sortOrder = sortOrder,
                excludeSensitives = excludeSensitives,
                page = page,
            )
        }
    }
}
