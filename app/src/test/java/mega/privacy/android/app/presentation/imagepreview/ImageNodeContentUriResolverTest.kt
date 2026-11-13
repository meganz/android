package mega.privacy.android.app.presentation.imagepreview

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewFetcherSource
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedImageNode
import mega.privacy.android.domain.entity.node.chat.ChatImageFile
import mega.privacy.android.domain.usecase.file.GetFingerprintUseCase
import mega.privacy.android.domain.usecase.node.AddImageTypeUseCase
import mega.privacy.android.domain.usecase.node.GetAlbumLinkNodeContentUriUseCase
import mega.privacy.android.domain.usecase.node.GetFolderLinkNodeContentUriUseCase
import mega.privacy.android.domain.usecase.node.GetNodeContentUriUseCase
import mega.privacy.android.domain.usecase.transfers.downloads.GetDownloadLocationOrDefaultUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ImageNodeContentUriResolverTest {

    private lateinit var underTest: ImageNodeContentUriResolver

    private val getFingerprintUseCase = mock<GetFingerprintUseCase>()
    private val addImageTypeUseCase = mock<AddImageTypeUseCase>()
    private val getFolderLinkNodeContentUriUseCase = mock<GetFolderLinkNodeContentUriUseCase>()
    private val getAlbumLinkNodeContentUriUseCase = mock<GetAlbumLinkNodeContentUriUseCase>()
    private val getNodeContentUriUseCase = mock<GetNodeContentUriUseCase>()
    private val getDownloadLocationOrDefaultUseCase = mock<GetDownloadLocationOrDefaultUseCase>()

    private val remoteUri = NodeContentUri.RemoteContentUri("http://127.0.0.1:4443/video.mp4", true)

    @TempDir
    lateinit var tempDir: File

    private lateinit var existingFile: File

    @BeforeEach
    fun setUp() {
        existingFile = File(tempDir, "video.mp4").apply { writeText("video") }
        underTest = ImageNodeContentUriResolver(
            getFingerprintUseCase = getFingerprintUseCase,
            addImageTypeUseCase = addImageTypeUseCase,
            getFolderLinkNodeContentUriUseCase = getFolderLinkNodeContentUriUseCase,
            getAlbumLinkNodeContentUriUseCase = getAlbumLinkNodeContentUriUseCase,
            getNodeContentUriUseCase = getNodeContentUriUseCase,
            getDownloadLocationOrDefaultUseCase = getDownloadLocationOrDefaultUseCase,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @AfterEach
    fun tearDown() {
        reset(
            getFingerprintUseCase,
            addImageTypeUseCase,
            getFolderLinkNodeContentUriUseCase,
            getAlbumLinkNodeContentUriUseCase,
            getNodeContentUriUseCase,
            getDownloadLocationOrDefaultUseCase,
        )
    }

    @ParameterizedTest
    @EnumSource(
        value = ImagePreviewFetcherSource::class,
        names = ["ZIP", "DEFAULT", "TIMELINE", "CLOUD_DRIVE", "FOLDER_LINK", "OFFLINE"],
    )
    fun `test that getLocalFile returns the existing full size file for sources that keep one`(
        source: ImagePreviewFetcherSource,
    ) = runTest {
        val node = imageNode(fullSizePath = existingFile.absolutePath)

        assertThat(underTest.getLocalFile(node, source)).isEqualTo(existingFile)
    }

    @Test
    fun `test that getLocalFile returns null when the node has no full size path`() = runTest {
        val node = imageNode(fullSizePath = null)

        assertThat(underTest.getLocalFile(node, ImagePreviewFetcherSource.DEFAULT)).isNull()
    }

    @Test
    fun `test that getLocalFile returns null when the full size path does not exist`() = runTest {
        val node = imageNode(fullSizePath = File(tempDir, "never-downloaded.mp4").absolutePath)

        assertThat(underTest.getLocalFile(node, ImagePreviewFetcherSource.DEFAULT)).isNull()
    }

    @Test
    fun `test that getLocalFile returns null for album sharing even when a file exists`() =
        runTest {
            val node = imageNode(fullSizePath = existingFile.absolutePath)

            assertThat(underTest.getLocalFile(node, ImagePreviewFetcherSource.ALBUM_SHARING))
                .isNull()
        }

    @Test
    fun `test that getRemoteContentUri uses the album link use case for album sharing`() =
        runTest {
            val node = imageNode(fullSizePath = null)
            whenever(getAlbumLinkNodeContentUriUseCase(NodeId(NODE_HANDLE))).thenReturn(remoteUri)

            val result = underTest.getRemoteContentUri(node, ImagePreviewFetcherSource.ALBUM_SHARING)

            assertThat(result).isEqualTo(remoteUri)
            verifyNoInteractions(getFolderLinkNodeContentUriUseCase, getNodeContentUriUseCase)
        }

    @Test
    fun `test that getRemoteContentUri uses the chat use case for chat nodes`() = runTest {
        val node = mock<ChatImageFile>()
        whenever(getNodeContentUriUseCase(node)).thenReturn(remoteUri)

        val result = underTest.getRemoteContentUri(node, ImagePreviewFetcherSource.CHAT)

        assertThat(result).isEqualTo(remoteUri)
        verifyNoInteractions(getFolderLinkNodeContentUriUseCase, getAlbumLinkNodeContentUriUseCase)
    }

    @Test
    fun `test that getRemoteContentUri fails when a chat source gets a node that is not a chat file`() =
        runTest {
            val node = imageNode(fullSizePath = null)

            val result = runCatching {
                underTest.getRemoteContentUri(node, ImagePreviewFetcherSource.CHAT)
            }

            assertThat(result.exceptionOrNull()).isInstanceOf(IllegalStateException::class.java)
            verifyNoInteractions(getNodeContentUriUseCase)
        }

    @ParameterizedTest
    @EnumSource(
        value = ImagePreviewFetcherSource::class,
        names = ["FOLDER_LINK", "FOLDER_LINK_MEDIA_DISCOVERY"],
    )
    fun `test that getRemoteContentUri uses the folder link use case with the typed node for folder link sources`(
        source: ImagePreviewFetcherSource,
    ) = runTest {
        val node = imageNode(fullSizePath = null)
        val typedNode = mock<TypedImageNode>()
        whenever(addImageTypeUseCase(node)).thenReturn(typedNode)
        whenever(getFolderLinkNodeContentUriUseCase(typedNode)).thenReturn(remoteUri)

        val result = underTest.getRemoteContentUri(node, source)

        assertThat(result).isEqualTo(remoteUri)
        verifyNoInteractions(getNodeContentUriUseCase, getAlbumLinkNodeContentUriUseCase)
    }

    @ParameterizedTest
    @EnumSource(
        value = ImagePreviewFetcherSource::class,
        names = ["CHAT", "ALBUM_SHARING", "FOLDER_LINK", "FOLDER_LINK_MEDIA_DISCOVERY", "ZIP"],
        mode = EnumSource.Mode.EXCLUDE,
    )
    fun `test that getRemoteContentUri uses the node content use case with the typed node for every other source`(
        source: ImagePreviewFetcherSource,
    ) = runTest {
        val node = imageNode(fullSizePath = null)
        val typedNode = mock<TypedImageNode>()
        whenever(addImageTypeUseCase(node)).thenReturn(typedNode)
        whenever(getNodeContentUriUseCase(typedNode)).thenReturn(remoteUri)

        val result = underTest.getRemoteContentUri(node, source)

        assertThat(result).isEqualTo(remoteUri)
        verifyNoInteractions(getFolderLinkNodeContentUriUseCase, getAlbumLinkNodeContentUriUseCase)
    }

    @Test
    fun `test that getRemoteContentUri fails without calling any use case when the source is a zip`() =
        runTest {
            val node = imageNode(fullSizePath = null)

            val result = runCatching {
                underTest.getRemoteContentUri(node, ImagePreviewFetcherSource.ZIP)
            }

            assertThat(result.exceptionOrNull()).isInstanceOf(IllegalStateException::class.java)
            verifyNoInteractions(
                addImageTypeUseCase,
                getFolderLinkNodeContentUriUseCase,
                getAlbumLinkNodeContentUriUseCase,
                getNodeContentUriUseCase,
            )
        }

    @Test
    fun `test that invoke fails without calling any use case when a zip entry file is missing`() =
        runTest {
            val node = imageNode(fullSizePath = File(tempDir, "removed.mp4").absolutePath)

            val result = runCatching { underTest(node, ImagePreviewFetcherSource.ZIP) }

            assertThat(result.exceptionOrNull()).isInstanceOf(IllegalStateException::class.java)
            verifyNoInteractions(
                addImageTypeUseCase,
                getFolderLinkNodeContentUriUseCase,
                getAlbumLinkNodeContentUriUseCase,
                getNodeContentUriUseCase,
            )
        }

    @Test
    fun `test that getRemoteContentUri reuses a typed node supplied by the caller`() = runTest {
        val node = imageNode(fullSizePath = null)
        val typedNode = mock<TypedImageNode>()
        whenever(getNodeContentUriUseCase(typedNode)).thenReturn(remoteUri)

        val result = underTest.getRemoteContentUri(
            imageNode = node,
            source = ImagePreviewFetcherSource.CLOUD_DRIVE,
            typedFileNode = typedNode,
        )

        assertThat(result).isEqualTo(remoteUri)
        verifyNoInteractions(addImageTypeUseCase)
    }

    @Test
    fun `test that invoke returns the local file without calling any use case`() = runTest {
        val node = imageNode(fullSizePath = existingFile.absolutePath)

        val result = underTest(node, ImagePreviewFetcherSource.TIMELINE)

        assertThat(result).isEqualTo(NodeContentUri.LocalContentUri(existingFile))
        verifyNoInteractions(
            addImageTypeUseCase,
            getFolderLinkNodeContentUriUseCase,
            getAlbumLinkNodeContentUriUseCase,
            getNodeContentUriUseCase,
        )
    }

    @Test
    fun `test that invoke falls back to the remote content uri when there is no local file`() =
        runTest {
            val node = imageNode(fullSizePath = null)
            val typedNode = mock<TypedImageNode>()
            whenever(addImageTypeUseCase(node)).thenReturn(typedNode)
            whenever(getNodeContentUriUseCase(any())).thenReturn(remoteUri)

            val result = underTest(node, ImagePreviewFetcherSource.TIMELINE)

            assertThat(result).isEqualTo(remoteUri)
            verify(getNodeContentUriUseCase).invoke(typedNode)
        }

    private fun imageNode(fullSizePath: String?) = mock<ImageNode> {
        on { id } doReturn NodeId(NODE_HANDLE)
        on { this.fullSizePath } doReturn fullSizePath
    }

    private companion object {
        const val NODE_HANDLE = 123L
    }
}
