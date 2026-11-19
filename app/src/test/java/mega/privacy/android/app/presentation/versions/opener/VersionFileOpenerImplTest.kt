package mega.privacy.android.app.presentation.versions.opener

import android.content.Context
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.presentation.versions.model.VersionFileOpenAction
import mega.privacy.android.app.utils.Constants.VERSIONS_ADAPTER
import mega.privacy.android.app.utils.wrapper.MegaNodeUtilWrapper
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.navigation.MegaNavigator
import nz.mega.sdk.MegaApiAndroid
import nz.mega.sdk.MegaNode
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File

class VersionFileOpenerImplTest {
    private lateinit var underTest: VersionFileOpenerImpl

    private val megaNavigator = mock<MegaNavigator>()
    private val megaNodeUtilWrapper = mock<MegaNodeUtilWrapper>()
    private val megaApi = mock<MegaApiAndroid>()
    private val context = mock<Context>()
    private val megaNode = mock<MegaNode>()

    @BeforeEach
    fun setUp() {
        underTest = VersionFileOpenerImpl(
            megaNavigator = megaNavigator,
            megaNodeUtilWrapper = megaNodeUtilWrapper,
            megaApi = megaApi,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @AfterEach
    fun tearDown() {
        reset(megaNavigator, megaNodeUtilWrapper, megaApi, context, megaNode)
    }

    @Test
    fun `test that open starts the media player with the local file and the versions adapter`() =
        runTest {
            val file = File("a.mp4")

            val result = underTest.open(
                context,
                mediaAction(NodeContentUri.LocalContentUri(file)),
            )

            assertThat(result).isTrue()
            verify(megaNavigator).openMediaPlayerActivityByLocalFile(
                context = context,
                localFile = file,
                handle = HANDLE,
                viewType = VERSIONS_ADAPTER,
                parentId = PARENT,
            )
        }

    @Test
    fun `test that open starts the media player with the streaming URI and the versions adapter`() =
        runTest {
            val result = underTest.open(context, mediaAction(REMOTE_CONTENT))

            assertThat(result).isTrue()
            verify(megaNavigator).openMediaPlayerActivity(
                context = context,
                contentUri = REMOTE_CONTENT,
                name = "a.mp4",
                handle = HANDLE,
                viewType = VERSIONS_ADAPTER,
                parentId = PARENT,
            )
        }

    @Test
    fun `test that open returns false when the media player fails`() = runTest {
        whenever(
            megaNavigator.openMediaPlayerActivity(
                context = any(),
                contentUri = any(),
                name = any(),
                handle = any(),
                viewType = anyOrNull(),
                parentId = any(),
                fileTypeInfo = anyOrNull(),
                sortOrder = any(),
                isFolderLink = any(),
                isMediaQueueAvailable = any(),
                searchedItems = anyOrNull(),
                mediaQueueTitle = anyOrNull(),
                nodeHandles = anyOrNull(),
                enableAddToAlbum = any(),
            )
        ).thenThrow(IllegalStateException())

        val result = underTest.open(context, mediaAction(REMOTE_CONTENT))

        assertThat(result).isFalse()
    }

    @Test
    fun `test that open starts the PDF viewer with the versions source type`() = runTest {
        val result = underTest.open(
            context,
            VersionFileOpenAction.Pdf(
                nodeId = NodeId(HANDLE),
                name = "a.pdf",
                mimeType = "application/pdf",
                content = REMOTE_CONTENT,
            ),
        )

        assertThat(result).isTrue()
        verify(megaNavigator).openPdfViewer(
            context = context,
            nodeHandle = HANDLE,
            fileName = "a.pdf",
            mimeType = "application/pdf",
            content = REMOTE_CONTENT,
            nodeSourceType = NodeSourceType.VERSIONS,
        )
    }

    @Test
    fun `test that open returns false when the PDF viewer fails`() = runTest {
        whenever(
            megaNavigator.openPdfViewer(any(), any(), any(), any(), any(), any())
        ) doThrow IllegalStateException()

        val result = underTest.open(
            context,
            VersionFileOpenAction.Pdf(
                nodeId = NodeId(HANDLE),
                name = "a.pdf",
                mimeType = "application/pdf",
                content = REMOTE_CONTENT,
            ),
        )

        assertThat(result).isFalse()
    }

    @Test
    fun `test that open manages the URL node`() = runTest {
        whenever(megaApi.getNodeByHandle(HANDLE)).thenReturn(megaNode)

        val result = underTest.open(context, VersionFileOpenAction.Url(NodeId(HANDLE)))

        assertThat(result).isTrue()
        verify(megaNodeUtilWrapper).manageURLNode(context, megaApi, megaNode)
    }

    @Test
    fun `test that open returns false when the node of a URL file is not found`() = runTest {
        whenever(megaApi.getNodeByHandle(HANDLE)).thenReturn(null)

        val result = underTest.open(context, VersionFileOpenAction.Url(NodeId(HANDLE)))

        assertThat(result).isFalse()
        verify(megaNodeUtilWrapper, never()).manageURLNode(any(), any(), any())
    }

    @Test
    fun `test that open opens the text editor with the versions adapter`() = runTest {
        whenever(megaApi.getNodeByHandle(HANDLE)).thenReturn(megaNode)

        val result = underTest.open(context, VersionFileOpenAction.Text(NodeId(HANDLE)))

        assertThat(result).isTrue()
        verify(megaNodeUtilWrapper).manageTextFileIntent(context, megaNode, VERSIONS_ADAPTER)
    }

    @Test
    fun `test that open returns false when the node of a text file is not found`() = runTest {
        whenever(megaApi.getNodeByHandle(HANDLE)).thenReturn(null)

        val result = underTest.open(context, VersionFileOpenAction.Text(NodeId(HANDLE)))

        assertThat(result).isFalse()
        verify(megaNodeUtilWrapper, never()).manageTextFileIntent(any(), any(), any())
    }

    private fun mediaAction(content: NodeContentUri) = VersionFileOpenAction.Media(
        nodeId = NodeId(HANDLE),
        name = "a.mp4",
        parentId = NodeId(PARENT),
        content = content,
    )

    private companion object {
        const val HANDLE = 2L
        const val PARENT = 10L
        val REMOTE_CONTENT = NodeContentUri.RemoteContentUri("http://127.0.0.1/a", false)
    }
}
