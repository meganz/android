package mega.privacy.android.domain.usecase.folderlink

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodePage
import mega.privacy.android.domain.entity.node.PageRequest
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.repository.FolderLinkRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetFolderLinkChildrenPageUseCaseTest {

    private lateinit var underTest: GetFolderLinkChildrenPageUseCase

    private val folderLinkRepository = mock<FolderLinkRepository>()

    private val parentId = NodeId(1L)
    private val page = PageRequest(offset = 500, limit = 500)
    private val expected =
        NodePage<TypedNode>(nodes = listOf(mock()), nextOffset = 1000, hasMore = true)

    @BeforeAll
    fun setUp() {
        underTest = GetFolderLinkChildrenPageUseCase(folderLinkRepository = folderLinkRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(folderLinkRepository)
    }

    @Test
    fun `test that invoke returns the page from the repository`() = runTest {
        whenever(folderLinkRepository.getTypedChildrenPage(any(), any(), any())).thenReturn(expected)

        val actual = underTest(
            parentId = parentId,
            sortOrder = SortOrder.ORDER_DEFAULT_ASC,
            page = page,
        )

        assertThat(actual).isEqualTo(expected)
    }

    @Test
    fun `test that invoke passes the folder, the sort order and the page to the repository`() =
        runTest {
            whenever(folderLinkRepository.getTypedChildrenPage(any(), any(), any()))
                .thenReturn(expected)

            underTest(
                parentId = parentId,
                sortOrder = SortOrder.ORDER_MODIFICATION_DESC,
                page = page,
            )

            verify(folderLinkRepository).getTypedChildrenPage(
                parentId = parentId,
                order = SortOrder.ORDER_MODIFICATION_DESC,
                page = page,
            )
        }
}
