package mega.privacy.android.core.nodecomponents.action

import android.content.Intent
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.mapper.FileNodeContentToNavKeyMapper
import mega.privacy.android.core.nodecomponents.mapper.NodeContentUriIntentMapper
import mega.privacy.android.core.nodecomponents.mapper.NodeSourceTypeToViewTypeMapper
import mega.privacy.android.core.nodecomponents.policy.builtInNodeSourceUiPolicyRegistry
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.ZipFileTypeInfo
import mega.privacy.android.domain.entity.node.FileNodeContent
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.texteditor.TextEditorMode
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.node.GetFileNodeContentForFileNodeUseCase
import mega.privacy.android.navigation.destination.LegacyTextEditorNavKey
import mega.privacy.android.navigation.destination.LegacyZipBrowserNavKey
import mega.privacy.android.navigation.destination.ZipBrowserNavKey
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.File

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NodeActionHandlerViewModelTest {
    private lateinit var viewModel: NodeActionHandlerViewModel

    private val getFileNodeContentForFileNodeUseCase = mock<GetFileNodeContentForFileNodeUseCase>()
    private val nodeContentUriIntentMapper = mock<NodeContentUriIntentMapper>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()

    @BeforeEach
    fun setUp() {
        reset(
            getFileNodeContentForFileNodeUseCase,
            nodeContentUriIntentMapper,
            getFeatureFlagValueUseCase,
        )
        viewModel = createViewModel()
    }

    private fun createViewModel() = NodeActionHandlerViewModel(
        getFileNodeContentForFileNodeUseCase = getFileNodeContentForFileNodeUseCase,
        nodeContentUriIntentMapper = nodeContentUriIntentMapper,
        fileNodeContentToNavKeyMapper = FileNodeContentToNavKeyMapper(
            NodeSourceTypeToViewTypeMapper(builtInNodeSourceUiPolicyRegistry())
        ),
        getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
    )

    @Test
    fun `test that applyNodeContentUri calls mapper with correct parameters`() {
        val intent = mock<Intent>()
        val content = NodeContentUri.LocalContentUri(File("test.txt"))
        val mimeType = "text/plain"
        val isSupported = true

        viewModel.applyNodeContentUri(intent, content, mimeType, isSupported)

        verify(nodeContentUriIntentMapper).invoke(intent, content, mimeType, isSupported)
    }

    @Test
    fun `test that applyNodeContentUri calls mapper with default isSupported parameter`() {
        val intent = mock<Intent>()
        val content = NodeContentUri.LocalContentUri(File("test.txt"))
        val mimeType = "text/plain"

        viewModel.applyNodeContentUri(intent, content, mimeType)

        verify(nodeContentUriIntentMapper).invoke(intent, content, mimeType, true)
    }

    @Test
    fun `test that handleFileNodeClicked returns content only`() = runTest {
        val fileNode = createMockFileNode()
        val expectedContent = FileNodeContent.TextContent
        whenever(getFileNodeContentForFileNodeUseCase(fileNode)).thenReturn(expectedContent)

        val result = viewModel.handleFileNodeClicked(fileNode)

        assertThat(result).isEqualTo(expectedContent)
        verify(getFileNodeContentForFileNodeUseCase).invoke(fileNode)
    }

    @Test
    fun `test that getFileNodeContentNavKey returns the nav key with the legacy view type of the source`() =
        runTest {
            val fileNode = createMockFileNode()

            val result = viewModel.getFileNodeContentNavKey(
                content = FileNodeContent.TextContent,
                fileNode = fileNode,
                nodeSourceData = NodeSourceData.Default(NodeSourceType.INCOMING_SHARES),
                sortOrder = SortOrder.ORDER_NONE,
                isMediaQueueAvailable = true,
                imageNodeIds = null,
            )

            assertThat(result).isEqualTo(
                LegacyTextEditorNavKey(
                    nodeHandle = 1L,
                    mode = TextEditorMode.View.value,
                    nodeSourceType = NodeSourceTypeInt.INCOMING_SHARES_ADAPTER,
                )
            )
            verifyNoInteractions(getFeatureFlagValueUseCase)
        }

    @Test
    fun `test that getFileNodeContentNavKey opens a local zip file in the revamped browser when the flag is on`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ZipBrowserRevamp)).thenReturn(true)

            assertThat(getLocalZipNavKey()).isEqualTo(
                ZipBrowserNavKey(zipFilePath = "/storage/a.zip", archiveName = "a.zip")
            )
        }

    @Test
    fun `test that getFileNodeContentNavKey opens a local zip file in the legacy browser when the flag is off`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ZipBrowserRevamp)).thenReturn(false)

            assertThat(getLocalZipNavKey())
                .isEqualTo(LegacyZipBrowserNavKey(zipFilePath = "/storage/a.zip"))
        }

    @Test
    fun `test that getFileNodeContentNavKey opens a local zip file in the legacy browser when the flag read fails`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ZipBrowserRevamp))
                .thenThrow(RuntimeException("flag read failed"))

            assertThat(getLocalZipNavKey())
                .isEqualTo(LegacyZipBrowserNavKey(zipFilePath = "/storage/a.zip"))
        }

    @Test
    fun `test that getFileNodeContentNavKey uses the flag value that is current when the zip file opens`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ZipBrowserRevamp))
                .thenReturn(false, true)

            assertThat(getLocalZipNavKey())
                .isEqualTo(LegacyZipBrowserNavKey(zipFilePath = "/storage/a.zip"))
            assertThat(getLocalZipNavKey()).isEqualTo(
                ZipBrowserNavKey(zipFilePath = "/storage/a.zip", archiveName = "a.zip")
            )
        }

    private suspend fun getLocalZipNavKey() = viewModel.getFileNodeContentNavKey(
        content = FileNodeContent.LocalZipFile(File("/storage/a.zip")),
        fileNode = createMockZipNode(),
        nodeSourceData = NodeSourceData.Default(NodeSourceType.CLOUD_DRIVE),
        sortOrder = SortOrder.ORDER_NONE,
        isMediaQueueAvailable = true,
        imageNodeIds = null,
    )

    private fun createMockZipNode(): TypedFileNode = mock {
        whenever(it.id).thenReturn(NodeId(2L))
        whenever(it.parentId).thenReturn(NodeId(0L))
        whenever(it.name).thenReturn("a.zip")
        whenever(it.type).thenReturn(ZipFileTypeInfo("application/zip", "zip"))
    }

    private fun createMockFileNode(): TypedFileNode = mock {
        whenever(it.id).thenReturn(NodeId(1L))
        whenever(it.parentId).thenReturn(NodeId(0L))
        whenever(it.name).thenReturn("test.txt")
        whenever(it.type).thenReturn(TextFileTypeInfo("text/plain", "txt"))
    }
}
