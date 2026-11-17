package mega.privacy.android.core.nodecomponents.action

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContentConsumed
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.android.core.ui.model.LocalizedText
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.privacy.android.core.nodecomponents.action.clickhandler.MultiNodeAction
import mega.privacy.android.core.nodecomponents.action.clickhandler.SingleNodeAction
import mega.privacy.android.core.nodecomponents.action.eventhandler.NodeMenuActionSource
import mega.privacy.android.core.nodecomponents.action.eventhandler.NodeOptionsActionEventSender
import mega.privacy.android.core.nodecomponents.mapper.NodeContentUriIntentMapper
import mega.privacy.android.core.nodecomponents.mapper.NodeDestinationMapper
import mega.privacy.android.core.nodecomponents.mapper.NodeHandlesToJsonMapper
import mega.privacy.android.core.nodecomponents.mapper.NodeSelectionModeActionMapper
import mega.privacy.android.core.nodecomponents.mapper.RestoreNodeResultMapper
import mega.privacy.android.shared.nodes.mapper.message.NodeMoveRequestMessageMapper
import mega.privacy.android.shared.nodes.namecollision.NameCollisionActionResult
import mega.privacy.android.shared.nodes.namecollision.NameCollisionOutcome
import mega.privacy.android.core.nodecomponents.mapper.message.NodeSendToChatMessageMapper
import mega.privacy.android.core.nodecomponents.mapper.message.NodeVersionHistoryRemoveMessageMapper
import mega.privacy.android.core.nodecomponents.menu.menuaction.CopyMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.DownloadMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.HideMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.MoveMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.TrashMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.VersionsMenuAction
import mega.privacy.android.core.nodecomponents.menu.registry.NodeMenuProviderRegistry
import mega.privacy.android.core.nodecomponents.model.NodeSelectionMenuItem
import mega.privacy.android.core.nodecomponents.model.NodeSelectionModeMenuItem
import mega.privacy.android.core.nodecomponents.model.ZipFileTypedNode
import mega.privacy.android.core.nodecomponents.policy.builtInNodeSourcePolicyRegistry
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.RawFileTypeInfo
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.StorageStateEvent
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.UnknownFileTypeInfo
import mega.privacy.android.domain.entity.UrlFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.ZipFileTypeInfo
import mega.privacy.android.domain.entity.account.AccountDetail
import mega.privacy.android.domain.entity.account.AccountLevelDetail
import mega.privacy.android.domain.entity.node.AddVideoToPlaylistResult
import mega.privacy.android.domain.entity.node.ChatRequestResult
import mega.privacy.android.domain.entity.node.FileNodeContent
import mega.privacy.android.domain.entity.node.MoveRequestResult
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeLocation
import mega.privacy.android.domain.entity.node.NodeNameCollision
import mega.privacy.android.domain.entity.node.NodeNameCollisionType
import mega.privacy.android.domain.entity.node.NodeNameCollisionWithActionResult
import mega.privacy.android.domain.entity.node.NodeNameCollisionsResult
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.chat.ChatDefaultFile
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.SensitiveNodeShareWarning
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.backup.BackupNodeType
import mega.privacy.android.domain.entity.node.publiclink.PublicLinkFile
import mega.privacy.android.domain.entity.node.publiclink.PublicNodeNameCollisionResult
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.entity.user.UserCredentials
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.domain.exception.QuotaExceededMegaException
import mega.privacy.android.domain.exception.node.ForeignNodeException
import mega.privacy.android.domain.node.BuiltInNodeSourcePolicies
import mega.privacy.android.domain.usecase.CheckNodeCanBeMovedToTargetNode
import mega.privacy.android.domain.usecase.GetBusinessStatusUseCase
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.domain.usecase.GetPathFromNodeContentUseCase
import mega.privacy.android.domain.usecase.GetRubbishNodeUseCase
import mega.privacy.android.domain.usecase.UpdateNodeSensitiveUseCase
import mega.privacy.android.domain.usecase.account.MonitorAccountDetailUseCase
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import mega.privacy.android.domain.usecase.account.MonitorUserCredentialsUseCase
import mega.privacy.android.domain.usecase.account.SetCopyLatestTargetPathUseCase
import mega.privacy.android.domain.usecase.account.SetMoveLatestTargetPathUseCase
import mega.privacy.android.domain.usecase.chat.AttachMultipleNodesUseCase
import mega.privacy.android.domain.usecase.chat.Get1On1ChatIdUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.filenode.DeleteNodeVersionsUseCase
import mega.privacy.android.domain.usecase.node.CheckChatNodesNameCollisionAndCopyUseCase
import mega.privacy.android.domain.usecase.node.CheckNodesNameCollisionUseCase
import mega.privacy.android.domain.usecase.node.CopyNodesUseCase
import mega.privacy.android.domain.usecase.node.GetFileTypeInfoByContentUseCase
import mega.privacy.android.domain.usecase.node.GetNodeContentUriUseCase
import mega.privacy.android.domain.usecase.node.GetNodeLocationUseCase
import mega.privacy.android.domain.usecase.node.GetNodePreviewFileUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInBackupsUseCase
import mega.privacy.android.domain.usecase.node.MoveNodesUseCase
import mega.privacy.android.domain.usecase.node.RestoreNodesUseCase
import mega.privacy.android.domain.usecase.node.backup.CheckBackupNodeTypeUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.GetShareFolderSensitiveWarningUseCase
import mega.privacy.android.domain.usecase.node.publiclink.CheckPublicNodesNameCollisionUseCase
import mega.privacy.android.domain.usecase.node.publiclink.CopyPublicNodeUseCase
import mega.privacy.android.domain.usecase.node.publiclink.MapTypedNodeToPublicLinkUseCase
import mega.privacy.android.domain.usecase.shares.CreateShareKeyUseCase
import mega.privacy.android.domain.usecase.shares.GetNodeAccessPermission
import mega.privacy.android.domain.usecase.videosection.RemoveRecentlyWatchedItemUseCase
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.navigation.contract.menu.CommonMenuAction
import mega.privacy.android.navigation.contract.queue.NavigationEventQueue
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.navigation.destination.DriveSyncNavKey
import mega.privacy.android.navigation.destination.HomeScreensNavKey
import mega.privacy.android.navigation.destination.OverDiskQuotaPaywallWarningNavKey
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever
import java.io.File
import java.util.stream.Stream
import kotlin.time.Duration

@ExtendWith(CoroutineMainDispatcherExtension::class)
@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NodeOptionsActionViewModelTest {
    private lateinit var viewModel: NodeOptionsActionViewModel

    private val checkNodesNameCollisionUseCase = mock<CheckNodesNameCollisionUseCase>()
    private val checkChatNodesNameCollisionAndCopyUseCase =
        mock<CheckChatNodesNameCollisionAndCopyUseCase>()
    private val moveNodesUseCase = mock<MoveNodesUseCase>()
    private val copyNodesUseCase = mock<CopyNodesUseCase>()
    private val restoreNodesUseCase = mock<RestoreNodesUseCase>()
    private val restoreNodeResultMapper = mock<RestoreNodeResultMapper>()
    private val setCopyLatestTargetPathUseCase = mock<SetCopyLatestTargetPathUseCase>()
    private val setMoveLatestTargetPathUseCase = mock<SetMoveLatestTargetPathUseCase>()
    private val deleteNodeVersionsUseCase = mock<DeleteNodeVersionsUseCase>()
    private val moveRequestMessageMapper = mock<NodeMoveRequestMessageMapper>()
    private val nodeVersionHistoryRemoveMessageMapper =
        mock<NodeVersionHistoryRemoveMessageMapper>()

    private val snackbarEventQueue = mock<SnackbarEventQueue>()
    private val checkBackupNodeTypeUseCase: CheckBackupNodeTypeUseCase = mock()
    private val attachMultipleNodesUseCase: AttachMultipleNodesUseCase = mock()
    private val nodeSendToChatMessageMapper: NodeSendToChatMessageMapper = mock()
    private val nodeHandlesToJsonMapper: NodeHandlesToJsonMapper = mock()
    private val nodeContentUriIntentMapper: NodeContentUriIntentMapper = mock()
    private val getNodeContentUriUseCase: GetNodeContentUriUseCase = mock()
    private val getPathFromNodeContentUseCase: GetPathFromNodeContentUseCase = mock()
    private val getNodePreviewFileUseCase: GetNodePreviewFileUseCase = mock()
    private val getFileTypeInfoByContentUseCase: GetFileTypeInfoByContentUseCase = mock()
    private val updateNodeSensitiveUseCase: UpdateNodeSensitiveUseCase = mock()
    private val monitorAccountDetailUseCase: MonitorAccountDetailUseCase = mock()
    private val get1On1ChatIdUseCase: Get1On1ChatIdUseCase = mock()
    private val sampleNode = mock<TypedFileNode>().stub {
        on { id } doReturn NodeId(123)
    }
    private val applicationScope = CoroutineScope(UnconfinedTestDispatcher())
    private val getBusinessStatusUseCase: GetBusinessStatusUseCase = mock()
    private val getFileTypeInfoByNameUseCase = mock<GetFileTypeInfoByNameUseCase>()
    private val createShareKeyUseCase = mock<CreateShareKeyUseCase>()
    private val getShareFolderSensitiveWarningUseCase =
        mock<GetShareFolderSensitiveWarningUseCase>()

    // Mock action handlers for testing
    private val mockSingleNodeActionHandler = mock<SingleNodeAction>()
    private val mockMultiNodeActionHandler = mock<MultiNodeAction>()
    private val singleNodeActionHandlers = setOf(mockSingleNodeActionHandler)
    private val multipleNodesActionHandlers = setOf(mockMultiNodeActionHandler)

    private val nodeSelectionModeActionMapper = mock<NodeSelectionModeActionMapper>()
    private val getRubbishNodeUseCase = mock<GetRubbishNodeUseCase>()
    private val monitorUserCredentialsUseCase = mock<MonitorUserCredentialsUseCase>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val isNodeInBackupsUseCase = mock<IsNodeInBackupsUseCase>()
    private val getNodeAccessPermission = mock<GetNodeAccessPermission>()
    private val checkNodeCanBeMovedToTargetNode = mock<CheckNodeCanBeMovedToTargetNode>()
    private val nodeMenuProviderRegistry = mock<NodeMenuProviderRegistry>()
    private val nodeOptionsActionEventSender = mock<NodeOptionsActionEventSender>()
    private val getNodeLocationUseCase = mock<GetNodeLocationUseCase>()
    private val nodeDestinationMapper = mock<NodeDestinationMapper>()
    private val navigationEventQueue = mock<NavigationEventQueue>()
    private val monitorStorageStateEventUseCase = mock<MonitorStorageStateEventUseCase>()
    private val removeRecentlyWatchedItemUseCase = mock<RemoveRecentlyWatchedItemUseCase>()
    private val mapTypedNodeToPublicLinkUseCase = mock<MapTypedNodeToPublicLinkUseCase>()
    private val copyPublicNodeUseCase = mock<CopyPublicNodeUseCase>()
    private val checkPublicNodesNameCollisionUseCase =
        mock<CheckPublicNodesNameCollisionUseCase>()
    private val mockRubbishNode = mock<TypedFileNode> {
        on { id } doReturn NodeId(999L)
    }

    private val mockFileNode = mock<TypedFileNode> {
        on { id } doReturn NodeId(123L)
        on { isTakenDown } doReturn false
    }

    private val mockFolderNode = mock<TypedFolderNode> {
        on { id } doReturn NodeId(456L)
        on { isTakenDown } doReturn false
    }

    private val fakeUserCredentials = UserCredentials(
        email = "test@mega.io",
        session = "session",
        firstName = null,
        lastName = null,
        myHandle = null,
    )

    private val mockNodeSelectionMenuItem = mock<NodeSelectionMenuItem<MenuActionWithIcon>>()
    private val mockNodeSelectionModeMenuItem = mock<NodeSelectionModeMenuItem>()
    private val mockContext = mock<Context>()

    private fun initViewModel(nodeSourceType: NodeSourceType? = null) {
        viewModel = NodeOptionsActionViewModel(
            checkNodesNameCollisionUseCase = checkNodesNameCollisionUseCase,
            checkChatNodesNameCollisionAndCopyUseCase = checkChatNodesNameCollisionAndCopyUseCase,
            moveNodesUseCase = moveNodesUseCase,
            copyNodesUseCase = copyNodesUseCase,
            restoreNodesUseCase = restoreNodesUseCase,
            restoreNodeResultMapper = restoreNodeResultMapper,
            setMoveLatestTargetPathUseCase = setMoveLatestTargetPathUseCase,
            setCopyLatestTargetPathUseCase = setCopyLatestTargetPathUseCase,
            deleteNodeVersionsUseCase = deleteNodeVersionsUseCase,
            moveRequestMessageMapper = moveRequestMessageMapper,
            versionHistoryRemoveMessageMapper = nodeVersionHistoryRemoveMessageMapper,
            snackbarEventQueue = snackbarEventQueue,
            checkBackupNodeTypeUseCase = checkBackupNodeTypeUseCase,
            attachMultipleNodesUseCase = attachMultipleNodesUseCase,
            nodeSendToChatMessageMapper = nodeSendToChatMessageMapper,
            nodeHandlesToJsonMapper = nodeHandlesToJsonMapper,
            getNodeContentUriUseCase = getNodeContentUriUseCase,
            nodeContentUriIntentMapper = nodeContentUriIntentMapper,
            getPathFromNodeContentUseCase = getPathFromNodeContentUseCase,
            getNodePreviewFileUseCase = getNodePreviewFileUseCase,
            getFileTypeInfoByContentUseCase = getFileTypeInfoByContentUseCase,
            applicationScope = applicationScope,
            nodeMenuProviderRegistry = nodeMenuProviderRegistry,
            nodeSelectionModeActionMapper = nodeSelectionModeActionMapper,
            updateNodeSensitiveUseCase = updateNodeSensitiveUseCase,
            get1On1ChatIdUseCase = get1On1ChatIdUseCase,
            monitorAccountDetailUseCase = monitorAccountDetailUseCase,
            getBusinessStatusUseCase = getBusinessStatusUseCase,
            getFileTypeInfoByNameUseCase = getFileTypeInfoByNameUseCase,
            singleNodeActionHandlers = singleNodeActionHandlers,
            multipleNodesActionHandlers = multipleNodesActionHandlers,
            createShareKeyUseCase = createShareKeyUseCase,
            getShareFolderSensitiveWarningUseCase = getShareFolderSensitiveWarningUseCase,
            getRubbishNodeUseCase = getRubbishNodeUseCase,
            isNodeInBackupsUseCase = isNodeInBackupsUseCase,
            getNodeAccessPermission = getNodeAccessPermission,
            checkNodeCanBeMovedToTargetNode = checkNodeCanBeMovedToTargetNode,
            nodeOptionsActionEventSender = nodeOptionsActionEventSender,
            getNodeLocationUseCase = getNodeLocationUseCase,
            nodeDestinationMapper = nodeDestinationMapper,
            navigationEventQueue = navigationEventQueue,
            removeRecentlyWatchedItemUseCase = removeRecentlyWatchedItemUseCase,
            mapTypedNodeToPublicLinkUseCase = mapTypedNodeToPublicLinkUseCase,
            copyPublicNodeUseCase = copyPublicNodeUseCase,
            checkPublicNodesNameCollisionUseCase = checkPublicNodesNameCollisionUseCase,
            monitorUserCredentialsUseCase = monitorUserCredentialsUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            applicationContext = mockContext,
            monitorStorageStateEventUseCase = monitorStorageStateEventUseCase,
            nodeSourcePolicyRegistry = builtInNodeSourcePolicyRegistry(),
            nodeSourceType = nodeSourceType
        )
    }

    @BeforeEach
    fun setUpNodeSelectionModeTests() {
        whenever(nodeMenuProviderRegistry.getSelectionModeOptions(any())).thenReturn(
            setOf(
                mockNodeSelectionMenuItem
            )
        )
        getRubbishNodeUseCase.stub {
            on { invoke() } doReturn mockRubbishNode
        }
        monitorUserCredentialsUseCase.stub {
            on { invoke() } doReturn flowOf(fakeUserCredentials)
        }
        nodeSelectionModeActionMapper.stub {
            on {
                invoke(
                    options = any(),
                    hasNodeAccessPermission = any(),
                    selectedNodes = any(),
                    allNodeCanBeMovedToTarget = any(),
                    noNodeInBackups = any(),
                    nodeSourceType = any()
                )
            } doReturn listOf(mockNodeSelectionModeMenuItem)
        }
        isNodeInBackupsUseCase.stub { on { invoke(any()) } doReturn false }
        getNodeAccessPermission.stub { on { invoke(any()) } doReturn AccessPermission.FULL }
        checkNodeCanBeMovedToTargetNode.stub { on { invoke(any(), any()) } doReturn true }
        getShareFolderSensitiveWarningUseCase.stub {
            on { invoke(any()) } doReturn SensitiveNodeShareWarning.None
        }
        getFeatureFlagValueUseCase.stub {
            on { invoke(ApiFeatures.ContactComposeFeature) } doReturn true
        }
        stubStorageState(StorageState.Green)
    }

    @AfterEach
    fun resetAllMocks() {
        reset(
            checkNodesNameCollisionUseCase,
            checkChatNodesNameCollisionAndCopyUseCase,
            moveNodesUseCase,
            copyNodesUseCase,
            restoreNodesUseCase,
            restoreNodeResultMapper,
            setCopyLatestTargetPathUseCase,
            setMoveLatestTargetPathUseCase,
            deleteNodeVersionsUseCase,
            moveRequestMessageMapper,
            nodeVersionHistoryRemoveMessageMapper,
            snackbarEventQueue,
            checkBackupNodeTypeUseCase,
            attachMultipleNodesUseCase,
            nodeSendToChatMessageMapper,
            nodeHandlesToJsonMapper,
            nodeContentUriIntentMapper,
            getNodeContentUriUseCase,
            getPathFromNodeContentUseCase,
            getNodePreviewFileUseCase,
            getFileTypeInfoByContentUseCase,
            updateNodeSensitiveUseCase,
            monitorAccountDetailUseCase,
            get1On1ChatIdUseCase,
            getBusinessStatusUseCase,
            getFileTypeInfoByNameUseCase,
            createShareKeyUseCase,
            getShareFolderSensitiveWarningUseCase,
            getFeatureFlagValueUseCase,
            mockSingleNodeActionHandler,
            mockMultiNodeActionHandler,
            nodeSelectionModeActionMapper,
            getRubbishNodeUseCase,
            monitorUserCredentialsUseCase,
            isNodeInBackupsUseCase,
            getNodeAccessPermission,
            checkNodeCanBeMovedToTargetNode,
            nodeOptionsActionEventSender,
            mockRubbishNode,
            mockFileNode,
            mockFolderNode,
            mockNodeSelectionMenuItem,
            mockNodeSelectionModeMenuItem,
            getNodeLocationUseCase,
            nodeDestinationMapper,
            navigationEventQueue,
            monitorStorageStateEventUseCase,
            removeRecentlyWatchedItemUseCase,
            copyPublicNodeUseCase,
            checkPublicNodesNameCollisionUseCase,
            mapTypedNodeToPublicLinkUseCase,
        )
    }

    @Test
    fun `test that moveNodesUseCase is called when move node method is invoked`() =
        runTest {
            whenever(moveNodesUseCase(emptyMap())).thenThrow(ForeignNodeException())
            initViewModel()
            whenever(moveRequestMessageMapper(any())).thenReturn("Move successful")
            viewModel.moveNodes(emptyMap())
            verify(moveNodesUseCase).invoke(emptyMap())
            viewModel.uiState.test {
                val uiState = awaitItem()
                assertThat(uiState.showForeignNodeDialog)
                    .isInstanceOf(StateEvent.Triggered::class.java)
            }
        }

    @Test
    fun `test that node name collision results are updated properly in uiState`() = runTest {
        whenever(
            checkNodesNameCollisionUseCase(
                nodes = listOf(element = 1).associate { Pair(1, sampleNode.id.longValue) },
                type = NodeNameCollisionType.MOVE,
            ),
        ).thenReturn(
            NodeNameCollisionsResult(
                noConflictNodes = emptyMap(),
                conflictNodes = emptyMap(),
                type = NodeNameCollisionType.MOVE
            )
        )
        initViewModel()
        viewModel.checkNodesNameCollision(
            nodes = listOf(element = 1),
            targetNode = sampleNode.id.longValue,
            type = NodeNameCollisionType.MOVE
        )
        viewModel.uiState.test {
            val uiStateOne = awaitItem()
            assertThat(uiStateOne.nodeNameCollisionsResult).isInstanceOf(
                StateEventWithContentTriggered::class.java
            )
        }
        viewModel.markHandleNodeNameCollisionResult()
        viewModel.uiState.test {
            val uiStateTwo = awaitItem()
            assertThat(uiStateTwo.nodeNameCollisionsResult).isInstanceOf(
                StateEventWithContentConsumed::class.java
            )
        }
    }

    @Test
    fun `test that checkCopyNameCollision runs a COPY collision check for the supplied source handles`() =
        runTest {
            val targetHandle = 999L
            whenever(
                checkNodesNameCollisionUseCase(
                    nodes = mapOf(sampleNode.id.longValue to targetHandle),
                    type = NodeNameCollisionType.COPY,
                ),
            ).thenReturn(
                NodeNameCollisionsResult(
                    noConflictNodes = emptyMap(),
                    conflictNodes = emptyMap(),
                    type = NodeNameCollisionType.COPY,
                )
            )
            initViewModel()

            viewModel.checkCopyNameCollision(
                nodeIds = listOf(sampleNode.id),
                target = NodeId(targetHandle),
            )

            verify(checkNodesNameCollisionUseCase).invoke(
                nodes = mapOf(sampleNode.id.longValue to targetHandle),
                type = NodeNameCollisionType.COPY,
            )
        }

    @Test
    fun `test that checkMoveNameCollision runs a MOVE collision check for the supplied node ids`() =
        runTest {
            val targetHandle = 999L
            whenever(
                checkNodesNameCollisionUseCase(
                    nodes = mapOf(sampleNode.id.longValue to targetHandle),
                    type = NodeNameCollisionType.MOVE,
                ),
            ).thenReturn(
                NodeNameCollisionsResult(
                    noConflictNodes = emptyMap(),
                    conflictNodes = emptyMap(),
                    type = NodeNameCollisionType.MOVE,
                )
            )
            initViewModel()

            viewModel.checkMoveNameCollision(
                nodeIds = listOf(sampleNode.id),
                target = NodeId(targetHandle),
            )

            verify(checkNodesNameCollisionUseCase).invoke(
                nodes = mapOf(sampleNode.id.longValue to targetHandle),
                type = NodeNameCollisionType.MOVE,
            )
        }

    @Test
    fun `test that checkMoveNameCollision is a no-op for an empty node id list`() =
        runTest {
            initViewModel()

            viewModel.checkMoveNameCollision(nodeIds = emptyList(), target = NodeId(999L))

            verifyNoInteractions(checkNodesNameCollisionUseCase)
        }

    @Test
    fun `test that checkMoveNameCollision navigates to the over disk quota paywall when storage state is PayWall`() =
        runTest {
            stubStorageState(StorageState.PayWall)
            initViewModel()

            viewModel.checkMoveNameCollision(
                nodeIds = listOf(sampleNode.id),
                target = NodeId(999L),
            )

            verifyOverDiskQuotaPaywallShown()
            verifyNoInteractions(checkNodesNameCollisionUseCase, moveNodesUseCase)
        }

    @Test
    fun `test that checkCopyNameCollision navigates to the over disk quota paywall when storage state is PayWall`() =
        runTest {
            stubStorageState(StorageState.PayWall)
            initViewModel()

            viewModel.checkCopyNameCollision(
                nodeIds = listOf(sampleNode.id),
                target = NodeId(999L),
            )

            verifyOverDiskQuotaPaywallShown()
            verifyNoInteractions(checkNodesNameCollisionUseCase, copyNodesUseCase)
        }

    private fun stubStorageState(storageState: StorageState) {
        whenever(monitorStorageStateEventUseCase()).thenReturn(
            MutableStateFlow(StorageStateEvent(handle = 1L, storageState = storageState))
        )
    }

    private suspend fun verifyOverDiskQuotaPaywallShown() {
        verify(navigationEventQueue).emit(
            navKey = eq(OverDiskQuotaPaywallWarningNavKey),
            priority = any(),
            navOptions = anyOrNull(),
        )
    }

    private fun stubChatFile(
        nodeHandle: Long = 321L,
        chatId: Long = 100L,
        messageId: Long = 200L,
    ) = mock<ChatDefaultFile> {
        on { id } doReturn NodeId(nodeHandle)
        on { this.chatId } doReturn chatId
        on { this.messageId } doReturn messageId
    }

    @Test
    fun `test that checkImportNameCollision copies through the chat use case when the selected node is a chat file`() =
        runTest {
            val targetHandle = 999L
            val chatFile = stubChatFile()
            whenever(
                checkChatNodesNameCollisionAndCopyUseCase(
                    chatId = 100L,
                    messageIds = listOf(200L),
                    newNodeParent = NodeId(targetHandle),
                )
            ).thenReturn(
                NodeNameCollisionWithActionResult(
                    collisionResult = NodeNameCollisionsResult(
                        noConflictNodes = mapOf(321L to targetHandle),
                        conflictNodes = emptyMap(),
                        type = NodeNameCollisionType.COPY,
                    ),
                    moveRequestResult = null,
                )
            )
            initViewModel()
            viewModel.updateSelectedNodes(listOf(chatFile))

            viewModel.checkImportNameCollision(listOf(chatFile.id), NodeId(targetHandle))

            verify(checkChatNodesNameCollisionAndCopyUseCase).invoke(
                chatId = 100L,
                messageIds = listOf(200L),
                newNodeParent = NodeId(targetHandle),
            )
            verifyNoInteractions(checkNodesNameCollisionUseCase)
        }

    @Test
    fun `test that checkNodesNameCollision copies through the chat use case when type is COPY and the selected node is the chat file`() =
        runTest {
            val targetHandle = 999L
            val chatFile = stubChatFile()
            whenever(
                checkChatNodesNameCollisionAndCopyUseCase(
                    chatId = 100L,
                    messageIds = listOf(200L),
                    newNodeParent = NodeId(targetHandle),
                )
            ).thenReturn(
                NodeNameCollisionWithActionResult(
                    collisionResult = NodeNameCollisionsResult(
                        noConflictNodes = mapOf(321L to targetHandle),
                        conflictNodes = emptyMap(),
                        type = NodeNameCollisionType.COPY,
                    ),
                    moveRequestResult = null,
                )
            )
            initViewModel()
            viewModel.updateSelectedNodes(listOf(chatFile))

            viewModel.checkNodesNameCollision(
                nodes = listOf(321L),
                targetNode = targetHandle,
                type = NodeNameCollisionType.COPY,
            )

            verify(checkChatNodesNameCollisionAndCopyUseCase).invoke(
                chatId = 100L,
                messageIds = listOf(200L),
                newNodeParent = NodeId(targetHandle),
            )
            verifyNoInteractions(checkNodesNameCollisionUseCase)
        }

    @Test
    fun `test that checkNodesNameCollision uses the generic use case when type is MOVE even if the selected node is a chat file`() =
        runTest {
            val targetHandle = 999L
            val chatFile = stubChatFile()
            whenever(
                checkNodesNameCollisionUseCase(
                    nodes = mapOf(321L to targetHandle),
                    type = NodeNameCollisionType.MOVE,
                )
            ).thenReturn(
                NodeNameCollisionsResult(
                    noConflictNodes = emptyMap(),
                    conflictNodes = emptyMap(),
                    type = NodeNameCollisionType.MOVE,
                )
            )
            initViewModel()
            viewModel.updateSelectedNodes(listOf(chatFile))

            viewModel.checkNodesNameCollision(
                nodes = listOf(321L),
                targetNode = targetHandle,
                type = NodeNameCollisionType.MOVE,
            )

            verifyNoInteractions(checkChatNodesNameCollisionAndCopyUseCase)
            verify(checkNodesNameCollisionUseCase).invoke(
                nodes = mapOf(321L to targetHandle),
                type = NodeNameCollisionType.MOVE,
            )
        }

    @Test
    fun `test that chat copy forwards only conflicts to nodeNameCollisionsResult when there are collisions`() =
        runTest {
            val targetHandle = 999L
            val chatFile = stubChatFile()
            val chatCollision = mock<NodeNameCollision.Chat>()
            whenever(
                checkChatNodesNameCollisionAndCopyUseCase(
                    chatId = 100L,
                    messageIds = listOf(200L),
                    newNodeParent = NodeId(targetHandle),
                )
            ).thenReturn(
                NodeNameCollisionWithActionResult(
                    collisionResult = NodeNameCollisionsResult(
                        noConflictNodes = mapOf(555L to targetHandle),
                        conflictNodes = mapOf(321L to chatCollision),
                        type = NodeNameCollisionType.COPY,
                    ),
                    moveRequestResult = null,
                )
            )
            initViewModel()
            viewModel.updateSelectedNodes(listOf(chatFile))

            viewModel.checkImportNameCollision(listOf(chatFile.id), NodeId(targetHandle))

            viewModel.uiState.test {
                val state = awaitItem()
                val content =
                    (state.nodeNameCollisionsResult as StateEventWithContentTriggered).content
                assertThat(content.conflictNodes).containsExactly(321L, chatCollision)
                assertThat(content.noConflictNodes).isEmpty()
            }
        }

    @Test
    fun `test that chat copy shows the copy result message when the use case copies the node`() =
        runTest {
            val targetHandle = 999L
            val chatFile = stubChatFile()
            val copyRequestResult = MoveRequestResult.GeneralMovement(1, 0)
            whenever(moveRequestMessageMapper(copyRequestResult)).thenReturn("copied")
            whenever(
                checkChatNodesNameCollisionAndCopyUseCase(
                    chatId = 100L,
                    messageIds = listOf(200L),
                    newNodeParent = NodeId(targetHandle),
                )
            ).thenReturn(
                NodeNameCollisionWithActionResult(
                    collisionResult = NodeNameCollisionsResult(
                        noConflictNodes = mapOf(321L to targetHandle),
                        conflictNodes = emptyMap(),
                        type = NodeNameCollisionType.COPY,
                    ),
                    moveRequestResult = copyRequestResult,
                )
            )
            initViewModel()
            viewModel.updateSelectedNodes(listOf(chatFile))

            viewModel.checkImportNameCollision(listOf(chatFile.id), NodeId(targetHandle))

            viewModel.uiState.test {
                val state = awaitItem()
                assertThat(state.infoToShowEvent)
                    .isInstanceOf(StateEventWithContentTriggered::class.java)
                assertThat(state.nodeNameCollisionsResult)
                    .isInstanceOf(StateEventWithContentConsumed::class.java)
            }
            verify(setCopyLatestTargetPathUseCase).invoke(targetHandle)
        }

    @Test
    fun `test that checkPublicCopyCollision surfaces a no-conflict result through publicCopyCollisionsResult`() =
        runTest {
            val publicNode = mock<PublicLinkFile> {
                on { id } doReturn NodeId(789L)
            }
            val targetHandle = sampleNode.id.longValue
            whenever(
                checkPublicNodesNameCollisionUseCase(
                    listOf(publicNode),
                    targetHandle,
                    NodeNameCollisionType.COPY,
                )
            ).thenReturn(
                PublicNodeNameCollisionResult(
                    noConflictNodes = listOf(publicNode),
                    conflictNodes = emptyList(),
                    type = NodeNameCollisionType.COPY,
                )
            )
            initViewModel()
            viewModel.updateSelectedNodes(listOf(publicNode))

            viewModel.checkPublicCopyCollision(targetHandle)

            verify(checkPublicNodesNameCollisionUseCase).invoke(
                listOf(publicNode),
                targetHandle,
                NodeNameCollisionType.COPY,
            )
            // checkPublicCopyCollision never copies directly; it always emits the
            // event and the host's handlePublicCopyCollisionResult dispatches.
            verify(copyPublicNodeUseCase, never()).invoke(any(), any(), anyOrNull())
            verify(checkNodesNameCollisionUseCase, never()).invoke(any(), any())
            viewModel.uiState.test {
                val state = awaitItem()
                assertThat(state.publicCopyCollisionsResult)
                    .isInstanceOf(StateEventWithContentTriggered::class.java)
            }
        }

    @Test
    fun `test that checkPublicCopyCollision surfaces conflicts via publicCopyCollisionsResult`() =
        runTest {
            val publicNode = mock<PublicLinkFile> {
                on { id } doReturn NodeId(789L)
            }
            val targetHandle = sampleNode.id.longValue
            val collision = NodeNameCollision.Default(
                collisionHandle = 1L,
                nodeHandle = 789L,
                name = "name",
                size = 0L,
                childFolderCount = 0,
                childFileCount = 0,
                lastModified = 0L,
                parentHandle = 0L,
                isFile = true,
            )
            whenever(
                checkPublicNodesNameCollisionUseCase(
                    listOf(publicNode),
                    targetHandle,
                    NodeNameCollisionType.COPY,
                )
            ).thenReturn(
                PublicNodeNameCollisionResult(
                    noConflictNodes = emptyList(),
                    conflictNodes = listOf(collision),
                    type = NodeNameCollisionType.COPY,
                )
            )
            initViewModel()
            viewModel.updateSelectedNodes(listOf(publicNode))

            viewModel.checkPublicCopyCollision(targetHandle)

            verify(checkPublicNodesNameCollisionUseCase).invoke(
                listOf(publicNode),
                targetHandle,
                NodeNameCollisionType.COPY,
            )
            verify(copyPublicNodeUseCase, never()).invoke(any(), any(), anyOrNull())
            viewModel.uiState.test {
                val state = awaitItem()
                assertThat(state.publicCopyCollisionsResult)
                    .isInstanceOf(StateEventWithContentTriggered::class.java)
                assertThat(state.nodeNameCollisionsResult)
                    .isNotInstanceOf(StateEventWithContentTriggered::class.java)
            }
        }

    @Test
    fun `test that copyPublicLinkFiles copies the single selected PublicLinkFile via copyPublicNodeUseCase`() =
        runTest {
            val publicNode = mock<PublicLinkFile> { on { id } doReturn NodeId(101L) }
            val targetHandle = sampleNode.id.longValue
            whenever(copyPublicNodeUseCase(publicNode, NodeId(targetHandle), null))
                .thenReturn(NodeId(9001L))
            whenever(moveRequestMessageMapper(any())).thenReturn("Item copied")
            initViewModel()
            viewModel.updateSelectedNodes(listOf(publicNode))

            viewModel.copyPublicLinkFile(targetHandle)

            verify(copyPublicNodeUseCase).invoke(publicNode, NodeId(targetHandle), null)
            verify(copyNodesUseCase, never()).invoke(any())
            verify(setCopyLatestTargetPathUseCase).invoke(targetHandle)
        }

    /**
     * Selects a single [PublicLinkFile] whose copy fails with [error], and returns the
     * destination handle to pass to [NodeOptionsActionViewModel.copyPublicLinkFile].
     */
    private suspend fun stubFailingPublicLinkCopy(error: Throwable): Long {
        val publicNode = mock<PublicLinkFile> { on { id } doReturn NodeId(101L) }
        val targetHandle = sampleNode.id.longValue
        // MegaException extends Throwable, not RuntimeException, so Mockito rejects thenThrow.
        whenever(copyPublicNodeUseCase(publicNode, NodeId(targetHandle), null))
            .thenAnswer { throw error }
        initViewModel()
        viewModel.updateSelectedNodes(listOf(publicNode))
        return targetHandle
    }

    @Test
    fun `test that copyPublicLinkFile shows the quota dialog when the copy fails with over quota`() =
        runTest {
            val targetHandle = stubFailingPublicLinkCopy(QuotaExceededMegaException(errorCode = -17))

            viewModel.copyPublicLinkFile(targetHandle)

            viewModel.uiState.test {
                val state = awaitItem()
                assertThat(state.showQuotaDialog)
                    .isInstanceOf(StateEventWithContentTriggered::class.java)
                assertThat((state.showQuotaDialog as StateEventWithContentTriggered).content)
                    .isTrue()
            }
        }

    @Test
    fun `test that copyPublicLinkFile does not show a snackbar when the copy fails with over quota`() =
        runTest {
            val targetHandle = stubFailingPublicLinkCopy(QuotaExceededMegaException(errorCode = -17))

            viewModel.copyPublicLinkFile(targetHandle)

            viewModel.uiState.test {
                val state = awaitItem()
                assertThat(state.infoToShowEvent)
                    .isNotInstanceOf(StateEventWithContentTriggered::class.java)
            }
        }

    @Test
    fun `test that copyPublicLinkFile shows a failure message when the copy fails with an unhandled error`() =
        runTest {
            val targetHandle = stubFailingPublicLinkCopy(RuntimeException("network down"))
            whenever(moveRequestMessageMapper(any())).thenReturn("1 item failed to copy")

            viewModel.copyPublicLinkFile(targetHandle)

            verify(moveRequestMessageMapper).invoke(
                argThat { count == 1 && errorCount == 1 }
            )
            viewModel.uiState.test {
                val state = awaitItem()
                assertThat(state.showQuotaDialog)
                    .isNotInstanceOf(StateEventWithContentTriggered::class.java)
                assertThat(state.infoToShowEvent)
                    .isInstanceOf(StateEventWithContentTriggered::class.java)
            }
        }

    @Test
    fun `test that copyPublicLinkFiles is a no-op for a multi-node selection`() = runTest {
        // Public-link copy is single-node only by design. A multi-node selection
        // (even all-PublicLinkFile) must no-op so the click-handler-level
        // invariant has a defensive backstop here in the VM.
        val first = mock<PublicLinkFile> { on { id } doReturn NodeId(101L) }
        val second = mock<PublicLinkFile> { on { id } doReturn NodeId(202L) }
        val targetHandle = sampleNode.id.longValue
        initViewModel()
        viewModel.updateSelectedNodes(listOf(first, second))

        viewModel.copyPublicLinkFile(targetHandle)

        verify(copyPublicNodeUseCase, never()).invoke(any(), any(), anyOrNull())
        verify(copyNodesUseCase, never()).invoke(any())
    }

    @Test
    fun `test that markHandlePublicCopyCollisionResult clears the public collision event`() =
        runTest {
            val publicNode = mock<PublicLinkFile> { on { id } doReturn NodeId(789L) }
            val targetHandle = sampleNode.id.longValue
            val collision = NodeNameCollision.Default(
                collisionHandle = 1L,
                nodeHandle = 789L,
                name = "name",
                size = 0L,
                childFolderCount = 0,
                childFileCount = 0,
                lastModified = 0L,
                parentHandle = 0L,
                isFile = true,
            )
            whenever(
                checkPublicNodesNameCollisionUseCase(
                    listOf(publicNode),
                    targetHandle,
                    NodeNameCollisionType.COPY,
                )
            ).thenReturn(
                PublicNodeNameCollisionResult(
                    noConflictNodes = emptyList(),
                    conflictNodes = listOf(collision),
                    type = NodeNameCollisionType.COPY,
                )
            )
            initViewModel()
            viewModel.updateSelectedNodes(listOf(publicNode))
            viewModel.checkPublicCopyCollision(targetHandle)

            viewModel.markHandlePublicCopyCollisionResult()

            viewModel.uiState.test {
                val state = awaitItem()
                assertThat(state.publicCopyCollisionsResult)
                    .isInstanceOf(StateEventWithContentConsumed::class.java)
            }
        }

    @Test
    fun `test that checkNodesNameCollision still uses the regular handle-based flow when selection contains PublicLinkFile`() =
        runTest {
            val publicNode = mock<PublicLinkFile> { on { id } doReturn NodeId(789L) }
            val targetHandle = sampleNode.id.longValue
            whenever(
                checkNodesNameCollisionUseCase(
                    mapOf(789L to targetHandle),
                    NodeNameCollisionType.COPY,
                )
            ).thenReturn(
                NodeNameCollisionsResult(
                    noConflictNodes = emptyMap(),
                    conflictNodes = emptyMap(),
                    type = NodeNameCollisionType.COPY,
                )
            )
            initViewModel()
            viewModel.updateSelectedNodes(listOf(publicNode))

            // Regular checkNodesNameCollision is NOT supposed to be invoked for public-link
            // selections — but if someone routes a public-link selection through it anyway,
            // the method must remain unbranched and call the handle-based use case.
            viewModel.checkNodesNameCollision(
                nodes = listOf(789L),
                targetNode = targetHandle,
                type = NodeNameCollisionType.COPY,
            )

            verify(checkNodesNameCollisionUseCase).invoke(
                mapOf(789L to targetHandle),
                NodeNameCollisionType.COPY,
            )
            verify(checkPublicNodesNameCollisionUseCase, never()).invoke(any(), any(), any())
            verify(copyPublicNodeUseCase, never()).invoke(any(), any(), anyOrNull())
        }

    @Test
    fun `test that checkImportNameCollision uses the public copy flow for a single PublicLinkFile selection`() =
        runTest {
            val publicNode = mock<PublicLinkFile> { on { id } doReturn NodeId(789L) }
            val targetHandle = sampleNode.id.longValue
            whenever(
                checkPublicNodesNameCollisionUseCase(
                    listOf(publicNode),
                    targetHandle,
                    NodeNameCollisionType.COPY,
                )
            ).thenReturn(
                PublicNodeNameCollisionResult(
                    noConflictNodes = listOf(publicNode),
                    conflictNodes = emptyList(),
                    type = NodeNameCollisionType.COPY,
                )
            )
            initViewModel()
            viewModel.updateSelectedNodes(listOf(publicNode))

            viewModel.checkImportNameCollision(listOf(publicNode.id), NodeId(targetHandle))

            verify(checkPublicNodesNameCollisionUseCase).invoke(
                listOf(publicNode),
                targetHandle,
                NodeNameCollisionType.COPY,
            )
            verify(checkNodesNameCollisionUseCase, never()).invoke(any(), any())
        }

    @Test
    fun `test that checkImportNameCollision uses the regular copy flow for a non-public selection`() =
        runTest {
            val targetHandle = 999L
            whenever(
                checkNodesNameCollisionUseCase(
                    nodes = mapOf(sampleNode.id.longValue to targetHandle),
                    type = NodeNameCollisionType.COPY,
                )
            ).thenReturn(
                NodeNameCollisionsResult(
                    noConflictNodes = emptyMap(),
                    conflictNodes = emptyMap(),
                    type = NodeNameCollisionType.COPY,
                )
            )
            initViewModel()
            viewModel.updateSelectedNodes(listOf(sampleNode))

            viewModel.checkImportNameCollision(listOf(sampleNode.id), NodeId(targetHandle))

            verify(checkNodesNameCollisionUseCase).invoke(
                nodes = mapOf(sampleNode.id.longValue to targetHandle),
                type = NodeNameCollisionType.COPY,
            )
            verify(checkPublicNodesNameCollisionUseCase, never()).invoke(any(), any(), any())
        }

    @Test
    fun `test that checkImportNameCollision copies the requested nodes when the selection no longer holds them`() =
        runTest {
            val targetHandle = 999L
            whenever(
                checkNodesNameCollisionUseCase(
                    nodes = mapOf(sampleNode.id.longValue to targetHandle),
                    type = NodeNameCollisionType.COPY,
                )
            ).thenReturn(
                NodeNameCollisionsResult(
                    noConflictNodes = emptyMap(),
                    conflictNodes = emptyMap(),
                    type = NodeNameCollisionType.COPY,
                )
            )
            initViewModel()
            viewModel.updateSelectedNodes(emptyList())

            viewModel.checkImportNameCollision(listOf(sampleNode.id), NodeId(targetHandle))

            verify(checkNodesNameCollisionUseCase).invoke(
                nodes = mapOf(sampleNode.id.longValue to targetHandle),
                type = NodeNameCollisionType.COPY,
            )
        }

    @Test
    fun `test that checkImportNameCollision does nothing when no node ids are given`() =
        runTest {
            initViewModel()
            viewModel.updateSelectedNodes(listOf(sampleNode))

            viewModel.checkImportNameCollision(emptyList(), NodeId(999L))

            verify(checkNodesNameCollisionUseCase, never()).invoke(any(), any())
            verify(checkPublicNodesNameCollisionUseCase, never()).invoke(any(), any(), any())
        }

    @Test
    fun `test that checkImportNameCollision uses the regular copy flow for a multi-node selection`() =
        runTest {
            val first = mock<PublicLinkFile> { on { id } doReturn NodeId(101L) }
            val second = mock<PublicLinkFile> { on { id } doReturn NodeId(202L) }
            val targetHandle = 999L
            whenever(
                checkNodesNameCollisionUseCase(
                    nodes = mapOf(101L to targetHandle, 202L to targetHandle),
                    type = NodeNameCollisionType.COPY,
                )
            ).thenReturn(
                NodeNameCollisionsResult(
                    noConflictNodes = emptyMap(),
                    conflictNodes = emptyMap(),
                    type = NodeNameCollisionType.COPY,
                )
            )
            initViewModel()
            viewModel.updateSelectedNodes(listOf(first, second))

            viewModel.checkImportNameCollision(listOf(first.id, second.id), NodeId(targetHandle))

            verify(checkNodesNameCollisionUseCase).invoke(
                nodes = mapOf(101L to targetHandle, 202L to targetHandle),
                type = NodeNameCollisionType.COPY,
            )
            verify(checkPublicNodesNameCollisionUseCase, never()).invoke(any(), any(), any())
        }

    @Test
    fun `test that setMoveTargetPath is called when move node is success`() = runTest {
        whenever(moveNodesUseCase(mapOf(sampleNode.id.longValue to sampleNode.id.longValue)))
            .thenReturn(MoveRequestResult.GeneralMovement(0, 0))
        initViewModel()
        whenever(moveRequestMessageMapper(any())).thenReturn("Move successful")
        viewModel.moveNodes(mapOf(sampleNode.id.longValue to sampleNode.id.longValue))
        verify(setMoveLatestTargetPathUseCase).invoke(sampleNode.id.longValue)
    }

    @Test
    fun `test that deleteNodeVersionsUseCase is triggered when delete node history is called`() =
        runTest {
            whenever(deleteNodeVersionsUseCase(sampleNode.id)).thenReturn(Unit)
            whenever(nodeVersionHistoryRemoveMessageMapper(anyOrNull())).thenReturn("")
            initViewModel()
            viewModel.deleteVersionHistory(sampleNode.id.longValue)
            verify(deleteNodeVersionsUseCase).invoke(sampleNode.id)
            verify(nodeVersionHistoryRemoveMessageMapper).invoke(anyOrNull())
            //verify(snackBarHandler).postSnackbarMessage("")
        }

    @Test
    fun `test that copyNodesUseCase is called when copy node method is invoked`() =
        runTest {
            whenever(copyNodesUseCase(emptyMap())).thenThrow(ForeignNodeException())
            initViewModel()
            whenever(moveRequestMessageMapper(any())).thenReturn("Move successful")
            viewModel.copyNodes(emptyMap())
            verify(copyNodesUseCase).invoke(emptyMap())
            viewModel.uiState.test {
                val uiState = awaitItem()
                assertThat(uiState.showForeignNodeDialog)
                    .isInstanceOf(StateEvent.Triggered::class.java)
            }
        }

    @Test
    fun `test that setCopyTargetPath is called when copy node is success`() = runTest {
        whenever(copyNodesUseCase(mapOf(sampleNode.id.longValue to sampleNode.id.longValue)))
            .thenReturn(MoveRequestResult.GeneralMovement(0, 0))
        initViewModel()
        whenever(moveRequestMessageMapper(any())).thenReturn("Move successful")
        viewModel.copyNodes(mapOf(sampleNode.id.longValue to sampleNode.id.longValue))
        verify(setCopyLatestTargetPathUseCase).invoke(sampleNode.id.longValue)
    }

    @Test
    fun `test that contactSelectedForShareFolder is called when contact list is selected`() =
        runTest {
            initViewModel()
            viewModel.contactSelectedForShareFolder(
                listOf("sample@mega.co.nz", "test@mega.co.nz"),
                listOf(1234L, 346L)
            )
            viewModel.uiState.test {
                val uiState = awaitItem()
                assertThat(uiState.contactsData)
                    .isInstanceOf(StateEventWithContentTriggered::class.java)
            }
        }

    @Test
    fun `test that contactSelectedForShareFolder pairs selected emails with the retained share handles`() =
        runTest {
            val mockFolderNode = mock<TypedFolderNode>().stub {
                on { id } doReturn NodeId(456L)
            }
            whenever(createShareKeyUseCase(mockFolderNode)).thenReturn(Unit)
            whenever(checkBackupNodeTypeUseCase(mockFolderNode))
                .thenReturn(BackupNodeType.NonBackupNode)
            initViewModel()

            viewModel.verifyShareFolderAction(mockFolderNode)
            viewModel.contactSelectedForShareFolder(listOf("sample@mega.co.nz"))

            verify(nodeHandlesToJsonMapper).invoke(listOf(456L))
            viewModel.uiState.test {
                assertThat(awaitItem().contactsData)
                    .isInstanceOf(StateEventWithContentTriggered::class.java)
            }
        }

    @Test
    fun `test that contactSelectedForShareFolder marks the share as from backups when the folder is a backup node`() =
        runTest {
            val mockFolderNode = mock<TypedFolderNode>().stub {
                on { id } doReturn NodeId(456L)
            }
            whenever(createShareKeyUseCase(mockFolderNode)).thenReturn(Unit)
            whenever(checkBackupNodeTypeUseCase(mockFolderNode))
                .thenReturn(BackupNodeType.RootNode)
            initViewModel()

            viewModel.verifyShareFolderAction(mockFolderNode)
            viewModel.triggerShareFolderFromDialogResult(listOf(456L))
            viewModel.contactSelectedForShareFolder(listOf("sample@mega.co.nz"))

            viewModel.uiState.test {
                val contactsData = awaitItem().contactsData
                assertThat(contactsData)
                    .isInstanceOf(StateEventWithContentTriggered::class.java)
                val content =
                    (contactsData as StateEventWithContentTriggered<Triple<List<String>, Boolean, String>>).content
                assertThat(content.second).isTrue()
            }
        }

    @Test
    fun `test that contactSelectedForShareFolder does not trigger contactsData when share handles are empty`() =
        runTest {
            initViewModel()
            viewModel.contactSelectedForShareFolder(listOf("sample@mega.co.nz"), emptyList())
            viewModel.uiState.test {
                assertThat(awaitItem().contactsData)
                    .isNotInstanceOf(StateEventWithContentTriggered::class.java)
            }
        }

    @Test
    fun `test that chatRequestMessageMapper is called when chatIds is selected`() =
        runTest {
            initViewModel()
            val chatIds = longArrayOf(1234L)
            val nodeIds = longArrayOf(sampleNode.id.longValue)
            val request = ChatRequestResult.ChatRequestAttachNode(
                count = 1,
                errorCount = 0
            )

            whenever(
                attachMultipleNodesUseCase(
                    listOf(sampleNode.id),
                    listOf(1234L)
                )
            ).thenReturn(request)
            whenever(nodeSendToChatMessageMapper(request)).thenReturn("Some value")

            viewModel.attachNodeToChats(
                nodeHandles = nodeIds,
                chatIds = chatIds,
                userHandles = longArrayOf()
            )

            verify(attachMultipleNodesUseCase).invoke(
                listOf(sampleNode.id),
                listOf(1234L)
            )
            verify(nodeSendToChatMessageMapper).invoke(request)
            //verify(snackBarHandler).postSnackbarMessage("Some value")
        }

    @ParameterizedTest(name = "File type is {0}")
    @MethodSource("provideNodeType")
    fun `test that invoke is called when node is provided with different file types`(
        node: TypedFileNode,
        expected: FileNodeContent,
    ) =
        runTest {
            val content = NodeContentUri.LocalContentUri(File("path"))
            whenever(getNodeContentUriUseCase(node)).thenReturn(
                content
            )
            whenever(getNodePreviewFileUseCase(any())).thenReturn(File("path"))

            initViewModel()
            val actual = viewModel.handleFileNodeClicked(node)
            when (node.type) {
                is ImageFileTypeInfo -> {
                    verifyNoMoreInteractions(getNodeContentUriUseCase)
                }

                is TextFileTypeInfo -> {
                    verifyNoMoreInteractions(getNodeContentUriUseCase)
                }

                is UrlFileTypeInfo -> {
                    verify(getNodeContentUriUseCase).invoke(node)
                    verify(getPathFromNodeContentUseCase).invoke(content)
                }

                is VideoFileTypeInfo,
                is PdfFileTypeInfo,
                is AudioFileTypeInfo,
                    -> {
                    verify(getNodeContentUriUseCase).invoke(node)
                }

                else -> {
                    verify(getNodePreviewFileUseCase).invoke(node)
                }
            }
            assertThat(actual).isInstanceOf(expected::class.java)
        }

    @Test
    fun `test that isOnboarding should return true when isPaid is true`() = runTest {
        val accountType = mock<AccountType> {
            on { isPaid } doReturn true
        }
        val accountLevelDetail = mock<AccountLevelDetail> {
            on { this.accountType } doReturn accountType
        }
        val accountDetail = mock<AccountDetail> {
            on { levelDetail } doReturn accountLevelDetail
        }
        whenever(monitorAccountDetailUseCase()) doReturn flowOf(accountDetail)
        initViewModel()
        val result = viewModel.isOnboarding()
        assertThat(result).isTrue()
    }

    @Test
    fun `test that isOnboarding should return false when accountType isPaid is false`() = runTest {
        val accountType = mock<AccountType> {
            on { isPaid } doReturn false
        }
        val accountLevelDetail = mock<AccountLevelDetail> {
            on { this.accountType } doReturn accountType
        }
        val accountDetail = mock<AccountDetail> {
            on { levelDetail } doReturn accountLevelDetail
        }
        whenever(monitorAccountDetailUseCase()) doReturn flowOf(accountDetail)
        initViewModel()
        val result = viewModel.isOnboarding()
        assertThat(result).isFalse()
    }

    @Test
    fun `test that isOnboarding should return false when accountType is null`() = runTest {
        val accountLevelDetail = mock<AccountLevelDetail> {
            on { accountType } doReturn null
        }
        val accountDetail = mock<AccountDetail> {
            on { levelDetail } doReturn accountLevelDetail
        }
        whenever(monitorAccountDetailUseCase()) doReturn flowOf(accountDetail)
        initViewModel()
        val result = viewModel.isOnboarding()
        assertThat(result).isFalse()
    }

    @Test
    fun `test that isOnboarding should return false when levelDetail is null`() = runTest {
        val accountDetail = mock<AccountDetail> {
            on { levelDetail } doReturn null
        }
        whenever(monitorAccountDetailUseCase()) doReturn flowOf(accountDetail)
        initViewModel()
        val result = viewModel.isOnboarding()
        assertThat(result).isFalse()
    }

    @Test
    fun `test getTypeInfo returns the type from the mapper`() = runTest {
        initViewModel()
        val file = File("/folder/foo.txt")
        val expected = mock<RawFileTypeInfo>()
        whenever(getFileTypeInfoByNameUseCase(file.name)) doReturn expected
        val actual = viewModel.getTypeInfo(file)
        assertThat(actual).isEqualTo(expected)
    }

    @Test
    fun `test handleSingleNodeAction executes block when handler is found`() = runTest {
        initViewModel()
        val mockAction = mock<VersionsMenuAction>()
        var blockExecuted = false
        var capturedHandler: SingleNodeAction? = null

        whenever(mockSingleNodeActionHandler.canHandle(mockAction)).thenReturn(true)

        viewModel.handleSingleNodeAction(mockAction) { handler ->
            blockExecuted = true
            capturedHandler = handler
        }

        assertThat(blockExecuted).isTrue()
        assertThat(capturedHandler).isEqualTo(mockSingleNodeActionHandler)
    }

    @Test
    fun `test handleSingleNodeAction throws exception when no handler found`() = runTest {
        val mockAction = mock<VersionsMenuAction>()

        whenever(mockSingleNodeActionHandler.canHandle(mockAction)).thenReturn(false)

        initViewModel()

        assertThrows<IllegalArgumentException> {
            viewModel.handleSingleNodeAction(mockAction) { }
        }
    }

    @Test
    fun `test handleMultipleNodesAction executes block when handler is found`() = runTest {
        val mockAction = mock<MoveMenuAction>()
        var blockExecuted = false
        var capturedHandler: MultiNodeAction? = null

        // Mock the handler to return true for canHandle
        whenever(mockMultiNodeActionHandler.canHandle(mockAction)).thenReturn(true)

        initViewModel()

        viewModel.handleMultipleNodesAction(mockAction) { handler ->
            blockExecuted = true
            capturedHandler = handler
        }

        assertThat(blockExecuted).isTrue()
        assertThat(capturedHandler).isEqualTo(mockMultiNodeActionHandler)
    }

    @Test
    fun `test handleMultipleNodesAction throws exception when no handler found`() = runTest {
        initViewModel()
        val mockAction = mock<MoveMenuAction>()

        whenever(mockMultiNodeActionHandler.canHandle(mockAction)).thenReturn(false)

        assertThrows<IllegalArgumentException> {
            viewModel.handleMultipleNodesAction(mockAction) { }
        }
    }

    @Test
    fun `test that handleSingleNodeAction does not send an event when a handler is found`() =
        runTest {
            initViewModel(NodeSourceType.CLOUD_DRIVE)
            val mockAction = mock<CopyMenuAction>()
            whenever(mockSingleNodeActionHandler.canHandle(mockAction)).thenReturn(true)

            viewModel.handleSingleNodeAction(mockAction) { }

            verifyNoInteractions(nodeOptionsActionEventSender)
        }

    @Test
    fun `test that handleMultipleNodesAction sends the event with SelectionToolbar when a handler is found`() =
        runTest {
            initViewModel(NodeSourceType.CLOUD_DRIVE)
            val mockAction = mock<CopyMenuAction>()
            whenever(mockMultiNodeActionHandler.canHandle(mockAction)).thenReturn(true)

            viewModel.handleMultipleNodesAction(mockAction) { }

            verify(nodeOptionsActionEventSender).invoke(
                mockAction,
                NodeSourceType.CLOUD_DRIVE,
                NodeMenuActionSource.SelectionToolbar
            )
        }

    @Test
    fun `test that trackBottomSheetAction sends the event with BottomSheet when it is called`() =
        runTest {
            initViewModel(NodeSourceType.CLOUD_DRIVE)
            val mockAction = mock<CopyMenuAction>()

            viewModel.trackBottomSheetAction(mockAction)

            verify(nodeOptionsActionEventSender).invoke(
                mockAction,
                NodeSourceType.CLOUD_DRIVE,
                NodeMenuActionSource.BottomSheet
            )
        }

    @Test
    fun `test handleSingleNodeAction with multiple handlers finds correct handler`() = runTest {
        // Create additional mock handlers
        val mockHandler1 = mock<SingleNodeAction>()
        val mockHandler2 = mock<SingleNodeAction>()
        val mockHandler3 = mock<SingleNodeAction>()

        val multipleHandlers = setOf(mockHandler1, mockHandler2, mockHandler3)
        val viewModelWithMultipleHandlers = NodeOptionsActionViewModel(
            checkNodesNameCollisionUseCase = checkNodesNameCollisionUseCase,
            checkChatNodesNameCollisionAndCopyUseCase = checkChatNodesNameCollisionAndCopyUseCase,
            moveNodesUseCase = moveNodesUseCase,
            copyNodesUseCase = copyNodesUseCase,
            restoreNodesUseCase = restoreNodesUseCase,
            restoreNodeResultMapper = restoreNodeResultMapper,
            setMoveLatestTargetPathUseCase = setMoveLatestTargetPathUseCase,
            setCopyLatestTargetPathUseCase = setCopyLatestTargetPathUseCase,
            deleteNodeVersionsUseCase = deleteNodeVersionsUseCase,
            moveRequestMessageMapper = moveRequestMessageMapper,
            versionHistoryRemoveMessageMapper = nodeVersionHistoryRemoveMessageMapper,
            checkBackupNodeTypeUseCase = checkBackupNodeTypeUseCase,
            attachMultipleNodesUseCase = attachMultipleNodesUseCase,
            nodeSendToChatMessageMapper = nodeSendToChatMessageMapper,
            nodeHandlesToJsonMapper = nodeHandlesToJsonMapper,
            getNodeContentUriUseCase = getNodeContentUriUseCase,
            nodeContentUriIntentMapper = nodeContentUriIntentMapper,
            getPathFromNodeContentUseCase = getPathFromNodeContentUseCase,
            getNodePreviewFileUseCase = getNodePreviewFileUseCase,
            getFileTypeInfoByContentUseCase = getFileTypeInfoByContentUseCase,
            applicationScope = applicationScope,
            nodeMenuProviderRegistry = nodeMenuProviderRegistry,
            nodeSelectionModeActionMapper = nodeSelectionModeActionMapper,
            updateNodeSensitiveUseCase = updateNodeSensitiveUseCase,
            get1On1ChatIdUseCase = get1On1ChatIdUseCase,
            monitorAccountDetailUseCase = monitorAccountDetailUseCase,
            getBusinessStatusUseCase = getBusinessStatusUseCase,
            getFileTypeInfoByNameUseCase = getFileTypeInfoByNameUseCase,
            singleNodeActionHandlers = multipleHandlers,
            multipleNodesActionHandlers = multipleNodesActionHandlers,
            createShareKeyUseCase = createShareKeyUseCase,
            getShareFolderSensitiveWarningUseCase = getShareFolderSensitiveWarningUseCase,
            snackbarEventQueue = snackbarEventQueue,
            getRubbishNodeUseCase = getRubbishNodeUseCase,
            isNodeInBackupsUseCase = isNodeInBackupsUseCase,
            getNodeAccessPermission = getNodeAccessPermission,
            checkNodeCanBeMovedToTargetNode = checkNodeCanBeMovedToTargetNode,
            nodeOptionsActionEventSender = nodeOptionsActionEventSender,
            applicationContext = mockContext,
            monitorStorageStateEventUseCase = monitorStorageStateEventUseCase,
            nodeSourcePolicyRegistry = builtInNodeSourcePolicyRegistry(),
            nodeSourceType = null,
            getNodeLocationUseCase = getNodeLocationUseCase,
            nodeDestinationMapper = nodeDestinationMapper,
            navigationEventQueue = navigationEventQueue,
            removeRecentlyWatchedItemUseCase = removeRecentlyWatchedItemUseCase,
            mapTypedNodeToPublicLinkUseCase = mapTypedNodeToPublicLinkUseCase,
            copyPublicNodeUseCase = copyPublicNodeUseCase,
            checkPublicNodesNameCollisionUseCase = checkPublicNodesNameCollisionUseCase,
            monitorUserCredentialsUseCase = monitorUserCredentialsUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
        )

        val mockAction = mock<VersionsMenuAction>()
        var capturedHandler: SingleNodeAction? = null

        // Mock handlers 1 and 3 to return false, handler 2 to return true
        whenever(mockHandler1.canHandle(mockAction)).thenReturn(false)
        whenever(mockHandler2.canHandle(mockAction)).thenReturn(true)
        whenever(mockHandler3.canHandle(mockAction)).thenReturn(false)

        viewModelWithMultipleHandlers.handleSingleNodeAction(mockAction) { handler ->
            capturedHandler = handler
        }

        assertThat(capturedHandler).isEqualTo(mockHandler2)
    }

    @Test
    fun `test handleMultipleNodesAction with multiple handlers finds correct handler`() = runTest {
        // Create additional mock handlers
        val mockHandler1 = mock<MultiNodeAction>()
        val mockHandler2 = mock<MultiNodeAction>()
        val mockHandler3 = mock<MultiNodeAction>()

        val multipleHandlers = setOf(mockHandler1, mockHandler2, mockHandler3)
        val viewModelWithMultipleHandlers = NodeOptionsActionViewModel(
            checkNodesNameCollisionUseCase = checkNodesNameCollisionUseCase,
            checkChatNodesNameCollisionAndCopyUseCase = checkChatNodesNameCollisionAndCopyUseCase,
            moveNodesUseCase = moveNodesUseCase,
            copyNodesUseCase = copyNodesUseCase,
            restoreNodesUseCase = restoreNodesUseCase,
            restoreNodeResultMapper = restoreNodeResultMapper,
            setMoveLatestTargetPathUseCase = setMoveLatestTargetPathUseCase,
            setCopyLatestTargetPathUseCase = setCopyLatestTargetPathUseCase,
            deleteNodeVersionsUseCase = deleteNodeVersionsUseCase,
            moveRequestMessageMapper = moveRequestMessageMapper,
            versionHistoryRemoveMessageMapper = nodeVersionHistoryRemoveMessageMapper,
            checkBackupNodeTypeUseCase = checkBackupNodeTypeUseCase,
            attachMultipleNodesUseCase = attachMultipleNodesUseCase,
            nodeSendToChatMessageMapper = nodeSendToChatMessageMapper,
            nodeHandlesToJsonMapper = nodeHandlesToJsonMapper,
            getNodeContentUriUseCase = getNodeContentUriUseCase,
            nodeContentUriIntentMapper = nodeContentUriIntentMapper,
            getPathFromNodeContentUseCase = getPathFromNodeContentUseCase,
            getNodePreviewFileUseCase = getNodePreviewFileUseCase,
            getFileTypeInfoByContentUseCase = getFileTypeInfoByContentUseCase,
            applicationScope = applicationScope,
            nodeMenuProviderRegistry = nodeMenuProviderRegistry,
            nodeSelectionModeActionMapper = nodeSelectionModeActionMapper,
            updateNodeSensitiveUseCase = updateNodeSensitiveUseCase,
            get1On1ChatIdUseCase = get1On1ChatIdUseCase,
            monitorAccountDetailUseCase = monitorAccountDetailUseCase,
            getBusinessStatusUseCase = getBusinessStatusUseCase,
            getFileTypeInfoByNameUseCase = getFileTypeInfoByNameUseCase,
            singleNodeActionHandlers = singleNodeActionHandlers,
            multipleNodesActionHandlers = multipleHandlers,
            createShareKeyUseCase = createShareKeyUseCase,
            getShareFolderSensitiveWarningUseCase = getShareFolderSensitiveWarningUseCase,
            snackbarEventQueue = snackbarEventQueue,
            getRubbishNodeUseCase = getRubbishNodeUseCase,
            isNodeInBackupsUseCase = isNodeInBackupsUseCase,
            getNodeAccessPermission = getNodeAccessPermission,
            checkNodeCanBeMovedToTargetNode = checkNodeCanBeMovedToTargetNode,
            nodeOptionsActionEventSender = nodeOptionsActionEventSender,
            applicationContext = mockContext,
            monitorStorageStateEventUseCase = monitorStorageStateEventUseCase,
            nodeSourcePolicyRegistry = builtInNodeSourcePolicyRegistry(),
            nodeSourceType = null,
            getNodeLocationUseCase = getNodeLocationUseCase,
            nodeDestinationMapper = nodeDestinationMapper,
            navigationEventQueue = navigationEventQueue,
            removeRecentlyWatchedItemUseCase = removeRecentlyWatchedItemUseCase,
            mapTypedNodeToPublicLinkUseCase = mapTypedNodeToPublicLinkUseCase,
            copyPublicNodeUseCase = copyPublicNodeUseCase,
            checkPublicNodesNameCollisionUseCase = checkPublicNodesNameCollisionUseCase,
            monitorUserCredentialsUseCase = monitorUserCredentialsUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
        )

        val mockAction = mock<MoveMenuAction>()
        var capturedHandler: MultiNodeAction? = null

        // Mock handlers 1 and 3 to return false, handler 2 to return true
        whenever(mockHandler1.canHandle(mockAction)).thenReturn(false)
        whenever(mockHandler2.canHandle(mockAction)).thenReturn(true)
        whenever(mockHandler3.canHandle(mockAction)).thenReturn(false)

        viewModelWithMultipleHandlers.handleMultipleNodesAction(mockAction) { handler ->
            capturedHandler = handler
        }

        assertThat(capturedHandler).isEqualTo(mockHandler2)
    }

    @Test
    fun `test handleSingleNodeAction with empty handlers set throws exception`() = runTest {
        val viewModelWithEmptyHandlers = NodeOptionsActionViewModel(
            checkNodesNameCollisionUseCase = checkNodesNameCollisionUseCase,
            checkChatNodesNameCollisionAndCopyUseCase = checkChatNodesNameCollisionAndCopyUseCase,
            moveNodesUseCase = moveNodesUseCase,
            copyNodesUseCase = copyNodesUseCase,
            restoreNodesUseCase = restoreNodesUseCase,
            restoreNodeResultMapper = restoreNodeResultMapper,
            setMoveLatestTargetPathUseCase = setMoveLatestTargetPathUseCase,
            setCopyLatestTargetPathUseCase = setCopyLatestTargetPathUseCase,
            deleteNodeVersionsUseCase = deleteNodeVersionsUseCase,
            moveRequestMessageMapper = moveRequestMessageMapper,
            versionHistoryRemoveMessageMapper = nodeVersionHistoryRemoveMessageMapper,
            checkBackupNodeTypeUseCase = checkBackupNodeTypeUseCase,
            attachMultipleNodesUseCase = attachMultipleNodesUseCase,
            nodeSendToChatMessageMapper = nodeSendToChatMessageMapper,
            nodeHandlesToJsonMapper = nodeHandlesToJsonMapper,
            getNodeContentUriUseCase = getNodeContentUriUseCase,
            nodeContentUriIntentMapper = nodeContentUriIntentMapper,
            getPathFromNodeContentUseCase = getPathFromNodeContentUseCase,
            getNodePreviewFileUseCase = getNodePreviewFileUseCase,
            getFileTypeInfoByContentUseCase = getFileTypeInfoByContentUseCase,
            applicationScope = applicationScope,
            nodeMenuProviderRegistry = nodeMenuProviderRegistry,
            nodeSelectionModeActionMapper = nodeSelectionModeActionMapper,
            updateNodeSensitiveUseCase = updateNodeSensitiveUseCase,
            get1On1ChatIdUseCase = get1On1ChatIdUseCase,
            monitorAccountDetailUseCase = monitorAccountDetailUseCase,
            getBusinessStatusUseCase = getBusinessStatusUseCase,
            getFileTypeInfoByNameUseCase = getFileTypeInfoByNameUseCase,
            singleNodeActionHandlers = emptySet(),
            multipleNodesActionHandlers = multipleNodesActionHandlers,
            createShareKeyUseCase = createShareKeyUseCase,
            getShareFolderSensitiveWarningUseCase = getShareFolderSensitiveWarningUseCase,
            snackbarEventQueue = snackbarEventQueue,
            getRubbishNodeUseCase = getRubbishNodeUseCase,
            isNodeInBackupsUseCase = isNodeInBackupsUseCase,
            getNodeAccessPermission = getNodeAccessPermission,
            checkNodeCanBeMovedToTargetNode = checkNodeCanBeMovedToTargetNode,
            nodeOptionsActionEventSender = nodeOptionsActionEventSender,
            applicationContext = mockContext,
            monitorStorageStateEventUseCase = monitorStorageStateEventUseCase,
            nodeSourcePolicyRegistry = builtInNodeSourcePolicyRegistry(),
            nodeSourceType = null,
            getNodeLocationUseCase = getNodeLocationUseCase,
            nodeDestinationMapper = nodeDestinationMapper,
            navigationEventQueue = navigationEventQueue,
            removeRecentlyWatchedItemUseCase = removeRecentlyWatchedItemUseCase,
            mapTypedNodeToPublicLinkUseCase = mapTypedNodeToPublicLinkUseCase,
            copyPublicNodeUseCase = copyPublicNodeUseCase,
            checkPublicNodesNameCollisionUseCase = checkPublicNodesNameCollisionUseCase,
            monitorUserCredentialsUseCase = monitorUserCredentialsUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
        )

        val mockAction = mock<VersionsMenuAction>()

        assertThrows<IllegalArgumentException> {
            viewModelWithEmptyHandlers.handleSingleNodeAction(mockAction) { }
        }
    }

    @Test
    fun `test handleMultipleNodesAction with empty handlers set throws exception`() = runTest {
        val viewModelWithEmptyHandlers = NodeOptionsActionViewModel(
            checkNodesNameCollisionUseCase = checkNodesNameCollisionUseCase,
            checkChatNodesNameCollisionAndCopyUseCase = checkChatNodesNameCollisionAndCopyUseCase,
            moveNodesUseCase = moveNodesUseCase,
            copyNodesUseCase = copyNodesUseCase,
            restoreNodesUseCase = restoreNodesUseCase,
            restoreNodeResultMapper = restoreNodeResultMapper,
            setMoveLatestTargetPathUseCase = setMoveLatestTargetPathUseCase,
            setCopyLatestTargetPathUseCase = setCopyLatestTargetPathUseCase,
            deleteNodeVersionsUseCase = deleteNodeVersionsUseCase,
            moveRequestMessageMapper = moveRequestMessageMapper,
            versionHistoryRemoveMessageMapper = nodeVersionHistoryRemoveMessageMapper,
            checkBackupNodeTypeUseCase = checkBackupNodeTypeUseCase,
            attachMultipleNodesUseCase = attachMultipleNodesUseCase,
            nodeSendToChatMessageMapper = nodeSendToChatMessageMapper,
            nodeHandlesToJsonMapper = nodeHandlesToJsonMapper,
            getNodeContentUriUseCase = getNodeContentUriUseCase,
            nodeContentUriIntentMapper = nodeContentUriIntentMapper,
            getPathFromNodeContentUseCase = getPathFromNodeContentUseCase,
            getNodePreviewFileUseCase = getNodePreviewFileUseCase,
            getFileTypeInfoByContentUseCase = getFileTypeInfoByContentUseCase,
            applicationScope = applicationScope,
            nodeMenuProviderRegistry = nodeMenuProviderRegistry,
            nodeSelectionModeActionMapper = nodeSelectionModeActionMapper,
            updateNodeSensitiveUseCase = updateNodeSensitiveUseCase,
            get1On1ChatIdUseCase = get1On1ChatIdUseCase,
            monitorAccountDetailUseCase = monitorAccountDetailUseCase,
            getBusinessStatusUseCase = getBusinessStatusUseCase,
            getFileTypeInfoByNameUseCase = getFileTypeInfoByNameUseCase,
            singleNodeActionHandlers = singleNodeActionHandlers,
            multipleNodesActionHandlers = emptySet(),
            createShareKeyUseCase = createShareKeyUseCase,
            getShareFolderSensitiveWarningUseCase = getShareFolderSensitiveWarningUseCase,
            snackbarEventQueue = snackbarEventQueue,
            getRubbishNodeUseCase = getRubbishNodeUseCase,
            isNodeInBackupsUseCase = isNodeInBackupsUseCase,
            getNodeAccessPermission = getNodeAccessPermission,
            checkNodeCanBeMovedToTargetNode = checkNodeCanBeMovedToTargetNode,
            nodeOptionsActionEventSender = nodeOptionsActionEventSender,
            applicationContext = mockContext,
            monitorStorageStateEventUseCase = monitorStorageStateEventUseCase,
            nodeSourcePolicyRegistry = builtInNodeSourcePolicyRegistry(),
            nodeSourceType = null,
            getNodeLocationUseCase = getNodeLocationUseCase,
            nodeDestinationMapper = nodeDestinationMapper,
            navigationEventQueue = navigationEventQueue,
            removeRecentlyWatchedItemUseCase = removeRecentlyWatchedItemUseCase,
            mapTypedNodeToPublicLinkUseCase = mapTypedNodeToPublicLinkUseCase,
            copyPublicNodeUseCase = copyPublicNodeUseCase,
            checkPublicNodesNameCollisionUseCase = checkPublicNodesNameCollisionUseCase,
            monitorUserCredentialsUseCase = monitorUserCredentialsUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
        )

        assertThrows<IllegalArgumentException> {
            viewModelWithEmptyHandlers.handleMultipleNodesAction(mock<MoveMenuAction>()) { }
        }
    }

    @Test
    fun `test handleRenameNodeRequest triggers renameNodeRequestEvent`() = runTest {
        initViewModel()
        val nodeId = NodeId(123L)

        viewModel.handleRenameNodeRequest(nodeId)

        viewModel.uiState.test {
            val uiState = awaitItem()
            assertThat(uiState.renameNodeRequestEvent).isInstanceOf(StateEventWithContentTriggered::class.java)
        }
    }

    @Test
    fun `test resetRenameNodeRequest consumes renameNodeRequestEvent`() = runTest {
        initViewModel()
        val nodeId = NodeId(123L)

        // First trigger the event
        viewModel.handleRenameNodeRequest(nodeId)

        // Then reset it
        viewModel.resetRenameNodeRequest()

        viewModel.uiState.test {
            val uiState = awaitItem()
            assertThat(uiState.renameNodeRequestEvent).isInstanceOf(StateEventWithContentConsumed::class.java)
        }
    }

    @Test
    fun `test verifyShareFolderAction triggers shareFolderDialogEvent when node is TypedFolderNode and backup type is not NonBackupNode`() =
        runTest {
            val mockFolderNode = mock<TypedFolderNode>().stub {
                on { id } doReturn NodeId(123L)
            }

            whenever(createShareKeyUseCase(mockFolderNode)).thenReturn(Unit)
            whenever(checkBackupNodeTypeUseCase(mockFolderNode)).thenReturn(BackupNodeType.RootNode)

            initViewModel()

            viewModel.verifyShareFolderAction(mockFolderNode)

            viewModel.uiState.test {
                assertThat(awaitItem().shareFolderDialogEvent).isInstanceOf(
                    StateEventWithContentTriggered::class.java
                )
            }

            verify(createShareKeyUseCase).invoke(mockFolderNode)
            verify(checkBackupNodeTypeUseCase).invoke(mockFolderNode)
        }

    @Test
    fun `test verifyShareFolderAction triggers shareFolderEvent when node is TypedFolderNode and backup type is NonBackupNode`() =
        runTest {
            val mockFolderNode = mock<TypedFolderNode>().stub {
                on { id } doReturn NodeId(456L)
            }

            whenever(createShareKeyUseCase(mockFolderNode)).thenReturn(Unit)
            whenever(checkBackupNodeTypeUseCase(mockFolderNode)).thenReturn(BackupNodeType.NonBackupNode)

            initViewModel()

            viewModel.verifyShareFolderAction(mockFolderNode)

            viewModel.uiState.test {
                assertThat(awaitItem().shareFolderEvent).isInstanceOf(StateEventWithContentTriggered::class.java)
            }

            verify(createShareKeyUseCase).invoke(mockFolderNode)
            verify(checkBackupNodeTypeUseCase).invoke(mockFolderNode)
        }

    @Test
    fun `test verifyShareFolderAction handles createShareKeyUseCase failure gracefully`() =
        runTest {
            val mockFolderNode = mock<TypedFolderNode>().stub {
                on { id } doReturn NodeId(123L)
            }

            whenever(createShareKeyUseCase(mockFolderNode)).thenThrow(RuntimeException("Test exception"))
            whenever(checkBackupNodeTypeUseCase(mockFolderNode)).thenReturn(BackupNodeType.RootNode)

            initViewModel()

            viewModel.verifyShareFolderAction(mockFolderNode)

            viewModel.uiState.test {
                assertThat(awaitItem().shareFolderDialogEvent).isInstanceOf(
                    StateEventWithContentTriggered::class.java
                )
            }
        }

    @Test
    fun `test verifyShareFolderAction with multiple nodes triggers shareFolderDialogEvent when any node is backup node`() =
        runTest {
            val mockFolderNode1 = mock<TypedFolderNode>().stub {
                on { id } doReturn NodeId(123L)
            }
            val mockFolderNode2 = mock<TypedFolderNode>().stub {
                on { id } doReturn NodeId(456L)
            }
            val mockFileNode = mock<TypedFileNode>().stub {
                on { id } doReturn NodeId(789L)
            }

            whenever(createShareKeyUseCase(mockFolderNode1)).thenReturn(Unit)
            whenever(createShareKeyUseCase(mockFolderNode2)).thenReturn(Unit)
            whenever(checkBackupNodeTypeUseCase(mockFolderNode1)).thenReturn(BackupNodeType.NonBackupNode)
            whenever(checkBackupNodeTypeUseCase(mockFolderNode2)).thenReturn(BackupNodeType.RootNode)

            initViewModel()

            viewModel.verifyShareFolderAction(
                listOf(
                    mockFolderNode1,
                    mockFolderNode2,
                    mockFileNode
                )
            )

            viewModel.uiState.test {
                assertThat(awaitItem().shareFolderDialogEvent).isInstanceOf(
                    StateEventWithContentTriggered::class.java
                )
            }
        }

    @Test
    fun `test verifyShareFolderAction with multiple nodes triggers shareFolderEvent when no nodes are backup nodes`() =
        runTest {
            val mockFolderNode1 = mock<TypedFolderNode>().stub {
                on { id } doReturn NodeId(123L)
            }
            val mockFolderNode2 = mock<TypedFolderNode>().stub {
                on { id } doReturn NodeId(456L)
            }
            val mockFileNode = mock<TypedFileNode>().stub {
                on { id } doReturn NodeId(789L)
            }

            whenever(createShareKeyUseCase(mockFolderNode1)).thenReturn(Unit)
            whenever(createShareKeyUseCase(mockFolderNode2)).thenReturn(Unit)
            whenever(checkBackupNodeTypeUseCase(mockFolderNode1)).thenReturn(BackupNodeType.NonBackupNode)
            whenever(checkBackupNodeTypeUseCase(mockFolderNode2)).thenReturn(BackupNodeType.NonBackupNode)

            initViewModel()

            viewModel.verifyShareFolderAction(
                listOf(
                    mockFolderNode1,
                    mockFolderNode2,
                    mockFileNode
                )
            )

            viewModel.uiState.test {
                assertThat(awaitItem().shareFolderEvent).isInstanceOf(
                    StateEventWithContentTriggered::class.java
                )
            }
        }

    @Test
    fun `test verifyShareFolderAction triggers shareHiddenNodeWarningEvent and does not proceed when warning is Folder`() =
        runTest {
            val mockFolderNode = mock<TypedFolderNode>().stub {
                on { id } doReturn NodeId(123L)
            }

            whenever(
                getShareFolderSensitiveWarningUseCase(listOf(NodeId(123L)))
            ).thenReturn(SensitiveNodeShareWarning.Folder)

            initViewModel()

            viewModel.verifyShareFolderAction(mockFolderNode)

            viewModel.uiState.test {
                val state = awaitItem()
                assertThat(state.shareHiddenNodeWarningEvent).isInstanceOf(
                    StateEventWithContentTriggered::class.java
                )
                val content =
                    (state.shareHiddenNodeWarningEvent as StateEventWithContentTriggered<Pair<List<Long>, Boolean>>).content
                assertThat(content.first).isEqualTo(listOf(123L))
                assertThat(content.second).isFalse()
                assertThat(state.shareFolderEvent).isInstanceOf(
                    StateEventWithContentConsumed::class.java
                )
                assertThat(state.shareFolderDialogEvent).isInstanceOf(
                    StateEventWithContentConsumed::class.java
                )
            }

            verifyNoInteractions(createShareKeyUseCase)
            verifyNoInteractions(checkBackupNodeTypeUseCase)
        }

    @Test
    fun `test verifyShareFolderAction reports sharingMultipleFolders when warning is Folders`() =
        runTest {
            val mockFolderNode1 = mock<TypedFolderNode>().stub {
                on { id } doReturn NodeId(123L)
            }
            val mockFolderNode2 = mock<TypedFolderNode>().stub {
                on { id } doReturn NodeId(456L)
            }

            whenever(
                getShareFolderSensitiveWarningUseCase(listOf(NodeId(123L), NodeId(456L)))
            ).thenReturn(SensitiveNodeShareWarning.Folders)

            initViewModel()

            viewModel.verifyShareFolderAction(listOf(mockFolderNode1, mockFolderNode2))

            viewModel.uiState.test {
                val state = awaitItem()
                val content =
                    (state.shareHiddenNodeWarningEvent as StateEventWithContentTriggered<Pair<List<Long>, Boolean>>).content
                assertThat(content.first).isEqualTo(listOf(123L, 456L))
                assertThat(content.second).isTrue()
            }
        }

    @Test
    fun `test verifyShareFolderAction proceeds without warning when warning is None`() =
        runTest {
            val mockFolderNode = mock<TypedFolderNode>().stub {
                on { id } doReturn NodeId(123L)
            }

            whenever(
                getShareFolderSensitiveWarningUseCase(listOf(NodeId(123L)))
            ).thenReturn(SensitiveNodeShareWarning.None)
            whenever(createShareKeyUseCase(mockFolderNode)).thenReturn(Unit)
            whenever(checkBackupNodeTypeUseCase(mockFolderNode))
                .thenReturn(BackupNodeType.NonBackupNode)

            initViewModel()

            viewModel.verifyShareFolderAction(mockFolderNode)

            viewModel.uiState.test {
                val state = awaitItem()
                assertThat(state.shareHiddenNodeWarningEvent).isInstanceOf(
                    StateEventWithContentConsumed::class.java
                )
                assertThat(state.shareFolderEvent).isInstanceOf(
                    StateEventWithContentTriggered::class.java
                )
            }

            verify(createShareKeyUseCase).invoke(mockFolderNode)
            verify(checkBackupNodeTypeUseCase).invoke(mockFolderNode)
        }

    @Test
    fun `test verifyShareFolderAction skips the sensitive-node warning and proceeds when ContactComposeFeature is off`() =
        runTest {
            val mockFolderNode = mock<TypedFolderNode>().stub {
                on { id } doReturn NodeId(123L)
            }

            whenever(getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)).thenReturn(false)
            whenever(createShareKeyUseCase(mockFolderNode)).thenReturn(Unit)
            whenever(checkBackupNodeTypeUseCase(mockFolderNode))
                .thenReturn(BackupNodeType.NonBackupNode)

            initViewModel()

            viewModel.verifyShareFolderAction(mockFolderNode)

            viewModel.uiState.test {
                val state = awaitItem()
                assertThat(state.shareHiddenNodeWarningEvent).isInstanceOf(
                    StateEventWithContentConsumed::class.java
                )
                assertThat(state.shareFolderEvent).isInstanceOf(
                    StateEventWithContentTriggered::class.java
                )
            }

            verify(getShareFolderSensitiveWarningUseCase, never()).invoke(any())
            verify(createShareKeyUseCase).invoke(mockFolderNode)
        }

    @Test
    fun `test onShareHiddenNodeWarningConfirmed proceeds with share after a warning was shown`() =
        runTest {
            val mockFolderNode = mock<TypedFolderNode>().stub {
                on { id } doReturn NodeId(123L)
            }

            whenever(
                getShareFolderSensitiveWarningUseCase(listOf(NodeId(123L)))
            ).thenReturn(SensitiveNodeShareWarning.Folder)
            whenever(createShareKeyUseCase(mockFolderNode)).thenReturn(Unit)
            whenever(checkBackupNodeTypeUseCase(mockFolderNode))
                .thenReturn(BackupNodeType.NonBackupNode)

            initViewModel()

            viewModel.verifyShareFolderAction(mockFolderNode)
            viewModel.onShareHiddenNodeWarningConfirmed(listOf(123L))

            viewModel.uiState.test {
                val state = awaitItem()
                assertThat(state.shareHiddenNodeWarningEvent).isInstanceOf(
                    StateEventWithContentConsumed::class.java
                )
                assertThat(state.shareFolderEvent).isInstanceOf(
                    StateEventWithContentTriggered::class.java
                )
            }

            verify(createShareKeyUseCase).invoke(mockFolderNode)
            verify(checkBackupNodeTypeUseCase).invoke(mockFolderNode)
        }

    @Test
    fun `test onShareHiddenNodeWarningConfirmed routes to backup dialog when confirmed node is a backup node`() =
        runTest {
            val mockFolderNode = mock<TypedFolderNode>().stub {
                on { id } doReturn NodeId(123L)
            }

            whenever(
                getShareFolderSensitiveWarningUseCase(listOf(NodeId(123L)))
            ).thenReturn(SensitiveNodeShareWarning.Folder)
            whenever(createShareKeyUseCase(mockFolderNode)).thenReturn(Unit)
            whenever(checkBackupNodeTypeUseCase(mockFolderNode))
                .thenReturn(BackupNodeType.RootNode)

            initViewModel()

            viewModel.verifyShareFolderAction(mockFolderNode)
            viewModel.onShareHiddenNodeWarningConfirmed(listOf(123L))

            viewModel.uiState.test {
                val state = awaitItem()
                assertThat(state.shareFolderDialogEvent).isInstanceOf(
                    StateEventWithContentTriggered::class.java
                )
            }
        }

    @Test
    fun `test resetShareHiddenNodeWarningEvent consumes the event`() =
        runTest {
            val mockFolderNode = mock<TypedFolderNode>().stub {
                on { id } doReturn NodeId(123L)
            }

            whenever(
                getShareFolderSensitiveWarningUseCase(listOf(NodeId(123L)))
            ).thenReturn(SensitiveNodeShareWarning.Folder)

            initViewModel()

            viewModel.verifyShareFolderAction(mockFolderNode)
            viewModel.resetShareHiddenNodeWarningEvent()

            viewModel.uiState.test {
                assertThat(awaitItem().shareHiddenNodeWarningEvent).isInstanceOf(
                    StateEventWithContentConsumed::class.java
                )
            }
        }

    @Test
    fun `test that view model initializes with empty state`() = runTest {
        initViewModel()

        viewModel.uiState.test {
            assertThat(awaitItem().visibleActions).isEmpty()
        }
    }

    @Test
    fun `test that getRubbishBinNode handles failure case gracefully`() = runTest {
        whenever(getRubbishNodeUseCase()).thenThrow(RuntimeException("Test exception"))

        initViewModel()

        // Should not crash and should still initialize
        viewModel.uiState.test {
            awaitItem()
        }
    }

    @Test
    fun `test that monitorIsLoggedIn updates isLoggedIn to true when credentials are present`() =
        runTest {
            monitorUserCredentialsUseCase.stub {
                on { invoke() } doReturn flowOf(fakeUserCredentials)
            }
            initViewModel()
            advanceUntilIdle()

            viewModel.uiState.test {
                val uiState = awaitItem()
                assertThat(uiState.isLoggedIn).isTrue()
            }
        }

    @Test
    fun `test that monitorIsLoggedIn updates isLoggedIn to false when credentials are null`() =
        runTest {
            monitorUserCredentialsUseCase.stub { on { invoke() } doReturn flowOf(null) }
            initViewModel()
            advanceUntilIdle()

            viewModel.uiState.test {
                val uiState = awaitItem()
                assertThat(uiState.isLoggedIn).isFalse()
            }
        }

    @Test
    fun `test that monitorIsLoggedIn updates isLoggedIn to false when credentials become null after logout`() =
        runTest {
            monitorUserCredentialsUseCase.stub {
                on { invoke() } doReturn flowOf(fakeUserCredentials, null)
            }
            initViewModel()
            advanceUntilIdle()

            viewModel.uiState.test {
                val uiState = awaitItem()
                assertThat(uiState.isLoggedIn).isFalse()
            }
        }

    @Test
    fun `test that monitorIsLoggedIn handles monitorUserCredentialsUseCase failure gracefully`() =
        runTest {
            monitorUserCredentialsUseCase.stub {
                on { invoke() } doReturn flow { throw RuntimeException("test") }
            }
            initViewModel()
            advanceUntilIdle()

            viewModel.uiState.test {
                val uiState = awaitItem()
                assertThat(uiState.isLoggedIn).isFalse()
            }
        }

    @Test
    fun `test updateSelectionModeAvailableActions when node cannot be moved to rubbish bin`() =
        runTest {
            whenever(checkNodeCanBeMovedToTargetNode(any(), any())).thenReturn(false)

            initViewModel()

            val selectedNodes = setOf(mockFileNode)
            val nodeSourceType = NodeSourceType.CLOUD_DRIVE

            viewModel.updateSelectionModeAvailableActions(selectedNodes, nodeSourceType)

            // Just ignore because we only want to verify the interactions
            viewModel.uiState.test {
                cancelAndIgnoreRemainingEvents()
            }

            verify(checkNodeCanBeMovedToTargetNode).invoke(mockFileNode.id, mockRubbishNode.id)
            verify(nodeSelectionModeActionMapper).invoke(
                options = setOf(mockNodeSelectionMenuItem),
                hasNodeAccessPermission = true,
                selectedNodes = selectedNodes.toList(),
                allNodeCanBeMovedToTarget = false, // Should be false when node cannot be moved to rubbish bin
                noNodeInBackups = true,
                nodeSourceType = NodeSourceType.CLOUD_DRIVE
            )
        }

    @Test
    fun `test that processIntent SelectedNodesChanged recomputes the selection mode actions`() =
        runTest {
            whenever(checkNodeCanBeMovedToTargetNode(any(), any())).thenReturn(true)

            initViewModel()

            val selectedNodes = listOf(mockFileNode)

            viewModel.processIntent(
                NodeOptionsActionIntent.SelectedNodesChanged(
                    nodes = selectedNodes,
                    nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                )
            )

            viewModel.uiState.test {
                cancelAndIgnoreRemainingEvents()
            }

            verify(nodeSelectionModeActionMapper).invoke(
                options = setOf(mockNodeSelectionMenuItem),
                hasNodeAccessPermission = true,
                selectedNodes = selectedNodes.toList(),
                allNodeCanBeMovedToTarget = true,
                noNodeInBackups = true,
                nodeSourceType = NodeSourceType.CLOUD_DRIVE
            )
        }

    private fun siblingFile(id: Long, parentId: Long, isIncomingShare: Boolean = false) =
        mock<TypedFileNode> {
            on { this.id } doReturn NodeId(id)
            on { this.parentId } doReturn NodeId(parentId)
            on { this.isIncomingShare } doReturn isIncomingShare
        }

    @Test
    fun `test that the backups and access checks run once per parent folder`() = runTest {
        initViewModel()
        val selectedNodes = listOf(
            siblingFile(id = 1L, parentId = 10L),
            siblingFile(id = 2L, parentId = 10L),
            siblingFile(id = 3L, parentId = 10L),
            siblingFile(id = 4L, parentId = 20L),
        )

        viewModel.processIntent(
            NodeOptionsActionIntent.SelectedNodesChanged(
                nodes = selectedNodes,
                nodeSourceType = NodeSourceType.INCOMING_SHARES,
            )
        )
        viewModel.uiState.test { cancelAndIgnoreRemainingEvents() }

        verify(isNodeInBackupsUseCase, times(2)).invoke(any())
        verify(getNodeAccessPermission, times(2)).invoke(any())
        verify(nodeSelectionModeActionMapper).invoke(
            options = setOf(mockNodeSelectionMenuItem),
            hasNodeAccessPermission = true,
            selectedNodes = selectedNodes,
            allNodeCanBeMovedToTarget = true,
            noNodeInBackups = true,
            nodeSourceType = NodeSourceType.INCOMING_SHARES,
        )
    }

    @Test
    fun `test that incoming share roots are checked individually even with a common parent`() =
        runTest {
            initViewModel()
            val readOnlyRoot = siblingFile(id = 2L, parentId = 10L, isIncomingShare = true)
            whenever(getNodeAccessPermission(NodeId(2L))).thenReturn(AccessPermission.READ)
            val selectedNodes = listOf(
                siblingFile(id = 1L, parentId = 10L, isIncomingShare = true),
                readOnlyRoot,
            )

            viewModel.processIntent(
                NodeOptionsActionIntent.SelectedNodesChanged(
                    nodes = selectedNodes,
                    nodeSourceType = NodeSourceType.INCOMING_SHARES,
                )
            )
            viewModel.uiState.test { cancelAndIgnoreRemainingEvents() }

            verify(getNodeAccessPermission, times(2)).invoke(any())
            verify(nodeSelectionModeActionMapper).invoke(
                options = setOf(mockNodeSelectionMenuItem),
                hasNodeAccessPermission = false,
                selectedNodes = selectedNodes,
                allNodeCanBeMovedToTarget = true,
                noNodeInBackups = true,
                nodeSourceType = NodeSourceType.INCOMING_SHARES,
            )
        }

    @Test
    fun `test that processIntent ActionTriggeredConsumed consumes the action triggered event`() =
        runTest {
            initViewModel()
            viewModel.onActionTriggered()

            viewModel.processIntent(NodeOptionsActionIntent.ActionTriggeredConsumed)

            viewModel.uiState.test {
                assertThat(awaitItem().actionTriggeredEvent).isEqualTo(consumed)
            }
        }

    @Test
    fun `test that processIntent DismissConsumed consumes the dismiss event`() =
        runTest {
            val handle = 999L
            whenever(removeRecentlyWatchedItemUseCase(handle)).thenReturn(Unit)
            initViewModel()
            viewModel.removeRecentlyWatchedItem(handle)
            advanceUntilIdle()

            viewModel.processIntent(NodeOptionsActionIntent.DismissConsumed)

            viewModel.uiState.test {
                assertThat(awaitItem().dismissEvent).isEqualTo(consumed)
            }
        }

    @Test
    fun `test updateSelectionModeAvailableActions when node is in backups sets noNodeInBackups to false`() =
        runTest {
            val expected = true
            whenever(isNodeInBackupsUseCase(any())).thenReturn(expected)

            initViewModel()

            val selectedNodes = setOf(mockFileNode)
            val nodeSourceType = NodeSourceType.CLOUD_DRIVE

            viewModel.updateSelectionModeAvailableActions(selectedNodes, nodeSourceType)

            // Just ignore because we only want to verify the interactions
            viewModel.uiState.test {
                cancelAndIgnoreRemainingEvents()
            }

            verify(nodeSelectionModeActionMapper).invoke(
                options = setOf(mockNodeSelectionMenuItem),
                hasNodeAccessPermission = true,
                selectedNodes = selectedNodes.toList(),
                allNodeCanBeMovedToTarget = true,
                noNodeInBackups = false, // Should be false when node is in backups
                nodeSourceType = NodeSourceType.CLOUD_DRIVE
            )
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `test updateSelectionModeAvailableActions limits actions to 4 and adds More when there are more than 4 actions`() =
        runTest {
            // Create 5 mock actions to test the "More" functionality
            val (actions, items) = createMockActions(5)

            initViewModel()

            whenever(
                nodeSelectionModeActionMapper(
                    options = any(),
                    hasNodeAccessPermission = any(),
                    selectedNodes = any(),
                    allNodeCanBeMovedToTarget = any(),
                    noNodeInBackups = any(),
                    nodeSourceType = any()
                )
            ).thenReturn(items)

            val selectedNodes = setOf(mockFileNode)
            val nodeSourceType = NodeSourceType.CLOUD_DRIVE

            viewModel.uiState.test {
                awaitItem()

                viewModel.updateSelectionModeAvailableActions(selectedNodes, nodeSourceType)

                val finalState = awaitItem()

                // Should have exactly 5 items: first 4 actions + More
                assertThat(finalState.visibleActions).hasSize(5)
                assertThat(finalState.visibleActions[0]).isEqualTo(actions[0])
                assertThat(finalState.visibleActions[1]).isEqualTo(actions[1])
                assertThat(finalState.visibleActions[2]).isEqualTo(actions[2])
                assertThat(finalState.visibleActions[3]).isEqualTo(actions[3])
                assertThat(finalState.visibleActions[4]).isEqualTo(CommonMenuAction.More)
            }
        }

    @Test
    fun `test updateSelectionModeAvailableActions shows all actions when there are 4 or fewer actions`() =
        runTest {
            val (actions, items) = createMockActions(4)

            initViewModel()

            whenever(
                nodeSelectionModeActionMapper(
                    options = any(),
                    hasNodeAccessPermission = any(),
                    selectedNodes = any(),
                    allNodeCanBeMovedToTarget = any(),
                    noNodeInBackups = any(),
                    nodeSourceType = any()
                )
            ).thenReturn(items)

            val selectedNodes = setOf(mockFileNode)
            val nodeSourceType = NodeSourceType.CLOUD_DRIVE

            viewModel.uiState.test {
                awaitItem()

                viewModel.updateSelectionModeAvailableActions(selectedNodes, nodeSourceType)

                val finalState = awaitItem()

                // Should have exactly 4 items: all actions, no More
                assertThat(finalState.visibleActions).hasSize(4)
                assertThat(finalState.visibleActions[0]).isEqualTo(actions[0])
                assertThat(finalState.visibleActions[1]).isEqualTo(actions[1])
                assertThat(finalState.visibleActions[2]).isEqualTo(actions[2])
                assertThat(finalState.visibleActions[3]).isEqualTo(actions[3])
                assertThat(finalState.visibleActions).doesNotContain(CommonMenuAction.More)
            }
        }

    @Test
    fun `test updateSelectionModeAvailableActions shows all actions without more action when there are 3 actions`() =
        runTest {
            // Create 3 mock actions to test normal behavior
            val (actions, items) = createMockActions(3)

            initViewModel()

            whenever(
                nodeSelectionModeActionMapper(
                    options = any(),
                    hasNodeAccessPermission = any(),
                    selectedNodes = any(),
                    allNodeCanBeMovedToTarget = any(),
                    noNodeInBackups = any(),
                    nodeSourceType = any()
                )
            ).thenReturn(items)

            val selectedNodes = setOf(mockFileNode)
            val nodeSourceType = NodeSourceType.CLOUD_DRIVE

            viewModel.uiState.test {
                awaitItem()

                viewModel.updateSelectionModeAvailableActions(selectedNodes, nodeSourceType)

                val finalState = awaitItem()

                // Should have exactly 3 items: all actions, no More
                assertThat(finalState.visibleActions).hasSize(3)
                assertThat(finalState.visibleActions[0]).isEqualTo(actions[0])
                assertThat(finalState.visibleActions[1]).isEqualTo(actions[1])
                assertThat(finalState.visibleActions[2]).isEqualTo(actions[2])
                assertThat(finalState.visibleActions).doesNotContain(CommonMenuAction.More)
            }
        }

    @Test
    fun `test updateSelectionModeAvailableActions sets both availableActions and visibleActions correctly`() =
        runTest {
            // Create 5 mock actions to test the More functionality
            val (actions, items) = createMockActions(5)

            initViewModel()

            whenever(
                nodeSelectionModeActionMapper(
                    options = any(),
                    hasNodeAccessPermission = any(),
                    selectedNodes = any(),
                    allNodeCanBeMovedToTarget = any(),
                    noNodeInBackups = any(),
                    nodeSourceType = any()
                )
            ).thenReturn(items)

            val selectedNodes = setOf(mockFileNode)
            val nodeSourceType = NodeSourceType.CLOUD_DRIVE

            viewModel.uiState.test {
                awaitItem()

                viewModel.updateSelectionModeAvailableActions(selectedNodes, nodeSourceType)

                val finalState = awaitItem()

                // Verify availableActions contains all 5 actions (without More)
                assertThat(finalState.availableActions).hasSize(5)
                assertThat(finalState.availableActions).containsExactly(
                    actions[0],
                    actions[1],
                    actions[2],
                    actions[3],
                    actions[4]
                )
                assertThat(finalState.availableActions).doesNotContain(CommonMenuAction.More)

                // Verify visibleActions contains first 4 actions + More (since we have 5 > DEFAULT_MAX_VISIBLE_ITEMS)
                assertThat(finalState.visibleActions).hasSize(5)
                assertThat(finalState.visibleActions).containsExactly(
                    actions[0],
                    actions[1],
                    actions[2],
                    actions[3],
                    CommonMenuAction.More
                )
            }
        }

    @Test
    fun `test updateSelectionModeAvailableActions sets availableActions and visibleActions to same values when actions are 4 or fewer`() =
        runTest {
            // Create 3 mock actions (less than DEFAULT_MAX_VISIBLE_ITEMS)
            val (actions, items) = createMockActions(3)

            initViewModel()

            whenever(
                nodeSelectionModeActionMapper(
                    options = any(),
                    hasNodeAccessPermission = any(),
                    selectedNodes = any(),
                    allNodeCanBeMovedToTarget = any(),
                    noNodeInBackups = any(),
                    nodeSourceType = any()
                )
            ).thenReturn(items)

            val selectedNodes = setOf(mockFileNode)
            val nodeSourceType = NodeSourceType.CLOUD_DRIVE

            viewModel.uiState.test {
                awaitItem()

                viewModel.updateSelectionModeAvailableActions(selectedNodes, nodeSourceType)

                val finalState = awaitItem()

                // Verify availableActions contains all 3 actions
                assertThat(finalState.availableActions).hasSize(3)
                assertThat(finalState.availableActions).containsExactly(
                    actions[0],
                    actions[1],
                    actions[2]
                )

                // Verify visibleActions is the same as availableActions (no More action added)
                assertThat(finalState.visibleActions).hasSize(3)
                assertThat(finalState.visibleActions).containsExactly(
                    actions[0],
                    actions[1],
                    actions[2]
                )
                assertThat(finalState.visibleActions).doesNotContain(CommonMenuAction.More)

                // Verify both lists are equal
                assertThat(finalState.visibleActions).isEqualTo(finalState.availableActions)
            }
        }

    @Test
    fun `test updateSelectionModeAvailableActions sets visibleActions is based on showAsActionOrder`() =
        runTest {
            val actions = listOf(
                mock<MoveMenuAction>(),
                mock<CopyMenuAction>(),
                mock<DownloadMenuAction>(),
                mock<TrashMenuAction>(),
                mock<HideMenuAction>(),
            )

            val items = actions
                .map { action ->
                    mock<NodeSelectionModeMenuItem> {
                        on { this.action } doReturn action
                        when (action) {
                            is TrashMenuAction -> on { showAsActionOrder }.then { 100 }
                            is HideMenuAction -> on { showAsActionOrder }.then { 200 }
                            else -> on { showAsActionOrder }.then { null }
                        }
                    }
                }

            initViewModel()

            whenever(
                nodeSelectionModeActionMapper(
                    options = any(),
                    hasNodeAccessPermission = any(),
                    selectedNodes = any(),
                    allNodeCanBeMovedToTarget = any(),
                    noNodeInBackups = any(),
                    nodeSourceType = any()
                )
            ).thenReturn(items)

            val selectedNodes = setOf(mockFileNode)
            val nodeSourceType = NodeSourceType.CLOUD_DRIVE

            viewModel.uiState.test {
                awaitItem()

                viewModel.updateSelectionModeAvailableActions(selectedNodes, nodeSourceType)

                val finalState = awaitItem()

                assertThat(finalState.visibleActions).hasSize(5)
                assertThat(finalState.visibleActions).containsExactly(
                    actions[3],
                    actions[4],
                    actions[0],
                    actions[1],
                    CommonMenuAction.More
                )
            }
        }

    @Test
    fun `test that addVideoToPlaylistResultEvent is updated as expected`() = runTest {
        val result = AddVideoToPlaylistResult("", false, -1)
        initViewModel()

        viewModel.triggerAddVideoToPlaylistResultEvent(result)
        advanceUntilIdle()

        viewModel.uiState.test {
            assertThat(awaitItem().addVideoToPlaylistResultEvent).isEqualTo(triggered(result))

            viewModel.resetAddVideoToPlaylistResultEvent()
            assertThat(awaitItem().addVideoToPlaylistResultEvent).isEqualTo(consumed())
        }
    }

    /**
     * Creates mock actions and their corresponding menu items for testing
     * @param count Number of mock actions to create
     * @return Pair of (actions, items) where actions is List<MenuActionWithIcon> and items is List<NodeSelectionModeMenuItem>
     */
    private fun createMockActions(count: Int): Pair<List<MenuActionWithIcon>, List<NodeSelectionModeMenuItem>> {
        val maxCount = count.coerceIn(1, 5)
        val actions = listOf(
            mock<MoveMenuAction>(),
            mock<CopyMenuAction>(),
            mock<DownloadMenuAction>(),
            mock<TrashMenuAction>(),
            mock<HideMenuAction>(),
        ).take(maxCount)
        val items = actions
            .take(maxCount)
            .map { action ->
                mock<NodeSelectionModeMenuItem> { on { this.action } doReturn action }
            }

        return actions to items
    }

    private fun provideNodeType() = Stream.of(
        Arguments.of(
            mock<TypedFileNode>().stub {
                on { type } doReturn PdfFileTypeInfo
            },
            mock<FileNodeContent.Pdf>()
        ),
        Arguments.of(
            mock<TypedFileNode>().stub {
                on { type } doReturn VideoFileTypeInfo(
                    extension = "mp4",
                    mimeType = "video",
                    duration = Duration.INFINITE
                )
            },
            mock<FileNodeContent.AudioOrVideo>()
        ),
        Arguments.of(
            mock<TypedFileNode>().stub {
                on { type } doReturn AudioFileTypeInfo(
                    extension = "mp3",
                    mimeType = "audio",
                    duration = Duration.INFINITE
                )
            },
            mock<FileNodeContent.AudioOrVideo>()
        ),
        Arguments.of(
            mock<TypedFileNode>().stub {
                on { type } doReturn StaticImageFileTypeInfo(
                    extension = "jpeg",
                    mimeType = "image",
                )
            },
            mock<FileNodeContent.ImageForNode>()
        ),
        Arguments.of(
            mock<TypedFileNode>().stub {
                whenever(it.type).thenReturn(
                    TextFileTypeInfo(
                        mimeType = "text/plain",
                        extension = "txt"
                    )
                )
            },
            mock<FileNodeContent.TextContent>()
        ),
        Arguments.of(
            mock<TypedFileNode>().stub {
                whenever(it.type).thenReturn(
                    ZipFileTypeInfo(
                        mimeType = "zip",
                        extension = "zip"
                    )
                )
            }, mock<FileNodeContent.Other>()
        ), Arguments.of(
            mock<TypedFileNode>().stub {
                whenever(it.type).thenReturn(
                    UnknownFileTypeInfo(
                        mimeType = "abc",
                        extension = "abc"
                    )
                )
            }, mock<FileNodeContent.Other>()
        ),
        Arguments.of(
            mock<TypedFileNode>().stub {
                whenever(it.type).thenReturn(
                    UrlFileTypeInfo
                )
            },
            mock<FileNodeContent.UrlContent>()
        )
    )

    @Test
    fun `test that removeRecentlyWatchedItem invokes removeRecentlyWatchedItemUseCase with the given handle`() =
        runTest {
            val handle = 12345L
            whenever(removeRecentlyWatchedItemUseCase(handle)).thenReturn(Unit)

            initViewModel()

            viewModel.removeRecentlyWatchedItem(handle)
            advanceUntilIdle()

            verify(removeRecentlyWatchedItemUseCase).invoke(handle)
        }

    @Test
    fun `test that removeRecentlyWatchedItem on success queues snackbar message and triggers dismiss`() =
        runTest {
            val handle = 999L
            whenever(removeRecentlyWatchedItemUseCase(handle)).thenReturn(Unit)

            initViewModel()

            viewModel.removeRecentlyWatchedItem(handle)
            advanceUntilIdle()

            verify(removeRecentlyWatchedItemUseCase).invoke(handle)
            verify(snackbarEventQueue).queueMessage(any(), any())
            viewModel.uiState.test {
                val uiState = awaitItem()
                assertThat(uiState.dismissEvent).isInstanceOf(StateEvent.Triggered::class.java)
            }
        }

    @Test
    fun `test that removeRecentlyWatchedItem on failure still triggers dismiss`() =
        runTest {
            val handle = 888L
            whenever(removeRecentlyWatchedItemUseCase(handle)).thenThrow(RuntimeException("test failure"))

            initViewModel()

            viewModel.removeRecentlyWatchedItem(handle)
            advanceUntilIdle()

            verify(removeRecentlyWatchedItemUseCase).invoke(handle)
            viewModel.uiState.test {
                val uiState = awaitItem()
                assertThat(uiState.dismissEvent).isInstanceOf(StateEvent.Triggered::class.java)
            }
        }

    @Test
    fun `test viewFileInFolder calls getNodeLocationUseCase and emits navigation destinations`() =
        runTest {
            initViewModel()
            val testNode = mockFileNode
            val nodeLocation = NodeLocation(
                node = testNode,
                nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                ancestorIds = listOf(NodeId(100L), NodeId(200L))
            )
            val destinations = listOf(
                HomeScreensNavKey(
                    root = DriveSyncNavKey(),
                    destinations = emptyList(),
                    timestamp = System.currentTimeMillis()
                )
            )

            whenever(getNodeLocationUseCase(testNode)).thenReturn(nodeLocation)
            whenever(nodeDestinationMapper(nodeLocation)).thenReturn(destinations)

            viewModel.viewFileInFolder(testNode)
            advanceUntilIdle()

            verify(getNodeLocationUseCase).invoke(testNode)
            verify(nodeDestinationMapper).invoke(nodeLocation)
            verify(navigationEventQueue).emit(destinations)

            viewModel.uiState.test {
                val uiState = awaitItem()
                assertThat(uiState.dismissEvent).isInstanceOf(StateEvent.Triggered::class.java)
            }
        }

    @Test
    fun `test that downloadNode triggers StartDownloadNode with original nodes when source type is null`() =
        runTest {
            initViewModel(nodeSourceType = null)
            viewModel.updateSelectedNodes(listOf(mockFileNode))

            viewModel.downloadNode(withStartMessage = false)

            viewModel.uiState.test {
                val state = awaitItem()
                val event = state.downloadEvent
                assertThat(event).isInstanceOf(StateEventWithContentTriggered::class.java)
                val trigger =
                    (event as StateEventWithContentTriggered).content as TransferTriggerEvent.StartDownloadNode
                assertThat(trigger.nodes).containsExactly(mockFileNode)
            }
        }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInNodeSourceTypes")
    fun `test that downloadNode maps nodes to public link types only when source type is a link`(
        nodeSourceType: NodeSourceType,
    ) = runTest {
        initViewModel(nodeSourceType = nodeSourceType)
        val publicLinkFile = mock<PublicLinkFile>()
        whenever(mapTypedNodeToPublicLinkUseCase(mockFileNode)).thenReturn(publicLinkFile)
        viewModel.updateSelectedNodes(listOf(mockFileNode))
        val isLink = nodeSourceType == NodeSourceType.FOLDER_LINK
                || nodeSourceType == NodeSourceType.FILE_LINK

        viewModel.downloadNode(withStartMessage = false)

        viewModel.uiState.test {
            val state = awaitItem()
            val event = state.downloadEvent
            assertThat(event).isInstanceOf(StateEventWithContentTriggered::class.java)
            val trigger =
                (event as StateEventWithContentTriggered).content as TransferTriggerEvent.StartDownloadNode
            assertThat(trigger.nodes).containsExactly(if (isLink) publicLinkFile else mockFileNode)
        }
    }

    fun builtInNodeSourceTypes(): List<NodeSourceType> =
        BuiltInNodeSourcePolicies.policies.map { it.type }

    @Test
    fun `test that downloadNode falls back to original nodes when mapTypedNodeToPublicLinkUseCase throws for FILE_LINK`() =
        runTest {
            initViewModel(nodeSourceType = NodeSourceType.FILE_LINK)
            whenever(mapTypedNodeToPublicLinkUseCase(mockFileNode))
                .thenThrow(RuntimeException("mapping failed"))
            viewModel.updateSelectedNodes(listOf(mockFileNode))

            viewModel.downloadNode(withStartMessage = false)

            viewModel.uiState.test {
                val state = awaitItem()
                val event = state.downloadEvent
                assertThat(event).isInstanceOf(StateEventWithContentTriggered::class.java)
                val trigger =
                    (event as StateEventWithContentTriggered).content as TransferTriggerEvent.StartDownloadNode
                assertThat(trigger.nodes).containsExactly(mockFileNode)
            }
        }

    @Test
    fun `test that downloadZipFile triggers CopyUri event with correct name and uri path`() =
        runTest {
            initViewModel()
            val mockFile = File("/path/to/video.mp4")
            val zipNode = ZipFileTypedNode(file = mockFile)
            val mockUri = mock<Uri>()
            whenever(mockUri.toString()).thenReturn("content://authority/video.mp4")

            Mockito.mockStatic(FileProvider::class.java).use { mockedProvider ->
                mockedProvider.`when`<Uri> {
                    FileProvider.getUriForFile(any(), any(), any())
                }.thenReturn(mockUri)

                viewModel.downloadZipFile(node = zipNode, withStartMessage = false)
            }

            viewModel.uiState.test {
                val state = awaitItem()
                val event = state.downloadEvent
                assertThat(event).isInstanceOf(StateEventWithContentTriggered::class.java)
                val trigger =
                    (event as StateEventWithContentTriggered).content as TransferTriggerEvent.CopyUri
                assertThat(trigger.name).isEqualTo("video.mp4")
                assertThat(trigger.withStartMessage).isFalse()
            }
        }

    @Test
    fun `test that downloadZipFile does not update downloadEvent when FileProvider throws`() =
        runTest {
            initViewModel()
            val zipNode = ZipFileTypedNode(file = File("/path/to/video.mp4"))

            Mockito.mockStatic(FileProvider::class.java).use { mockedProvider ->
                mockedProvider.`when`<Uri> {
                    FileProvider.getUriForFile(any(), any(), any())
                }.thenThrow(IllegalArgumentException("test failure"))

                viewModel.downloadZipFile(node = zipNode, withStartMessage = false)
            }

            viewModel.uiState.test {
                val state = awaitItem()
                assertThat(state.downloadEvent).isInstanceOf(StateEventWithContentConsumed::class.java)
            }
        }

    @Test
    fun `test that onNameCollisionOutcome shows the completed action message`() = runTest {
        initViewModel()

        viewModel.onNameCollisionOutcome(
            NameCollisionOutcome.ActionCompleted(NameCollisionActionResult(message = "Moved"))
        )

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat((state.infoToShowEvent as StateEventWithContentTriggered).content)
                .isEqualTo(LocalizedText.Literal("Moved"))
            assertThat(state.showForeignNodeDialog).isEqualTo(StateEvent.Consumed)
        }
    }

    @Test
    fun `test that onNameCollisionOutcome shows the foreign node dialog when the action completed on a foreign node`() =
        runTest {
            initViewModel()

            viewModel.onNameCollisionOutcome(
                NameCollisionOutcome.ActionCompleted(
                    NameCollisionActionResult(message = "Moved", isForeignNode = true)
                )
            )

            viewModel.uiState.test {
                val state = awaitItem()
                assertThat(state.showForeignNodeDialog).isEqualTo(StateEvent.Triggered)
                assertThat(state.infoToShowEvent)
                    .isInstanceOf(StateEventWithContentConsumed::class.java)
            }
        }

    @Test
    fun `test that onNameCollisionOutcome shows the quota dialog when the action failed with quota exceeded`() =
        runTest {
            initViewModel()

            viewModel.onNameCollisionOutcome(
                NameCollisionOutcome.Failed(QuotaExceededMegaException(1, "quota"))
            )

            viewModel.uiState.test {
                val state = awaitItem()
                assertThat((state.showQuotaDialog as StateEventWithContentTriggered).content)
                    .isTrue()
                assertThat(state.infoToShowEvent)
                    .isInstanceOf(StateEventWithContentConsumed::class.java)
            }
        }

    @Test
    fun `test that onNameCollisionOutcome shows the error message when the action failed with another mega exception`() =
        runTest {
            initViewModel()
            val error = MegaException(errorCode = -1, errorString = "boom")

            viewModel.onNameCollisionOutcome(NameCollisionOutcome.Failed(error))

            viewModel.uiState.test {
                val state = awaitItem()
                assertThat((state.infoToShowEvent as StateEventWithContentTriggered).content)
                    .isEqualTo(LocalizedText.Literal(error.message.orEmpty()))
            }
        }

    @Test
    fun `test that onNameCollisionOutcome does not update the state when the action failed with a plain throwable`() =
        runTest {
            initViewModel()

            viewModel.onNameCollisionOutcome(NameCollisionOutcome.Failed(RuntimeException("boom")))

            viewModel.uiState.test {
                val state = awaitItem()
                assertThat(state.infoToShowEvent)
                    .isInstanceOf(StateEventWithContentConsumed::class.java)
                assertThat(state.showQuotaDialog)
                    .isInstanceOf(StateEventWithContentConsumed::class.java)
                assertThat(state.showForeignNodeDialog).isEqualTo(StateEvent.Consumed)
            }
        }
} 