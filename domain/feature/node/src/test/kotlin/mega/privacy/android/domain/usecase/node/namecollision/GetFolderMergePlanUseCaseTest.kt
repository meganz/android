package mega.privacy.android.domain.usecase.node.namecollision

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeNameCollision
import mega.privacy.android.domain.entity.node.NodeNameCollisionType
import mega.privacy.android.domain.entity.node.UnTypedNode
import mega.privacy.android.domain.entity.node.namecollision.FolderMergePlan
import mega.privacy.android.domain.entity.node.namecollision.FolderMergeTransfer
import mega.privacy.android.domain.exception.node.NodeDoesNotExistsException
import mega.privacy.android.domain.repository.FolderLinkRepository
import mega.privacy.android.domain.repository.NodeRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetFolderMergePlanUseCaseTest {
    private lateinit var underTest: GetFolderMergePlanUseCase

    private val nodeRepository = mock<NodeRepository>()
    private val folderLinkRepository = mock<FolderLinkRepository>()

    private val sourceFolder = folder(id = 1L, name = "Folder")
    private val destinationFolder =
        folder(id = 2L, name = "Folder", childFolderCount = 3, childFileCount = 4)

    @BeforeAll
    fun setUp() {
        underTest = GetFolderMergePlanUseCase(
            nodeRepository = nodeRepository,
            folderLinkRepository = folderLinkRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(nodeRepository, folderLinkRepository)
    }

    @Test
    fun `test that invoke returns only the source folder as merged when the source folder is empty`() =
        runTest {
            stubTopLevelFolders(sourceChildren = emptyList(), destinationChildren = emptyList())

            val actual =
                underTest(sourceFolder.id, destinationFolder.id, NodeNameCollisionType.COPY)

            assertThat(actual).isEqualTo(
                FolderMergePlan(
                    transfers = emptyList(),
                    collisions = emptyList(),
                    mergedSourceFolders = listOf(sourceFolder.id),
                )
            )
        }

    @Test
    fun `test that invoke throws NodeDoesNotExistsException when the destination folder does not exist`() =
        runTest {
            whenever(nodeRepository.getNodeById(sourceFolder.id)).thenReturn(sourceFolder)
            whenever(nodeRepository.getNodeById(destinationFolder.id)).thenReturn(null)

            assertThrows<NodeDoesNotExistsException> {
                underTest(sourceFolder.id, destinationFolder.id, NodeNameCollisionType.COPY)
            }
            verify(nodeRepository, never()).getNodeChildren(sourceFolder.id)
        }

    @Test
    fun `test that invoke transfers the children to the destination folder when no name matches`() =
        runTest {
            val sourceFile = file(id = 10L, name = "a.txt")
            val sourceSubFolder = folder(id = 11L, name = "Sub")
            stubTopLevelFolders(
                sourceChildren = listOf(sourceFile, sourceSubFolder),
                destinationChildren = listOf(file(id = 20L, name = "b.txt")),
            )

            val actual =
                underTest(sourceFolder.id, destinationFolder.id, NodeNameCollisionType.COPY)

            assertThat(actual).isEqualTo(
                FolderMergePlan(
                    transfers = listOf(
                        FolderMergeTransfer(sourceFile.id, destinationFolder.id),
                        FolderMergeTransfer(sourceSubFolder.id, destinationFolder.id),
                    ),
                    collisions = emptyList(),
                    mergedSourceFolders = listOf(sourceFolder.id),
                )
            )
            verify(nodeRepository, never()).getNodeChildren(sourceSubFolder.id)
        }

    @Test
    fun `test that invoke returns a collision when a file matches a file`() = runTest {
        val sourceFile = file(id = 10L, name = "a.txt", size = 100L, modificationTime = 500L)
        val destinationFile = file(id = 20L, name = "a.txt")
        stubTopLevelFolders(
            sourceChildren = listOf(sourceFile),
            destinationChildren = listOf(destinationFile),
        )

        val actual = underTest(sourceFolder.id, destinationFolder.id, NodeNameCollisionType.COPY)

        assertThat(actual).isEqualTo(
            FolderMergePlan(
                transfers = emptyList(),
                collisions = listOf(
                    NodeNameCollision.Default(
                        collisionHandle = destinationFile.id.longValue,
                        nodeHandle = sourceFile.id.longValue,
                        name = "a.txt",
                        size = 100L,
                        childFolderCount = 3,
                        childFileCount = 4,
                        lastModified = 500L,
                        parentHandle = destinationFolder.id.longValue,
                        isFile = true,
                        type = NodeNameCollisionType.COPY,
                    )
                ),
                mergedSourceFolders = listOf(sourceFolder.id),
            )
        )
    }

    @Test
    fun `test that invoke returns collisions when a file matches a folder and a folder matches a file`() =
        runTest {
            val sourceFile = file(id = 10L, name = "a")
            val sourceSubFolder = folder(id = 11L, name = "b")
            val destinationSubFolder = folder(id = 20L, name = "a")
            val destinationFile = file(id = 21L, name = "b")
            stubTopLevelFolders(
                sourceChildren = listOf(sourceFile, sourceSubFolder),
                destinationChildren = listOf(destinationSubFolder, destinationFile),
            )

            val actual =
                underTest(sourceFolder.id, destinationFolder.id, NodeNameCollisionType.COPY)

            assertThat(actual.transfers).isEmpty()
            assertThat(actual.mergedSourceFolders).containsExactly(sourceFolder.id)
            assertThat(actual.collisions.map {
                Triple(it.nodeHandle, it.collisionHandle, it.isFile)
            }).containsExactly(
                Triple(sourceFile.id.longValue, destinationSubFolder.id.longValue, true),
                Triple(sourceSubFolder.id.longValue, destinationFile.id.longValue, false),
            )
            verify(nodeRepository, never()).getNodeChildren(sourceSubFolder.id)
        }

    @Test
    fun `test that invoke merges nested folders without a collision when a folder matches a folder at depth 2`() =
        runTest {
            val sourceLevel1 = folder(id = 10L, name = "L1")
            val sourceLevel2 = folder(id = 11L, name = "L2")
            val sourceMatchingFile = file(id = 12L, name = "same.txt")
            val sourceNewFile = file(id = 13L, name = "new.txt")
            val destinationLevel1 = folder(id = 20L, name = "L1")
            val destinationLevel2 =
                folder(id = 21L, name = "L2", childFolderCount = 7, childFileCount = 8)
            val destinationMatchingFile = file(id = 22L, name = "same.txt")
            stubTopLevelFolders(
                sourceChildren = listOf(sourceLevel1),
                destinationChildren = listOf(destinationLevel1),
            )
            stubChildren(sourceLevel1, listOf(sourceLevel2))
            stubChildren(destinationLevel1, listOf(destinationLevel2))
            stubChildren(sourceLevel2, listOf(sourceMatchingFile, sourceNewFile))
            stubChildren(destinationLevel2, listOf(destinationMatchingFile))

            val actual =
                underTest(sourceFolder.id, destinationFolder.id, NodeNameCollisionType.MOVE)

            assertThat(actual.transfers)
                .containsExactly(FolderMergeTransfer(sourceNewFile.id, destinationLevel2.id))
            assertThat(actual.mergedSourceFolders)
                .containsExactly(sourceFolder.id, sourceLevel1.id, sourceLevel2.id)
            val collision = actual.collisions.single()
            assertThat(collision.nodeHandle).isEqualTo(sourceMatchingFile.id.longValue)
            assertThat(collision.collisionHandle).isEqualTo(destinationMatchingFile.id.longValue)
            assertThat(collision.parentHandle).isEqualTo(destinationLevel2.id.longValue)
            assertThat(collision.childFolderCount).isEqualTo(7)
            assertThat(collision.childFileCount).isEqualTo(8)
        }

    @ParameterizedTest(name = "type {0}")
    @EnumSource(value = NodeNameCollisionType::class, names = ["MOVE", "COPY"])
    fun `test that invoke sets the operation type on the collision when a file matches a file`(
        type: NodeNameCollisionType,
    ) = runTest {
        stubTopLevelFolders(
            sourceChildren = listOf(file(id = 10L, name = "a.txt")),
            destinationChildren = listOf(file(id = 20L, name = "a.txt")),
        )

        val actual = underTest(sourceFolder.id, destinationFolder.id, type)

        assertThat(actual.collisions.single().type).isEqualTo(type)
    }

    @Test
    fun `test that invoke reads the source children from the folder link when the source folder is not in the account`() =
        runTest {
            val sourceFile = file(id = 10L, name = "a.txt")
            val sourceSubFolder = folder(id = 11L, name = "Sub")
            val sourceNestedFile = file(id = 12L, name = "nested.txt")
            val destinationSubFolder = folder(id = 21L, name = "Sub")
            whenever(nodeRepository.getNodeById(sourceFolder.id)).thenReturn(null)
            whenever(nodeRepository.getNodeById(destinationFolder.id))
                .thenReturn(destinationFolder)
            whenever(folderLinkRepository.getNodeChildren(sourceFolder.id.longValue))
                .thenReturn(listOf(sourceFile, sourceSubFolder))
            whenever(folderLinkRepository.getNodeChildren(sourceSubFolder.id.longValue))
                .thenReturn(listOf(sourceNestedFile))
            stubChildren(destinationFolder, listOf(destinationSubFolder))
            stubChildren(destinationSubFolder, emptyList())

            val actual =
                underTest(sourceFolder.id, destinationFolder.id, NodeNameCollisionType.COPY)

            assertThat(actual).isEqualTo(
                FolderMergePlan(
                    transfers = listOf(
                        FolderMergeTransfer(sourceFile.id, destinationFolder.id),
                        FolderMergeTransfer(sourceNestedFile.id, destinationSubFolder.id),
                    ),
                    collisions = emptyList(),
                    mergedSourceFolders = listOf(sourceFolder.id, sourceSubFolder.id),
                )
            )
        }

    private suspend fun stubTopLevelFolders(
        sourceChildren: List<UnTypedNode>,
        destinationChildren: List<UnTypedNode>,
    ) {
        whenever(nodeRepository.getNodeById(sourceFolder.id)).thenReturn(sourceFolder)
        whenever(nodeRepository.getNodeById(destinationFolder.id)).thenReturn(destinationFolder)
        stubChildren(sourceFolder, sourceChildren)
        stubChildren(destinationFolder, destinationChildren)
    }

    private suspend fun stubChildren(folder: FolderNode, children: List<UnTypedNode>) {
        whenever(nodeRepository.getNodeChildren(folder.id)).thenReturn(children)
    }

    private fun folder(
        id: Long,
        name: String,
        childFolderCount: Int = 0,
        childFileCount: Int = 0,
    ) = mock<FolderNode> {
        on { this.id } doReturn NodeId(id)
        on { this.name } doReturn name
        on { this.childFolderCount } doReturn childFolderCount
        on { this.childFileCount } doReturn childFileCount
    }

    private fun file(
        id: Long,
        name: String,
        size: Long = 0L,
        modificationTime: Long = 0L,
    ) = mock<FileNode> {
        on { this.id } doReturn NodeId(id)
        on { this.name } doReturn name
        on { this.size } doReturn size
        on { this.modificationTime } doReturn modificationTime
    }
}
