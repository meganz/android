package mega.privacy.android.data.repository

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.constant.SortOrderSource
import mega.privacy.android.data.database.dao.RecentSearchDao
import mega.privacy.android.data.database.entity.RecentSearchEntity
import mega.privacy.android.data.gateway.MegaLocalRoomGateway
import mega.privacy.android.data.gateway.api.MegaApiFolderGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.mapper.SortOrderIntMapper
import mega.privacy.android.data.mapper.node.NodeMapper
import mega.privacy.android.data.mapper.node.TypedNodeMapper
import mega.privacy.android.data.mapper.search.MegaSearchFilterMapper
import mega.privacy.android.data.mapper.search.MegaSearchPageMapper
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.PageRequest
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.search.SearchCategory
import mega.privacy.android.domain.entity.search.SearchParameters
import mega.privacy.android.domain.entity.search.SensitivityFilterOption
import mega.privacy.android.domain.repository.SearchRepository
import mega.privacy.android.domain.usecase.GetLinksSortOrderUseCase
import mega.privacy.android.domain.usecase.GetOthersSortOrder
import mega.privacy.android.domain.usecase.node.sort.GetOutgoingSharesSortOrderUseCase
import nz.mega.sdk.MegaCancelToken
import nz.mega.sdk.MegaNode
import nz.mega.sdk.MegaSearchFilter
import nz.mega.sdk.MegaSearchPage
import nz.mega.sdk.MegaShare
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@OptIn(ExperimentalCoroutinesApi::class)
class SearchRepositoryImplTest {
    private lateinit var underTest: SearchRepository
    private val nodeMapper: NodeMapper = mock()
    private val typedNodeMapper: TypedNodeMapper = mock()
    private val megaApiGateway: MegaApiGateway = mock()
    private val megaApiFolderGateway: MegaApiFolderGateway = mock()
    private val ioDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher()
    private val cancelTokenProvider: CancelTokenProvider = mock()
    private val getLinksSortOrderUseCase: GetLinksSortOrderUseCase = mock()
    private val sortOrderIntMapper: SortOrderIntMapper = mock()
    private val getOutgoingSharesSortOrderUseCase: GetOutgoingSharesSortOrderUseCase = mock()
    private val getOthersSortOrder: GetOthersSortOrder = mock()
    private val megaCancelToken: MegaCancelToken = mock()
    private val megsSearchFilterMapper: MegaSearchFilterMapper = mock()
    private val megaLocalRoomGateway: MegaLocalRoomGateway = mock()
    private val recentSearchDao: RecentSearchDao = mock()
    private val typedNode: TypedFileNode = mock {
        on { id } doReturn nodeId
    }
    private val megaNode: MegaNode = mock {
        on { handle } doReturn 123456L
    }
    private val megaSearchPage: MegaSearchPage = mock()
    private val megaSearchPageMapper: MegaSearchPageMapper = mock {
        on { invoke(any(), any()) } doReturn megaSearchPage
    }


    @BeforeAll
    fun setUp() {
        underTest = SearchRepositoryImpl(
            nodeMapper = nodeMapper,
            typedNodeMapper = typedNodeMapper,
            megaNodePaging = MegaNodePaging(megaSearchPageMapper),
            megaApiGateway = megaApiGateway,
            megaApiFolderGateway = megaApiFolderGateway,
            ioDispatcher = ioDispatcher,
            cancelTokenProvider = cancelTokenProvider,
            getLinksSOrtOrderUseCase = getLinksSortOrderUseCase,
            sortOrderIntMapper = sortOrderIntMapper,
            megaSearchFilterMapper = megsSearchFilterMapper,
            megaSearchPageMapper = megaSearchPageMapper,
            megaLocalRoomGateway = megaLocalRoomGateway,
            getOutgoingSharesSortOrderUseCase = getOutgoingSharesSortOrderUseCase,
            getOthersSortOrder = getOthersSortOrder,
            recentSearchDao = recentSearchDao
        )
    }

    @Test
    fun `test that when search called with empty query calls getNodeChildren() once`() = runTest {
        whenever(sortOrderIntMapper(any(), any())).thenReturn(0)
        val nodeID = NodeId(-1L)
        val megaNode: MegaNode = mock()
        val query = "Some query"
        val order = SortOrder.ORDER_NONE
        val filter = mock<MegaSearchFilter>()
        whenever(megaNode.handle).thenReturn(-1L)
        whenever(cancelTokenProvider.getOrCreateCancelToken()).thenReturn(megaCancelToken)
        whenever(megaApiGateway.getMegaNodeByHandle(nodeID.longValue)).thenReturn(megaNode)
        whenever(megaLocalRoomGateway.getAllOfflineInfo()).thenReturn(emptyList())
        whenever(
            megsSearchFilterMapper(
                searchQuery = query,
                parentHandle = nodeId,
                searchCategory = SearchCategory.ALL
            )
        ).thenReturn(filter)
        whenever(
            megaApiGateway.getChildren(
                filter = filter,
                order = sortOrderIntMapper(order),
                megaCancelToken = megaCancelToken,
                megaSearchPage = megaSearchPage,
            )
        ).thenReturn(emptyList())
        val list = underTest.getChildren(
            nodeId = nodeId,
            order = SortOrder.ORDER_NONE,
            parameters = SearchParameters(
                query = query,
            ),
        )
        assertThat(list).isEmpty()
    }

    @Test
    fun `test that when search called with some query calls search() once`() = runTest {
        whenever(sortOrderIntMapper(any(), any())).thenReturn(0)
        val nodeID = NodeId(-1L)
        val megaNode: MegaNode = mock()
        val query = "Some query"
        val order = SortOrder.ORDER_NONE
        val filter = mock<MegaSearchFilter>()
        whenever(megaNode.handle).thenReturn(-1L)
        whenever(cancelTokenProvider.getOrCreateCancelToken()).thenReturn(megaCancelToken)
        whenever(megaApiGateway.getMegaNodeByHandle(nodeID.longValue)).thenReturn(megaNode)
        whenever(megaLocalRoomGateway.getAllOfflineInfo()).thenReturn(emptyList())
        whenever(
            megsSearchFilterMapper(
                searchQuery = query,
                parentHandle = nodeID,
                searchCategory = SearchCategory.ALL
            )
        ).thenReturn(filter)


        whenever(
            megaApiGateway.searchWithFilter(
                filter = filter,
                megaCancelToken = megaCancelToken,
                order = sortOrderIntMapper(order),
                megaSearchPage = megaSearchPage,
            )
        ).thenReturn(emptyList())

        underTest.search(
            nodeId = nodeID,
            order = order,
            parameters = SearchParameters(
                query = query,
            ),
        )
        verify(megaApiGateway).searchWithFilter(
            filter,
            sortOrderIntMapper(SortOrder.ORDER_NONE),
            megaCancelToken,
            megaSearchPage,
        )
    }

    @Test
    fun `test that search passes the result limit page to the SDK`() =
        runTest {
            whenever(sortOrderIntMapper(any(), any())).thenReturn(0)
            val nodeID = NodeId(-1L)
            val query = "Limited query"
            val order = SortOrder.ORDER_NONE
            val filter = mock<MegaSearchFilter>()
            whenever(cancelTokenProvider.getOrCreateCancelToken()).thenReturn(megaCancelToken)
            whenever(megaLocalRoomGateway.getAllOfflineInfo()).thenReturn(emptyList())
            whenever(
                megsSearchFilterMapper(
                    searchQuery = query,
                    parentHandle = nodeID,
                    searchCategory = SearchCategory.ALL
                )
            ).thenReturn(filter)
            whenever(
                megaApiGateway.searchWithFilter(
                    filter = filter,
                    megaCancelToken = megaCancelToken,
                    order = sortOrderIntMapper(order),
                    megaSearchPage = megaSearchPage,
                )
            ).thenReturn(emptyList())

            underTest.search(
                nodeId = nodeID,
                order = order,
                parameters = SearchParameters(query = query),
            )

            verify(megaApiGateway).searchWithFilter(
                filter,
                sortOrderIntMapper(order),
                megaCancelToken,
                megaSearchPage,
            )
        }

    @Test
    fun `test that search passes useAndForTextQuery override from parameters to the filter mapper`() =
        runTest {
            whenever(sortOrderIntMapper(any(), any())).thenReturn(0)
            val nodeID = NodeId(-1L)
            val query = "Some query"
            val order = SortOrder.ORDER_NONE
            val filter = mock<MegaSearchFilter>()
            whenever(cancelTokenProvider.getOrCreateCancelToken()).thenReturn(megaCancelToken)
            whenever(megaLocalRoomGateway.getAllOfflineInfo()).thenReturn(emptyList())
            whenever(
                megsSearchFilterMapper(
                    searchQuery = query,
                    parentHandle = nodeID,
                    searchCategory = SearchCategory.ALL,
                    tag = "marketing",
                    useAndForTextQuery = true,
                )
            ).thenReturn(filter)
            whenever(
                megaApiGateway.searchWithFilter(
                    filter = filter,
                    megaCancelToken = megaCancelToken,
                    order = sortOrderIntMapper(order),
                    megaSearchPage = megaSearchPage,
                )
            ).thenReturn(emptyList())

            underTest.search(
                nodeId = nodeID,
                order = order,
                parameters = SearchParameters(
                    query = query,
                    tag = "marketing",
                    useAndForTextQuery = true,
                ),
            )

            verify(megaApiGateway).searchWithFilter(
                filter,
                sortOrderIntMapper(SortOrder.ORDER_NONE),
                megaCancelToken,
                megaSearchPage,
            )
        }

    @Test
    fun `test that searchInFolderLink searches through the folder api and maps nodes as folder link nodes`() =
        runTest {
            whenever(sortOrderIntMapper(any(), any())).thenReturn(0)
            val nodeID = NodeId(123456L)
            val query = "Some query"
            val filter = mock<MegaSearchFilter>()
            whenever(cancelTokenProvider.getOrCreateCancelToken()).thenReturn(megaCancelToken)
            whenever(
                megsSearchFilterMapper(
                    searchQuery = query,
                    parentHandle = nodeID,
                    searchCategory = SearchCategory.ALL,
                )
            ).thenReturn(filter)
            whenever(
                megaApiFolderGateway.search(
                    filter = filter,
                    order = 0,
                    megaCancelToken = megaCancelToken,
                    megaSearchPage = megaSearchPage,
                )
            ).thenReturn(listOf(megaNode))
            whenever(nodeMapper(megaNode, fromFolderLink = true)).thenReturn(typedNode)

            val actual = underTest.searchInFolderLink(
                nodeId = nodeID,
                order = SortOrder.ORDER_NONE,
                parameters = SearchParameters(query = query),
            )

            assertThat(actual.first().id).isEqualTo(nodeId)
        }

    @Test
    fun `test that getInShares returns list of untyped nodes`() = runTest {
        whenever(getOthersSortOrder()).thenReturn(SortOrder.ORDER_NONE)
        whenever(megaApiGateway.getInShares(sortOrderIntMapper(SortOrder.ORDER_NONE))).thenReturn(
            listOf(megaNode)
        )
        whenever(nodeMapper(megaNode)).thenReturn(typedNode)
        val actual = underTest.getInShares()
        assertThat(actual.first().id).isEqualTo(nodeId)
    }

    @Test
    fun `test that getPublicLinks returns list of untyped nodes`() =
        runTest {
            whenever(getLinksSortOrderUseCase(true)).thenReturn(SortOrder.ORDER_NONE)
            whenever(megaApiGateway.getPublicLinks(sortOrderIntMapper(SortOrder.ORDER_NONE)))
                .thenReturn(listOf(megaNode))
            whenever(nodeMapper(megaNode)).thenReturn(typedNode)
            val actual = underTest.getPublicLinks()
            assertThat(actual.first().id).isEqualTo(nodeId)
        }

    @Test
    fun `test that getBackupNodeId returns node id`() = runTest {
        whenever(megaApiGateway.getBackupsNode()).thenReturn(megaNode)
        val actual = underTest.getBackUpNodeId()
        assertThat(actual).isEqualTo(nodeId)
    }

    @Test
    fun `test that getRootNodeId returns node id`() = runTest {
        whenever(megaApiGateway.getRootNode()).thenReturn(megaNode)
        val actual = underTest.getRootNodeId()
        assertThat(actual).isEqualTo(nodeId)
    }

    @Test
    fun `test that getRubbishNodeId returns node id`() = runTest {
        whenever(megaApiGateway.getRubbishBinNode()).thenReturn(megaNode)
        val actual = underTest.getRubbishNodeId()
        assertThat(actual).isEqualTo(nodeId)
    }

    @Test
    fun `test that getOutShares returns list of untyped nodes`() = runTest {
        whenever(getOutgoingSharesSortOrderUseCase()).thenReturn(SortOrder.ORDER_NONE)
        val share = mock<MegaShare> {
            on { nodeHandle } doReturn 123456L
        }
        val shares = listOf(share)
        whenever(megaApiGateway.getOutgoingSharesNode(sortOrderIntMapper(SortOrder.ORDER_NONE))).thenReturn(
            shares
        )
        whenever(megaApiGateway.getMegaNodeByHandle(megaNode.handle)).thenReturn(megaNode)
        whenever(megaNode.handle).thenReturn(123456L)
        whenever(nodeMapper(megaNode)).thenReturn(typedNode)
        val actual = underTest.getOutShares()
        assertThat(actual.first().id).isEqualTo(nodeId)
    }

    @Test
    fun `test that getOutShares requests the outgoing shares in the order that GetOutgoingSharesSortOrderUseCase returns`() =
        runTest {
            val sdkOrder = 4242
            whenever(getOutgoingSharesSortOrderUseCase())
                .thenReturn(SortOrder.ORDER_SHARE_CREATION_DESC)
            whenever(
                sortOrderIntMapper(
                    SortOrder.ORDER_SHARE_CREATION_DESC,
                    SortOrderSource.OutgoingShares,
                )
            ).thenReturn(sdkOrder)
            whenever(megaApiGateway.getOutgoingSharesNode(sdkOrder)).thenReturn(emptyList())

            underTest.getOutShares()

            verify(megaApiGateway).getOutgoingSharesNode(sdkOrder)
        }

    @Test
    fun `test that getInvalidHandle returns invalid node id`() = runTest {
        whenever(megaApiGateway.getInvalidHandle()).thenReturn(-1L)
        val actual = underTest.getInvalidHandle()
        assertThat(actual).isEqualTo(NodeId(-1L))
    }

    @Test
    fun `test that saveRecentSearch calls dao with correct entity when query is not empty`() =
        runTest {
            val query = "test query"
            underTest.saveRecentSearch(query)
            verify(recentSearchDao).insertRecentSearchWithPrefixCleanup(
                argThat { entity ->
                    entity.searchQuery == query && entity.timestamp > 0
                }
            )
        }

    @Test
    fun `test that saveRecentSearch does not call dao when query is empty`() = runTest {
        underTest.saveRecentSearch("")
        verify(recentSearchDao, never()).insertRecentSearchWithPrefixCleanup(any())
    }

    @Test
    fun `test that monitorRecentSearches returns mapped flow of search queries`() = runTest {
        val entities = listOf(
            RecentSearchEntity("query1", 1000L),
            RecentSearchEntity("query2", 2000L)
        )
        whenever(recentSearchDao.monitorRecentSearches()).thenReturn(flowOf(entities))
        val result = underTest.monitorRecentSearches().first()
        assertThat(result).containsExactly("query1", "query2").inOrder()
    }

    @Test
    fun `test that searchPage asks the sdk for one row more than the page limit`() = runTest {
        stubPageQuery()
        whenever(
            megaApiGateway.searchWithFilter(
                filter = anyOrNull(),
                order = any(),
                megaCancelToken = any(),
                megaSearchPage = any(),
            )
        ).thenReturn(emptyList())

        underTest.searchPage(
            nodeId = nodeId,
            order = SortOrder.ORDER_NONE,
            parameters = SearchParameters(query = "query"),
            page = PageRequest(offset = 40, limit = 20),
            folderTypeData = null,
            sensitivityFilter = null,
        )

        verify(megaSearchPageMapper).invoke(offset = 40L, limit = 21L)
    }

    @Test
    fun `test that searchPage reports more rows when the sdk returns more than the page limit`() =
        runTest {
            stubPageQuery()
            val sdkNodes = stubMappedNodes(3)
            whenever(
                megaApiGateway.searchWithFilter(
                    filter = anyOrNull(),
                    order = any(),
                    megaCancelToken = any(),
                    megaSearchPage = any(),
                )
            ).thenReturn(sdkNodes)

            val actual = underTest.searchPage(
                nodeId = nodeId,
                order = SortOrder.ORDER_NONE,
                parameters = SearchParameters(query = "query"),
                page = PageRequest(offset = 10, limit = 2),
                folderTypeData = null,
                sensitivityFilter = null,
            )

            assertThat(actual.nodes).hasSize(2)
            assertThat(actual.hasMore).isTrue()
            assertThat(actual.nextOffset).isEqualTo(12)
        }

    @Test
    fun `test that searchPage reports no more rows when the sdk returns fewer than it asked for`() =
        runTest {
            stubPageQuery()
            val sdkNodes = stubMappedNodes(3)
            whenever(
                megaApiGateway.searchWithFilter(
                    filter = anyOrNull(),
                    order = any(),
                    megaCancelToken = any(),
                    megaSearchPage = any(),
                )
            ).thenReturn(sdkNodes)

            val actual = underTest.searchPage(
                nodeId = nodeId,
                order = SortOrder.ORDER_NONE,
                parameters = SearchParameters(query = "query"),
                page = PageRequest(offset = 0, limit = 3),
                folderTypeData = null,
                sensitivityFilter = null,
            )

            assertThat(actual.nodes).hasSize(3)
            assertThat(actual.hasMore).isFalse()
            assertThat(actual.nextOffset).isEqualTo(3)
        }

    @Test
    fun `test that searchInFolderLinkPage asks the folder link api for one row more than the page limit`() =
        runTest {
            stubPageQuery()
            whenever(
                megaApiFolderGateway.search(
                    filter = anyOrNull(),
                    order = any(),
                    megaCancelToken = any(),
                    megaSearchPage = any(),
                )
            ).thenReturn(emptyList())

            underTest.searchInFolderLinkPage(
                nodeId = nodeId,
                order = SortOrder.ORDER_NONE,
                parameters = SearchParameters(query = "query"),
                page = PageRequest(offset = 80, limit = 40),
                sensitivityFilter = null,
            )

            verify(megaSearchPageMapper).invoke(offset = 80L, limit = 41L)
        }

    @Test
    fun `test that searchInFolderLinkPage reports more rows when the folder link api returns more than the page limit`() =
        runTest {
            stubPageQuery()
            val sdkNodes = stubMappedNodes(2)
            whenever(
                megaApiFolderGateway.search(
                    filter = anyOrNull(),
                    order = any(),
                    megaCancelToken = any(),
                    megaSearchPage = any(),
                )
            ).thenReturn(sdkNodes)

            val actual = underTest.searchInFolderLinkPage(
                nodeId = nodeId,
                order = SortOrder.ORDER_NONE,
                parameters = SearchParameters(query = "query"),
                page = PageRequest(offset = 5, limit = 1),
                sensitivityFilter = null,
            )

            assertThat(actual.nodes).hasSize(1)
            assertThat(actual.hasMore).isTrue()
            assertThat(actual.nextOffset).isEqualTo(6)
        }

    @Test
    fun `test that searchPage leaves sensitive nodes out of the sdk query when asked`() = runTest {
        stubPageQuery()
        whenever(
            megaApiGateway.searchWithFilter(
                filter = anyOrNull(),
                order = any(),
                megaCancelToken = any(),
                megaSearchPage = any(),
            )
        ).thenReturn(emptyList())

        underTest.searchPage(
            nodeId = nodeId,
            order = SortOrder.ORDER_NONE,
            parameters = SearchParameters(query = "sensitive page"),
            page = PageRequest(offset = 0, limit = 20),
            folderTypeData = null,
            sensitivityFilter = SensitivityFilterOption.NonSensitiveOnly,
        )

        verify(megsSearchFilterMapper).invoke(
            searchQuery = "sensitive page",
            parentHandle = nodeId,
            sensitivityFilter = SensitivityFilterOption.NonSensitiveOnly,
        )
    }

    @Test
    fun `test that searchPage leaves sensitive children out of the folder counts when asked`() =
        runTest {
            stubPageQuery()
            val nodes = stubMappedNodes(1)
            whenever(
                megaApiGateway.searchWithFilter(
                    filter = anyOrNull(),
                    order = any(),
                    megaCancelToken = any(),
                    megaSearchPage = any(),
                )
            ).thenReturn(nodes)

            underTest.searchPage(
                nodeId = nodeId,
                order = SortOrder.ORDER_NONE,
                parameters = SearchParameters(query = "sensitive counts page"),
                page = PageRequest(offset = 0, limit = 20),
                folderTypeData = null,
                sensitivityFilter = SensitivityFilterOption.NonSensitiveOnly,
            )

            verify(typedNodeMapper).invoke(
                megaNodes = any(),
                folderTypeData = anyOrNull(),
                offlineItems = anyOrNull(),
                fromFolderLink = any(),
                excludeSensitives = eq(true),
            )
        }

    @Test
    fun `test that searchPage keeps sensitive children in the folder counts without a sensitivity filter`() =
        runTest {
            stubPageQuery()
            val nodes = stubMappedNodes(1)
            whenever(
                megaApiGateway.searchWithFilter(
                    filter = anyOrNull(),
                    order = any(),
                    megaCancelToken = any(),
                    megaSearchPage = any(),
                )
            ).thenReturn(nodes)

            underTest.searchPage(
                nodeId = nodeId,
                order = SortOrder.ORDER_NONE,
                parameters = SearchParameters(query = "page"),
                page = PageRequest(offset = 0, limit = 20),
                folderTypeData = null,
                sensitivityFilter = null,
            )

            verify(typedNodeMapper).invoke(
                megaNodes = any(),
                folderTypeData = anyOrNull(),
                offlineItems = anyOrNull(),
                fromFolderLink = any(),
                excludeSensitives = eq(false),
            )
        }

    @Test
    fun `test that searchInFolderLinkPage leaves sensitive nodes out of the sdk query when asked`() =
        runTest {
            stubPageQuery()
            whenever(
                megaApiFolderGateway.search(
                    filter = anyOrNull(),
                    order = any(),
                    megaCancelToken = any(),
                    megaSearchPage = any(),
                )
            ).thenReturn(emptyList())

            underTest.searchInFolderLinkPage(
                nodeId = nodeId,
                order = SortOrder.ORDER_NONE,
                parameters = SearchParameters(query = "sensitive folder link page"),
                page = PageRequest(offset = 0, limit = 20),
                sensitivityFilter = SensitivityFilterOption.NonSensitiveOnly,
            )

            verify(megsSearchFilterMapper).invoke(
                searchQuery = "sensitive folder link page",
                parentHandle = nodeId,
                sensitivityFilter = SensitivityFilterOption.NonSensitiveOnly,
            )
        }

    @Test
    fun `test that searchPage passes a cancel token of its own to the sdk`() = runTest {
        stubPageQuery()
        val callToken = mock<MegaCancelToken>()
        cancelTokenProvider.stubCallToken(callToken)
        whenever(
            megaApiGateway.searchWithFilter(
                filter = anyOrNull(),
                order = any(),
                megaCancelToken = any(),
                megaSearchPage = any(),
            )
        ).thenReturn(emptyList())

        underTest.searchPage(
            nodeId = nodeId,
            order = SortOrder.ORDER_NONE,
            parameters = SearchParameters(query = "own token"),
            page = PageRequest(offset = 0, limit = 20),
            folderTypeData = null,
            sensitivityFilter = null,
        )

        verify(megaApiGateway).searchWithFilter(
            filter = anyOrNull(),
            order = any(),
            megaCancelToken = eq(callToken),
            megaSearchPage = any(),
        )
    }

    @Test
    fun `test that searchInFolderLinkPage passes a cancel token of its own to the sdk`() =
        runTest {
            stubPageQuery()
            val callToken = mock<MegaCancelToken>()
            cancelTokenProvider.stubCallToken(callToken)
            whenever(
                megaApiFolderGateway.search(
                    filter = anyOrNull(),
                    order = any(),
                    megaCancelToken = any(),
                    megaSearchPage = any(),
                )
            ).thenReturn(emptyList())

            underTest.searchInFolderLinkPage(
                nodeId = nodeId,
                order = SortOrder.ORDER_NONE,
                parameters = SearchParameters(query = "own folder link token"),
                page = PageRequest(offset = 0, limit = 20),
                sensitivityFilter = null,
            )

            verify(megaApiFolderGateway).search(
                filter = anyOrNull(),
                order = any(),
                megaCancelToken = eq(callToken),
                megaSearchPage = any(),
            )
        }

    private suspend fun stubPageQuery() {
        whenever(sortOrderIntMapper(any(), any())).thenReturn(0)
        cancelTokenProvider.stubCallToken(megaCancelToken)
        whenever(megaLocalRoomGateway.getAllOfflineInfo()).thenReturn(emptyList())
    }

    /**
     * Returns [count] SDK nodes, which the typed node mapper maps one for one, so that the page
     * carries them all.
     */
    private suspend fun stubMappedNodes(count: Int): List<MegaNode> {
        whenever(
            typedNodeMapper(
                megaNodes = any(),
                folderTypeData = anyOrNull(),
                offlineItems = anyOrNull(),
                fromFolderLink = any(),
                excludeSensitives = any(),
            )
        ).thenAnswer { invocation ->
            @Suppress("UNCHECKED_CAST")
            (invocation.arguments.first() as List<MegaNode>).map { typedNode }
        }
        return (0 until count).map { index ->
            mock<MegaNode> { on { handle } doReturn index.toLong() }
        }
    }

    companion object {
        private val nodeId = NodeId(123456L)
    }
}