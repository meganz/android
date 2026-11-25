package mega.privacy.android.domain.usecase

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.entity.photos.AlbumId
import mega.privacy.android.domain.entity.photos.AlbumPhotoId
import mega.privacy.android.domain.repository.AlbumRepository
import mega.privacy.android.domain.repository.PhotosRepository
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorCustomAlbumNodesUseCaseTest {

    private lateinit var underTest: MonitorCustomAlbumNodesUseCase

    private val albumRepository = mock<AlbumRepository>()
    private val photosRepository = mock<PhotosRepository>()
    private val monitorNodeUpdatesUseCase = mock<MonitorNodeUpdatesUseCase>()

    private val albumElementIds = MutableSharedFlow<List<AlbumPhotoId>>()
    private val nodeUpdates = MutableSharedFlow<NodeUpdate>()

    private val firstNode = imageNode(1L)
    private val secondNode = imageNode(2L)

    @BeforeAll
    fun setUp() {
        underTest = MonitorCustomAlbumNodesUseCase(
            albumRepository = albumRepository,
            photosRepository = photosRepository,
            monitorNodeUpdatesUseCase = monitorNodeUpdatesUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() = runTest {
        reset(albumRepository, photosRepository, monitorNodeUpdatesUseCase)
        whenever(albumRepository.getAlbumElementIDs(ALBUM_ID, false))
            .thenReturn(elements(1L, 2L))
        whenever(albumRepository.monitorAlbumElementIds(ALBUM_ID)).thenReturn(albumElementIds)
        whenever(monitorNodeUpdatesUseCase()).thenReturn(nodeUpdates)
        whenever(photosRepository.monitorImageNodes()).thenReturn(flowOf())
        whenever(photosRepository.getImageNodeFromCache(any())).thenReturn(null)
        whenever(photosRepository.fetchImageNode(NodeId(1L))).thenReturn(firstNode)
        whenever(photosRepository.fetchImageNode(NodeId(2L))).thenReturn(secondNode)
    }

    @Test
    fun `test that invoke emits the album nodes when the image node cache is empty`() = runTest {
        underTest(ALBUM_ID).test {
            assertThat(awaitItem()).containsExactly(firstNode, secondNode).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke does not start the full media scan`() = runTest {
        underTest(ALBUM_ID).test {
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }

        verify(photosRepository, never()).monitorImageNodes()
    }

    @Test
    fun `test that invoke leaves out an element whose node cannot be fetched`() = runTest {
        whenever(photosRepository.fetchImageNode(NodeId(2L))).thenReturn(null)

        underTest(ALBUM_ID).test {
            assertThat(awaitItem()).containsExactly(firstNode)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke emits the updated nodes when a node of the album changes`() = runTest {
        val renamedNode = imageNode(2L)

        underTest(ALBUM_ID).test {
            awaitItem()
            whenever(photosRepository.fetchImageNode(NodeId(2L))).thenReturn(renamedNode)
            nodeUpdates.emit(NodeUpdate(mapOf(fileNode(2L) to listOf(NodeChanges.Name))))

            assertThat(awaitItem()).containsExactly(firstNode, renamedNode).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke emits the updated nodes when a folder becomes sensitive`() = runTest {
        val folder = mock<FolderNode> { on { id } doReturn NodeId(99L) }

        underTest(ALBUM_ID).test {
            awaitItem()
            whenever(photosRepository.fetchImageNode(NodeId(1L))).thenReturn(null)
            nodeUpdates.emit(NodeUpdate(mapOf(folder to listOf(NodeChanges.Sensitive))))

            assertThat(awaitItem()).containsExactly(secondNode)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke ignores node updates of nodes outside the album`() = runTest {
        underTest(ALBUM_ID).test {
            awaitItem()
            nodeUpdates.emit(NodeUpdate(mapOf(fileNode(3L) to listOf(NodeChanges.Name))))

            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke emits the new nodes when the album elements change`() = runTest {
        val thirdNode = imageNode(3L)
        whenever(photosRepository.fetchImageNode(NodeId(3L))).thenReturn(thirdNode)

        underTest(ALBUM_ID).test {
            awaitItem()
            whenever(albumRepository.getAlbumElementIDs(ALBUM_ID, false))
                .thenReturn(elements(1L, 3L))
            albumElementIds.emit(elements(1L, 3L))

            assertThat(awaitItem()).containsExactly(firstNode, thirdNode).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke uses the new album elements for later node updates`() = runTest {
        val thirdNode = imageNode(3L)
        whenever(photosRepository.fetchImageNode(NodeId(3L))).thenReturn(thirdNode)

        underTest(ALBUM_ID).test {
            awaitItem()
            whenever(albumRepository.getAlbumElementIDs(ALBUM_ID, false))
                .thenReturn(elements(1L, 3L))
            albumElementIds.emit(elements(1L, 3L))
            awaitItem()

            nodeUpdates.emit(NodeUpdate(mapOf(fileNode(3L) to listOf(NodeChanges.Name))))

            assertThat(awaitItem()).containsExactly(firstNode, thirdNode).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun elements(vararg nodeIds: Long) = nodeIds.map {
        AlbumPhotoId(id = it, nodeId = NodeId(it), albumId = ALBUM_ID)
    }

    private fun imageNode(id: Long) = mock<ImageNode> { on { this.id } doReturn NodeId(id) }

    private fun fileNode(id: Long) = mock<FileNode> { on { this.id } doReturn NodeId(id) }

    private companion object {
        val ALBUM_ID = AlbumId(7L)
    }
}
