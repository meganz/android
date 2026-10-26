package mega.privacy.android.domain.usecase.node

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodePage
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.PageRequest
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.search.SearchCategory
import mega.privacy.android.domain.entity.search.SearchParameters
import mega.privacy.android.domain.node.BuiltInNodeSourcePolicies
import mega.privacy.android.domain.node.NodeSourcePolicyRegistryImpl
import mega.privacy.android.domain.usecase.node.clouddrive.GetNodeChildrenPageUseCase
import mega.privacy.android.domain.usecase.search.SearchNodesPageUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetNodeListPageUseCaseTest {

    private lateinit var underTest: GetNodeListPageUseCase

    private val getNodeChildrenPageUseCase = mock<GetNodeChildrenPageUseCase>()
    private val searchNodesPageUseCase = mock<SearchNodesPageUseCase>()

    private val folderId = NodeId(1L)
    private val page = PageRequest(offset = 500, limit = 500)
    private val expected =
        NodePage<TypedNode>(nodes = listOf(mock()), nextOffset = 1000, hasMore = true)

    @BeforeAll
    fun setUp() {
        underTest = GetNodeListPageUseCase(
            nodeSourcePolicyRegistry = NodeSourcePolicyRegistryImpl(BuiltInNodeSourcePolicies.policies),
            getNodeChildrenPageUseCase = getNodeChildrenPageUseCase,
            searchNodesPageUseCase = searchNodesPageUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getNodeChildrenPageUseCase, searchNodesPageUseCase)
    }

    @Test
    fun `test that invoke returns the children page when the source has no category`() = runTest {
        whenever(getNodeChildrenPageUseCase(any(), any(), any(), any())).thenReturn(expected)

        val actual = underTest(
            nodeSourceType = NodeSourceType.CLOUD_DRIVE,
            parentId = folderId,
            sortOrder = SortOrder.ORDER_SIZE_DESC,
            excludeSensitives = true,
            page = page,
        )

        assertThat(actual).isEqualTo(expected)
        verify(getNodeChildrenPageUseCase).invoke(
            nodeId = folderId,
            sortOrder = SortOrder.ORDER_SIZE_DESC,
            excludeSensitives = true,
            page = page,
        )
        verifyNoInteractions(searchNodesPageUseCase)
    }

    @Test
    fun `test that invoke searches the category of the source when it has one`() = runTest {
        whenever(searchNodesPageUseCase(any(), any(), any(), any(), any(), any()))
            .thenReturn(expected)

        val actual = underTest(
            nodeSourceType = NodeSourceType.FAVOURITES,
            parentId = NodeId.Invalid,
            sortOrder = SortOrder.ORDER_SIZE_DESC,
            excludeSensitives = true,
            page = page,
        )

        assertThat(actual).isEqualTo(expected)
        verify(searchNodesPageUseCase).invoke(
            parentHandle = NodeId.Invalid,
            nodeSourceType = NodeSourceType.FAVOURITES,
            searchParameters = SearchParameters(query = "", searchCategory = SearchCategory.FAVOURITES),
            sortOrder = SortOrder.ORDER_SIZE_DESC,
            excludeSensitives = true,
            page = page,
        )
        verifyNoInteractions(getNodeChildrenPageUseCase)
    }

    @Test
    fun `test that invoke returns the children page when a category source opens a folder`() =
        runTest {
            whenever(getNodeChildrenPageUseCase(any(), any(), any(), any())).thenReturn(expected)

            val actual = underTest(
                nodeSourceType = NodeSourceType.FAVOURITES,
                parentId = folderId,
                sortOrder = SortOrder.ORDER_DEFAULT_ASC,
                excludeSensitives = false,
                page = page,
            )

            assertThat(actual).isEqualTo(expected)
            verify(getNodeChildrenPageUseCase).invoke(
                nodeId = folderId,
                sortOrder = SortOrder.ORDER_DEFAULT_ASC,
                excludeSensitives = false,
                page = page,
            )
            verifyNoInteractions(searchNodesPageUseCase)
        }

    @Test
    fun `test that invoke searches the audio category for the audio source`() = runTest {
        whenever(searchNodesPageUseCase(any(), any(), any(), any(), any(), any()))
            .thenReturn(expected)

        underTest(
            nodeSourceType = NodeSourceType.AUDIO,
            parentId = NodeId.Invalid,
            sortOrder = SortOrder.ORDER_DEFAULT_ASC,
            excludeSensitives = false,
            page = page,
        )

        verify(searchNodesPageUseCase).invoke(
            parentHandle = NodeId.Invalid,
            nodeSourceType = NodeSourceType.AUDIO,
            searchParameters = SearchParameters(query = "", searchCategory = SearchCategory.AUDIO),
            sortOrder = SortOrder.ORDER_DEFAULT_ASC,
            excludeSensitives = false,
            page = page,
        )
    }
}
