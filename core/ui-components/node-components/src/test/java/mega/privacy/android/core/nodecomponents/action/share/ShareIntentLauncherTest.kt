package mega.privacy.android.core.nodecomponents.action.share

import android.content.Context
import android.content.Intent
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.mapper.NodeShareContentUrisIntentMapper
import mega.privacy.android.domain.entity.UnknownFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeShareContentUri
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.shared.resources.R as sharedResR
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.File
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ShareIntentLauncherTest {

    private lateinit var underTest: ShareIntentLauncher

    private val nodeShareContentUrisIntentMapper = mock<NodeShareContentUrisIntentMapper>()
    private val mockContext = mock<Context>()
    private val shareIntent = mock<Intent>()

    @BeforeAll
    fun setUp() {
        underTest = ShareIntentLauncher(
            nodeShareContentUrisIntentMapper = nodeShareContentUrisIntentMapper,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(nodeShareContentUrisIntentMapper, mockContext)
        whenever(nodeShareContentUrisIntentMapper(any(), any(), anyOrNull()))
            .thenReturn(shareIntent)
    }

    @Test
    fun `test that shareFile starts the chooser for the file with the node name and MIME type`() {
        val node = fileNode(name = "a.txt", mimeType = "text/plain")
        val file = File("a.txt")

        underTest.shareFile(node, file, singleProvider(CoroutineScope(Job())))

        verify(nodeShareContentUrisIntentMapper).invoke(
            title = "a.txt",
            content = NodeShareContentUri.LocalContentUris(listOf(file)),
            mimeType = "text/plain"
        )
        verifyChooserStarted()
    }

    @Test
    fun `test that shareFile does not start the chooser when the scope is cancelled`() {
        val cancelledScope = CoroutineScope(Job().apply { cancel() })

        assertThrows<CancellationException> {
            underTest.shareFile(
                fileNode(name = "a.txt", mimeType = "text/plain"),
                File("a.txt"),
                singleProvider(cancelledScope)
            )
        }

        verify(mockContext, never()).startActivity(anyOrNull())
    }

    @Test
    fun `test that shareFiles uses the common MIME type and the node name when one node is shared`() {
        val node = fileNode(name = "a.txt", mimeType = "text/plain")
        val files = listOf(File("a.txt"))

        underTest.shareFiles(mockContext, listOf(node), listOf(node), files)

        verify(nodeShareContentUrisIntentMapper).invoke(
            title = "a.txt",
            content = NodeShareContentUri.LocalContentUris(files),
            mimeType = "text/plain"
        )
        verifyChooserStarted()
    }

    @Test
    fun `test that shareFiles uses the common MIME type when all files have the same type`() {
        val first = fileNode(name = "a.txt", mimeType = "text/plain")
        val second = fileNode(name = "b.txt", mimeType = "text/plain")

        underTest.shareFiles(
            mockContext,
            listOf(first, second),
            listOf(first, second),
            listOf(File("a.txt"), File("b.txt"))
        )

        verify(nodeShareContentUrisIntentMapper).invoke(any(), any(), eq("text/plain"))
    }

    @Test
    fun `test that shareFiles uses any MIME type and a random title when files have different types`() {
        val first = fileNode(name = "a.txt", mimeType = "text/plain")
        val second = fileNode(name = "b.png", mimeType = "image/png")
        val files = listOf(File("a.txt"), File("b.png"))

        underTest.shareFiles(mockContext, listOf(first, second), listOf(first, second), files)

        val titleCaptor = argumentCaptor<String>()
        verify(nodeShareContentUrisIntentMapper).invoke(
            titleCaptor.capture(),
            eq(NodeShareContentUri.LocalContentUris(files)),
            eq("*/*")
        )
        assertThat(UUID.fromString(titleCaptor.firstValue).toString())
            .isEqualTo(titleCaptor.firstValue)
        verifyChooserStarted()
    }

    @Test
    fun `test that shareLinks starts the chooser for the links with the node name when one node is shared`() {
        val node = folderNode(name = "Folder")

        underTest.shareLinks(mockContext, listOf("https://folder"), listOf(node))

        verify(nodeShareContentUrisIntentMapper).invoke(
            title = "Folder",
            content = NodeShareContentUri.RemoteContentUris(listOf("https://folder")),
            mimeType = null
        )
        verifyChooserStarted()
    }

    @Test
    fun `test that shareLinks uses a random title when more than one node is shared`() {
        val links = listOf("https://a", "https://b")

        underTest.shareLinks(mockContext, links, listOf(folderNode("A"), folderNode("B")))

        val titleCaptor = argumentCaptor<String>()
        verify(nodeShareContentUrisIntentMapper).invoke(
            titleCaptor.capture(),
            eq(NodeShareContentUri.RemoteContentUris(links)),
            anyOrNull()
        )
        assertThat(UUID.fromString(titleCaptor.firstValue).toString())
            .isEqualTo(titleCaptor.firstValue)
    }

    @Test
    fun `test that shareLinks does not start the chooser when there are no links`() {
        underTest.shareLinks(mockContext, emptyList(), listOf(folderNode("Folder")))

        verifyNoInteractions(nodeShareContentUrisIntentMapper, mockContext)
    }

    @Test
    fun `test that startShareIntent starts the chooser for the link with the node name`() {
        underTest.startShareIntent(mockContext, "https://link", "Folder")

        verify(nodeShareContentUrisIntentMapper).invoke(
            title = "Folder",
            content = NodeShareContentUri.RemoteContentUris(listOf("https://link")),
            mimeType = null
        )
        verifyChooserStarted()
    }

    private fun verifyChooserStarted() {
        verify(mockContext).getString(sharedResR.string.general_share)
        verify(mockContext).startActivity(anyOrNull())
    }

    private fun fileNode(name: String, mimeType: String): TypedFileNode {
        val fileType = UnknownFileTypeInfo(mimeType = mimeType, extension = "")
        return mock {
            on { this.name } doReturn name
            on { type } doReturn fileType
        }
    }

    private fun folderNode(name: String) = mock<TypedFolderNode> {
        on { this.name } doReturn name
    }

    private fun singleProvider(scope: CoroutineScope) = mock<SingleNodeActionProvider> {
        on { context } doReturn mockContext
        on { coroutineScope } doReturn scope
    }
}
