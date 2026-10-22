package mega.privacy.android.domain.usecase.search

import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodePage
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.PageRequest
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.search.SearchParameters
import mega.privacy.android.domain.entity.search.SearchTarget
import mega.privacy.android.domain.entity.search.SensitivityFilterOption
import mega.privacy.android.domain.node.NodeSourcePolicyRegistry
import mega.privacy.android.domain.repository.SearchRepository
import mega.privacy.android.domain.usecase.GetFolderTypeDataUseCase
import javax.inject.Inject
import mega.privacy.android.domain.usecase.node.GetNodeSourceParentIdUseCase

/**
 * One page of search results, typed and in the given order.
 *
 * The search screen only searches: it asks for results when the user typed a query, picked a tag
 * or applied a filter, and shows nothing until then. It therefore needs no listing of a root, and
 * every source answers with a recursive search below the searched folder.
 *
 * A source whose policy searches public nodes, such as a folder link, is the exception, because
 * the folder link api answers it, and its nodes carry no folder type of their own.
 *
 * @property searchRepository
 * @property getNodeSourceParentIdUseCase
 * @property getFolderTypeDataUseCase
 * @property mapIncomingShareNodesUseCase
 * @property nodeSourcePolicyRegistry
 */
class SearchNodesPageUseCase @Inject constructor(
    private val searchRepository: SearchRepository,
    private val getNodeSourceParentIdUseCase: GetNodeSourceParentIdUseCase,
    private val getFolderTypeDataUseCase: GetFolderTypeDataUseCase,
    private val mapIncomingShareNodesUseCase: MapIncomingShareNodesUseCase,
    private val nodeSourcePolicyRegistry: NodeSourcePolicyRegistry,
) {
    /**
     * Invoke
     *
     * @param parentHandle the folder the user searches in, the invalid handle at a root
     * @param nodeSourceType which screen the search started from
     * @param searchParameters the query and its filters
     * @param sortOrder the order the SDK applies before it slices the page
     * @param excludeSensitives when true, the SDK search filter leaves out sensitive (hidden)
     * nodes, so that a page is never short of the rows the screen shows
     * @param page the offset and size of the page
     */
    suspend operator fun invoke(
        parentHandle: NodeId,
        nodeSourceType: NodeSourceType,
        searchParameters: SearchParameters,
        sortOrder: SortOrder,
        excludeSensitives: Boolean,
        page: PageRequest,
    ): NodePage<TypedNode> {
        val sensitivityFilter = SensitivityFilterOption.NonSensitiveOnly
            .takeIf { excludeSensitives }
        val nodePage = if (nodeSourcePolicyRegistry[nodeSourceType].searchesPublicNodes) {
            searchRepository.searchInFolderLinkPage(
                nodeId = parentHandle,
                order = sortOrder,
                parameters = searchParameters,
                page = page,
                sensitivityFilter = sensitivityFilter,
            )
        } else {
            searchRepository.searchPage(
                nodeId = getNodeSourceParentIdUseCase(nodeSourceType, parentHandle),
                order = sortOrder,
                parameters = searchParameters,
                page = page,
                folderTypeData = getFolderTypeDataUseCase(),
                sensitivityFilter = sensitivityFilter,
            )
        }
        if (searchParameters.searchTarget != SearchTarget.INCOMING_SHARE) return nodePage
        return nodePage.copy(
            nodes = mapIncomingShareNodesUseCase(
                nodes = nodePage.nodes,
                invalidNodeHandle = searchRepository.getInvalidHandle(),
            )
        )
    }
}
