package mega.privacy.android.core.nodecomponents.action.share

import android.content.Context
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.action.MultipleNodesActionProvider
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.domain.entity.node.ExportedData
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.usecase.GetLocalFilePathUseCase
import mega.privacy.android.domain.usecase.node.ExportNodeUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CloudNodeShareStrategyTest {

    private lateinit var underTest: CloudNodeShareStrategy

    private val getLocalFilePathUseCase = mock<GetLocalFilePathUseCase>()
    private val exportNodeUseCase = mock<ExportNodeUseCase>()
    private val shareIntentLauncher = mock<ShareIntentLauncher>()
    private val mockContext = mock<Context>()

    @TempDir
    lateinit var tempDir: File

    @BeforeAll
    fun setUp() {
        underTest = CloudNodeShareStrategy(
            getLocalFilePathUseCase = getLocalFilePathUseCase,
            exportNodesUseCase = exportNodeUseCase,
            shareIntentLauncher = shareIntentLauncher,
            supportedSourceTypes = emptySet(),
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getLocalFilePathUseCase, exportNodeUseCase, shareIntentLauncher, mockContext)
    }

    @Test
    fun `test that share single shares the local file when the file node has a local copy`() =
        runTest {
            val node = fileNode(id = 1L, name = "a.txt")
            val file = existingFile("a.txt")
            whenever(getLocalFilePathUseCase(node)).thenReturn(file.absolutePath)
            val provider = singleProvider()

            underTest.share(node, provider)

            verify(shareIntentLauncher).shareFile(node, file, provider)
        }

    @Test
    fun `test that share single shares the public link when the local copy does not exist`() =
        runTest {
            val node = fileNode(id = 1L, name = "a.txt", publicLink = "https://link")
            whenever(getLocalFilePathUseCase(node))
                .thenReturn(File(tempDir, "missing.txt").absolutePath)

            underTest.share(node, singleProvider())

            verify(shareIntentLauncher).startShareIntent(mockContext, "https://link", "a.txt")
            verifyNoInteractions(exportNodeUseCase)
        }

    @Test
    fun `test that share single shares the folder public link when the folder has a local path`() =
        runTest {
            val node = folderNode(id = 2L, name = "Folder", publicLink = "https://folder")
            whenever(getLocalFilePathUseCase(node)).thenReturn(existingFile("Folder").absolutePath)

            underTest.share(node, singleProvider())

            verify(shareIntentLauncher).startShareIntent(mockContext, "https://folder", "Folder")
        }

    @Test
    fun `test that share single shares the public link when getting the local path fails`() =
        runTest {
            val node = fileNode(id = 1L, name = "a.txt", publicLink = "https://link")
            whenever(getLocalFilePathUseCase(node)).thenThrow(RuntimeException())

            underTest.share(node, singleProvider())

            verify(shareIntentLauncher).startShareIntent(mockContext, "https://link", "a.txt")
        }

    @Test
    fun `test that share single exports the node and shares the new link when the node has no link`() =
        runTest {
            val node = folderNode(id = 2L, name = "Folder")
            whenever(getLocalFilePathUseCase(node)).thenReturn(null)
            whenever(
                exportNodeUseCase(
                    nodeToExport = NodeId(2L),
                    callerName = "ShareActionClickHandler:single"
                )
            ).thenReturn("https://exported")

            underTest.share(node, singleProvider())

            verify(shareIntentLauncher).startShareIntent(mockContext, "https://exported", "Folder")
        }

    @Test
    fun `test that share single does not start a share when the export fails`() = runTest {
        val node = folderNode(id = 2L, name = "Folder")
        whenever(getLocalFilePathUseCase(node)).thenReturn(null)
        whenever(exportNodeUseCase(nodeToExport = any(), expireTime = anyOrNull(), callerName = any()))
            .thenThrow(RuntimeException())

        underTest.share(node, singleProvider())

        verifyNoInteractions(shareIntentLauncher)
    }

    @Test
    fun `test that share single does not start a share when the scope is cancelled`() = runTest {
        val node = folderNode(id = 2L, name = "Folder", publicLink = "https://folder")
        whenever(getLocalFilePathUseCase(node)).thenReturn(null)
        val cancelledScope = CoroutineScope(Job().apply { cancel() })

        val result = runCatching {
            underTest.share(node, singleProvider(scope = cancelledScope))
        }

        assertThat(result.exceptionOrNull()).isInstanceOf(CancellationException::class.java)

        verifyNoInteractions(shareIntentLauncher)
    }

    @Test
    fun `test that share multiple shares the local files when all nodes have a local copy`() =
        runTest {
            val first = fileNode(id = 1L, name = "a.txt")
            val second = fileNode(id = 2L, name = "b.txt")
            val firstFile = existingFile("a.txt")
            val secondFile = existingFile("b.txt")
            whenever(getLocalFilePathUseCase(first)).thenReturn(firstFile.absolutePath)
            whenever(getLocalFilePathUseCase(second)).thenReturn(secondFile.absolutePath)
            val nodes = listOf(first, second)

            underTest.share(nodes, multipleProvider())

            verify(shareIntentLauncher).shareFiles(
                context = mockContext,
                nodes = nodes,
                fileNodes = nodes,
                files = listOf(firstFile, secondFile)
            )
        }

    @Test
    fun `test that share multiple shares the existing links when a node has no local copy and all nodes are exported`() =
        runTest {
            val file = fileNode(id = 1L, name = "a.txt", publicLink = "https://a")
            val folder = folderNode(id = 2L, name = "Folder", publicLink = "https://folder")
            whenever(getLocalFilePathUseCase(file)).thenReturn(existingFile("a.txt").absolutePath)
            val nodes = listOf(file, folder)

            underTest.share(nodes, multipleProvider())

            verify(shareIntentLauncher).shareLinks(
                context = mockContext,
                links = listOf("https://a", "https://folder"),
                selectedNodes = nodes
            )
            verifyNoInteractions(exportNodeUseCase)
        }

    @Test
    fun `test that share multiple exports the nodes and skips failed exports when a node is not exported`() =
        runTest {
            val first = fileNode(id = 1L, name = "a.txt")
            val second = folderNode(id = 2L, name = "Folder")
            val third = folderNode(id = 3L, name = "Other")
            whenever(getLocalFilePathUseCase(first)).thenReturn(null)
            whenever(
                exportNodeUseCase(
                    nodeToExport = NodeId(1L),
                    callerName = "ShareActionClickHandler:multiple"
                )
            ).thenReturn("https://a")
            whenever(
                exportNodeUseCase(
                    nodeToExport = NodeId(2L),
                    callerName = "ShareActionClickHandler:multiple"
                )
            ).thenThrow(RuntimeException())
            whenever(
                exportNodeUseCase(
                    nodeToExport = NodeId(3L),
                    callerName = "ShareActionClickHandler:multiple"
                )
            ).thenReturn("https://other")
            val nodes = listOf(first, second, third)

            underTest.share(nodes, multipleProvider())

            verify(shareIntentLauncher).shareLinks(
                context = mockContext,
                links = listOf("https://a", "https://other"),
                selectedNodes = nodes
            )
        }

    @Test
    fun `test that share multiple shares the links when getting a local path fails`() = runTest {
        val first = fileNode(id = 1L, name = "a.txt", publicLink = "https://a")
        val second = fileNode(id = 2L, name = "b.txt", publicLink = "https://b")
        whenever(getLocalFilePathUseCase(first)).thenReturn(existingFile("a.txt").absolutePath)
        whenever(getLocalFilePathUseCase(second)).thenThrow(RuntimeException())
        val nodes = listOf(first, second)

        underTest.share(nodes, multipleProvider())

        verify(shareIntentLauncher).shareLinks(
            context = mockContext,
            links = listOf("https://a", "https://b"),
            selectedNodes = nodes
        )
    }

    private fun existingFile(name: String) = File(tempDir, name).apply { writeText("content") }

    private fun fileNode(id: Long, name: String, publicLink: String? = null) =
        mock<TypedFileNode> {
            on { this.id } doReturn NodeId(id)
            on { this.name } doReturn name
            on { exportedData } doReturn publicLink?.let { ExportedData(it, 0L) }
        }

    private fun folderNode(id: Long, name: String, publicLink: String? = null) =
        mock<TypedFolderNode> {
            on { this.id } doReturn NodeId(id)
            on { this.name } doReturn name
            on { exportedData } doReturn publicLink?.let { ExportedData(it, 0L) }
        }

    private fun singleProvider(scope: CoroutineScope = CoroutineScope(Job())) =
        mock<SingleNodeActionProvider> {
            on { context } doReturn mockContext
            on { coroutineScope } doReturn scope
        }

    private fun multipleProvider() = mock<MultipleNodesActionProvider> {
        on { context } doReturn mockContext
    }
}
