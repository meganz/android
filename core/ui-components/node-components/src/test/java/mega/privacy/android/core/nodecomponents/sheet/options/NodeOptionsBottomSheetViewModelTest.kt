package mega.privacy.android.core.nodecomponents.sheet.options

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentTriggered
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.android.core.ui.model.SnackbarAttributes
import mega.privacy.android.core.nodecomponents.mapper.NodeBottomSheetActionMapper
import mega.privacy.android.core.nodecomponents.mapper.OfflineTypedNodeMapper
import mega.privacy.android.core.nodecomponents.mapper.ZipFileTypedNodeMapper
import mega.privacy.android.core.nodecomponents.menu.menuitem.InfoBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.registry.NodeMenuProviderRegistry
import mega.privacy.android.core.nodecomponents.model.NodeActionModeMenuItem
import mega.privacy.android.core.nodecomponents.model.ZipFileTypedNode
import mega.privacy.android.core.nodecomponents.sheet.options.loader.ChatNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.CloudNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.FileLinkNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.FolderLinkNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.OfflineNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.ZipFileNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.di.NodeOptionsNodeLoaderModule
import mega.privacy.android.core.nodecomponents.policy.builtInNodeSourcePolicyRegistry
import mega.privacy.android.core.nodecomponents.policy.builtInNodeSourceUiPolicyRegistry
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.node.chat.ChatDefaultFile
import mega.privacy.android.domain.entity.node.publiclink.PublicLinkFile
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.node.BuiltInNodeSourcePolicies
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.MonitorNodeUpdatesById
import mega.privacy.android.domain.usecase.MonitorOfflineFileAvailabilityUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.file.GetFileByPathUseCase
import mega.privacy.android.domain.usecase.filelink.GetPublicNodeFromSerializedDataUseCase
import mega.privacy.android.domain.usecase.filelink.GetPublicNodeUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.node.GetPublicNodeByIdUseCase
import mega.privacy.android.domain.usecase.node.IsNodeDeletedFromBackupsUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInBackupsUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInRubbishBinUseCase
import mega.privacy.android.domain.usecase.node.chat.GetChatFileUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.node.publiclink.MapTypedNodeToPublicLinkUseCase
import mega.privacy.android.domain.usecase.offline.GetOfflineFileInformationByIdUseCase
import mega.privacy.android.domain.usecase.offline.MonitorOfflineNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.shares.GetNodeAccessPermission
import mega.privacy.android.domain.usecase.transfers.offline.MonitorOfflineDownloadInProgressUseCase
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.model.NodeViewItem
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.File

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_METHOD)
class NodeOptionsBottomSheetViewModelTest {

    private lateinit var viewModel: NodeOptionsBottomSheetViewModel
    private val getNodeAccessPermission = mock<GetNodeAccessPermission>()
    private val isNodeInRubbishBinUseCase = mock<IsNodeInRubbishBinUseCase>()
    private val isNodeInBackupsUseCase = mock<IsNodeInBackupsUseCase>()
    private val getNodeByIdUseCase = mock<GetNodeByIdUseCase>()
    private val getPublicNodeByIdUseCase = mock<GetPublicNodeByIdUseCase>()
    private val getPublicNodeUseCase = mock<GetPublicNodeUseCase>()
    private val mapTypedNodeToPublicLinkUseCase = mock<MapTypedNodeToPublicLinkUseCase>()
    private val nodeBottomSheetActionMapper = mock<NodeBottomSheetActionMapper>()
    private val monitorConnectivityUseCase = mock<MonitorConnectivityUseCase>()
    private val isNodeDeletedFromBackupsUseCase: IsNodeDeletedFromBackupsUseCase = mock()
    private val getOfflineFileInformationByIdUseCase = mock<GetOfflineFileInformationByIdUseCase>()
    private val monitorOfflineNodeUpdatesUseCase = mock<MonitorOfflineNodeUpdatesUseCase>()
    private val monitorNodeUpdatesById = mock<MonitorNodeUpdatesById>()
    private val monitorOfflineDownloadInProgressUseCase =
        mock<MonitorOfflineDownloadInProgressUseCase>()
    private val monitorOfflineFileAvailabilityUseCase =
        mock<MonitorOfflineFileAvailabilityUseCase>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase> {
        onBlocking { invoke(ApiFeatures.OfflineDownloadInProgressState) } doReturn true
    }
    private val offlineTypedNodeMapper = mock<OfflineTypedNodeMapper>()
    private val zipFileTypedNodeMapper = mock<ZipFileTypedNodeMapper>()
    private val getFileByPathUseCase = mock<GetFileByPathUseCase>()
    private val getPublicNodeFromSerializedDataUseCase =
        mock<GetPublicNodeFromSerializedDataUseCase>()
    private val getChatFileUseCase = mock<GetChatFileUseCase>()

    private val sampleFileNode = mock<TypedFileNode>().stub {
        on { id } doReturn NodeId(123)
        on { name } doReturn "test_file.txt"
        on { isIncomingShare } doReturn false
    }

    private val nodeViewItemMapper: NodeViewItemMapper = mock()
    private val snackbarEventQueue: SnackbarEventQueue = mock()
    private val nodeMenuProviderRegistry = mock<NodeMenuProviderRegistry>()
    private val monitorHiddenNodesEnabledUseCase = mock<MonitorHiddenNodesEnabledUseCase>()
    private val monitorShowHiddenItemsUseCase = mock<MonitorShowHiddenItemsUseCase>()

    @BeforeEach
    fun commonStubs() {
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(false))
        whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))
        whenever(monitorConnectivityUseCase()).thenReturn(flowOf(true))
        whenever(monitorOfflineNodeUpdatesUseCase()).thenReturn(flowOf(emptyList()))
        whenever(monitorNodeUpdatesById(any())).thenReturn(emptyFlow())
        whenever(monitorOfflineDownloadInProgressUseCase(any())).thenReturn(flowOf(false))
        whenever(monitorOfflineFileAvailabilityUseCase()).thenReturn(emptyFlow())
        whenever(nodeMenuProviderRegistry.getBottomSheetOptions(any())).thenReturn(emptySet())
    }

    private fun initViewModel(
        nodeId: Long = sampleFileNode.id.longValue,
        nodeSourceType: NodeSourceType = NodeSourceType.CLOUD_DRIVE,
        partiallyExpand: Boolean = true,
        chatId: Long? = null,
        msgId: Long? = null,
        publicLinkUrl: String? = null,
        localFilePath: String? = null,
        serializedData: String? = null,
        zipFilePath: String? = null,
        zipEntryPath: String? = null,
    ) {
        viewModel = NodeOptionsBottomSheetViewModel(
            nodeBottomSheetActionMapper = nodeBottomSheetActionMapper,
            getNodeAccessPermission = getNodeAccessPermission,
            isNodeInRubbishBinUseCase = isNodeInRubbishBinUseCase,
            isNodeInBackupsUseCase = isNodeInBackupsUseCase,
            monitorConnectivityUseCase = monitorConnectivityUseCase,
            nodeViewItemMapper = nodeViewItemMapper,
            monitorOfflineNodeUpdatesUseCase = monitorOfflineNodeUpdatesUseCase,
            monitorNodeUpdatesById = monitorNodeUpdatesById,
            monitorOfflineDownloadInProgressUseCase = monitorOfflineDownloadInProgressUseCase,
            monitorOfflineFileAvailabilityUseCase = monitorOfflineFileAvailabilityUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            monitorHiddenNodesEnabledUseCase = monitorHiddenNodesEnabledUseCase,
            monitorShowHiddenItemsUseCase = monitorShowHiddenItemsUseCase,
            snackbarEventQueue = snackbarEventQueue,
            nodeMenuProviderRegistry = nodeMenuProviderRegistry,
            isNodeDeletedFromBackupsUseCase = isNodeDeletedFromBackupsUseCase,
            nodeSourcePolicyRegistry = builtInNodeSourcePolicyRegistry(),
            nodeSourceUiPolicyRegistry = builtInNodeSourceUiPolicyRegistry(),
            nodeOptionsNodeLoaders = builtInNodeOptionsNodeLoaders(),
            nodeId = nodeId,
            nodeSourceType = nodeSourceType,
            partiallyExpand = partiallyExpand,
            chatId = chatId,
            msgId = msgId,
            publicLinkUrl = publicLinkUrl,
            localFilePath = localFilePath,
            serializedData = serializedData,
            zipFilePath = zipFilePath,
            zipEntryPath = zipEntryPath,
        )
    }

    @Test
    fun `test that init invokes getNodeByIdUseCase for non folder link source`() = runTest {
        whenever(getNodeByIdUseCase(any(), any())).thenReturn(sampleFileNode)
        val mockNodeUi = mock<NodeViewItem<TypedNode>>()
        whenever(mapNodeItems(listOf(sampleFileNode))).thenReturn(listOf(mockNodeUi))
        whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
        whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
        whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
        whenever(nodeBottomSheetActionMapper(any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(emptyList())

        initViewModel(
            nodeId = sampleFileNode.id.longValue,
            nodeSourceType = NodeSourceType.CLOUD_DRIVE,
        )

        verify(getNodeByIdUseCase).invoke(sampleFileNode.id)
        verify(isNodeInRubbishBinUseCase).invoke(sampleFileNode.id)
        verify(isNodeInBackupsUseCase).invoke(sampleFileNode.id.longValue)
        verify(getNodeAccessPermission).invoke(sampleFileNode.id)
    }

    @Test
    fun `test that init invokes getPublicNodeByIdUseCase for FOLDER_LINK source`() = runTest {
        whenever(getPublicNodeByIdUseCase(any())).thenReturn(sampleFileNode)
        val mockNodeUi = mock<NodeViewItem<TypedNode>>()
        whenever(mapNodeItems(listOf(sampleFileNode), nodeSourceType = NodeSourceType.FOLDER_LINK)).thenReturn(listOf(mockNodeUi))
        whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
        whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
        whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
        whenever(nodeBottomSheetActionMapper(any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(emptyList())

        initViewModel(
            nodeId = sampleFileNode.id.longValue,
            nodeSourceType = NodeSourceType.FOLDER_LINK,
        )

        verify(getPublicNodeByIdUseCase).invoke(sampleFileNode.id)
    }

    @Test
    fun `test that init maps the node with the sheet node source type`() = runTest {
        whenever(getNodeByIdUseCase(any(), any())).thenReturn(sampleFileNode)
        val expectedNodeUi = mock<NodeViewItem<TypedNode>>()
        whenever(
            mapNodeItems(listOf(sampleFileNode), nodeSourceType = NodeSourceType.INCOMING_SHARES)
        ).thenReturn(listOf(expectedNodeUi))
        whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
        whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
        whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.READ)
        whenever(nodeBottomSheetActionMapper(any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(emptyList())

        initViewModel(
            nodeId = sampleFileNode.id.longValue,
            nodeSourceType = NodeSourceType.INCOMING_SHARES,
        )

        viewModel.uiState.test {
            var state = awaitItem()
            while (state.node == null) state = awaitItem()
            assertThat(state.node).isEqualTo(expectedNodeUi)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that init updates state with node information when successful`() = runTest {
        val mockActions = listOf(
            NodeActionModeMenuItem(1, 1, mock()),
            NodeActionModeMenuItem(1, 2, mock())
        )
        whenever(getNodeByIdUseCase(any(), any())).thenReturn(sampleFileNode)
        val mockNodeUi = mock<NodeViewItem<TypedNode>>()
        whenever(mapNodeItems(listOf(sampleFileNode))).thenReturn(listOf(mockNodeUi))
        whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
        whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
        whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
        whenever(nodeBottomSheetActionMapper(any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(mockActions)

        initViewModel(
            nodeId = sampleFileNode.id.longValue,
            nodeSourceType = NodeSourceType.CLOUD_DRIVE,
        )

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.node).isEqualTo(mockNodeUi)
            assertThat(state.actions).isNotEmpty()
        }
    }

    @ParameterizedTest(name = "source {0}")
    @MethodSource("sourcesThatDoNotExpandPartially")
    fun `test that init does not expand partially when the source policy forbids it`(
        source: NodeSourceType,
    ) = runTest {
        initViewModel(nodeSourceType = source, partiallyExpand = true)

        assertThat(viewModel.uiState.value.partiallyExpand).isFalse()
    }

    @ParameterizedTest(name = "requested {0}")
    @ValueSource(booleans = [true, false])
    fun `test that init keeps the requested partial expansion when the source policy allows it`(
        requested: Boolean,
    ) = runTest {
        initViewModel(nodeSourceType = NodeSourceType.CLOUD_DRIVE, partiallyExpand = requested)

        assertThat(viewModel.uiState.value.partiallyExpand).isEqualTo(requested)
    }

    @Test
    fun `test that init handles exceptions gracefully`() = runTest {
        whenever(getNodeByIdUseCase(any(), any())).thenThrow(RuntimeException("Network error"))

        initViewModel(
            nodeId = sampleFileNode.id.longValue,
            nodeSourceType = NodeSourceType.CLOUD_DRIVE,
        )

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.node).isNull()
            assertThat(state.actions).isEmpty()
        }
    }

    @Test
    fun `test that onConsumeErrorState consumes error`() = runTest {
        whenever(getNodeByIdUseCase(any(), any())).thenReturn(null)

        initViewModel(
            nodeId = 999L,
            nodeSourceType = NodeSourceType.CLOUD_DRIVE,
        )

        viewModel.uiState.test {
            awaitItem()

            viewModel.onConsumeErrorState()

            val finalState = awaitItem()
            assertThat(finalState).isNotNull()
        }
    }

    @Test
    fun `test that on show snackbar should call use case`() = runTest {
        initViewModel()

        val snackbarAttributes = mock<SnackbarAttributes>()
        viewModel.showSnackbar(snackbarAttributes)

        verify(snackbarEventQueue).queueMessage(snackbarAttributes)
    }

    @Test
    fun `test that init starts offline monitoring when source type is OFFLINE`() = runTest {
        whenever(monitorOfflineNodeUpdatesUseCase()).thenReturn(flowOf(emptyList()))

        initViewModel(
            nodeId = 123L,
            nodeSourceType = NodeSourceType.OFFLINE,
        )

        verify(monitorOfflineNodeUpdatesUseCase).invoke()
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInNodeSourceTypes")
    fun `test that offline node removal closes the sheet only when source type is OFFLINE`(
        nodeSourceType: NodeSourceType,
    ) = runTest {
        stubLoadedNode(nodeSourceType)
        whenever(monitorOfflineNodeUpdatesUseCase()).thenReturn(flowOf(emptyList()))
        val isOffline = nodeSourceType == NodeSourceType.OFFLINE

        initViewModel(nodeId = sampleFileNode.id.longValue, nodeSourceType = nodeSourceType)

        verify(monitorOfflineNodeUpdatesUseCase, times(if (isOffline) 1 else 0)).invoke()
        viewModel.uiState.test {
            val error = awaitItem().error as? StateEventWithContentTriggered
            assertThat(error?.content?.message == "Offline node removed").isEqualTo(isOffline)
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInNodeSourceTypes")
    fun `test that offline downloads are monitored only when source type tracks offline availability`(
        nodeSourceType: NodeSourceType,
    ) = runTest {
        stubLoadedNode(nodeSourceType)
        val tracksOfflineAvailability = nodeSourceType != NodeSourceType.FILE_LINK
                && nodeSourceType != NodeSourceType.FOLDER_LINK
                && nodeSourceType != NodeSourceType.MEDIA_PLAYER_ZIP_FILE

        initViewModel(nodeId = sampleFileNode.id.longValue, nodeSourceType = nodeSourceType)

        verify(monitorNodeUpdatesById, times(if (tracksOfflineAvailability) 1 else 0))
            .invoke(sampleFileNode.id)
        verify(monitorOfflineDownloadInProgressUseCase, times(if (tracksOfflineAvailability) 1 else 0))
            .invoke(sampleFileNode)
    }

    @Test
    fun `test that FILE_LINK source fetches via getPublicNodeUseCase and wraps as PublicLinkFile`() =
        runTest {
            val publicLink = "https://mega.nz/file/abc#xyz"
            val publicFileNode = mock<TypedFileNode>().stub {
                on { id } doReturn NodeId(456)
                on { name } doReturn "public_file.txt"
                on { isIncomingShare } doReturn false
                on { previewPath } doReturn null
            }
            val wrappedPublicNode = mock<PublicLinkFile>().stub {
                on { id } doReturn NodeId(456)
                on { name } doReturn "public_file.txt"
                on { isIncomingShare } doReturn false
                on { previewPath } doReturn null
            }
            val expectedNodeUi = mock<NodeViewItem<TypedNode>>()
            whenever(getPublicNodeUseCase(publicLink)).thenReturn(publicFileNode)
            whenever(mapTypedNodeToPublicLinkUseCase(publicFileNode)).thenReturn(wrappedPublicNode)
            whenever(mapNodeItems(listOf(wrappedPublicNode), nodeSourceType = NodeSourceType.FILE_LINK)).thenReturn(listOf(expectedNodeUi))
            whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
            whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
            whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
            whenever(
                nodeBottomSheetActionMapper(
                    any(),
                    any(),
                    any(),
                    anyOrNull(),
                    any(),
                    any(),
                    any()
                )
            )
                .thenReturn(emptyList())

            initViewModel(
                nodeId = publicFileNode.id.longValue,
                nodeSourceType = NodeSourceType.FILE_LINK,
                publicLinkUrl = publicLink,
            )

            viewModel.uiState.test {
                val state = awaitItem()
                assertThat(state.node).isEqualTo(expectedNodeUi)
                verify(mapTypedNodeToPublicLinkUseCase).invoke(publicFileNode)
            }
        }

    @Test
    fun `test that FILE_LINK source falls back to getNodeByIdUseCase when publicLinkUrl is null`() =
        runTest {
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(sampleFileNode)
            val mockNodeUi = mock<NodeViewItem<TypedNode>>()
            whenever(mapNodeItems(listOf(sampleFileNode), nodeSourceType = NodeSourceType.FILE_LINK)).thenReturn(listOf(mockNodeUi))
            whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
            whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
            whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
            whenever(
                nodeBottomSheetActionMapper(
                    any(),
                    any(),
                    any(),
                    anyOrNull(),
                    any(),
                    any(),
                    any()
                )
            )
                .thenReturn(emptyList())

            initViewModel(
                nodeId = sampleFileNode.id.longValue,
                nodeSourceType = NodeSourceType.FILE_LINK,
                publicLinkUrl = null,
            )

            verify(getNodeByIdUseCase).invoke(sampleFileNode.id)
            verify(getPublicNodeUseCase, never()).invoke(any())
            verify(mapTypedNodeToPublicLinkUseCase, never()).invoke(any())
        }

    @Test
    fun `test that FILE_LINK source falls back to getNodeByIdUseCase when publicLinkUrl is blank`() =
        runTest {
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(sampleFileNode)
            val mockNodeUi = mock<NodeViewItem<TypedNode>>()
            whenever(mapNodeItems(listOf(sampleFileNode), nodeSourceType = NodeSourceType.FILE_LINK)).thenReturn(listOf(mockNodeUi))
            whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
            whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
            whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
            whenever(
                nodeBottomSheetActionMapper(
                    any(),
                    any(),
                    any(),
                    anyOrNull(),
                    any(),
                    any(),
                    any()
                )
            )
                .thenReturn(emptyList())

            initViewModel(
                nodeId = sampleFileNode.id.longValue,
                nodeSourceType = NodeSourceType.FILE_LINK,
                publicLinkUrl = "   ",
            )

            verify(getNodeByIdUseCase).invoke(sampleFileNode.id)
            verify(getPublicNodeUseCase, never()).invoke(any())
            verify(mapTypedNodeToPublicLinkUseCase, never()).invoke(any())
        }

    @Test
    fun `test that init starts monitoring node updates for non folder link non public link source`() =
        runTest {
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(sampleFileNode)
            whenever(mapNodeItems(listOf(sampleFileNode))).thenReturn(listOf(mock()))
            whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
            whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
            whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
            whenever(
                nodeBottomSheetActionMapper(
                    any(),
                    any(),
                    any(),
                    anyOrNull(),
                    any(),
                    any(),
                    any()
                )
            )
                .thenReturn(emptyList())

            initViewModel(
                nodeId = sampleFileNode.id.longValue,
                nodeSourceType = NodeSourceType.CLOUD_DRIVE,
            )

            verify(monitorNodeUpdatesById).invoke(sampleFileNode.id)
        }

    @Test
    fun `test that init does not monitor node updates for FOLDER_LINK source`() = runTest {
        whenever(getPublicNodeByIdUseCase(any())).thenReturn(sampleFileNode)
        val mockNodeUi = mock<NodeViewItem<TypedNode>>()
        whenever(mapNodeItems(listOf(sampleFileNode), nodeSourceType = NodeSourceType.FOLDER_LINK)).thenReturn(listOf(mockNodeUi))
        whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
        whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
        whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
        whenever(nodeBottomSheetActionMapper(any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(emptyList())

        initViewModel(
            nodeId = sampleFileNode.id.longValue,
            nodeSourceType = NodeSourceType.FOLDER_LINK,
        )

        verify(monitorNodeUpdatesById, never()).invoke(any())
    }

    @Test
    fun `test that init does not monitor node updates for FILE_LINK source`() = runTest {
        whenever(getNodeByIdUseCase(any(), any())).thenReturn(sampleFileNode)
        val mockNodeUi = mock<NodeViewItem<TypedNode>>()
        whenever(mapNodeItems(listOf(sampleFileNode), nodeSourceType = NodeSourceType.FILE_LINK)).thenReturn(listOf(mockNodeUi))
        whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
        whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
        whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
        whenever(nodeBottomSheetActionMapper(any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(emptyList())

        initViewModel(
            nodeId = sampleFileNode.id.longValue,
            nodeSourceType = NodeSourceType.FILE_LINK,
        )

        verify(monitorNodeUpdatesById, never()).invoke(any())
    }

    @Test
    fun `test that options are refreshed when node update is received`() = runTest {
        val nodeUpdatesFlow = MutableSharedFlow<List<NodeChanges>>()
        whenever(monitorNodeUpdatesById(any())).thenReturn(nodeUpdatesFlow)
        val initialNode = mock<TypedFileNode>().stub {
            on { id } doReturn NodeId(123)
            on { name } doReturn "test_file.txt"
            on { isIncomingShare } doReturn false
        }
        val updatedNode = mock<TypedFileNode>().stub {
            on { id } doReturn NodeId(123)
            on { name } doReturn "test_file.txt"
            on { isIncomingShare } doReturn false
        }
        val initialNodeUi = mock<NodeViewItem<TypedNode>>()
        val updatedNodeUi = mock<NodeViewItem<TypedNode>>()
        whenever(getNodeByIdUseCase(any(), any()))
            .thenReturn(initialNode)
            .thenReturn(updatedNode)
        whenever(mapNodeItems(listOf(initialNode))).thenReturn(listOf(initialNodeUi))
        whenever(mapNodeItems(listOf(updatedNode))).thenReturn(listOf(updatedNodeUi))
        whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
        whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
        whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
        whenever(nodeBottomSheetActionMapper(any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(emptyList())

        initViewModel(
            nodeId = sampleFileNode.id.longValue,
            nodeSourceType = NodeSourceType.CLOUD_DRIVE,
        )

        viewModel.uiState.test {
            var state = awaitItem()
            while (state.node == null) state = awaitItem()
            assertThat(state.node).isEqualTo(initialNodeUi)
            nodeUpdatesFlow.emit(listOf(NodeChanges.Sensitive))
            var updatedState = awaitItem()
            while (updatedState.node != updatedNodeUi) updatedState = awaitItem()
            assertThat(updatedState.node).isEqualTo(updatedNodeUi)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that init does not invoke getPublicNodeUseCase when publicLinkUrl is blank`() =
        runTest {
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(sampleFileNode)
            val mockNodeUi = mock<NodeViewItem<TypedNode>>()
            whenever(mapNodeItems(listOf(sampleFileNode))).thenReturn(listOf(mockNodeUi))
            whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
            whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
            whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
            whenever(
                nodeBottomSheetActionMapper(
                    any(),
                    any(),
                    any(),
                    anyOrNull(),
                    any(),
                    any(),
                    any()
                )
            )
                .thenReturn(emptyList())

            initViewModel(
                nodeId = sampleFileNode.id.longValue,
                nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                publicLinkUrl = "   ",
            )

            verify(getPublicNodeUseCase, never()).invoke(any())
            verify(getNodeByIdUseCase).invoke(sampleFileNode.id)
        }

    @Test
    fun `test that init does not monitor node updates for MEDIA_PLAYER_ZIP_FILE source`() =
        runTest {
            val localPath = "/data/app/test.mp4"
            val file = File(localPath)
            val zipNode = ZipFileTypedNode(file)
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(null)
            whenever(getFileByPathUseCase(localPath)).thenReturn(file)
            whenever(zipFileTypedNodeMapper(file)).thenReturn(zipNode)
            whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
            whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
            whenever(
                nodeBottomSheetActionMapper(
                    any(),
                    any(),
                    any(),
                    anyOrNull(),
                    any(),
                    any(),
                    any()
                )
            )
                .thenReturn(emptyList())
            whenever(
                nodeViewItemMapper(
                    any(), any(), anyOrNull(), any(), anyOrNull(), any(), any()
                )
            ).thenReturn(listOf(mock()))

            initViewModel(
                nodeSourceType = NodeSourceType.MEDIA_PLAYER_ZIP_FILE,
                localFilePath = localPath,
            )

            verify(monitorNodeUpdatesById, never()).invoke(any())
        }

    @Test
    fun `test that init loads ZipFileTypedNode when source type is MEDIA_PLAYER_ZIP_FILE and localFilePath is provided`() =
        runTest {
            val localPath = "/data/app/test.mp4"
            val file = File(localPath)
            val zipNode = ZipFileTypedNode(file)
            val expectedNodeUi = mock<NodeViewItem<TypedNode>>()
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(null)
            whenever(getFileByPathUseCase(localPath)).thenReturn(file)
            whenever(zipFileTypedNodeMapper(file)).thenReturn(zipNode)
            whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
            whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
            whenever(
                nodeBottomSheetActionMapper(
                    any(),
                    any(),
                    any(),
                    anyOrNull(),
                    any(),
                    any(),
                    any()
                )
            )
                .thenReturn(emptyList())
            whenever(
                nodeViewItemMapper(
                    any(), any(), anyOrNull(), any(), anyOrNull(), any(), any()
                )
            ).thenReturn(listOf(expectedNodeUi))

            initViewModel(
                nodeSourceType = NodeSourceType.MEDIA_PLAYER_ZIP_FILE,
                localFilePath = localPath,
            )

            viewModel.uiState.test {
                val state = awaitItem()
                assertThat(state.node).isEqualTo(expectedNodeUi)
            }
        }

    @Test
    fun `test that init does not load ZipFileTypedNode when source type is MEDIA_PLAYER_ZIP_FILE and localFilePath is null`() =
        runTest {
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(null)

            initViewModel(
                nodeSourceType = NodeSourceType.MEDIA_PLAYER_ZIP_FILE,
                localFilePath = null,
            )

            verify(zipFileTypedNodeMapper, never()).invoke(any())
        }

    @Test
    fun `test that init does not load ZipFileTypedNode when getFileByPathUseCase returns null for MEDIA_PLAYER_ZIP_FILE source`() =
        runTest {
            val localPath = "/data/app/test.mp4"
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(null)
            whenever(getFileByPathUseCase(localPath)).thenReturn(null)

            initViewModel(
                nodeSourceType = NodeSourceType.MEDIA_PLAYER_ZIP_FILE,
                localFilePath = localPath,
            )

            verify(zipFileTypedNodeMapper, never()).invoke(any())
        }

    @Test
    fun `test that state actions are grouped by group ascending and sorted by orderInGroup within each group`() =
        runTest {
            val groupTwoOrderOne = NodeActionModeMenuItem(2, 1, mock())
            val groupOneOrderTwo = NodeActionModeMenuItem(1, 2, mock())
            val groupOneOrderOne = NodeActionModeMenuItem(1, 1, mock())
            val groupTwoOrderTwo = NodeActionModeMenuItem(2, 2, mock())
            val groupZeroOrderFive = NodeActionModeMenuItem(0, 5, mock())
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(sampleFileNode)
            whenever(mapNodeItems(listOf(sampleFileNode)))
                .thenReturn(listOf(mock<NodeViewItem<TypedNode>>()))
            whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
            whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
            whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
            whenever(nodeBottomSheetActionMapper(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(
                    listOf(
                        groupTwoOrderOne,
                        groupOneOrderTwo,
                        groupOneOrderOne,
                        groupTwoOrderTwo,
                        groupZeroOrderFive,
                    )
                )

            initViewModel(
                nodeId = sampleFileNode.id.longValue,
                nodeSourceType = NodeSourceType.CLOUD_DRIVE,
            )

            viewModel.uiState.test {
                val state = awaitItem()
                assertThat(state.actions).containsExactly(
                    listOf(groupZeroOrderFive),
                    listOf(groupOneOrderOne, groupOneOrderTwo),
                    listOf(groupTwoOrderOne, groupTwoOrderTwo),
                ).inOrder()
            }
        }

    @Test
    fun `test that getPublicNodeFromSerializedDataUseCase is called as fallback when getPublicNodeByIdUseCase returns null for FOLDER_LINK with serializedData`() =
        runTest {
            val serializedData = "serialized_node_data"
            val mockPublicLinkFile = mock<PublicLinkFile>()
            whenever(getPublicNodeByIdUseCase(any())).thenReturn(null)
            whenever(getPublicNodeFromSerializedDataUseCase(serializedData)).thenReturn(
                mockPublicLinkFile
            )
            whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
            whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
            whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
            whenever(nodeBottomSheetActionMapper(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(emptyList())
            whenever(
                mapNodeItems(listOf(element = mockPublicLinkFile), nodeSourceType = NodeSourceType.FOLDER_LINK)
            ).thenReturn(emptyList())

            initViewModel(
                nodeId = sampleFileNode.id.longValue,
                nodeSourceType = NodeSourceType.FOLDER_LINK,
                serializedData = serializedData,
            )

            verify(getPublicNodeFromSerializedDataUseCase).invoke(serializedData)
        }

    @Test
    fun `test that getPublicNodeFromSerializedDataUseCase is not called when getPublicNodeByIdUseCase returns a node for FOLDER_LINK`() =
        runTest {
            whenever(getPublicNodeByIdUseCase(any())).thenReturn(sampleFileNode)
            whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
            whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
            whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
            whenever(nodeBottomSheetActionMapper(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(emptyList())
            whenever(
                mapNodeItems(listOf(element = sampleFileNode), nodeSourceType = NodeSourceType.FOLDER_LINK)
            ).thenReturn(emptyList())

            initViewModel(
                nodeId = sampleFileNode.id.longValue,
                nodeSourceType = NodeSourceType.FOLDER_LINK,
                serializedData = "serialized_node_data",
            )

            verify(getPublicNodeFromSerializedDataUseCase, never()).invoke(any())
        }

    @Test
    fun `test that getPublicNodeFromSerializedDataUseCase is not called when serializedData is null for FOLDER_LINK`() =
        runTest {
            whenever(getPublicNodeByIdUseCase(any())).thenReturn(null)

            initViewModel(
                nodeId = sampleFileNode.id.longValue,
                nodeSourceType = NodeSourceType.FOLDER_LINK,
                serializedData = null,
            )

            verify(getPublicNodeFromSerializedDataUseCase, never()).invoke(any())
        }

    @Test
    fun `test that CHAT source uses getNodeByIdUseCase result when it returns a node`() = runTest {
        whenever(getNodeByIdUseCase(any(), any())).thenReturn(sampleFileNode)
        whenever(mapNodeItems(listOf(sampleFileNode), nodeSourceType = NodeSourceType.CHAT)).thenReturn(listOf(mock()))
        whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
        whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
        whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
        whenever(nodeBottomSheetActionMapper(any(), any(), any(), anyOrNull(), any(), any(), any()))
            .thenReturn(emptyList())

        initViewModel(
            nodeId = sampleFileNode.id.longValue,
            nodeSourceType = NodeSourceType.CHAT,
            chatId = 100L,
            msgId = 200L,
        )

        verifyNoInteractions(getChatFileUseCase)
    }

    @Test
    fun `test that CHAT source calls getChatFileUseCase when getNodeByIdUseCase returns null and chatId and msgId are provided`() =
        runTest {
            val chatId = 100L
            val msgId = 200L
            val mockChatFile = ChatDefaultFile(
                typedFileNode = sampleFileNode,
                chatId = chatId,
                messageId = msgId,
            )
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(null)
            whenever(getChatFileUseCase(chatId, msgId)).thenReturn(mockChatFile)
            whenever(mapNodeItems(listOf(mockChatFile), nodeSourceType = NodeSourceType.CHAT)).thenReturn(emptyList())
            whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
            whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
            whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
            whenever(
                nodeBottomSheetActionMapper(any(), any(), any(), anyOrNull(), any(), any(), any())
            ).thenReturn(emptyList())

            initViewModel(
                nodeId = mockChatFile.id.longValue,
                nodeSourceType = NodeSourceType.CHAT,
                chatId = chatId,
                msgId = msgId,
            )

            verify(getChatFileUseCase).invoke(chatId, msgId)
        }

    @Test
    fun `test that CHAT source does not call getChatFileUseCase when chatId is null`() = runTest {
        whenever(getNodeByIdUseCase(any(), any())).thenReturn(null)

        initViewModel(
            nodeId = sampleFileNode.id.longValue,
            nodeSourceType = NodeSourceType.CHAT,
            chatId = null,
            msgId = 200L,
        )

        verifyNoInteractions(getChatFileUseCase)
    }

    @Test
    fun `test that CHAT source does not call getChatFileUseCase when msgId is null`() = runTest {
        whenever(getNodeByIdUseCase(any(), any())).thenReturn(null)

        initViewModel(
            nodeId = sampleFileNode.id.longValue,
            nodeSourceType = NodeSourceType.CHAT,
            chatId = 100L,
            msgId = null,
        )

        verifyNoInteractions(getChatFileUseCase)
    }

    @Test
    fun `test that InfoBottomSheetMenuItem is filtered from options when chat node is from others`() =
        runTest {
            val chatId = 100L
            val msgId = 200L
            val infoMenuItem = mock<InfoBottomSheetMenuItem>()
            val mockChatFile = ChatDefaultFile(
                typedFileNode = sampleFileNode,
                chatId = chatId,
                messageId = msgId,
            )
            whenever(nodeMenuProviderRegistry.getBottomSheetOptions(NodeSourceType.CHAT))
                .thenReturn(setOf(infoMenuItem))
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(null)
            whenever(getChatFileUseCase(chatId, msgId)).thenReturn(mockChatFile)
            whenever(mapNodeItems(listOf(mockChatFile), nodeSourceType = NodeSourceType.CHAT)).thenReturn(emptyList())
            whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
            whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
            whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
            whenever(
                nodeBottomSheetActionMapper(any(), any(), any(), anyOrNull(), any(), any(), any())
            ).thenReturn(emptyList())

            initViewModel(
                nodeId = mockChatFile.id.longValue,
                nodeSourceType = NodeSourceType.CHAT,
                chatId = chatId,
                msgId = msgId,
            )

            verify(nodeBottomSheetActionMapper).invoke(
                argThat { options -> options.none { it is InfoBottomSheetMenuItem } },
                any(),
                any(),
                anyOrNull(),
                any(),
                any(),
                any(),
            )
        }

    @Test
    fun `test that options are refreshed when an offline download starts for the node`() = runTest {
        val inProgressFlow = MutableSharedFlow<Boolean>()
        whenever(monitorOfflineDownloadInProgressUseCase(any())).thenReturn(inProgressFlow)
        val initialNode = mock<TypedFileNode>().stub {
            on { id } doReturn NodeId(123)
            on { name } doReturn "test_file.txt"
            on { isIncomingShare } doReturn false
        }
        val updatedNode = mock<TypedFileNode>().stub {
            on { id } doReturn NodeId(123)
            on { name } doReturn "test_file.txt"
            on { isIncomingShare } doReturn false
        }
        val initialNodeUi = mock<NodeViewItem<TypedNode>>()
        val updatedNodeUi = mock<NodeViewItem<TypedNode>>()
        whenever(getNodeByIdUseCase(any(), any()))
            .thenReturn(initialNode)
            .thenReturn(updatedNode)
        whenever(mapNodeItems(listOf(initialNode))).thenReturn(listOf(initialNodeUi))
        whenever(mapNodeItems(listOf(updatedNode))).thenReturn(listOf(updatedNodeUi))
        whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
        whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
        whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
        whenever(nodeBottomSheetActionMapper(any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(emptyList())

        initViewModel(nodeId = sampleFileNode.id.longValue)

        viewModel.uiState.test {
            var state = awaitItem()
            while (state.node == null) state = awaitItem()
            assertThat(state.node).isEqualTo(initialNodeUi)
            inProgressFlow.emit(false)
            inProgressFlow.emit(true)
            var updatedState = awaitItem()
            while (updatedState.node != updatedNodeUi) updatedState = awaitItem()
            assertThat(updatedState.node).isEqualTo(updatedNodeUi)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that options are refreshed when offline file availability is broadcast for the node`() =
        runTest {
            val availabilityFlow = MutableSharedFlow<Long>()
            whenever(monitorOfflineFileAvailabilityUseCase()).thenReturn(availabilityFlow)
            val initialNode = mock<TypedFileNode>().stub {
                on { id } doReturn NodeId(123)
                on { name } doReturn "test_file.txt"
                on { isIncomingShare } doReturn false
            }
            val updatedNode = mock<TypedFileNode>().stub {
                on { id } doReturn NodeId(123)
                on { name } doReturn "test_file.txt"
                on { isIncomingShare } doReturn false
            }
            val initialNodeUi = mock<NodeViewItem<TypedNode>>()
            val updatedNodeUi = mock<NodeViewItem<TypedNode>>()
            whenever(getNodeByIdUseCase(any(), any()))
                .thenReturn(initialNode)
                .thenReturn(updatedNode)
            whenever(mapNodeItems(listOf(initialNode))).thenReturn(listOf(initialNodeUi))
            whenever(mapNodeItems(listOf(updatedNode))).thenReturn(listOf(updatedNodeUi))
            whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
            whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
            whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
            whenever(nodeBottomSheetActionMapper(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(emptyList())

            initViewModel(nodeId = sampleFileNode.id.longValue)

            viewModel.uiState.test {
                var state = awaitItem()
                while (state.node == null) state = awaitItem()
                availabilityFlow.emit(sampleFileNode.id.longValue)
                var updatedState = awaitItem()
                while (updatedState.node != updatedNodeUi) updatedState = awaitItem()
                assertThat(updatedState.node).isEqualTo(updatedNodeUi)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that offline downloads in progress are not monitored when the feature flag is disabled`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.OfflineDownloadInProgressState))
                .thenReturn(false)
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(sampleFileNode)
            whenever(mapNodeItems(listOf(sampleFileNode)))
                .thenReturn(listOf(mock<NodeViewItem<TypedNode>>()))
            whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
            whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
            whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
            whenever(nodeBottomSheetActionMapper(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(emptyList())

            initViewModel(nodeId = sampleFileNode.id.longValue)

            viewModel.uiState.test {
                var state = awaitItem()
                while (state.node == null) state = awaitItem()
                cancelAndIgnoreRemainingEvents()
            }
            verifyNoInteractions(monitorOfflineDownloadInProgressUseCase)
        }

    @Test
    fun `test that offline downloads in progress are not monitored for a file link`() = runTest {
        val publicLink = "https://mega.nz/file/abc#xyz"
        val publicFileNode = mock<TypedFileNode>().stub {
            on { id } doReturn NodeId(456)
            on { name } doReturn "public_file.txt"
            on { isIncomingShare } doReturn false
            on { previewPath } doReturn null
        }
        val wrappedPublicNode = mock<PublicLinkFile>().stub {
            on { id } doReturn NodeId(456)
            on { name } doReturn "public_file.txt"
            on { isIncomingShare } doReturn false
            on { previewPath } doReturn null
        }
        whenever(getPublicNodeUseCase(publicLink)).thenReturn(publicFileNode)
        whenever(mapTypedNodeToPublicLinkUseCase(publicFileNode)).thenReturn(wrappedPublicNode)
        whenever(mapNodeItems(listOf(wrappedPublicNode), nodeSourceType = NodeSourceType.FILE_LINK))
            .thenReturn(listOf(mock<NodeViewItem<TypedNode>>()))
        whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
        whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
        whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
        whenever(nodeBottomSheetActionMapper(any(), any(), any(), anyOrNull(), any(), any(), any()))
            .thenReturn(emptyList())

        initViewModel(
            nodeId = publicFileNode.id.longValue,
            nodeSourceType = NodeSourceType.FILE_LINK,
            publicLinkUrl = publicLink,
        )

        verifyNoInteractions(monitorOfflineDownloadInProgressUseCase)
    }

    @Test
    fun `test that init builds the actions with the current connectivity state`() = runTest {
        whenever(monitorConnectivityUseCase()).thenReturn(flowOf(false))
        stubLoadedFileNode()

        initViewModel(nodeId = sampleFileNode.id.longValue)

        assertThat(viewModel.uiState.value.isOnline).isFalse()
        verify(nodeBottomSheetActionMapper)
            .invoke(any(), any(), any(), anyOrNull(), any(), eq(false), any())
    }

    @Test
    fun `test that init does not build the actions until the connectivity state is known`() =
        runTest {
            whenever(monitorConnectivityUseCase()).thenReturn(MutableSharedFlow())
            stubLoadedFileNode()

            initViewModel(nodeId = sampleFileNode.id.longValue)

            verifyNoInteractions(nodeBottomSheetActionMapper)
        }

    @Test
    fun `test that actions are rebuilt when connectivity changes`() = runTest {
        val connectivityFlow = MutableSharedFlow<Boolean>()
        whenever(monitorConnectivityUseCase()).thenReturn(connectivityFlow)
        stubLoadedFileNode()

        initViewModel(nodeId = sampleFileNode.id.longValue)
        connectivityFlow.emit(false)
        connectivityFlow.emit(true)

        assertThat(viewModel.uiState.value.isOnline).isTrue()
        verify(nodeBottomSheetActionMapper)
            .invoke(any(), any(), any(), anyOrNull(), any(), eq(false), any())
        verify(nodeBottomSheetActionMapper)
            .invoke(any(), any(), any(), anyOrNull(), any(), eq(true), any())
    }

    @Test
    fun `test that actions are not rebuilt when connectivity is re-emitted unchanged`() = runTest {
        val connectivityFlow = MutableSharedFlow<Boolean>()
        whenever(monitorConnectivityUseCase()).thenReturn(connectivityFlow)
        stubLoadedFileNode()

        initViewModel(nodeId = sampleFileNode.id.longValue)
        connectivityFlow.emit(true)
        connectivityFlow.emit(true)

        verify(nodeBottomSheetActionMapper, times(1))
            .invoke(any(), any(), any(), anyOrNull(), any(), any(), any())
    }

    @Test
    fun `test that actions are built with the current state when connectivity cannot be monitored`() =
        runTest {
            whenever(monitorConnectivityUseCase()).thenReturn(flow { throw RuntimeException() })
            stubLoadedFileNode()

            initViewModel(nodeId = sampleFileNode.id.longValue)

            verify(nodeBottomSheetActionMapper)
                .invoke(any(), any(), any(), anyOrNull(), any(), eq(false), any())
        }

    @Test
    fun `test that init leaves sensitive children out of the folder counts when hidden nodes are enabled and not shown`() =
        runTest {
            stubLoadedFileNode()
            whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(true))
            whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))

            initViewModel(nodeSourceType = NodeSourceType.CLOUD_DRIVE)

            verify(getNodeByIdUseCase).invoke(id = sampleFileNode.id, excludeSensitives = true)
        }

    @Test
    fun `test that init keeps sensitive children in the folder counts when hidden items are shown`() =
        runTest {
            stubLoadedFileNode()
            whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(true))
            whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(true))

            initViewModel(nodeSourceType = NodeSourceType.CLOUD_DRIVE)

            verify(getNodeByIdUseCase).invoke(id = sampleFileNode.id, excludeSensitives = false)
        }

    @Test
    fun `test that init keeps sensitive children in the folder counts when hidden nodes are not enabled`() =
        runTest {
            stubLoadedFileNode()
            whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(false))
            whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))

            initViewModel(nodeSourceType = NodeSourceType.CLOUD_DRIVE)

            verify(getNodeByIdUseCase).invoke(id = sampleFileNode.id, excludeSensitives = false)
        }

    @Test
    fun `test that init keeps sensitive children in the folder counts when the source shows hidden nodes`() =
        runTest {
            stubLoadedFileNode(nodeSourceType = NodeSourceType.RUBBISH_BIN)
            whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(true))
            whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))

            initViewModel(nodeSourceType = NodeSourceType.RUBBISH_BIN)

            verify(getNodeByIdUseCase).invoke(id = sampleFileNode.id, excludeSensitives = false)
        }

    @Test
    fun `test that init keeps sensitive children in the folder counts when the hidden nodes settings fail`() =
        runTest {
            stubLoadedFileNode()
            whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flow { throw RuntimeException() })
            whenever(monitorShowHiddenItemsUseCase()).thenReturn(flow { throw RuntimeException() })

            initViewModel(nodeSourceType = NodeSourceType.CLOUD_DRIVE)

            verify(getNodeByIdUseCase).invoke(id = sampleFileNode.id, excludeSensitives = false)
        }

    private fun builtInNodeOptionsNodeLoaders() = CloudNodeOptionsNodeLoader(
        supportedSourceTypes = NodeOptionsNodeLoaderModule.provideCloudNodeOptionsNodeLoaderSources(),
        getNodeByIdUseCase = getNodeByIdUseCase,
    ).let { cloud ->
        NodeOptionsNodeLoaderModule.provideNodeOptionsNodeLoaders(
            cloud = cloud,
            fileLink = FileLinkNodeOptionsNodeLoader(
                getPublicNodeUseCase = getPublicNodeUseCase,
                mapTypedNodeToPublicLinkUseCase = mapTypedNodeToPublicLinkUseCase,
                getNodeByIdUseCase = getNodeByIdUseCase,
            ),
            folderLink = FolderLinkNodeOptionsNodeLoader(
                getPublicNodeByIdUseCase = getPublicNodeByIdUseCase,
                getPublicNodeFromSerializedDataUseCase = getPublicNodeFromSerializedDataUseCase,
            ),
            chat = ChatNodeOptionsNodeLoader(
                getNodeByIdUseCase = getNodeByIdUseCase,
                getChatFileUseCase = getChatFileUseCase,
            ),
            offline = OfflineNodeOptionsNodeLoader(
                cloudNodeOptionsNodeLoader = cloud,
                getOfflineFileInformationByIdUseCase = getOfflineFileInformationByIdUseCase,
                offlineTypedNodeMapper = offlineTypedNodeMapper,
            ),
            zipFile = ZipFileNodeOptionsNodeLoader(
                cloudNodeOptionsNodeLoader = cloud,
                getFileByPathUseCase = getFileByPathUseCase,
                zipFileTypedNodeMapper = zipFileTypedNodeMapper,
            ),
        )
    }

    private suspend fun stubLoadedFileNode(
        nodeSourceType: NodeSourceType = NodeSourceType.CLOUD_DRIVE,
    ) {
        whenever(getNodeByIdUseCase(any(), any())).thenReturn(sampleFileNode)
        whenever(mapNodeItems(listOf(sampleFileNode), nodeSourceType = nodeSourceType))
            .thenReturn(listOf(mock<NodeViewItem<TypedNode>>()))
        whenever(isNodeInRubbishBinUseCase(any())).thenReturn(false)
        whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
        whenever(getNodeAccessPermission(any())).thenReturn(AccessPermission.FULL)
        whenever(nodeBottomSheetActionMapper(any(), any(), any(), anyOrNull(), any(), any(), any()))
            .thenReturn(emptyList())
    }

    private suspend fun stubLoadedNode(nodeSourceType: NodeSourceType) {
        stubLoadedFileNode(nodeSourceType)
        whenever(getPublicNodeByIdUseCase(any())).thenReturn(sampleFileNode)
        whenever(nodeBottomSheetActionMapper(any(), any(), any(), anyOrNull(), any(), any(), any()))
            .thenReturn(listOf(NodeActionModeMenuItem(1, 1, mock())))
    }

    companion object {
        @JvmStatic
        fun builtInNodeSourceTypes(): List<NodeSourceType> =
            BuiltInNodeSourcePolicies.policies.map { it.type }

        @JvmStatic
        fun sourcesThatDoNotExpandPartially(): List<NodeSourceType> = listOf(
            NodeSourceType.RUBBISH_BIN,
            NodeSourceType.CHAT,
            NodeSourceType.FILE_LINK,
            NodeSourceType.FOLDER_LINK,
            NodeSourceType.MEDIA_PLAYER_VERSIONS,
            NodeSourceType.MEDIA_PLAYER_ZIP_FILE,
            NodeSourceType.MEDIA_PLAYER_IMAGE_VIEWER,
            NodeSourceType.OFFLINE,
        )
    }

    /**
     * Calls the mapper with the arguments the ViewModel passes, so it can be stubbed or verified.
     */
    private suspend fun mapNodeItems(
        nodes: List<TypedNode>,
        nodeSourceType: NodeSourceType = NodeSourceType.CLOUD_DRIVE,
    ) = nodeViewItemMapper(
        nodeList = nodes,
        nodeSourceType = nodeSourceType,
        highlightedNodeId = null,
        isHiddenNodesEnabled = true,
        highlightedNames = null,
        isContactVerificationOn = false,
    )
}
