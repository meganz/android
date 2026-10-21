package mega.privacy.android.domain.repository

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.entity.FolderTypeData
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodePage
import mega.privacy.android.domain.entity.node.PageRequest
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.node.UnTypedNode
import mega.privacy.android.domain.entity.search.SearchParameters
import mega.privacy.android.domain.entity.search.SensitivityFilterOption

/**
 * Search Repository
 *
 * All the methods related to search will be included here
 */
interface SearchRepository {
    /**
     * Search node and return list of [UnTypedNode]
     * @param nodeId [NodeId] place to be searched
     * @param order [SortOrder] locally saved user selected sort order
     * @param parameters [SearchParameters] additional search parameters
     */
    suspend fun search(
        nodeId: NodeId?,
        order: SortOrder,
        parameters: SearchParameters,
    ): List<UnTypedNode>

    /**
     * One page of a recursive search below [nodeId], typed and in the given order.
     *
     * @param nodeId where the search starts, null for the whole account
     * @param order the order the SDK applies before it slices the page
     * @param parameters the query and its filters
     * @param page the offset and size of the page
     * @param folderTypeData pre-fetched data for folder type determination
     * @param sensitivityFilter optional filter to exclude sensitive (hidden) nodes via the SDK
     *   search filter
     */
    suspend fun searchPage(
        nodeId: NodeId?,
        order: SortOrder,
        parameters: SearchParameters,
        page: PageRequest,
        folderTypeData: FolderTypeData?,
        sensitivityFilter: SensitivityFilterOption?,
    ): NodePage<TypedNode>

    /**
     * Get children of a node and return list of [UnTypedNode]
     * @param nodeId [NodeId] place to be searched
     * @param order [SortOrder] locally saved user selected sort order
     * @param parameters [SearchParameters] additional search parameters
     */
    suspend fun getChildren(
        nodeId: NodeId?,
        order: SortOrder,
        parameters: SearchParameters,
    ): List<UnTypedNode>

    /**
     * One page of a search inside a folder link, typed and in the given order.
     *
     * The nodes of a folder link belong to another account, so they carry no folder type of
     * their own and no offline state.
     *
     * @param nodeId where the search starts
     * @param order the order the SDK applies before it slices the page
     * @param parameters the query and its filters
     * @param page the offset and size of the page
     * @param sensitivityFilter optional filter to exclude sensitive (hidden) nodes via the SDK
     *   search filter
     */
    suspend fun searchInFolderLinkPage(
        nodeId: NodeId?,
        order: SortOrder,
        parameters: SearchParameters,
        page: PageRequest,
        sensitivityFilter: SensitivityFilterOption?,
    ): NodePage<TypedNode>

    /**
     * Search nodes in a folder link and return list of [UnTypedNode]
     * @param nodeId [NodeId] place to be searched
     * @param order [SortOrder] locally saved user selected sort order
     * @param parameters [SearchParameters] additional search parameters
     */
    suspend fun searchInFolderLink(
        nodeId: NodeId?,
        order: SortOrder,
        parameters: SearchParameters,
    ): List<UnTypedNode>

    /**
     * get incoming shares node list
     */
    suspend fun getInShares(): List<UnTypedNode>

    /**
     * get outgoing shares node list
     */
    suspend fun getOutShares(): List<UnTypedNode>

    /**
     * get links node list
     */
    suspend fun getPublicLinks(): List<UnTypedNode>

    /**
     * get root node id
     */
    suspend fun getRubbishNodeId(): NodeId?

    /**
     * get backup node id
     */
    suspend fun getBackUpNodeId(): NodeId?

    /**
     * get root node id
     */
    suspend fun getRootNodeId(): NodeId?

    /**
     * get invalid handle
     */
    suspend fun getInvalidHandle(): NodeId

    /**
     * Save a recent search query
     * @param query The search query to save
     */
    suspend fun saveRecentSearch(query: String)

    /**
     * Monitor recent searches sorted by timestamp descending (most recent first)
     * @return Flow of recent search queries
     */
    fun monitorRecentSearches(): Flow<List<String>>

    /**
     * Clear all recent searches
     */
    suspend fun clearRecentSearches()
}