package mega.privacy.android.core.nodecomponents.action.share

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.action.MultipleNodesActionProvider
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.domain.entity.node.ExportedData
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.offline.OtherOfflineNodeInformation
import mega.privacy.android.domain.usecase.favourites.GetOfflineFileUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.node.ExportNodeUseCase
import mega.privacy.android.domain.usecase.offline.GetOfflineNodeInformationByNodeIdUseCase
import mega.privacy.android.shared.nodes.R as NodesR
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

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class OfflineNodeShareStrategyTest {

    private lateinit var underTest: OfflineNodeShareStrategy

    private val exportNodeUseCase = mock<ExportNodeUseCase>()
    private val getOfflineNodeInformationByNodeIdUseCase =
        mock<GetOfflineNodeInformationByNodeIdUseCase>()
    private val getOfflineFileUseCase = mock<GetOfflineFileUseCase>()
    private val monitorConnectivityUseCase = mock<MonitorConnectivityUseCase>()
    private val shareIntentLauncher = mock<ShareIntentLauncher>()
    private val mockContext = mock<Context>()
    private val mockPostMessage = mock<(String) -> Unit>()

    @TempDir
    lateinit var tempDir: File

    @BeforeAll
    fun setUp() {
        underTest = OfflineNodeShareStrategy(
            exportNodesUseCase = exportNodeUseCase,
            getOfflineNodeInformationByNodeIdUseCase = getOfflineNodeInformationByNodeIdUseCase,
            getOfflineFileUseCase = getOfflineFileUseCase,
            monitorConnectivityUseCase = monitorConnectivityUseCase,
            shareIntentLauncher = shareIntentLauncher,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            exportNodeUseCase,
            getOfflineNodeInformationByNodeIdUseCase,
            getOfflineFileUseCase,
            monitorConnectivityUseCase,
            shareIntentLauncher,
            mockContext,
            mockPostMessage,
        )
        whenever(mockContext.getString(NodesR.string.error_server_connection_problem))
            .thenReturn(CONNECTION_ERROR)
    }

    @Test
    fun `test that share single shares the offline file when the file node has an offline copy`() =
        runTest {
            stubConnectivity(false)
            val node = fileNode(id = 1L, name = "a.txt")
            val file = stubOfflineFile(node, existingFile("a.txt"))
            val provider = singleProvider()

            underTest.share(node, provider)

            verify(shareIntentLauncher).shareFile(node, file, provider)
        }

    @Test
    fun `test that share single does not start a share when the file node has no offline information`() =
        runTest {
            stubConnectivity(true)
            val node = fileNode(id = 1L, name = "a.txt")
            whenever(getOfflineNodeInformationByNodeIdUseCase(NodeId(1L))).thenReturn(null)

            underTest.share(node, singleProvider())

            verifyNoInteractions(shareIntentLauncher, getOfflineFileUseCase)
        }

    @Test
    fun `test that share single does not start a share when the offline file does not exist`() =
        runTest {
            stubConnectivity(true)
            val node = fileNode(id = 1L, name = "a.txt")
            stubOfflineFile(node, File(tempDir, "missing.txt"))

            underTest.share(node, singleProvider())

            verifyNoInteractions(shareIntentLauncher)
        }

    @Test
    fun `test that share single does not start a share when getting the offline file fails`() =
        runTest {
            stubConnectivity(true)
            val node = fileNode(id = 1L, name = "a.txt")
            whenever(getOfflineNodeInformationByNodeIdUseCase(NodeId(1L)))
                .thenThrow(RuntimeException())

            underTest.share(node, singleProvider())

            verifyNoInteractions(shareIntentLauncher)
        }

    @Test
    fun `test that share single shares the folder public link when connected`() = runTest {
        stubConnectivity(true)
        val node = folderNode(id = 2L, name = "Folder", publicLink = "https://folder")

        underTest.share(node, singleProvider())

        verify(shareIntentLauncher).startShareIntent(mockContext, "https://folder", "Folder")
        verifyNoInteractions(exportNodeUseCase)
    }

    @Test
    fun `test that share single exports the folder and shares the new link when connected and the folder has no link`() =
        runTest {
            stubConnectivity(true)
            val node = folderNode(id = 2L, name = "Folder")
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
    fun `test that share single does not start a share when the folder export fails`() = runTest {
        stubConnectivity(true)
        val node = folderNode(id = 2L, name = "Folder")
        whenever(exportNodeUseCase(nodeToExport = any(), expireTime = anyOrNull(), callerName = any()))
            .thenThrow(RuntimeException())

        underTest.share(node, singleProvider())

        verifyNoInteractions(shareIntentLauncher)
    }

    @Test
    fun `test that share single posts the connection error when the folder is shared while disconnected`() =
        runTest {
            stubConnectivity(false)
            val node = folderNode(id = 2L, name = "Folder", publicLink = "https://folder")

            underTest.share(node, singleProvider())

            verify(mockPostMessage).invoke(CONNECTION_ERROR)
            verifyNoInteractions(shareIntentLauncher, exportNodeUseCase)
        }

    @Test
    fun `test that share multiple shares the existing offline files when all nodes are files`() =
        runTest {
            stubConnectivity(false)
            val first = fileNode(id = 1L, name = "a.txt")
            val second = fileNode(id = 2L, name = "b.txt")
            val firstFile = stubOfflineFile(first, existingFile("a.txt"))
            stubOfflineFile(second, File(tempDir, "missing.txt"))
            val nodes = listOf(first, second)

            underTest.share(nodes, multipleProvider())

            verify(shareIntentLauncher).shareFiles(
                context = mockContext,
                nodes = nodes,
                fileNodes = nodes,
                files = listOf(firstFile)
            )
        }

    @Test
    fun `test that share multiple does not start a share when no offline file exists`() =
        runTest {
            stubConnectivity(true)
            val first = fileNode(id = 1L, name = "a.txt")
            whenever(getOfflineNodeInformationByNodeIdUseCase(NodeId(1L))).thenReturn(null)

            underTest.share(listOf(first), multipleProvider())

            verifyNoInteractions(shareIntentLauncher, exportNodeUseCase)
        }

    @Test
    fun `test that share multiple exports the nodes and skips failed exports when connected and a node is a folder`() =
        runTest {
            stubConnectivity(true)
            val file = fileNode(id = 1L, name = "a.txt")
            val folder = folderNode(id = 2L, name = "Folder")
            whenever(
                exportNodeUseCase(
                    nodeToExport = NodeId(1L),
                    callerName = "ShareActionClickHandler:multiple:offline"
                )
            ).thenThrow(RuntimeException())
            whenever(
                exportNodeUseCase(
                    nodeToExport = NodeId(2L),
                    callerName = "ShareActionClickHandler:multiple:offline"
                )
            ).thenReturn("https://folder")
            val nodes = listOf(file, folder)

            underTest.share(nodes, multipleProvider())

            verify(shareIntentLauncher).shareLinks(
                context = mockContext,
                links = listOf("https://folder"),
                selectedNodes = nodes
            )
        }

    @Test
    fun `test that share multiple posts the connection error when disconnected and a node is a folder`() =
        runTest {
            stubConnectivity(false)
            val nodes = listOf(fileNode(id = 1L, name = "a.txt"), folderNode(2L, "Folder"))

            underTest.share(nodes, multipleProvider())

            verify(mockPostMessage).invoke(CONNECTION_ERROR)
            verifyNoInteractions(shareIntentLauncher, exportNodeUseCase)
        }

    private fun stubConnectivity(isConnected: Boolean) {
        whenever(monitorConnectivityUseCase()).thenReturn(flowOf(isConnected))
    }

    private suspend fun stubOfflineFile(node: TypedFileNode, file: File): File {
        val information = OtherOfflineNodeInformation(
            id = node.id.longValue.toInt(),
            path = "/",
            name = node.name,
            handle = node.id.longValue.toString(),
            isFolder = false,
            lastModifiedTime = null,
            parentId = -1,
        )
        whenever(getOfflineNodeInformationByNodeIdUseCase(node.id)).thenReturn(information)
        whenever(getOfflineFileUseCase(information)).thenReturn(file)
        return file
    }

    private fun existingFile(name: String) = File(tempDir, name).apply { writeText("content") }

    private fun fileNode(id: Long, name: String) = mock<TypedFileNode> {
        on { this.id } doReturn NodeId(id)
        on { this.name } doReturn name
    }

    private fun folderNode(id: Long, name: String, publicLink: String? = null) =
        mock<TypedFolderNode> {
            on { this.id } doReturn NodeId(id)
            on { this.name } doReturn name
            on { exportedData } doReturn publicLink?.let { ExportedData(it, 0L) }
        }

    private fun singleProvider() = mock<SingleNodeActionProvider> {
        on { context } doReturn mockContext
        on { coroutineScope } doReturn CoroutineScope(Job())
        on { postMessage } doReturn mockPostMessage
    }

    private fun multipleProvider() = mock<MultipleNodesActionProvider> {
        on { context } doReturn mockContext
        on { postMessage } doReturn mockPostMessage
    }

    companion object {
        private const val CONNECTION_ERROR = "connection error"
    }
}
