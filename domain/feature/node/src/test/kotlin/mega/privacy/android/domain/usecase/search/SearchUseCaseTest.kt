package mega.privacy.android.domain.usecase.search

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.shares.ShareFolderNode
import mega.privacy.android.domain.entity.search.DateFilterOption
import mega.privacy.android.domain.entity.search.SearchCategory
import mega.privacy.android.domain.entity.search.SearchParameters
import mega.privacy.android.domain.entity.search.SearchTarget
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.node.BuiltInNodeSourcePolicies
import mega.privacy.android.domain.node.NodeSourcePolicyRegistryImpl
import mega.privacy.android.domain.repository.FavouritesRepository
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.repository.SearchRepository
import mega.privacy.android.domain.usecase.GetCloudSortOrder
import mega.privacy.android.domain.usecase.favourites.SortFavouritesUseCase
import mega.privacy.android.domain.usecase.node.AddNodesTypeUseCase
import mega.privacy.android.domain.usecase.node.GetNodeSourceParentIdUseCase
import mega.privacy.android.domain.usecase.shares.MapNodeToShareUseCase
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.stream.Stream

class SearchUseCaseTest {

    private val getCloudSortOrder: GetCloudSortOrder = mock()
    private val searchRepository: SearchRepository = mock()
    private val favouritesRepository: FavouritesRepository = mock()
    private val addNodesTypeUseCase: AddNodesTypeUseCase = mock()
    private val sortFavouritesUseCase: SortFavouritesUseCase = mock()
    private val mapNodeToShareUseCase: MapNodeToShareUseCase = mock()
    private val nodeRepository: NodeRepository = mock()
    private val nodeSourcePolicyRegistry = NodeSourcePolicyRegistryImpl(
        BuiltInNodeSourcePolicies.policies + folderLinkPolicy.copy(type = publicNodesSource)
    )

    private val underTest = SearchUseCase(
        getCloudSortOrder = getCloudSortOrder,
        searchRepository = searchRepository,
        favouritesRepository = favouritesRepository,
        sortFavouritesUseCase = sortFavouritesUseCase,
        addNodesTypeUseCase = addNodesTypeUseCase,
        getNodeSourceParentIdUseCase = GetNodeSourceParentIdUseCase(
            searchRepository = searchRepository,
            nodeSourcePolicyRegistry = nodeSourcePolicyRegistry,
        ),
        mapIncomingShareNodesUseCase = MapIncomingShareNodesUseCase(
            nodeRepository = nodeRepository,
            mapNodeToShareUseCase = mapNodeToShareUseCase,
        ),
        nodeSourcePolicyRegistry = nodeSourcePolicyRegistry,
    )

    @Test
    fun `test that getAllFavorites is called when query is empty and parentHandle is invalid and nodeSourceType is FAVOURITES`() =
        runTest {
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            underTest(
                parentHandle = NodeId(-1),
                nodeSourceType = NodeSourceType.FAVOURITES,
                searchParameters = SearchParameters(
                    query = "",
                    searchTarget = SearchTarget.ALL,
                    searchCategory = SearchCategory.FAVOURITES,
                    description = null,
                    tag = null,
                ),
            )
            verify(favouritesRepository).getAllFavorites()
        }

    @Test
    fun `test that getInShares is called when query is empty and parentHandle is invalid and searchTarget is INCOMING_SHARE`() =
        runTest {
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            whenever(searchRepository.getInShares()).thenReturn(emptyList())
            whenever(addNodesTypeUseCase(any())).thenReturn(emptyList())
            underTest(
                parentHandle = NodeId(-1),
                nodeSourceType = NodeSourceType.INCOMING_SHARES,
                searchParameters = SearchParameters(
                    query = "",
                    searchTarget = SearchTarget.INCOMING_SHARE,
                    searchCategory = SearchCategory.ALL,
                    description = null,
                    tag = null,
                ),
            )
            verify(searchRepository).getInShares()
        }

    @Test
    fun `test that getInShares is called when query is empty and description and tag exist and parentHandle is invalid and searchTarget is INCOMING_SHARE`() =
        runTest {
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            whenever(searchRepository.getInShares()).thenReturn(emptyList())
            whenever(addNodesTypeUseCase(any())).thenReturn(emptyList())
            underTest(
                parentHandle = NodeId(-1),
                nodeSourceType = NodeSourceType.INCOMING_SHARES,
                searchParameters = SearchParameters(
                    query = "",
                    searchTarget = SearchTarget.INCOMING_SHARE,
                    searchCategory = SearchCategory.ALL,
                    description = "description",
                    tag = "tag",
                ),
            )
            verify(searchRepository).getInShares()
        }

    @Test
    fun `test that getOutShares is called when query is empty and parentHandle is invalid and searchTarget is OUTGOING_SHARE`() =
        runTest {
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            underTest(
                parentHandle = NodeId(-1),
                nodeSourceType = NodeSourceType.OUTGOING_SHARES,
                searchParameters = SearchParameters(
                    query = "",
                    searchTarget = SearchTarget.OUTGOING_SHARE,
                    searchCategory = SearchCategory.ALL,
                    description = null,
                    tag = null,
                ),
            )
            verify(searchRepository).getOutShares()
        }

    @Test
    fun `test that getOutShares is not called when query is empty but description and tag exist and parentHandle is invalid and searchTarget is OUTGOING_SHARE`() =
        runTest {
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            underTest(
                parentHandle = NodeId(-1),
                nodeSourceType = NodeSourceType.OUTGOING_SHARES,
                searchParameters = SearchParameters(
                    query = "",
                    searchTarget = SearchTarget.OUTGOING_SHARE,
                    searchCategory = SearchCategory.ALL,
                    description = "description",
                    tag = "tag",
                ),
            )
            verify(searchRepository, times(0)).getOutShares()
        }

    @Test
    fun `test that getPublicLinks is called when query is empty and parentHandle is invalid and searchTarget is LINKS_SHARE`() =
        runTest {
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            underTest(
                parentHandle = NodeId(-1),
                nodeSourceType = NodeSourceType.LINKS,
                searchParameters = SearchParameters(
                    query = "",
                    searchTarget = SearchTarget.LINKS_SHARE,
                    searchCategory = SearchCategory.ALL,
                    description = null,
                    tag = null,
                ),
            )
            verify(searchRepository).getPublicLinks()
        }

    @Test
    fun `test that getPublicLinks is not called when query is empty but description and tag exist and parentHandle is invalid and searchTarget is LINKS_SHARE`() =
        runTest {
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            underTest(
                parentHandle = NodeId(-1),
                nodeSourceType = NodeSourceType.LINKS,
                searchParameters = SearchParameters(
                    query = "",
                    searchTarget = SearchTarget.LINKS_SHARE,
                    searchCategory = SearchCategory.ALL,
                    description = "description",
                    tag = "tag",
                ),
            )
            verify(searchRepository, times(0)).getPublicLinks()
        }

    @Test
    fun `test that search is called when query is empty and description and tag exist and parentHandle is invalid and searchTarget is OUTGOING_SHARE`() {
        runTest {
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            whenever(getCloudSortOrder()).thenReturn(SortOrder.ORDER_NONE)
            val searchParameters = SearchParameters(
                query = "",
                searchTarget = SearchTarget.OUTGOING_SHARE,
                searchCategory = SearchCategory.ALL,
                description = "description",
                tag = "tag",
            )

            underTest(
                parentHandle = NodeId(-1),
                nodeSourceType = NodeSourceType.OUTGOING_SHARES,
                searchParameters = searchParameters,
            )
            verify(searchRepository).search(
                nodeId = null,
                order = getCloudSortOrder(),
                parameters = searchParameters,
            )
        }
    }

    @Test
    fun `test that search is called when query is empty and description and tag exist and parentHandle is invalid and searchTarget is LINKS_SHARE`() {
        runTest {
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            whenever(getCloudSortOrder()).thenReturn(SortOrder.ORDER_NONE)
            val searchParameters = SearchParameters(
                query = "",
                searchTarget = SearchTarget.LINKS_SHARE,
                searchCategory = SearchCategory.ALL,
                description = "description",
                tag = "tag",
            )

            underTest(
                parentHandle = NodeId(-1),
                nodeSourceType = NodeSourceType.LINKS,
                searchParameters = searchParameters,
            )
            verify(searchRepository).search(
                nodeId = null,
                order = getCloudSortOrder(),
                parameters = searchParameters,
            )
        }
    }

    @Test
    fun `test that getChildren is called when query is empty and source type is cloud drive`() =
        runTest {
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            whenever(getCloudSortOrder()).thenReturn(SortOrder.ORDER_NONE)
            whenever(searchRepository.getRootNodeId()).thenReturn(NodeId(-1))
            underTest(
                parentHandle = NodeId(-1),
                nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                searchParameters = SearchParameters(
                    query = "",
                    searchCategory = SearchCategory.ALL
                ),
            )
            verify(searchRepository).getChildren(
                nodeId = NodeId(-1),
                order = getCloudSortOrder(),
                parameters = SearchParameters(
                    query = "",
                    searchTarget = SearchTarget.ROOT_NODES,
                    searchCategory = SearchCategory.ALL,
                ),
            )
        }

    @Test
    fun `test that getChildren is called when query is empty and source type is backups`() =
        runTest {
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            whenever(getCloudSortOrder()).thenReturn(SortOrder.ORDER_NONE)
            whenever(searchRepository.getBackUpNodeId()).thenReturn(NodeId(-1))
            underTest(
                parentHandle = NodeId(-1),
                nodeSourceType = NodeSourceType.BACKUPS,
                searchParameters = SearchParameters(
                    query = "",
                    searchCategory = SearchCategory.ALL
                ),
            )
            verify(searchRepository).getChildren(
                nodeId = NodeId(-1),
                order = getCloudSortOrder(),
                parameters = SearchParameters(
                    query = "",
                    searchTarget = SearchTarget.ROOT_NODES,
                    searchCategory = SearchCategory.ALL,
                ),
            )
        }

    @Test
    fun `test that getChildren is called when query is empty and source type is rubbish bin`() =
        runTest {
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            whenever(getCloudSortOrder()).thenReturn(SortOrder.ORDER_NONE)
            whenever(searchRepository.getRubbishNodeId()).thenReturn(NodeId(-1))
            underTest(
                parentHandle = NodeId(-1),
                nodeSourceType = NodeSourceType.RUBBISH_BIN,
                searchParameters = SearchParameters(
                    query = "",
                    searchCategory = SearchCategory.ALL
                ),
            )
            verify(searchRepository).getChildren(
                nodeId = NodeId(-1),
                order = getCloudSortOrder(),
                parameters = SearchParameters(
                    query = "",
                    searchTarget = SearchTarget.ROOT_NODES,
                    searchCategory = SearchCategory.ALL,
                ),
            )
        }

    @Test
    fun `test that getChildren is called when query is empty and parent handle is not invalid handle`() =
        runTest {
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            whenever(getCloudSortOrder()).thenReturn(SortOrder.ORDER_NONE)
            whenever(searchRepository.getRubbishNodeId()).thenReturn(NodeId(-1))
            underTest(
                parentHandle = NodeId(123456),
                nodeSourceType = NodeSourceType.RUBBISH_BIN,
                searchParameters = SearchParameters(
                    query = "",
                    searchCategory = SearchCategory.ALL
                ),
            )
            verify(searchRepository).getChildren(
                nodeId = NodeId(123456),
                order = getCloudSortOrder(),
                parameters = SearchParameters(
                    query = "",
                    searchTarget = SearchTarget.ROOT_NODES,
                    searchCategory = SearchCategory.ALL,
                ),
            )
        }

    @Test
    fun `test that search is called when query is not empty`() {
        runTest {
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            whenever(getCloudSortOrder()).thenReturn(SortOrder.ORDER_NONE)
            whenever(searchRepository.getRubbishNodeId()).thenReturn(NodeId(-1))
            underTest(
                parentHandle = NodeId(123456),
                nodeSourceType = NodeSourceType.RUBBISH_BIN,
                searchParameters = SearchParameters(
                    query = "test",
                    searchCategory = SearchCategory.ALL,
                    modificationDate = DateFilterOption.Today,
                ),
            )
            verify(searchRepository).search(
                nodeId = NodeId(123456),
                order = getCloudSortOrder(),
                parameters = SearchParameters(
                    query = "test",
                    searchTarget = SearchTarget.ROOT_NODES,
                    searchCategory = SearchCategory.ALL,
                    modificationDate = DateFilterOption.Today,
                    creationDate = null
                ),
            )
        }
    }

    @Test
    fun `test that search is called when tag search is triggered`() {
        runTest {
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            whenever(getCloudSortOrder()).thenReturn(SortOrder.ORDER_NONE)
            whenever(searchRepository.getRubbishNodeId()).thenReturn(NodeId(-1))
            underTest(
                parentHandle = NodeId(123456),
                nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                searchParameters = SearchParameters(
                    query = "",
                    searchCategory = SearchCategory.ALL,
                    tag = "tag"
                ),
            )
            verify(searchRepository).search(
                nodeId = NodeId(123456),
                order = getCloudSortOrder(),
                parameters = SearchParameters(
                    query = "",
                    searchTarget = SearchTarget.ROOT_NODES,
                    searchCategory = SearchCategory.ALL,
                    tag = "tag",
                ),
            )
        }
    }

    @Test
    fun `test that getChildren is called when tag and query is empty`() {
        runTest {
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            whenever(getCloudSortOrder()).thenReturn(SortOrder.ORDER_NONE)
            whenever(searchRepository.getRubbishNodeId()).thenReturn(NodeId(-1))
            underTest(
                parentHandle = NodeId(123456),
                nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                searchParameters = SearchParameters(
                    query = "",
                    searchCategory = SearchCategory.ALL,
                ),
            )
            verify(searchRepository).getChildren(
                nodeId = NodeId(123456),
                order = getCloudSortOrder(),
                parameters = SearchParameters(
                    query = "",
                    searchTarget = SearchTarget.ROOT_NODES,
                    searchCategory = SearchCategory.ALL,
                ),
            )
        }
    }

    @Test
    fun `test that searchInFolderLink is called when query is empty and source type is folder link`() =
        runTest {
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            whenever(getCloudSortOrder()).thenReturn(SortOrder.ORDER_NONE)
            val searchParameters = SearchParameters(
                query = "",
                searchCategory = SearchCategory.ALL,
            )
            underTest(
                parentHandle = NodeId(123456),
                nodeSourceType = NodeSourceType.FOLDER_LINK,
                searchParameters = searchParameters,
            )
            verify(searchRepository).searchInFolderLink(
                nodeId = NodeId(123456),
                order = getCloudSortOrder(),
                parameters = searchParameters,
            )
        }

    @Test
    fun `test that searchInFolderLink is called when query is not empty and source type is folder link`() =
        runTest {
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            whenever(getCloudSortOrder()).thenReturn(SortOrder.ORDER_NONE)
            val searchParameters = SearchParameters(
                query = "test",
                searchCategory = SearchCategory.ALL,
                tag = "test",
            )
            underTest(
                parentHandle = NodeId(123456),
                nodeSourceType = NodeSourceType.FOLDER_LINK,
                searchParameters = searchParameters,
            )
            verify(searchRepository).searchInFolderLink(
                nodeId = NodeId(123456),
                order = getCloudSortOrder(),
                parameters = searchParameters,
            )
        }

    @Test
    fun `test that searchInFolderLink is called when the source policy searches public nodes`() =
        runTest {
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            whenever(getCloudSortOrder()).thenReturn(SortOrder.ORDER_NONE)
            val searchParameters = SearchParameters(query = "test")

            underTest(
                parentHandle = NodeId(123456),
                nodeSourceType = publicNodesSource,
                searchParameters = searchParameters,
            )

            verify(searchRepository).searchInFolderLink(
                nodeId = NodeId(123456),
                order = SortOrder.ORDER_NONE,
                parameters = searchParameters,
            )
            verify(searchRepository, never()).search(anyOrNull(), any(), any())
        }

    @Test
    fun `test that root incoming share search results are wrapped as share nodes while inner results stay plain`() =
        runTest {
            val rootNode = mock<TypedFolderNode> {
                on { id }.thenReturn(NodeId(123L))
                on { parentId }.thenReturn(NodeId(-1))
            }
            val innerNode = mock<TypedFolderNode> {
                on { id }.thenReturn(NodeId(999L))
                on { parentId }.thenReturn(NodeId(555L))
            }
            val shareNode = mock<ShareFolderNode>()
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            whenever(getCloudSortOrder()).thenReturn(SortOrder.ORDER_NONE)
            whenever(searchRepository.search(anyOrNull(), any(), any())).thenReturn(emptyList())
            whenever(addNodesTypeUseCase(any())).thenReturn(listOf(rootNode, innerNode))
            whenever(nodeRepository.getNodeAccessPermission(NodeId(123L))).thenReturn(
                AccessPermission.READ
            )
            whenever(nodeRepository.getIncomingShareParentUserEmail(NodeId(123L))).thenReturn("sharer@mega.co.nz")
            whenever(mapNodeToShareUseCase(eq(rootNode), anyOrNull())).thenReturn(shareNode)

            val result = underTest(
                parentHandle = NodeId(-1),
                nodeSourceType = NodeSourceType.INCOMING_SHARES,
                searchParameters = SearchParameters(
                    query = "doc",
                    searchTarget = SearchTarget.INCOMING_SHARE,
                    searchCategory = SearchCategory.ALL,
                    description = null,
                    tag = null,
                ),
            )

            assertThat(result).containsExactly(shareNode, innerNode).inOrder()
            verify(nodeRepository, times(0)).getNodeAccessPermission(NodeId(999L))
            verify(mapNodeToShareUseCase, times(0)).invoke(eq(innerNode), anyOrNull())
        }

    @Test
    fun `test that root incoming share with no access stays plain`() =
        runTest {
            val rootNode = mock<TypedFolderNode> {
                on { id }.thenReturn(NodeId(123L))
                on { parentId }.thenReturn(NodeId(-1))
            }
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            whenever(getCloudSortOrder()).thenReturn(SortOrder.ORDER_NONE)
            whenever(searchRepository.search(anyOrNull(), any(), any())).thenReturn(emptyList())
            whenever(addNodesTypeUseCase(any())).thenReturn(listOf(rootNode))
            whenever(nodeRepository.getNodeAccessPermission(NodeId(123L))).thenReturn(null)

            val result = underTest(
                parentHandle = NodeId(-1),
                nodeSourceType = NodeSourceType.INCOMING_SHARES,
                searchParameters = SearchParameters(
                    query = "doc",
                    searchTarget = SearchTarget.INCOMING_SHARE,
                    searchCategory = SearchCategory.ALL,
                    description = null,
                    tag = null,
                ),
            )

            assertThat(result).containsExactly(rootNode)
            verify(mapNodeToShareUseCase, times(0)).invoke(any(), anyOrNull())
        }

    @Test
    fun `test that non incoming share search results are not wrapped as share nodes`() =
        runTest {
            val folderNode = mock<TypedFolderNode>()
            whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
            whenever(getCloudSortOrder()).thenReturn(SortOrder.ORDER_NONE)
            whenever(searchRepository.getRootNodeId()).thenReturn(NodeId(-1))
            whenever(searchRepository.search(anyOrNull(), any(), any())).thenReturn(emptyList())
            whenever(addNodesTypeUseCase(any())).thenReturn(listOf(folderNode))

            val result = underTest(
                parentHandle = NodeId(-1),
                nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                searchParameters = SearchParameters(
                    query = "doc",
                    searchTarget = SearchTarget.ROOT_NODES,
                    searchCategory = SearchCategory.ALL,
                    description = null,
                    tag = null,
                ),
            )

            assertThat(result).containsExactly(folderNode)
            verify(nodeRepository, times(0)).getNodeAccessPermission(any())
        }

    @ParameterizedTest(name = "when node source type is {0}, then the parent node is {1}")
    @MethodSource("provideSearchRootParameters")
    fun `test that invoke searches from the root node of the source policy when parentHandle is invalid`(
        nodeSourceType: NodeSourceType,
        expectedParentNode: NodeId?,
    ) = runTest {
        whenever(searchRepository.getInvalidHandle()).thenReturn(NodeId(-1))
        whenever(getCloudSortOrder()).thenReturn(SortOrder.ORDER_NONE)
        whenever(searchRepository.getRootNodeId()).thenReturn(cloudRootNodeId)
        whenever(searchRepository.getRubbishNodeId()).thenReturn(rubbishRootNodeId)
        whenever(searchRepository.getBackUpNodeId()).thenReturn(backupsRootNodeId)
        val searchParameters = SearchParameters(
            query = "query",
            searchTarget = SearchTarget.ROOT_NODES,
            searchCategory = SearchCategory.ALL,
        )

        underTest(
            parentHandle = NodeId(-1),
            nodeSourceType = nodeSourceType,
            searchParameters = searchParameters,
        )

        verify(searchRepository).search(
            nodeId = expectedParentNode,
            order = SortOrder.ORDER_NONE,
            parameters = searchParameters,
        )
    }

    companion object {
        private val cloudRootNodeId = NodeId(1L)
        private val rubbishRootNodeId = NodeId(2L)
        private val backupsRootNodeId = NodeId(3L)
        private val publicNodesSource = NodeSourceType("PUBLIC_NODES_SOURCE")
        private val folderLinkPolicy = BuiltInNodeSourcePolicies.policies
            .first { it.type == NodeSourceType.FOLDER_LINK }

        @JvmStatic
        fun provideSearchRootParameters(): Stream<Arguments> = Stream.of(
            Arguments.of(NodeSourceType.CLOUD_DRIVE, cloudRootNodeId),
            Arguments.of(NodeSourceType.RUBBISH_BIN, rubbishRootNodeId),
            Arguments.of(NodeSourceType.BACKUPS, backupsRootNodeId),
            Arguments.of(NodeSourceType.HOME, null),
            Arguments.of(NodeSourceType.INCOMING_SHARES, null),
            Arguments.of(NodeSourceType.OTHER, null),
        )
    }
}
