package mega.privacy.android.domain.usecase.node.batchrename

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameResult
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameRule
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameTextPosition
import mega.privacy.android.domain.usecase.node.NodeExistsInCurrentLocationUseCase
import mega.privacy.android.domain.usecase.node.RenameNodeUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BatchRenameNodesUseCaseTest {

    private lateinit var underTest: BatchRenameNodesUseCase

    private val nodeExistsInCurrentLocationUseCase = mock<NodeExistsInCurrentLocationUseCase>()
    private val renameNodeUseCase = mock<RenameNodeUseCase>()

    private val parentId = NodeId(100L)
    private val addRule = BatchRenameRule.AddText("_2026", BatchRenameTextPosition.AfterName)

    @BeforeAll
    fun setUp() {
        underTest = BatchRenameNodesUseCase(
            getBatchRenameNameUseCase = GetBatchRenameNameUseCase(),
            nodeExistsInCurrentLocationUseCase = nodeExistsInCurrentLocationUseCase,
            renameNodeUseCase = renameNodeUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(nodeExistsInCurrentLocationUseCase, renameNodeUseCase)
    }

    private fun file(handle: Long, name: String) = mock<FileNode> {
        on { id } doReturn NodeId(handle)
        on { this.name } doReturn name
        on { parentId } doReturn parentId
    }

    private fun folder(handle: Long, name: String) = mock<FolderNode> {
        on { id } doReturn NodeId(handle)
        on { this.name } doReturn name
        on { parentId } doReturn parentId
    }

    private suspend fun stubExistingNames(vararg names: String) {
        whenever(nodeExistsInCurrentLocationUseCase(any(), any())).thenReturn(false)
        names.forEach {
            whenever(nodeExistsInCurrentLocationUseCase(parentId, it)).thenReturn(true)
        }
    }

    @Test
    fun `test that invoke renames every node and returns the result`() = runTest {
        stubExistingNames("a.jpg", "b.png")

        val result = underTest(listOf(file(1, "a.jpg"), file(2, "b.png")), addRule)

        verify(renameNodeUseCase).invoke(1, "a_2026.jpg")
        verify(renameNodeUseCase).invoke(2, "b_2026.png")
        assertThat(result).isEqualTo(BatchRenameResult(2, 0, 0))
    }

    @Test
    fun `test that invoke sends all renames before the first rename finishes`() = runTest {
        stubExistingNames("a.jpg", "b.jpg")
        val response = CompletableDeferred<Unit>()
        whenever(renameNodeUseCase(any(), any())).doSuspendableAnswer { response.await() }

        val rename = async { underTest(listOf(file(1, "a.jpg"), file(2, "b.jpg")), addRule) }
        runCurrent()

        verify(renameNodeUseCase).invoke(1, "a_2026.jpg")
        verify(renameNodeUseCase).invoke(2, "b_2026.jpg")
        response.complete(Unit)
        assertThat(rename.await()).isEqualTo(BatchRenameResult(2, 0, 0))
    }

    @Test
    fun `test that invoke adds a counter when the new name exists outside the batch`() = runTest {
        stubExistingNames("a.jpg", "a_2026.jpg", "a_2026 (1).jpg")

        underTest(listOf(file(1, "a.jpg")), addRule)

        verify(renameNodeUseCase).invoke(1, "a_2026 (2).jpg")
    }

    @Test
    fun `test that invoke adds a counter when two nodes get the same new name`() = runTest {
        stubExistingNames("Holiday 1.jpg", "holiday 1.jpg")
        val rule = BatchRenameRule.ReplaceText(find = "holiday ", replaceWith = "Trip")

        underTest(listOf(file(1, "Holiday 1.jpg"), file(2, "holiday 1.jpg")), rule)

        verify(renameNodeUseCase).invoke(1, "Trip1.jpg")
        verify(renameNodeUseCase).invoke(2, "Trip1 (1).jpg")
    }

    @Test
    fun `test that invoke renames the node that has a new name before the node that takes it`() =
        runTest {
            stubExistingNames("x.jpg", "x_1.jpg", "x_1_1.jpg")
            val rule = BatchRenameRule.AddText("_1", BatchRenameTextPosition.AfterName)

            underTest(listOf(file(1, "x.jpg"), file(2, "x_1.jpg"), file(3, "x_1_1.jpg")), rule)

            val order = inOrder(renameNodeUseCase)
            order.verify(renameNodeUseCase).invoke(3, "x_1_1_1.jpg")
            order.verify(renameNodeUseCase).invoke(2, "x_1_1.jpg")
            order.verify(renameNodeUseCase).invoke(1, "x_1.jpg")
        }

    @Test
    fun `test that invoke sends the rename that takes a name after the rename that frees it finishes`() =
        runTest {
            stubExistingNames("x.jpg", "x_1.jpg")
            val response = CompletableDeferred<Unit>()
            whenever(renameNodeUseCase(2, "x_1_1.jpg")).doSuspendableAnswer { response.await() }
            val rule = BatchRenameRule.AddText("_1", BatchRenameTextPosition.AfterName)

            val rename = async { underTest(listOf(file(1, "x.jpg"), file(2, "x_1.jpg")), rule) }
            runCurrent()

            verify(renameNodeUseCase, never()).invoke(eq(1L), any())
            response.complete(Unit)
            rename.await()
            verify(renameNodeUseCase).invoke(1, "x_1.jpg")
        }

    @Test
    fun `test that invoke adds a counter when the node that has the new name fails`() = runTest {
        stubExistingNames("x.jpg", "x_1.jpg")
        whenever(renameNodeUseCase(2, "x_1_1.jpg")).thenThrow(RuntimeException())
        val rule = BatchRenameRule.AddText("_1", BatchRenameTextPosition.AfterName)

        val result = underTest(listOf(file(1, "x.jpg"), file(2, "x_1.jpg")), rule)

        verify(renameNodeUseCase).invoke(1, "x_1 (1).jpg")
        assertThat(result).isEqualTo(BatchRenameResult(1, 1, 0))
    }

    @Test
    fun `test that invoke keeps the current name when the counter gives the current name`() =
        runTest {
            stubExistingNames("Photo.jpg", "Photo (1).jpg")
            val rule = BatchRenameRule.ReplaceText(find = " (1)", replaceWith = "")

            val result = underTest(listOf(file(1, "Photo (1).jpg")), rule)

            verify(renameNodeUseCase, never()).invoke(any(), any())
            assertThat(result).isEqualTo(BatchRenameResult(0, 0, 1))
        }

    @Test
    fun `test that invoke adds a counter to one node when two nodes swap names`() = runTest {
        stubExistingNames("a.jpg", "b.jpg")
        val swapName = mock<GetBatchRenameNameUseCase> {
            on { invoke(eq("a.jpg"), any(), any()) } doReturn "b.jpg"
            on { invoke(eq("b.jpg"), any(), any()) } doReturn "a.jpg"
        }
        val swapTest = BatchRenameNodesUseCase(
            getBatchRenameNameUseCase = swapName,
            nodeExistsInCurrentLocationUseCase = nodeExistsInCurrentLocationUseCase,
            renameNodeUseCase = renameNodeUseCase,
        )

        val result = swapTest(listOf(file(1, "a.jpg"), file(2, "b.jpg")), addRule)

        val order = inOrder(renameNodeUseCase)
        order.verify(renameNodeUseCase).invoke(2, "a (1).jpg")
        order.verify(renameNodeUseCase).invoke(1, "b.jpg")
        assertThat(result).isEqualTo(BatchRenameResult(2, 0, 0))
    }

    @Test
    fun `test that invoke adds a counter when a node that keeps its name has the new name`() = runTest {
        stubExistingNames("a.jpg", "b.jpg")
        val rule = BatchRenameRule.ReplaceText(find = "a", replaceWith = "b")

        underTest(listOf(file(1, "a.jpg"), file(2, "b.jpg")), rule)

        verify(renameNodeUseCase).invoke(1, "b (1).jpg")
    }

    @Test
    fun `test that invoke checks the names in each folder separately`() = runTest {
        whenever(nodeExistsInCurrentLocationUseCase(any(), any())).thenReturn(false)
        val other = mock<FileNode> {
            on { id } doReturn NodeId(2L)
            on { name } doReturn "a.jpg"
            on { parentId } doReturn NodeId(200L)
        }

        underTest(listOf(file(1, "a.jpg"), other), addRule)

        verify(renameNodeUseCase).invoke(1, "a_2026.jpg")
        verify(renameNodeUseCase).invoke(2, "a_2026.jpg")
    }

    @Test
    fun `test that invoke counts a node as failed when the name check fails`() = runTest {
        stubExistingNames("a.jpg", "b.jpg")
        whenever(nodeExistsInCurrentLocationUseCase(parentId, "a_2026.jpg"))
            .thenThrow(RuntimeException())

        val result = underTest(listOf(file(1, "a.jpg"), file(2, "b.jpg")), addRule)

        verify(renameNodeUseCase, never()).invoke(eq(1L), any())
        verify(renameNodeUseCase).invoke(2, "b_2026.jpg")
        assertThat(result).isEqualTo(BatchRenameResult(1, 1, 0))
    }

    @Test
    fun `test that invoke rethrows a cancellation from the rename`() = runTest {
        stubExistingNames("a.jpg")
        whenever(renameNodeUseCase(1, "a_2026.jpg")).thenThrow(CancellationException())

        val error = runCatching { underTest(listOf(file(1, "a.jpg")), addRule) }.exceptionOrNull()

        assertThat(error).isInstanceOf(CancellationException::class.java)
    }

    @Test
    fun `test that invoke adds the counter to a folder name without an extension`() = runTest {
        stubExistingNames("v1.0", "old v1.0")
        val rule = BatchRenameRule.AddText("old ", BatchRenameTextPosition.BeforeName)

        underTest(listOf(folder(1, "v1.0")), rule)

        verify(renameNodeUseCase).invoke(1, "old v1.0 (1)")
    }

    @Test
    fun `test that invoke skips a node that the rule does not change`() = runTest {
        stubExistingNames("a.jpg", "b.jpg")
        val rule = BatchRenameRule.ReplaceText(find = "a", replaceWith = "c")

        val result = underTest(listOf(file(1, "a.jpg"), file(2, "b.jpg")), rule)

        verify(renameNodeUseCase).invoke(1, "c.jpg")
        verify(renameNodeUseCase, never()).invoke(eq(2L), any())
        assertThat(result).isEqualTo(BatchRenameResult(1, 0, 1))
    }

    @Test
    fun `test that invoke counts a failed rename and renames the other nodes`() = runTest {
        stubExistingNames("a.jpg", "b.jpg")
        whenever(renameNodeUseCase(1, "a_2026.jpg")).thenThrow(RuntimeException())

        val result = underTest(listOf(file(1, "a.jpg"), file(2, "b.jpg")), addRule)

        verify(renameNodeUseCase).invoke(2, "b_2026.jpg")
        assertThat(result).isEqualTo(BatchRenameResult(1, 1, 0))
    }
}
