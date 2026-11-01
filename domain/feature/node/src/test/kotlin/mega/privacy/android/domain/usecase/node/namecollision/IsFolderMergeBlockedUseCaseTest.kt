package mega.privacy.android.domain.usecase.node.namecollision

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.UnTypedNode
import mega.privacy.android.domain.repository.NodeRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IsFolderMergeBlockedUseCaseTest {
    private lateinit var underTest: IsFolderMergeBlockedUseCase

    private val nodeRepository = mock<NodeRepository>()

    @BeforeAll
    fun setUp() {
        underTest = IsFolderMergeBlockedUseCase(nodeRepository = nodeRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(nodeRepository)
    }

    @Test
    fun `test that invoke returns false when no merged folder is shared`() = runTest {
        val sourceParent = folder(id = 100L, name = "Parent")
        val source = folder(id = 1L, name = "Folder")
        val destination = folder(id = 2L, name = "Folder")
        stubTopLevelFolders(source, destination, sourceParent = sourceParent)
        stubChildren(source, emptyList())
        stubChildren(destination, emptyList())

        assertThat(underTest(source.id, destination.id)).isFalse()
    }

    @Test
    fun `test that invoke returns true when the source folder is an outgoing share`() = runTest {
        val source = folder(id = 1L, name = "Folder", isShared = true)
        val destination = folder(id = 2L, name = "Folder")
        stubTopLevelFolders(source, destination)

        assertThat(underTest(source.id, destination.id)).isTrue()
    }

    @Test
    fun `test that invoke returns true when the destination folder is a pending outgoing share`() =
        runTest {
            val source = folder(id = 1L, name = "Folder")
            val destination = folder(id = 2L, name = "Folder", isPendingShare = true)
            stubTopLevelFolders(source, destination)

            assertThat(underTest(source.id, destination.id)).isTrue()
        }

    @Test
    fun `test that invoke returns true when the destination folder is an incoming share`() =
        runTest {
            val source = folder(id = 1L, name = "Folder")
            val destination = folder(id = 2L, name = "Folder", isIncomingShare = true)
            stubTopLevelFolders(source, destination)

            assertThat(underTest(source.id, destination.id)).isTrue()
        }

    @Test
    fun `test that invoke returns true when an ancestor of the source folder is shared`() =
        runTest {
            val source = folder(id = 1L, name = "Folder")
            val destination = folder(id = 2L, name = "Folder")
            stubTopLevelFolders(
                source,
                destination,
                sourceParent = folder(id = 100L, name = "Parent", isShared = true),
            )

            assertThat(underTest(source.id, destination.id)).isTrue()
        }

    @Test
    fun `test that invoke returns true when a nested merged folder is shared`() = runTest {
        val source = folder(id = 1L, name = "Folder")
        val destination = folder(id = 2L, name = "Folder")
        val sourceLevel1 = folder(id = 10L, name = "L1")
        val sourceLevel2 = folder(id = 11L, name = "L2")
        val destinationLevel1 = folder(id = 20L, name = "L1")
        val destinationLevel2 = folder(id = 21L, name = "L2", isShared = true)
        stubTopLevelFolders(source, destination)
        stubChildren(source, listOf(sourceLevel1))
        stubChildren(destination, listOf(destinationLevel1))
        stubChildren(sourceLevel1, listOf(sourceLevel2))
        stubChildren(destinationLevel1, listOf(destinationLevel2))

        assertThat(underTest(source.id, destination.id)).isTrue()
    }

    @Test
    fun `test that invoke returns false when a shared folder in the source folder is not merged`() =
        runTest {
            val source = folder(id = 1L, name = "Folder")
            val destination = folder(id = 2L, name = "Folder")
            val sharedSubFolder = folder(id = 10L, name = "Shared", isShared = true)
            stubTopLevelFolders(source, destination)
            stubChildren(source, listOf(sharedSubFolder))
            stubChildren(destination, listOf(file(id = 20L, name = "Shared")))

            assertThat(underTest(source.id, destination.id)).isFalse()
        }

    private suspend fun stubTopLevelFolders(
        source: FolderNode,
        destination: FolderNode,
        sourceParent: FolderNode? = null,
    ) {
        whenever(nodeRepository.getNodeById(source.id)).thenReturn(source)
        whenever(nodeRepository.getNodeById(destination.id)).thenReturn(destination)
        whenever(nodeRepository.getParentNode(source.id)).thenReturn(sourceParent)
        whenever(nodeRepository.getParentNode(destination.id)).thenReturn(null)
        sourceParent?.let { whenever(nodeRepository.getParentNode(it.id)).thenReturn(null) }
    }

    private suspend fun stubChildren(folder: FolderNode, children: List<UnTypedNode>) {
        whenever(nodeRepository.getNodeChildren(folder.id)).thenReturn(children)
    }

    private fun folder(
        id: Long,
        name: String,
        isShared: Boolean = false,
        isPendingShare: Boolean = false,
        isIncomingShare: Boolean = false,
    ) = mock<FolderNode> {
        on { this.id } doReturn NodeId(id)
        on { this.name } doReturn name
        on { this.isShared } doReturn isShared
        on { this.isPendingShare } doReturn isPendingShare
        on { this.isIncomingShare } doReturn isIncomingShare
    }

    private fun file(id: Long, name: String) = mock<FileNode> {
        on { this.id } doReturn NodeId(id)
        on { this.name } doReturn name
    }
}
