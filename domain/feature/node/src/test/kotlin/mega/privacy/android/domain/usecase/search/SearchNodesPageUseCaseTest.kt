package mega.privacy.android.domain.usecase.search

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.FolderTypeData
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodePage
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.PageRequest
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.search.SearchParameters
import mega.privacy.android.domain.entity.search.SearchTarget
import mega.privacy.android.domain.entity.search.SensitivityFilterOption
import mega.privacy.android.domain.node.BuiltInNodeSourcePolicies
import mega.privacy.android.domain.node.NodeSourcePolicyRegistryImpl
import mega.privacy.android.domain.repository.SearchRepository
import mega.privacy.android.domain.usecase.GetFolderTypeDataUseCase
import mega.privacy.android.domain.usecase.node.GetNodeSourceParentIdUseCase
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class SearchNodesPageUseCaseTest {

    private val searchRepository: SearchRepository = mock {
        onBlocking { getInvalidHandle() } doReturn invalidHandle
    }
    private val getNodeSourceParentIdUseCase: GetNodeSourceParentIdUseCase = mock()
    private val getFolderTypeDataUseCase: GetFolderTypeDataUseCase = mock()
    private val mapIncomingShareNodesUseCase: MapIncomingShareNodesUseCase = mock()

    private val underTest = SearchNodesPageUseCase(
        searchRepository = searchRepository,
        getNodeSourceParentIdUseCase = getNodeSourceParentIdUseCase,
        getFolderTypeDataUseCase = getFolderTypeDataUseCase,
        mapIncomingShareNodesUseCase = mapIncomingShareNodesUseCase,
        nodeSourcePolicyRegistry = NodeSourcePolicyRegistryImpl(
            BuiltInNodeSourcePolicies.policies + folderLinkPolicy.copy(type = publicNodesSource)
        ),
    )

    @Test
    fun `test that invoke searches below the parent the source resolves to`() = runTest {
        val page = PageRequest(offset = 20, limit = 10)
        val parameters = SearchParameters(query = "doc")
        whenever(getNodeSourceParentIdUseCase(NodeSourceType.CLOUD_DRIVE, invalidHandle))
            .thenReturn(rootNodeId)
        whenever(getFolderTypeDataUseCase()).thenReturn(folderTypeData)
        whenever(searchRepository.searchPage(anyOrNull(), any(), any(), any(), anyOrNull(), anyOrNull()))
            .thenReturn(NodePage(nodes = emptyList(), nextOffset = 30, hasMore = true))

        val actual = underTest(
            parentHandle = invalidHandle,
            nodeSourceType = NodeSourceType.CLOUD_DRIVE,
            searchParameters = parameters,
            sortOrder = SortOrder.ORDER_DEFAULT_ASC,
            excludeSensitives = false,
            page = page,
        )

        verify(searchRepository).searchPage(
            nodeId = rootNodeId,
            order = SortOrder.ORDER_DEFAULT_ASC,
            parameters = parameters,
            page = page,
            folderTypeData = folderTypeData,
            sensitivityFilter = null,
        )
        assertThat(actual.nextOffset).isEqualTo(30)
        assertThat(actual.hasMore).isTrue()
    }

    @Test
    fun `test that invoke returns the nodes of the page`() = runTest {
        val folderNode = mock<TypedFolderNode>()
        whenever(searchRepository.searchPage(anyOrNull(), any(), any(), any(), anyOrNull(), anyOrNull()))
            .thenReturn(NodePage(nodes = listOf(folderNode), nextOffset = 1, hasMore = false))

        val actual = underTest(
            parentHandle = NodeId(5),
            nodeSourceType = NodeSourceType.CLOUD_DRIVE,
            searchParameters = SearchParameters(query = "doc"),
            sortOrder = SortOrder.ORDER_DEFAULT_ASC,
            excludeSensitives = false,
            page = PageRequest(offset = 0, limit = 10),
        )

        assertThat(actual.nodes).containsExactly(folderNode)
    }

    @Test
    fun `test that invoke wraps the results of an incoming share search`() = runTest {
        val typedNode = mock<TypedFolderNode>()
        val shareNode = mock<TypedFolderNode>()
        whenever(searchRepository.searchPage(anyOrNull(), any(), any(), any(), anyOrNull(), anyOrNull()))
            .thenReturn(NodePage(nodes = listOf(typedNode), nextOffset = 1, hasMore = false))
        whenever(mapIncomingShareNodesUseCase(listOf<TypedNode>(typedNode), invalidHandle))
            .thenReturn(listOf(shareNode))

        val actual = underTest(
            parentHandle = invalidHandle,
            nodeSourceType = NodeSourceType.INCOMING_SHARES,
            searchParameters = SearchParameters(
                query = "doc",
                searchTarget = SearchTarget.INCOMING_SHARE,
            ),
            sortOrder = SortOrder.ORDER_DEFAULT_ASC,
            excludeSensitives = false,
            page = PageRequest(offset = 0, limit = 10),
        )

        assertThat(actual.nodes).containsExactly(shareNode)
    }

    @Test
    fun `test that invoke does not wrap the results of a search outside the incoming shares`() =
        runTest {
            val typedNode = mock<TypedFolderNode>()
            whenever(searchRepository.searchPage(anyOrNull(), any(), any(), any(), anyOrNull(), anyOrNull()))
                .thenReturn(NodePage(nodes = listOf(typedNode), nextOffset = 1, hasMore = false))

            val actual = underTest(
                parentHandle = NodeId(5),
                nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                searchParameters = SearchParameters(query = "doc"),
                sortOrder = SortOrder.ORDER_DEFAULT_ASC,
                excludeSensitives = false,
                page = PageRequest(offset = 0, limit = 10),
            )

            verify(mapIncomingShareNodesUseCase, never())(any(), any())
            assertThat(actual.nodes).containsExactly(typedNode)
        }

    @Test
    fun `test that invoke asks the folder link api for the requested page`() = runTest {
        val folderNode = mock<TypedFolderNode>()
        val page = PageRequest(offset = 10, limit = 10)
        val parameters = SearchParameters(query = "doc")
        whenever(searchRepository.searchInFolderLinkPage(anyOrNull(), any(), any(), any(), anyOrNull()))
            .thenReturn(NodePage(nodes = listOf(folderNode), nextOffset = 11, hasMore = true))

        val actual = underTest(
            parentHandle = NodeId(7),
            nodeSourceType = NodeSourceType.FOLDER_LINK,
            searchParameters = parameters,
            sortOrder = SortOrder.ORDER_DEFAULT_ASC,
            excludeSensitives = false,
            page = page,
        )

        verify(searchRepository).searchInFolderLinkPage(
            nodeId = NodeId(7),
            order = SortOrder.ORDER_DEFAULT_ASC,
            parameters = parameters,
            page = page,
            sensitivityFilter = null,
        )
        verify(searchRepository, never())
            .searchPage(anyOrNull(), any(), any(), any(), anyOrNull(), anyOrNull())
        verify(getFolderTypeDataUseCase, never())()
        assertThat(actual.nodes).containsExactly(folderNode)
        assertThat(actual.hasMore).isTrue()
    }

    @Test
    fun `test that invoke asks the folder link api when the source policy searches public nodes`() =
        runTest {
            val page = PageRequest(offset = 0, limit = 10)
            val parameters = SearchParameters(query = "doc")
            whenever(searchRepository.searchInFolderLinkPage(anyOrNull(), any(), any(), any(), anyOrNull()))
                .thenReturn(NodePage(nodes = emptyList(), nextOffset = 0, hasMore = false))

            underTest(
                parentHandle = NodeId(7),
                nodeSourceType = publicNodesSource,
                searchParameters = parameters,
                sortOrder = SortOrder.ORDER_DEFAULT_ASC,
                excludeSensitives = false,
                page = page,
            )

            verify(searchRepository).searchInFolderLinkPage(
                nodeId = NodeId(7),
                order = SortOrder.ORDER_DEFAULT_ASC,
                parameters = parameters,
                page = page,
                sensitivityFilter = null,
            )
            verify(searchRepository, never())
                .searchPage(anyOrNull(), any(), any(), any(), anyOrNull(), anyOrNull())
        }

    @Test
    fun `test that invoke leaves sensitive nodes out of the search when they are hidden`() =
        runTest {
            val page = PageRequest(offset = 0, limit = 10)
            val parameters = SearchParameters(query = "doc")
            whenever(searchRepository.searchPage(anyOrNull(), any(), any(), any(), anyOrNull(), anyOrNull()))
                .thenReturn(NodePage(nodes = emptyList(), nextOffset = 0, hasMore = false))

            underTest(
                parentHandle = NodeId(5),
                nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                searchParameters = parameters,
                sortOrder = SortOrder.ORDER_DEFAULT_ASC,
                excludeSensitives = true,
                page = page,
            )

            verify(searchRepository).searchPage(
                nodeId = anyOrNull(),
                order = any(),
                parameters = any(),
                page = any(),
                folderTypeData = anyOrNull(),
                sensitivityFilter = eq(SensitivityFilterOption.NonSensitiveOnly),
            )
        }

    @Test
    fun `test that invoke leaves sensitive nodes out of a folder link search when they are hidden`() =
        runTest {
            val page = PageRequest(offset = 0, limit = 10)
            whenever(searchRepository.searchInFolderLinkPage(anyOrNull(), any(), any(), any(), anyOrNull()))
                .thenReturn(NodePage(nodes = emptyList(), nextOffset = 0, hasMore = false))

            underTest(
                parentHandle = NodeId(7),
                nodeSourceType = NodeSourceType.FOLDER_LINK,
                searchParameters = SearchParameters(query = "doc"),
                sortOrder = SortOrder.ORDER_DEFAULT_ASC,
                excludeSensitives = true,
                page = page,
            )

            verify(searchRepository).searchInFolderLinkPage(
                nodeId = anyOrNull(),
                order = any(),
                parameters = any(),
                page = any(),
                sensitivityFilter = eq(SensitivityFilterOption.NonSensitiveOnly),
            )
        }

    private companion object {
        val invalidHandle = NodeId(-1L)
        val rootNodeId = NodeId(1L)
        val folderTypeData: FolderTypeData = mock()
        val publicNodesSource = NodeSourceType("PUBLIC_NODES_SOURCE")
        val folderLinkPolicy = BuiltInNodeSourcePolicies.policies
            .first { it.type == NodeSourceType.FOLDER_LINK }
    }
}
