package mega.privacy.android.core.nodecomponents.action

import android.content.Context
import android.content.Intent
import androidx.activity.result.ActivityResultLauncher
import androidx.navigation3.runtime.NavKey
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.android.core.ui.model.menu.MenuAction
import mega.privacy.android.analytics.test.AnalyticsTestExtension
import mega.privacy.android.core.nodecomponents.action.clickhandler.AddToActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.AddToAlbumActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.AddToPlaylistActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.AvailableOfflineActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.CopyActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.DeletePermanentActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.DisputeTakeDownActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.DownloadActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.EditActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.FavouriteActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.GetLinkActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.HideActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.InfoActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.LabelActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.LeaveShareActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.ManageLinkActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.ManageShareFolderActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.MoveActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.MoveToRubbishBinActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.OpenWithActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.RemoveFavouriteActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.RemoveLinkActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.RemoveOfflineActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.RemoveShareActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.RenameNodeActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.RestoreActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.SaveToMegaActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.SendToChatActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.ShareActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.ShareFolderActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.SyncActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.UnhideActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.VerifyActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.VersionsActionClickHandler
import mega.privacy.android.core.nodecomponents.action.clickhandler.ViewInFolderActionClickHandler
import mega.privacy.android.core.nodecomponents.action.download.CloudNodeDownloadStrategy
import mega.privacy.android.core.nodecomponents.action.info.FileNodeInfoOpener
import mega.privacy.android.core.nodecomponents.action.info.OfflineNodeInfoOpener
import mega.privacy.android.core.nodecomponents.action.savetomega.CloudNodeSaveToMegaStrategy
import mega.privacy.android.core.nodecomponents.action.share.CloudNodeShareStrategy
import mega.privacy.android.core.nodecomponents.action.share.OfflineNodeShareStrategy
import mega.privacy.android.core.nodecomponents.action.share.ShareIntentLauncher
import mega.privacy.android.core.nodecomponents.action.share.ZipFileNodeShareStrategy
import mega.privacy.android.core.nodecomponents.di.NodeDownloadStrategyModule
import mega.privacy.android.core.nodecomponents.di.NodeInfoOpenerModule
import mega.privacy.android.core.nodecomponents.di.NodeSaveToMegaStrategyModule
import mega.privacy.android.core.nodecomponents.di.NodeShareStrategyModule
import mega.privacy.android.core.nodecomponents.dialog.delete.MoveToRubbishOrDeleteDialogArgs
import mega.privacy.android.core.nodecomponents.dialog.leaveshare.LeaveShareDialogNavKey
import mega.privacy.android.core.nodecomponents.mapper.NodeHandlesToJsonMapper
import mega.privacy.android.core.nodecomponents.mapper.NodeShareContentUrisIntentMapper
import mega.privacy.android.core.nodecomponents.mapper.NodeSourceTypeToViewTypeMapper
import mega.privacy.android.core.nodecomponents.menu.menuaction.AddToAlbumMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.AddToMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.AddToPlaylistMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.AvailableOfflineMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.CopyMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.DeletePermanentlyMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.DisputeTakeDownMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.DownloadMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.EditMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.FavouriteMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.GetLinkMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.HideMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.InfoMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.LabelMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.LeaveShareMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.ManageLinkMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.ManageShareFolderMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.MoveMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.OpenWithMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.RemoveFavouriteMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.RemoveLinkMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.RemoveShareMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.RenameMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.RestoreMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.SaveToMegaMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.SendToChatMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.ShareFolderMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.ShareMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.SyncMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.TrashMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.UnhideMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.VerifyMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.VersionsMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.ViewInFolderMenuAction
import mega.privacy.android.core.nodecomponents.model.NodeActionState
import mega.privacy.android.core.nodecomponents.model.ZipFileTypedNode
import mega.privacy.android.core.nodecomponents.policy.builtInNodeSourceUiPolicyRegistry
import mega.privacy.android.core.nodecomponents.sheet.changelabel.ChangeLabelBottomSheet
import mega.privacy.android.core.nodecomponents.sheet.changelabel.ChangeLabelBottomSheetMultiple
import mega.privacy.android.domain.entity.ShareData
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeShareContentUri
import mega.privacy.android.domain.entity.node.NodeNameCollisionType
import mega.privacy.android.domain.entity.node.NodeNameCollisionsResult
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.publiclink.PublicLinkFile
import mega.privacy.android.domain.entity.texteditor.TextEditorMode
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.GetLocalFilePathUseCase
import mega.privacy.android.domain.usecase.IsHiddenNodesOnboardedUseCase
import mega.privacy.android.domain.usecase.UpdateNodeFavoriteUseCase
import mega.privacy.android.domain.usecase.UpdateNodeSensitiveUseCase
import mega.privacy.android.domain.usecase.chat.GetNodeToAttachUseCase
import mega.privacy.android.domain.usecase.favourites.GetOfflineFileUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.file.GetFileUriUseCase
import mega.privacy.android.domain.usecase.mediaplayer.MegaApiHttpServerIsRunningUseCase
import mega.privacy.android.domain.usecase.mediaplayer.MegaApiHttpServerStartUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.node.CheckNodesNameCollisionUseCase
import mega.privacy.android.domain.usecase.node.ExportNodeUseCase
import mega.privacy.android.domain.usecase.node.GetNodePreviewFileUseCase
import mega.privacy.android.domain.usecase.node.IsNodeDeletedFromBackupsUseCase
import mega.privacy.android.domain.usecase.offline.GetOfflineNodeInformationByNodeIdUseCase
import mega.privacy.android.domain.usecase.offline.RemoveOfflineNodeUseCase
import mega.privacy.android.domain.usecase.transfers.offline.CancelAndDeleteOfflineDownloadUseCase
import mega.privacy.android.domain.usecase.shares.GetNodeShareDataUseCase
import mega.privacy.android.domain.usecase.streaming.GetStreamingUriStringForNode
import mega.privacy.android.feature_flags.AppFeatures
import mega.privacy.android.navigation.MegaNavigator
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.CopyNavKey
import mega.privacy.android.navigation.destination.FileInfoNavKey
import mega.privacy.android.navigation.destination.ImportNavKey
import mega.privacy.android.navigation.destination.LegacyTextEditorNavKey
import mega.privacy.android.navigation.destination.MoveNavKey
import mega.privacy.android.navigation.destination.OfflineInfoNavKey
import mega.privacy.android.navigation.destination.ShareLinkNavKey
import mega.privacy.android.shared.nodes.dialog.batchrename.BatchRenameDialogNavKey
import mega.privacy.android.shared.nodes.dialog.batchrename.BatchRenameLaunchSourceHolder
import mega.privacy.android.shared.nodes.dialog.removelink.RemoveNodeLinkDialogNavKey
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt
import mega.privacy.android.navigation.destination.SyncNewFolderNavKey
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.NullSource
import org.mockito.ArgumentMatchers.anyBoolean
import org.mockito.ArgumentMatchers.anyList
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class NodeActionClickHandlerTest {

    companion object {
        @JvmField
        @RegisterExtension
        val analyticsExtension = AnalyticsTestExtension()

        /**
         * Reads the constants from the companion with reflection, so that a new built-in node source
         * is also checked by the tests that use this list.
         */
        @JvmStatic
        private fun builtInNodeSourceTypes(): List<NodeSourceType> =
            NodeSourceType.Companion::class.java.declaredMethods
                .filter { it.parameterCount == 0 && it.returnType == NodeSourceType::class.java }
                .map { it.invoke(NodeSourceType.Companion) as NodeSourceType }
    }

    private val testScope = TestScope(UnconfinedTestDispatcher())
    private val mockContext = mock<Context>()
    private val mockNavigationHandler = mock<NavigationHandler>()
    private val mockMegaNavigator = mock<MegaNavigator>()
    private val mockViewModel = mock<NodeOptionsActionViewModel>()
    private val mockNodeHandlesToJsonMapper = mock<NodeHandlesToJsonMapper>()
    private val mockCheckNodesNameCollisionUseCase = mock<CheckNodesNameCollisionUseCase>()
    private val mockIsHiddenNodesOnboardedUseCase = mock<IsHiddenNodesOnboardedUseCase>()
    private val mockRemoveOfflineNodeUseCase = mock<RemoveOfflineNodeUseCase>()
    private val mockCancelAndDeleteOfflineDownloadUseCase = mock<CancelAndDeleteOfflineDownloadUseCase>()
    private val mockGetNodeToAttachUseCase = mock<GetNodeToAttachUseCase>()
    private val mockGetFileUriUseCase = mock<GetFileUriUseCase>()
    private val mockGetNodePreviewFileUseCase = mock<GetNodePreviewFileUseCase>()
    private val mockHttpServerStartUseCase = mock<MegaApiHttpServerStartUseCase>()
    private val mockHttpServerIsRunningUseCase = mock<MegaApiHttpServerIsRunningUseCase>()
    private val mockGetStreamingUriStringForNode = mock<GetStreamingUriStringForNode>()
    private val mockGetFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase> {
        onBlocking { invoke(ApiFeatures.OfflineDownloadInProgressState) } doReturn true
    }
    private val mockGetLocalFilePathUseCase = mock<GetLocalFilePathUseCase>()
    private val mockExportNodeUseCase = mock<ExportNodeUseCase>()
    private val mockGetNodeShareDataUseCase = mock<GetNodeShareDataUseCase>()
    private val mockGetOfflineNodeInformationByNodeIdUseCase =
        mock<GetOfflineNodeInformationByNodeIdUseCase>()
    private val mockGetOfflineFileUseCase = mock<GetOfflineFileUseCase>()
    private val mockNodeShareContentUrisIntentMapper = mock<NodeShareContentUrisIntentMapper>()
    private val mockMonitorConnectivityUseCase = mock<MonitorConnectivityUseCase>()
    private val mockUpdateNodeSensitiveUseCase = mock<UpdateNodeSensitiveUseCase>()
    private val mockUpdateNodeFavoriteUseCase = mock<UpdateNodeFavoriteUseCase>()

    private val mockFileNode = mock<TypedFileNode> {
        on { id } doReturn NodeId(123L)
        on { parentId } doReturn NodeId(789L)
        on { name } doReturn "filename"
    }

    private val mockFolderNode = mock<TypedFolderNode> {
        on { id } doReturn NodeId(456L)
        on { parentId } doReturn NodeId(999L)
        on { name } doReturn "foldername"
    }

    private val mockVersionsLauncher = mock<ActivityResultLauncher<Long>>()
    private val mockVersionsComposeLauncher = mock<ActivityResultLauncher<Long>>()
    private val mockMoveLauncher = mock<ActivityResultLauncher<LongArray>>()
    private val mockCopyLauncher = mock<ActivityResultLauncher<LongArray>>()
    private val mockPublicCopyLauncher = mock<ActivityResultLauncher<LongArray>>()
    private val mockSendToChatLauncher = mock<ActivityResultLauncher<LongArray>>()
    private val mockHiddenNodesOnboardingLauncher = mock<ActivityResultLauncher<Boolean>>()
    private val isNodeDeletedFromBackupsUseCase = mock<IsNodeDeletedFromBackupsUseCase>()
    private val mockAddToAlbumLauncher = mock<ActivityResultLauncher<Pair<Array<Long>, Int>>>()
    private val mockVideoToPlaylistLauncher = mock<ActivityResultLauncher<Long>>()

    private val mockSingleNodeActionProvider = SingleNodeActionProvider(
        viewModel = mockViewModel,
        context = mockContext,
        coroutineScope = testScope,
        postMessage = { },
        megaNavigator = mockMegaNavigator,
        navigationHandler = mockNavigationHandler,
        moveLauncher = mockMoveLauncher,
        copyLauncher = mockCopyLauncher,
        publicCopyLauncher = mockPublicCopyLauncher,
        sendToChatLauncher = mockSendToChatLauncher,
        hiddenNodesOnboardingLauncher = mockHiddenNodesOnboardingLauncher,
        versionsLauncher = mockVersionsLauncher,
        versionsComposeLauncher = mockVersionsComposeLauncher,
        addToAlbumLauncher = mockAddToAlbumLauncher,
        videoToPlaylistLauncher = mockVideoToPlaylistLauncher
    )

    private val mockSingleNodeActionProviderNoHandler = SingleNodeActionProvider(
        viewModel = mockViewModel,
        context = mockContext,
        coroutineScope = testScope,
        postMessage = { },
        megaNavigator = mockMegaNavigator,
        navigationHandler = null,
        moveLauncher = mockMoveLauncher,
        copyLauncher = mockCopyLauncher,
        publicCopyLauncher = mockPublicCopyLauncher,
        sendToChatLauncher = mockSendToChatLauncher,
        hiddenNodesOnboardingLauncher = mockHiddenNodesOnboardingLauncher,
        versionsLauncher = mockVersionsLauncher,
        versionsComposeLauncher = mockVersionsComposeLauncher,
        addToAlbumLauncher = mockAddToAlbumLauncher,
        videoToPlaylistLauncher = mockVideoToPlaylistLauncher
    )

    private val mockMultipleNodesActionProvider = MultipleNodesActionProvider(
        viewModel = mockViewModel,
        context = mockContext,
        coroutineScope = testScope,
        postMessage = { },
        megaNavigator = mockMegaNavigator,
        navigationHandler = mockNavigationHandler,
        moveLauncher = mockMoveLauncher,
        copyLauncher = mockCopyLauncher,
        publicCopyLauncher = mockPublicCopyLauncher,
        sendToChatLauncher = mockSendToChatLauncher,
        hiddenNodesOnboardingLauncher = mockHiddenNodesOnboardingLauncher,
        addToAlbumLauncher = mockAddToAlbumLauncher
    )

    private val mockMultipleNodesActionProviderNoHandler = MultipleNodesActionProvider(
        viewModel = mockViewModel,
        context = mockContext,
        coroutineScope = testScope,
        postMessage = { },
        megaNavigator = mockMegaNavigator,
        navigationHandler = null,
        moveLauncher = mockMoveLauncher,
        copyLauncher = mockCopyLauncher,
        publicCopyLauncher = mockPublicCopyLauncher,
        sendToChatLauncher = mockSendToChatLauncher,
        hiddenNodesOnboardingLauncher = mockHiddenNodesOnboardingLauncher,
        addToAlbumLauncher = mockAddToAlbumLauncher
    )

    @BeforeEach
    fun setUp() {
        // Reset mocks
        whenever(mockViewModel.uiState).thenReturn(MutableStateFlow(NodeActionState()))
        whenever(mockNodeHandlesToJsonMapper(any<List<Long>>())).thenReturn("test-json")
        whenever(mockNodeHandlesToJsonMapper(any<String>())).thenReturn(listOf())
        mockCheckNodesNameCollisionUseCase.stub {
            on { invoke(any(), any()) } doReturn NodeNameCollisionsResult(
                noConflictNodes = emptyMap(),
                conflictNodes = emptyMap(),
                type = NodeNameCollisionType.RESTORE
            )
        }
        mockIsHiddenNodesOnboardedUseCase.stub {
            on { invoke() } doReturn false
        }
        mockViewModel.stub {
            on { isOnboarding() } doReturn false
        }
    }

    @AfterEach
    fun resetMocks() {
        reset(
            mockContext,
            mockNavigationHandler,
            mockMegaNavigator,
            mockViewModel,
            mockNodeHandlesToJsonMapper,
            mockCheckNodesNameCollisionUseCase,
            mockIsHiddenNodesOnboardedUseCase,
            mockRemoveOfflineNodeUseCase,
            mockGetNodeToAttachUseCase,
            mockGetFileUriUseCase,
            mockGetNodePreviewFileUseCase,
            mockHttpServerStartUseCase,
            mockHttpServerIsRunningUseCase,
            mockGetStreamingUriStringForNode,
            mockGetFeatureFlagValueUseCase,
            mockGetLocalFilePathUseCase,
            mockExportNodeUseCase,
            mockUpdateNodeSensitiveUseCase,
            mockUpdateNodeFavoriteUseCase,
            mockVersionsLauncher,
            mockVersionsComposeLauncher,
            mockMoveLauncher,
            mockCopyLauncher,
            mockPublicCopyLauncher,
            mockSendToChatLauncher,
            mockHiddenNodesOnboardingLauncher,
            mockGetNodeShareDataUseCase,
            mockAddToAlbumLauncher
        )
    }

    // VersionsAction Tests
    @Test
    fun `test VersionsAction canHandle returns true for VersionsMenuAction`() {
        val action = VersionsActionClickHandler(mockGetFeatureFlagValueUseCase)
        val menuAction = mock<VersionsMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test VersionsAction canHandle returns false for other actions`() {
        val action = VersionsActionClickHandler(mockGetFeatureFlagValueUseCase)
        val otherAction = mock<CopyMenuAction>()

        assertThat(action.canHandle(otherAction)).isFalse()
    }

    @Test
    fun `test that VersionsAction handle launches the compose launcher when the flag is enabled`() =
        runTest {
            whenever(mockGetFeatureFlagValueUseCase(AppFeatures.VersionsFileComposeUI))
                .thenReturn(true)
            val action = VersionsActionClickHandler(mockGetFeatureFlagValueUseCase)

            action.handle(mock<VersionsMenuAction>(), mockFileNode, mockSingleNodeActionProvider)

            verify(mockVersionsComposeLauncher).launch(123L)
            verifyNoInteractions(mockVersionsLauncher)
        }

    @Test
    fun `test that VersionsAction handle launches the legacy launcher when the flag is disabled`() =
        runTest {
            whenever(mockGetFeatureFlagValueUseCase(AppFeatures.VersionsFileComposeUI))
                .thenReturn(false)
            val action = VersionsActionClickHandler(mockGetFeatureFlagValueUseCase)

            action.handle(mock<VersionsMenuAction>(), mockFileNode, mockSingleNodeActionProvider)

            verify(mockVersionsLauncher).launch(123L)
            verifyNoInteractions(mockVersionsComposeLauncher)
        }

    @Test
    fun `test that VersionsAction handle launches the legacy launcher when the flag read fails`() =
        runTest {
            whenever(mockGetFeatureFlagValueUseCase(AppFeatures.VersionsFileComposeUI))
                .thenThrow(RuntimeException("flag read failed"))
            val action = VersionsActionClickHandler(mockGetFeatureFlagValueUseCase)

            action.handle(mock<VersionsMenuAction>(), mockFileNode, mockSingleNodeActionProvider)

            verify(mockVersionsLauncher).launch(123L)
            verifyNoInteractions(mockVersionsComposeLauncher)
        }

    // MoveAction Tests
    @Test
    fun `test MoveAction canHandle returns true for MoveMenuAction`() {
        val action = MoveActionClickHandler()
        val menuAction = mock<MoveMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test MoveAction single node handle calls moveLauncher with correct node id`() {
        val action = MoveActionClickHandler()
        val menuAction = mock<MoveMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockMoveLauncher).launch(longArrayOf(123L))
    }

    @Test
    fun `test MoveAction multiple nodes handle calls moveLauncher with correct node ids`() {
        val action = MoveActionClickHandler()
        val menuAction = mock<MoveMenuAction>()
        val nodes = listOf(mockFileNode, mockFolderNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        verify(mockMoveLauncher).launch(longArrayOf(123L, 456L))
    }

    // CopyAction Tests
    @Test
    fun `test CopyAction canHandle returns true for CopyMenuAction`() {
        val action = CopyActionClickHandler()
        val menuAction = mock<CopyMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test CopyAction single node handle calls copyLauncher with correct node id`() {
        val action = CopyActionClickHandler()
        val menuAction = mock<CopyMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockCopyLauncher).launch(longArrayOf(123L))
    }

    @Test
    fun `test CopyAction multiple nodes handle calls copyLauncher with correct node ids`() {
        val action = CopyActionClickHandler()
        val menuAction = mock<CopyMenuAction>()
        val nodes = listOf(mockFileNode, mockFolderNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        verify(mockCopyLauncher).launch(longArrayOf(123L, 456L))
    }

    @Test
    fun `test CopyAction single node navigates to CopyNavKey when cloud explorer enabled`() {
        whenever(mockViewModel.uiState).thenReturn(
            MutableStateFlow(NodeActionState(isCloudExplorerAvailable = true))
        )
        val action = CopyActionClickHandler()
        val menuAction = mock<CopyMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockNavigationHandler).navigate(CopyNavKey(nodeIds = listOf(NodeId(123L))))
    }

    @Test
    fun `test CopyAction multiple nodes navigates to CopyNavKey when cloud explorer enabled`() {
        whenever(mockViewModel.uiState).thenReturn(
            MutableStateFlow(NodeActionState(isCloudExplorerAvailable = true))
        )
        val action = CopyActionClickHandler()
        val menuAction = mock<CopyMenuAction>()
        val nodes = listOf(mockFileNode, mockFolderNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        verify(mockNavigationHandler).navigate(
            CopyNavKey(
                nodeIds = listOf(
                    NodeId(123L),
                    NodeId(456L)
                )
            )
        )
    }

    @Test
    fun `test CopyAction uses copyLauncher when cloud explorer enabled but navigationHandler is null`() {
        whenever(mockViewModel.uiState).thenReturn(
            MutableStateFlow(NodeActionState(isCloudExplorerAvailable = true))
        )
        val action = CopyActionClickHandler()
        val menuAction = mock<CopyMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProviderNoHandler)

        verify(mockCopyLauncher).launch(longArrayOf(123L))
    }

    @Test
    fun `test MoveAction single node navigates to MoveNavKey with the node parent when cloud explorer enabled`() {
        whenever(mockViewModel.uiState).thenReturn(
            MutableStateFlow(NodeActionState(isCloudExplorerAvailable = true))
        )
        val action = MoveActionClickHandler()
        val menuAction = mock<MoveMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockNavigationHandler).navigate(
            MoveNavKey(nodeIds = listOf(NodeId(123L)), disabledTargetId = NodeId(789L))
        )
    }

    @Test
    fun `test MoveAction multiple nodes navigates to MoveNavKey with the first node parent when cloud explorer enabled`() {
        whenever(mockViewModel.uiState).thenReturn(
            MutableStateFlow(NodeActionState(isCloudExplorerAvailable = true))
        )
        val action = MoveActionClickHandler()
        val menuAction = mock<MoveMenuAction>()
        val nodes = listOf(mockFileNode, mockFolderNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        verify(mockNavigationHandler).navigate(
            MoveNavKey(
                nodeIds = listOf(NodeId(123L), NodeId(456L)),
                disabledTargetId = NodeId(789L),
            )
        )
    }

    @Test
    fun `test MoveAction uses moveLauncher when cloud explorer enabled but navigationHandler is null`() {
        whenever(mockViewModel.uiState).thenReturn(
            MutableStateFlow(NodeActionState(isCloudExplorerAvailable = true))
        )
        val action = MoveActionClickHandler()
        val menuAction = mock<MoveMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProviderNoHandler)

        verify(mockMoveLauncher).launch(longArrayOf(123L))
    }

    // SaveToMegaAction Tests
    @Test
    fun `test SaveToMegaAction single node navigates to ImportNavKey when cloud explorer enabled`() {
        whenever(mockViewModel.uiState).thenReturn(
            MutableStateFlow(NodeActionState(isLoggedIn = true, isCloudExplorerAvailable = true))
        )
        val action = saveToMegaActionClickHandler()
        val menuAction = mock<SaveToMegaMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockNavigationHandler).navigate(ImportNavKey(nodeIds = listOf(NodeId(123L))))
        verify(mockCopyLauncher, never()).launch(any())
    }

    @Test
    fun `test SaveToMegaAction multiple nodes navigates to ImportNavKey when cloud explorer enabled`() {
        whenever(mockViewModel.uiState).thenReturn(
            MutableStateFlow(NodeActionState(isLoggedIn = true, isCloudExplorerAvailable = true))
        )
        val action = saveToMegaActionClickHandler()
        val menuAction = mock<SaveToMegaMenuAction>()
        val nodes = listOf(mockFileNode, mockFolderNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        verify(mockNavigationHandler).navigate(
            ImportNavKey(nodeIds = listOf(NodeId(123L), NodeId(456L)))
        )
        verify(mockCopyLauncher, never()).launch(any())
    }

    @Test
    fun `test SaveToMegaAction canHandle returns true for SaveToMegaMenuAction`() {
        val action = saveToMegaActionClickHandler()
        val menuAction = mock<SaveToMegaMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test SaveToMegaAction launches copyLauncher when logged in`() {
        whenever(mockViewModel.uiState).thenReturn(
            MutableStateFlow(NodeActionState(isLoggedIn = true))
        )
        val action = saveToMegaActionClickHandler()
        val menuAction = mock<SaveToMegaMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockCopyLauncher).launch(longArrayOf(123L))
        verify(mockViewModel, never()).triggerLoginRequiredEvent()
    }

    @Test
    fun `test SaveToMegaAction triggers login required when not logged in`() {
        whenever(mockViewModel.uiState).thenReturn(
            MutableStateFlow(NodeActionState(isLoggedIn = false))
        )
        val action = saveToMegaActionClickHandler()
        val menuAction = mock<SaveToMegaMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockViewModel).triggerLoginRequiredEvent()
        verify(mockCopyLauncher, never()).launch(any())
        verify(mockPublicCopyLauncher, never()).launch(any())
    }

    @Test
    fun `test SaveToMegaAction routes a PublicLinkFile through publicCopyLauncher`() {
        whenever(mockViewModel.uiState).thenReturn(
            MutableStateFlow(NodeActionState(isLoggedIn = true))
        )
        val action = saveToMegaActionClickHandler()
        val menuAction = mock<SaveToMegaMenuAction>()
        val publicNode = mock<PublicLinkFile> {
            on { id } doReturn NodeId(789L)
        }

        action.handle(menuAction, publicNode, mockSingleNodeActionProvider)

        verify(mockPublicCopyLauncher).launch(longArrayOf(789L))
        verify(mockCopyLauncher, never()).launch(any())
    }

    @Test
    fun `test SaveToMegaAction multi-node always uses copyLauncher even with PublicLinkFile in the list`() {
        // Multi-select is not exposed for public-link sources (their menus are
        // single-item only), but defensively confirm that the multi-node path
        // never routes to publicCopyLauncher even if a PublicLinkFile somehow
        // ends up in the list.
        whenever(mockViewModel.uiState).thenReturn(
            MutableStateFlow(NodeActionState(isLoggedIn = true))
        )
        val action = saveToMegaActionClickHandler()
        val menuAction = mock<SaveToMegaMenuAction>()
        val publicNode = mock<PublicLinkFile> {
            on { id } doReturn NodeId(789L)
        }
        val nodes = listOf(publicNode, mockFileNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        verify(mockCopyLauncher).launch(longArrayOf(789L, 123L))
        verify(mockPublicCopyLauncher, never()).launch(any())
    }

    @Test
    fun `test CopyAction does not branch on PublicLinkFile and uses copyLauncher`() {
        // Copy is exposed only for owned-node source types (no FILE_LINK menu entry)
        // so the handler intentionally does not differentiate. PublicLinkFile is
        // routed through the regular copyLauncher just like an owned file would
        // be — the public-link copy path lives on SaveToMegaActionClickHandler
        // / publicCopyLauncher instead.
        val action = CopyActionClickHandler()
        val menuAction = mock<CopyMenuAction>()
        val publicNode = mock<PublicLinkFile> {
            on { id } doReturn NodeId(789L)
        }

        action.handle(menuAction, publicNode, mockSingleNodeActionProvider)

        verify(mockCopyLauncher).launch(longArrayOf(789L))
        verify(mockPublicCopyLauncher, never()).launch(any())
    }

    @Test
    fun `test CopyAction routes an owned node through copyLauncher`() {
        val action = CopyActionClickHandler()
        val menuAction = mock<CopyMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockCopyLauncher).launch(longArrayOf(123L))
        verify(mockPublicCopyLauncher, never()).launch(any())
    }

    // ShareFolderAction Tests
    @Test
    fun `test ShareFolderAction canHandle returns true for ShareFolderMenuAction`() {
        val action = ShareFolderActionClickHandler()
        val menuAction = mock<ShareFolderMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test ShareFolderAction single node handle calls verifyShareFolderAction`() {
        val action = ShareFolderActionClickHandler()
        val menuAction = mock<ShareFolderMenuAction>()

        action.handle(menuAction, mockFolderNode, mockSingleNodeActionProvider)

        verify(mockViewModel).verifyShareFolderAction(mockFolderNode)
    }

    @Test
    fun `test ShareFolderAction multiple nodes handle calls verifyShareFolderAction with nodes list`() {
        val action = ShareFolderActionClickHandler()
        val menuAction = mock<ShareFolderMenuAction>()
        val nodes = listOf(mockFolderNode, mockFileNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        verify(mockViewModel).verifyShareFolderAction(nodes)
    }

    // RestoreAction Tests
    @Test
    fun `test RestoreAction canHandle returns true for RestoreMenuAction`() = runTest {
        val action = RestoreActionClickHandler(
            mockCheckNodesNameCollisionUseCase,
            isNodeDeletedFromBackupsUseCase
        )
        val menuAction = mock<RestoreMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test RestoreAction single node handle calls checkNodesNameCollisionUseCase`() = runTest {
        val action = RestoreActionClickHandler(
            mockCheckNodesNameCollisionUseCase,
            isNodeDeletedFromBackupsUseCase
        )
        val menuAction = mock<RestoreMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockCheckNodesNameCollisionUseCase).invoke(
            mapOf(123L to -1L),
            NodeNameCollisionType.RESTORE
        )
    }

    @Test
    fun `test RestoreAction multiple nodes handle calls checkNodesNameCollisionUseCase with all nodes`() =
        runTest {
            val action = RestoreActionClickHandler(
                mockCheckNodesNameCollisionUseCase,
                isNodeDeletedFromBackupsUseCase
            )
            val menuAction = mock<RestoreMenuAction>()
            val nodes = listOf(mockFileNode, mockFolderNode)
            whenever(isNodeDeletedFromBackupsUseCase(any())).thenReturn(false)
            action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

            verify(mockCheckNodesNameCollisionUseCase).invoke(
                mapOf(123L to -1L, 456L to -1L),
                NodeNameCollisionType.RESTORE
            )
        }

    // SendToChatAction Tests
    @Test
    fun `test SendToChatAction canHandle returns true for SendToChatMenuAction`() {
        val action = SendToChatActionClickHandler(mockGetNodeToAttachUseCase)
        val menuAction = mock<SendToChatMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test SendToChatAction single node handle calls getNodeToAttachUseCase and sendToChatLauncher for TypedFileNode`() =
        runTest {
            val action = SendToChatActionClickHandler(mockGetNodeToAttachUseCase)
            val menuAction = mock<SendToChatMenuAction>()
            val mockTypedNode = mock<TypedFileNode> {
                on { id } doReturn NodeId(123L)
            }

            whenever(mockGetNodeToAttachUseCase(mockTypedNode)).thenReturn(mockTypedNode)

            action.handle(menuAction, mockTypedNode, mockSingleNodeActionProvider)

            verify(mockGetNodeToAttachUseCase).invoke(mockTypedNode)
            verify(mockSingleNodeActionProvider.sendToChatLauncher).launch(longArrayOf(123L))
        }

    @Test
    fun `test SendToChatAction single node handle does not call sendToChatLauncher for non-TypedFileNode`() =
        runTest {
            val action = SendToChatActionClickHandler(mockGetNodeToAttachUseCase)
            val menuAction = mock<SendToChatMenuAction>()

            action.handle(menuAction, mockFolderNode, mockSingleNodeActionProvider)

            verify(mockGetNodeToAttachUseCase, never()).invoke(any())
            verify(mockSingleNodeActionProvider.sendToChatLauncher, never()).launch(any())
        }

    @Test
    fun `test SendToChatAction single node handle does not call sendToChatLauncher when getNodeToAttachUseCase returns null`() =
        runTest {
            val action = SendToChatActionClickHandler(mockGetNodeToAttachUseCase)
            val menuAction = mock<SendToChatMenuAction>()

            whenever(mockGetNodeToAttachUseCase(mockFileNode)).thenReturn(null)

            action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

            verify(mockGetNodeToAttachUseCase).invoke(mockFileNode)
            verify(mockSingleNodeActionProvider.sendToChatLauncher, never()).launch(any())
        }

    @Test
    fun `test SendToChatAction multiple nodes handle calls sendToChatLauncher with all node ids`() {
        val action = SendToChatActionClickHandler(mockGetNodeToAttachUseCase)
        val menuAction = mock<SendToChatMenuAction>()
        val nodes = listOf(mockFileNode, mockFolderNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        verify(mockMultipleNodesActionProvider.sendToChatLauncher).launch(longArrayOf(123L, 456L))
    }

    // OpenWithAction Tests
    @Test
    fun `test OpenWithAction canHandle returns true for OpenWithMenuAction`() {
        val action = OpenWithActionClickHandler(
            mockGetFileUriUseCase,
            mockGetNodePreviewFileUseCase,
            mockHttpServerStartUseCase,
            mockHttpServerIsRunningUseCase,
            mockGetStreamingUriStringForNode
        )
        val menuAction = mock<OpenWithMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test OpenWithAction single node handle calls downloadNodeForPreview for non-TypedFileNode`() =
        runTest {
            val action = OpenWithActionClickHandler(
                mockGetFileUriUseCase,
                mockGetNodePreviewFileUseCase,
                mockHttpServerStartUseCase,
                mockHttpServerIsRunningUseCase,
                mockGetStreamingUriStringForNode
            )
            val menuAction = mock<OpenWithMenuAction>()

            action.handle(menuAction, mockFolderNode, mockSingleNodeActionProvider)

            // For non-TypedFileNode, it should log an error but not call downloadNodeForPreview
            verify(mockViewModel, never()).downloadNodeForPreview(anyBoolean())
        }

    @Test
    fun `test OpenWithAction multiple nodes handle calls downloadNodeForPreview`() {
        val action = OpenWithActionClickHandler(
            mockGetFileUriUseCase,
            mockGetNodePreviewFileUseCase,
            mockHttpServerStartUseCase,
            mockHttpServerIsRunningUseCase,
            mockGetStreamingUriStringForNode
        )
        val menuAction = mock<OpenWithMenuAction>()
        val nodes = listOf(mockFileNode, mockFolderNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        verify(mockViewModel).downloadNodeForPreview(true)
    }

    // DownloadAction Tests
    @Test
    fun `test DownloadAction canHandle returns true for DownloadMenuAction`() {
        val action = downloadActionClickHandler()
        val menuAction = mock<DownloadMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test DownloadAction single node handle calls downloadNode`() {
        val action = downloadActionClickHandler()
        val menuAction = mock<DownloadMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockViewModel).downloadNode(withStartMessage = false)
    }

    @Test
    fun `test that DownloadAction single node handle calls downloadZipFile when the node is a zip file node`() {
        val action = downloadActionClickHandler()
        val menuAction = mock<DownloadMenuAction>()
        val zipNode = ZipFileTypedNode(File("archive.zip"))

        action.handle(menuAction, zipNode, mockSingleNodeActionProvider)

        verify(mockViewModel).downloadZipFile(node = zipNode, withStartMessage = false)
        verify(mockViewModel, never()).downloadNode(withStartMessage = false)
    }

    @Test
    fun `test that builtInNodeSourceTypes returns the built-in node sources`() {
        assertThat(builtInNodeSourceTypes()).containsAtLeast(
            NodeSourceType.CLOUD_DRIVE,
            NodeSourceType.MEDIA_PLAYER_ZIP_FILE,
        )
    }

    @ParameterizedTest(name = "node source {0}")
    @MethodSource("builtInNodeSourceTypes")
    @NullSource
    fun `test that DownloadAction single node handle calls downloadZipFile when the node is a zip file node from any node source`(
        source: NodeSourceType?,
    ) {
        val action = downloadActionClickHandler()
        val menuAction = mock<DownloadMenuAction>()
        val zipNode = ZipFileTypedNode(File("archive.zip"))
        whenever(mockViewModel.getNodeSourceType()).thenReturn(source)

        action.handle(menuAction, zipNode, mockSingleNodeActionProvider)

        verify(mockViewModel).downloadZipFile(node = zipNode, withStartMessage = false)
        verify(mockViewModel, never()).downloadNode(any())
    }

    @Test
    fun `test that DownloadAction single node handle calls downloadNode when the zip file source node is not a zip file node`() {
        val action = downloadActionClickHandler()
        val menuAction = mock<DownloadMenuAction>()
        whenever(mockViewModel.getNodeSourceType()).thenReturn(NodeSourceType.MEDIA_PLAYER_ZIP_FILE)

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockViewModel).downloadNode(withStartMessage = false)
        verify(mockViewModel, never()).downloadZipFile(any(), any())
    }

    @Test
    fun `test DownloadAction multiple nodes handle calls downloadNode`() {
        val action = downloadActionClickHandler()
        val menuAction = mock<DownloadMenuAction>()
        val nodes = listOf(mockFileNode, mockFolderNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        verify(mockViewModel).downloadNode(withStartMessage = false)
    }

    // AvailableOfflineAction Tests
    @Test
    fun `test AvailableOfflineAction canHandle returns true for AvailableOfflineMenuAction`() {
        val action = AvailableOfflineActionClickHandler()
        val menuAction = mock<AvailableOfflineMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test AvailableOfflineAction single node handle calls downloadNodesForOffline when node is not available offline`() =
        runTest {
            val action = AvailableOfflineActionClickHandler()
            val menuAction = mock<AvailableOfflineMenuAction>()
            val nodeNotOffline = mock<TypedFileNode> {
                on { id } doReturn NodeId(123L)
                on { isAvailableOffline } doReturn false
            }

            action.handle(menuAction, nodeNotOffline, mockSingleNodeActionProvider)

            verify(mockViewModel).downloadNodesForOffline(
                nodes = listOf(nodeNotOffline),
                withStartMessage = false,
            )
        }

    @Test
    fun `test AvailableOfflineAction multiple nodes handle calls downloadNodesForOffline`() {
        val action = AvailableOfflineActionClickHandler()
        val menuAction = mock<AvailableOfflineMenuAction>()
        val nodes = listOf(mockFileNode, mockFolderNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        verify(mockViewModel).downloadNodesForOffline(
            nodes = nodes,
            withStartMessage = false,
        )
    }

    @Test
    fun `test that RemoveOfflineAction cancels the offline download of the node before removing it`() =
        runTest {
            val action = removeOfflineActionClickHandler()
            val menuAction = mock<AvailableOfflineMenuAction>()
            val node = mock<TypedFileNode> {
                on { id } doReturn NodeId(123L)
                on { isAvailableOffline } doReturn false
            }

            action.handle(menuAction, node, mockSingleNodeActionProvider)

            inOrder(mockCancelAndDeleteOfflineDownloadUseCase, mockRemoveOfflineNodeUseCase) {
                verify(mockCancelAndDeleteOfflineDownloadUseCase).invoke(node)
                verify(mockRemoveOfflineNodeUseCase).invoke(node.id)
            }
        }

    @Test
    fun `test RemoveOfflineAction single node handle calls removeOfflineNodeUseCase when node is available offline`() =
        runTest {
            val action = removeOfflineActionClickHandler()
            val menuAction = mock<AvailableOfflineMenuAction>()
            val nodeOffline = mock<TypedFileNode> {
                on { id } doReturn NodeId(123L)
                on { isAvailableOffline } doReturn true
            }

            action.handle(menuAction, nodeOffline, mockSingleNodeActionProvider)

            verify(mockRemoveOfflineNodeUseCase).invoke(NodeId(123L))
        }

    @Test
    fun `test RemoveOfflineAction multiple node handle calls removeOfflineNodeUseCase for all the nodes`() =
        runTest {
            val action = removeOfflineActionClickHandler()
            val menuAction = mock<AvailableOfflineMenuAction>()
            val node1 = mock<TypedFileNode> {
                on { id } doReturn NodeId(123L)
                on { isAvailableOffline } doReturn false
            }
            val node2 = mock<TypedFileNode> {
                on { id } doReturn NodeId(456L)
                on { isAvailableOffline } doReturn true
            }

            action.handle(menuAction, listOf(node1, node2), mockMultipleNodesActionProvider)

            verify(mockRemoveOfflineNodeUseCase).invoke(node1.id)
            verify(mockRemoveOfflineNodeUseCase).invoke(node2.id)
        }

    // HideAction Tests
    @Test
    fun `test HideAction canHandle returns true for HideMenuAction`() {
        val action = HideActionClickHandler(mockIsHiddenNodesOnboardedUseCase)
        val menuAction = mock<HideMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test HideAction single node handle calls isHiddenNodesOnboardedUseCase and isOnboarding`() =
        runTest {
            val action = HideActionClickHandler(mockIsHiddenNodesOnboardedUseCase)
            val menuAction = mock<HideMenuAction>()

            action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

            verify(mockIsHiddenNodesOnboardedUseCase).invoke()
            verify(mockViewModel).isOnboarding()
        }

    @Test
    fun `test HideAction multiple nodes handle calls isHiddenNodesOnboardedUseCase and isOnboarding`() =
        runTest {
            val action = HideActionClickHandler(mockIsHiddenNodesOnboardedUseCase)
            val menuAction = mock<HideMenuAction>()
            val nodes = listOf(mockFileNode, mockFolderNode)

            action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

            verify(mockIsHiddenNodesOnboardedUseCase).invoke()
            verify(mockViewModel).isOnboarding()
        }

    // RenameNodeAction Tests
    @Test
    fun `test RenameNodeAction canHandle returns true for RenameMenuAction`() {
        val action = RenameNodeActionClickHandler(BatchRenameLaunchSourceHolder())
        val menuAction = mock<RenameMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test RenameNodeAction handle calls handleRenameNodeRequest`() {
        val action = RenameNodeActionClickHandler(BatchRenameLaunchSourceHolder())
        val menuAction = mock<RenameMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockViewModel).handleRenameNodeRequest(NodeId(123L))
    }

    // MoveToRubbishBinAction Tests
    @Test
    fun `test MoveToRubbishBinAction canHandle returns true for TrashMenuAction`() {
        val action = MoveToRubbishBinActionClickHandler(mockNodeHandlesToJsonMapper)
        val menuAction = mock<TrashMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test MoveToRubbishBinAction single node handle calls nodeHandlesToJsonMapper and navigate`() =
        runTest {
            val action = MoveToRubbishBinActionClickHandler(mockNodeHandlesToJsonMapper)
            val menuAction = mock<TrashMenuAction>()

            action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

            verify(mockNodeHandlesToJsonMapper).invoke(listOf(123L))
            verify(mockSingleNodeActionProvider.viewModel).navigateWithNavKey(
                MoveToRubbishOrDeleteDialogArgs(
                    isInRubbish = false,
                    nodeHandles = listOf(123L)
                )
            )
        }

    @Test
    fun `test MoveToRubbishBinAction multiple nodes handle calls nodeHandlesToJsonMapper and navigate`() =
        runTest {
            val action = MoveToRubbishBinActionClickHandler(mockNodeHandlesToJsonMapper)
            val menuAction = mock<TrashMenuAction>()
            val nodes = listOf(mockFileNode, mockFolderNode)

            action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

            verify(mockNodeHandlesToJsonMapper).invoke(listOf(123L, 456L))
            verify(mockMultipleNodesActionProvider.viewModel).navigateWithNavKey(
                MoveToRubbishOrDeleteDialogArgs(
                    isInRubbish = false,
                    nodeHandles = listOf(123L, 456L)
                )
            )
        }

    // ManageLinkAction Tests
    @Test
    fun `test ManageLinkAction canHandle returns true for ManageLinkMenuAction`() {
        val action = ManageLinkActionClickHandler()
        val menuAction = mock<ManageLinkMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test that ManageLinkAction single node handle navigates via ShareLinkNavKey when navigationHandler is not null`() {
        val action = ManageLinkActionClickHandler()
        val menuAction = mock<ManageLinkMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockNavigationHandler).navigate(ShareLinkNavKey(handles = listOf(123L)))
    }

    @Test
    fun `test that ManageLinkAction single node handle calls megaNavigator when navigationHandler is null`() {
        val action = ManageLinkActionClickHandler()
        val menuAction = mock<ManageLinkMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProviderNoHandler)

        verify(mockMegaNavigator).openGetLinkActivity(context = mockContext, 123L)
    }

    @Test
    fun `test that ManageLinkAction multiple nodes handle navigates via ShareLinkNavKey when navigationHandler is not null`() {
        val action = ManageLinkActionClickHandler()
        val menuAction = mock<ManageLinkMenuAction>()
        val nodes = listOf(mockFileNode, mockFolderNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        verify(mockNavigationHandler).navigate(ShareLinkNavKey(handles = listOf(123L, 456L)))
    }

    @Test
    fun `test that ManageLinkAction multiple nodes handle calls openGetLinkActivity when navigationHandler is null`() {
        val action = ManageLinkActionClickHandler()
        val menuAction = mock<ManageLinkMenuAction>()
        val nodes = listOf(mockFileNode, mockFolderNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProviderNoHandler)

        verify(mockMegaNavigator).openGetLinkActivity(
            context = mockContext,
            123L,
            456L
        )
    }

    // DeletePermanentAction Tests
    @Test
    fun `test DeletePermanentAction canHandle returns true for DeletePermanentlyMenuAction`() {
        val action = DeletePermanentActionClickHandler(mockNodeHandlesToJsonMapper)
        val menuAction = mock<DeletePermanentlyMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test DeletePermanentAction single node handle calls nodeHandlesToJsonMapper and navigate`() =
        runTest {
            val action = DeletePermanentActionClickHandler(mockNodeHandlesToJsonMapper)
            val menuAction = mock<DeletePermanentlyMenuAction>()

            action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

            verify(mockNodeHandlesToJsonMapper).invoke(listOf(123L))
            verify(mockMultipleNodesActionProvider.viewModel).navigateWithNavKey(
                MoveToRubbishOrDeleteDialogArgs(
                    isInRubbish = true,
                    nodeHandles = listOf(123L)
                )
            )
        }

    @Test
    fun `test DeletePermanentAction multiple nodes handle calls nodeHandlesToJsonMapper and navigate`() =
        runTest {
            val action = DeletePermanentActionClickHandler(mockNodeHandlesToJsonMapper)
            val menuAction = mock<DeletePermanentlyMenuAction>()
            val nodes = listOf(mockFileNode, mockFolderNode)

            action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

            verify(mockNodeHandlesToJsonMapper).invoke(listOf(123L, 456L))
            verify(mockMultipleNodesActionProvider.viewModel).navigateWithNavKey(
                MoveToRubbishOrDeleteDialogArgs(
                    isInRubbish = true,
                    nodeHandles = listOf(123L, 456L)
                )
            )
        }

    // Test that actions don't handle wrong menu action types
    // LabelAction Tests
    @Test
    fun `test LabelAction canHandle returns true for LabelMenuAction`() {
        val action = LabelActionClickHandler()
        val menuAction = mock<LabelMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test LabelAction single node handle calls navigationHandler`() {
        val action = LabelActionClickHandler()
        val menuAction = mock<LabelMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockSingleNodeActionProvider.viewModel).navigateWithNavKey(
            ChangeLabelBottomSheet(123L)
        )
    }

    @Test
    fun `test LabelAction multiple nodes handle navigates with ChangeLabelBottomSheetMultiple`() {
        val action = LabelActionClickHandler()
        val menuAction = mock<LabelMenuAction>()
        val nodes = listOf(mockFileNode, mockFolderNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        verify(mockMultipleNodesActionProvider.viewModel).navigateWithNavKey(
            ChangeLabelBottomSheetMultiple(listOf(123L, 456L))
        )
    }

    @Test
    fun `test LabelAction single node in multi handle navigates with ChangeLabelBottomSheet`() {
        val action = LabelActionClickHandler()
        val menuAction = mock<LabelMenuAction>()

        action.handle(menuAction, listOf(mockFileNode), mockMultipleNodesActionProvider)

        verify(mockMultipleNodesActionProvider.viewModel).navigateWithNavKey(
            ChangeLabelBottomSheet(123L)
        )
    }

    @Test
    fun `test LabelAction empty nodes handle does not navigate`() {
        val action = LabelActionClickHandler()
        val menuAction = mock<LabelMenuAction>()

        action.handle(menuAction, emptyList(), mockMultipleNodesActionProvider)

        verify(mockMultipleNodesActionProvider.viewModel, never()).navigateWithNavKey(any())
    }

    // ManageShareFolderAction Tests
    @Test
    fun `test ManageShareFolderAction canHandle returns true for ManageShareFolderMenuAction`() {
        val action =
            ManageShareFolderActionClickHandler(mockMegaNavigator)
        val menuAction = mock<ManageShareFolderMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test ManageShareFolderAction single node handle calls megaNavigator`() = runTest {
        val action =
            ManageShareFolderActionClickHandler(mockMegaNavigator)
        val menuAction = mock<ManageShareFolderMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockMegaNavigator).openFileContactListActivity(any(), any(), any())
    }

    // InfoAction Tests
    @Test
    fun `test InfoAction canHandle returns true for InfoMenuAction`() {
        val action = infoActionClickHandler()
        val menuAction = mock<InfoMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test that InfoAction handle navigates via FileInfoNavKey when navigationHandler is not null`() {
        val action = infoActionClickHandler()
        val menuAction = mock<InfoMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockNavigationHandler).navigate(FileInfoNavKey(nodeHandle = 123L))
    }

    @Test
    fun `test that InfoAction handle calls megaNavigator when navigationHandler is null`() {
        val action = infoActionClickHandler()
        val menuAction = mock<InfoMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProviderNoHandler)

        verify(mockMegaNavigator).openFileInfoActivity(mockContext, 123L)
    }

    @Test
    fun `test that InfoAction handle navigates via FileInfoNavKey when the source is a cloud source`() {
        whenever(mockViewModel.getNodeSourceType()).thenReturn(NodeSourceType.CLOUD_DRIVE)
        val action = infoActionClickHandler()
        val menuAction = mock<InfoMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockNavigationHandler).navigate(FileInfoNavKey(nodeHandle = 123L))
        verify(mockViewModel).dismiss()
    }

    @Test
    fun `test that InfoAction handle navigates via OfflineInfoNavKey when the source is offline`() {
        whenever(mockViewModel.getNodeSourceType()).thenReturn(NodeSourceType.OFFLINE)
        val action = infoActionClickHandler()
        val menuAction = mock<InfoMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockNavigationHandler).navigate(OfflineInfoNavKey(handle = "123"))
        verify(mockViewModel).dismiss()
    }

    @Test
    fun `test that InfoAction handle does not open file info when the source is offline and navigationHandler is null`() {
        whenever(mockViewModel.getNodeSourceType()).thenReturn(NodeSourceType.OFFLINE)
        val action = infoActionClickHandler()
        val menuAction = mock<InfoMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProviderNoHandler)

        verify(mockMegaNavigator, never()).openFileInfoActivity(any(), any())
        verify(mockViewModel).dismiss()
    }

    private fun infoActionClickHandler(): InfoActionClickHandler {
        val fileNodeInfoOpener = FileNodeInfoOpener(
            megaNavigator = mockMegaNavigator,
            supportedSourceTypes = NodeInfoOpenerModule.provideCloudNodeInfoSources(),
        )
        return InfoActionClickHandler(
            openers = NodeInfoOpenerModule.provideNodeInfoOpeners(
                fileNodeInfoOpener = fileNodeInfoOpener,
                offlineNodeInfoOpener = OfflineNodeInfoOpener(),
            ),
            fileNodeInfoOpener = fileNodeInfoOpener,
        )
    }

    @Test
    fun `test that RemoveOfflineAction does not cancel the offline download when the feature flag is disabled`() =
        runTest {
            whenever(mockGetFeatureFlagValueUseCase(ApiFeatures.OfflineDownloadInProgressState))
                .thenReturn(false)
            val action = removeOfflineActionClickHandler()
            val menuAction = mock<AvailableOfflineMenuAction>()
            val node = mock<TypedFileNode> {
                on { id } doReturn NodeId(123L)
                on { isAvailableOffline } doReturn false
            }

            action.handle(menuAction, node, mockSingleNodeActionProvider)

            verifyNoInteractions(mockCancelAndDeleteOfflineDownloadUseCase)
            verify(mockRemoveOfflineNodeUseCase).invoke(node.id)
        }

    private fun removeOfflineActionClickHandler() = RemoveOfflineActionClickHandler(
        mockRemoveOfflineNodeUseCase,
        mockCancelAndDeleteOfflineDownloadUseCase,
        mockGetFeatureFlagValueUseCase,
    )

    // EditAction Tests
    @Test
    fun `test EditAction canHandle returns true for EditMenuAction`() {
        val action = EditActionClickHandler(NodeSourceTypeToViewTypeMapper(builtInNodeSourceUiPolicyRegistry()))
        val menuAction = mock<EditMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test that EditAction handle navigates to text editor in Edit mode`() {
        val action = EditActionClickHandler(NodeSourceTypeToViewTypeMapper(builtInNodeSourceUiPolicyRegistry()))
        val menuAction = mock<EditMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockNavigationHandler).navigate(
            LegacyTextEditorNavKey(
                nodeHandle = mockFileNode.id.longValue,
                mode = TextEditorMode.Edit.value,
            )
        )
    }

    @Test
    fun `test that EditAction handle navigates with node source type when opened from incoming shares`() {
        val action = EditActionClickHandler(NodeSourceTypeToViewTypeMapper(builtInNodeSourceUiPolicyRegistry()))
        val menuAction = mock<EditMenuAction>()

        whenever(mockViewModel.getNodeSourceType()).thenReturn(NodeSourceType.INCOMING_SHARES)

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockNavigationHandler).navigate(
            LegacyTextEditorNavKey(
                nodeHandle = mockFileNode.id.longValue,
                mode = TextEditorMode.Edit.value,
                nodeSourceType = NodeSourceTypeInt.INCOMING_SHARES_ADAPTER,
            )
        )
    }

    @Test
    fun `test that EditAction handle dismisses bottom sheet`() {
        val action = EditActionClickHandler(NodeSourceTypeToViewTypeMapper(builtInNodeSourceUiPolicyRegistry()))
        val menuAction = mock<EditMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockViewModel).dismiss()
    }

    // DisputeTakeDownAction Tests
    @Test
    fun `test DisputeTakeDownAction canHandle returns true for DisputeTakeDownMenuAction`() {
        val action = DisputeTakeDownActionClickHandler(mockMegaNavigator)
        val menuAction = mock<DisputeTakeDownMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test DisputeTakeDownAction single node handle calls megaNavigator`() {
        val action = DisputeTakeDownActionClickHandler(mockMegaNavigator)
        val menuAction = mock<DisputeTakeDownMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockMegaNavigator).launchUrl(any(), any(), anyBoolean())
    }

    // VerifyAction Tests
    @Test
    fun `test VerifyAction canHandle returns true for VerifyMenuAction`() {
        val action = VerifyActionClickHandler(
            mockGetNodeShareDataUseCase,
            mockMegaNavigator
        )
        val menuAction = mock<VerifyMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test VerifyAction single node handle calls getNodeShareDataUseCase`() = runTest {
        val action = VerifyActionClickHandler(
            mockGetNodeShareDataUseCase,
            mockMegaNavigator
        )
        val menuAction = mock<VerifyMenuAction>()
        val mockShareData = mock<ShareData> {
            on { user } doReturn "test@example.com"
            on { isVerified } doReturn false
            on { isPending } doReturn true
        }

        whenever(mockGetNodeShareDataUseCase(mockFileNode)).thenReturn(mockShareData)

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockGetNodeShareDataUseCase).invoke(mockFileNode)
    }

    @Test
    fun `test VerifyAction single node handle navigates to CannotVerifyContactDialog when not verified and pending`() =
        runTest {
            val action = VerifyActionClickHandler(
                mockGetNodeShareDataUseCase,
                mockMegaNavigator
            )
            val menuAction = mock<VerifyMenuAction>()
            val mockShareData = mock<ShareData> {
                on { user } doReturn "test@example.com"
                on { isVerified } doReturn false
                on { isPending } doReturn true
            }

            whenever(mockGetNodeShareDataUseCase(mockFileNode)).thenReturn(mockShareData)

            action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

            verify(mockMultipleNodesActionProvider.viewModel).navigateWithNavKey(any<NavKey>())
        }

    @Test
    fun `test VerifyAction single node handle opens AuthenticityCredentialsActivity when verified or not pending`() =
        runTest {
            val action = VerifyActionClickHandler(
                mockGetNodeShareDataUseCase,
                mockMegaNavigator
            )
            val menuAction = mock<VerifyMenuAction>()
            val mockShareData = mock<ShareData> {
                on { user } doReturn "test@example.com"
                on { isVerified } doReturn true
                on { isPending } doReturn false
            }

            whenever(mockGetNodeShareDataUseCase(mockFileNode)).thenReturn(mockShareData)

            action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

            verify(mockMegaNavigator).openAuthenticityCredentialsActivity(any(), any(), any())
        }

    @Test
    fun `test VerifyAction single node handle does nothing when no share data`() = runTest {
        val action = VerifyActionClickHandler(
            mockGetNodeShareDataUseCase,
            mockMegaNavigator
        )
        val menuAction = mock<VerifyMenuAction>()

        whenever(mockGetNodeShareDataUseCase(mockFileNode)).thenReturn(null)

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockGetNodeShareDataUseCase).invoke(mockFileNode)
        verify(mockNavigationHandler, never()).navigate(any<NavKey>(), anyOrNull())
        verify(mockMegaNavigator, never()).openAuthenticityCredentialsActivity(any(), any(), any())
    }

    private fun downloadActionClickHandler(): DownloadActionClickHandler {
        val cloudNodeDownloadStrategy = CloudNodeDownloadStrategy(
            supportedSourceTypes = NodeDownloadStrategyModule.provideCloudNodeDownloadSources(),
        )
        return DownloadActionClickHandler(
            strategies = NodeDownloadStrategyModule.provideNodeDownloadStrategies(
                cloudNodeDownloadStrategy = cloudNodeDownloadStrategy,
            ),
            cloudNodeDownloadStrategy = cloudNodeDownloadStrategy,
        )
    }

    private fun saveToMegaActionClickHandler(): SaveToMegaActionClickHandler {
        val cloudNodeSaveToMegaStrategy = CloudNodeSaveToMegaStrategy(
            supportedSourceTypes = NodeSaveToMegaStrategyModule.provideCloudNodeSaveToMegaSources(),
        )
        return SaveToMegaActionClickHandler(
            strategies = NodeSaveToMegaStrategyModule.provideNodeSaveToMegaStrategies(
                cloudNodeSaveToMegaStrategy = cloudNodeSaveToMegaStrategy,
            ),
            cloudNodeSaveToMegaStrategy = cloudNodeSaveToMegaStrategy,
        )
    }

    private fun shareActionClickHandler(): ShareActionClickHandler {
        val shareIntentLauncher = ShareIntentLauncher(mockNodeShareContentUrisIntentMapper)
        val cloudNodeShareStrategy = CloudNodeShareStrategy(
            getLocalFilePathUseCase = mockGetLocalFilePathUseCase,
            exportNodesUseCase = mockExportNodeUseCase,
            shareIntentLauncher = shareIntentLauncher,
            supportedSourceTypes = NodeShareStrategyModule.provideCloudNodeShareSources(),
        )
        return ShareActionClickHandler(
            strategies = NodeShareStrategyModule.provideNodeShareStrategies(
                cloudNodeShareStrategy = cloudNodeShareStrategy,
                offlineNodeShareStrategy = OfflineNodeShareStrategy(
                    exportNodesUseCase = mockExportNodeUseCase,
                    getOfflineNodeInformationByNodeIdUseCase = mockGetOfflineNodeInformationByNodeIdUseCase,
                    getOfflineFileUseCase = mockGetOfflineFileUseCase,
                    monitorConnectivityUseCase = mockMonitorConnectivityUseCase,
                    shareIntentLauncher = shareIntentLauncher,
                ),
                zipFileNodeShareStrategy = ZipFileNodeShareStrategy(
                    cloudNodeShareStrategy = cloudNodeShareStrategy,
                    shareIntentLauncher = shareIntentLauncher,
                ),
            ),
            cloudNodeShareStrategy = cloudNodeShareStrategy,
        )
    }

    // ShareAction Tests
    @Test
    fun `test ShareAction canHandle returns true for ShareMenuAction`() {
        val action = shareActionClickHandler()
        val menuAction = mock<ShareMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test ShareAction single node handle calls getLocalFilePathUseCase`() = runTest {
        val action = shareActionClickHandler()
        val menuAction = mock<ShareMenuAction>()

        whenever(mockGetLocalFilePathUseCase(any())).thenReturn("/test/path")

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockGetLocalFilePathUseCase).invoke(mockFileNode)
    }

    @Test
    fun `test ShareAction single node handle collects connectivity before NonCancellable for offline source`() =
        runTest {
            val action = shareActionClickHandler()
            val menuAction = mock<ShareMenuAction>()

            whenever(mockViewModel.getNodeSourceType()).thenReturn(NodeSourceType.OFFLINE)
            whenever(mockMonitorConnectivityUseCase()).thenReturn(flowOf(true))
            whenever(mockGetOfflineNodeInformationByNodeIdUseCase(any())).thenReturn(null)

            action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)
            testScope.advanceUntilIdle()

            verify(mockMonitorConnectivityUseCase).invoke()
            verify(mockViewModel).dismiss()
        }

    @Test
    fun `test ShareAction single node handle does not collect connectivity for non-offline source`() =
        runTest {
            val action = shareActionClickHandler()
            val menuAction = mock<ShareMenuAction>()

            whenever(mockViewModel.getNodeSourceType()).thenReturn(NodeSourceType.CLOUD_DRIVE)
            whenever(mockGetLocalFilePathUseCase(any())).thenReturn("/test/path")

            action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)
            testScope.advanceUntilIdle()

            verify(mockMonitorConnectivityUseCase, never()).invoke()
        }

    @Test
    fun `test ShareAction single node handle calls dismiss even when share throws exception`() =
        runTest {
            val action = shareActionClickHandler()
            val menuAction = mock<ShareMenuAction>()

            whenever(mockViewModel.getNodeSourceType()).thenReturn(NodeSourceType.CLOUD_DRIVE)
            whenever(mockGetLocalFilePathUseCase(any())).thenThrow(RuntimeException("File error"))

            action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)
            testScope.advanceUntilIdle()

            verify(mockViewModel).dismiss()
        }

    @Test
    fun `test ShareAction single node handle falls through to link sharing when local file does not exist`() =
        runTest {
            val action = shareActionClickHandler()
            val menuAction = mock<ShareMenuAction>()

            whenever(mockViewModel.getNodeSourceType()).thenReturn(NodeSourceType.CLOUD_DRIVE)
            whenever(mockGetLocalFilePathUseCase(any())).thenReturn("/nonexistent/path.pdf")
            whenever(
                mockExportNodeUseCase(
                    any(),
                    anyOrNull(),
                    any()
                )
            ).thenReturn("https://link.example.com")

            action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)
            testScope.advanceUntilIdle()

            // Should fall through to export link since file doesn't exist
            verify(mockExportNodeUseCase).invoke(any(), anyOrNull(), any())
            verify(mockViewModel).dismiss()
        }

    @Test
    fun `test ShareAction multi node handle collects connectivity before NonCancellable for offline source`() =
        runTest {
            val action = shareActionClickHandler()
            val menuAction = mock<ShareMenuAction>()
            val nodes = listOf(mockFileNode)

            whenever(mockViewModel.getNodeSourceType()).thenReturn(NodeSourceType.OFFLINE)
            whenever(mockMonitorConnectivityUseCase()).thenReturn(flowOf(true))
            whenever(mockGetOfflineNodeInformationByNodeIdUseCase(any())).thenReturn(null)

            action.handle(menuAction, nodes, mockMultipleNodesActionProvider)
            testScope.advanceUntilIdle()

            verify(mockMonitorConnectivityUseCase).invoke()
            verify(mockViewModel).dismiss()
        }

    @Test
    fun `test that ShareAction single node handle shares the zip file when the source is the zip file source`() =
        runTest {
            val file = File.createTempFile("share", ".mp4").apply { deleteOnExit() }
            val zipNode = ZipFileTypedNode(file)
            whenever(mockViewModel.getNodeSourceType()).thenReturn(NodeSourceType.MEDIA_PLAYER_ZIP_FILE)
            whenever(mockNodeShareContentUrisIntentMapper(any(), any(), anyOrNull())).thenReturn(Intent())

            shareActionClickHandler().handle(mock<ShareMenuAction>(), zipNode, mockSingleNodeActionProvider)
            testScope.advanceUntilIdle()

            verify(mockNodeShareContentUrisIntentMapper).invoke(
                title = file.name,
                content = NodeShareContentUri.LocalContentUris(listOf(file)),
                mimeType = zipNode.type.mimeType,
            )
            verify(mockGetLocalFilePathUseCase, never()).invoke(any())
            verify(mockViewModel).dismiss()
        }

    @Test
    fun `test that ShareAction single node handle does not share when the zip file source node is not a zip file node`() =
        runTest {
            whenever(mockViewModel.getNodeSourceType()).thenReturn(NodeSourceType.MEDIA_PLAYER_ZIP_FILE)

            shareActionClickHandler().handle(mock<ShareMenuAction>(), mockFileNode, mockSingleNodeActionProvider)
            testScope.advanceUntilIdle()

            verifyNoInteractions(mockNodeShareContentUrisIntentMapper)
            verify(mockGetLocalFilePathUseCase, never()).invoke(any())
            verify(mockViewModel).dismiss()
        }

    @Test
    fun `test that ShareAction multi node handle shares as cloud nodes when the source is the zip file source`() =
        runTest {
            whenever(mockViewModel.getNodeSourceType()).thenReturn(NodeSourceType.MEDIA_PLAYER_ZIP_FILE)

            shareActionClickHandler().handle(
                mock<ShareMenuAction>(),
                listOf(mockFileNode),
                mockMultipleNodesActionProvider
            )
            testScope.advanceUntilIdle()

            verify(mockGetLocalFilePathUseCase).invoke(mockFileNode)
            verify(mockViewModel).dismiss()
        }

    @Test
    fun `test that ShareAction single node handle exports the offline folder when connected`() =
        runTest {
            whenever(mockViewModel.getNodeSourceType()).thenReturn(NodeSourceType.OFFLINE)
            whenever(mockMonitorConnectivityUseCase()).thenReturn(flowOf(true))

            shareActionClickHandler().handle(mock<ShareMenuAction>(), mockFolderNode, mockSingleNodeActionProvider)
            testScope.advanceUntilIdle()

            verify(mockExportNodeUseCase).invoke(
                nodeToExport = NodeId(456L),
                expireTime = null,
                callerName = "ShareActionClickHandler:single",
            )
            verify(mockViewModel).dismiss()
        }

    @Test
    fun `test that ShareAction single node handle does not export the offline folder when not connected`() =
        runTest {
            whenever(mockViewModel.getNodeSourceType()).thenReturn(NodeSourceType.OFFLINE)
            whenever(mockMonitorConnectivityUseCase()).thenReturn(flowOf(false))

            shareActionClickHandler().handle(mock<ShareMenuAction>(), mockFolderNode, mockSingleNodeActionProvider)
            testScope.advanceUntilIdle()

            verifyNoInteractions(mockExportNodeUseCase)
            verify(mockViewModel).dismiss()
        }

    @Test
    fun `test that ShareAction multi node handle does not export offline folders when not connected`() =
        runTest {
            whenever(mockViewModel.getNodeSourceType()).thenReturn(NodeSourceType.OFFLINE)
            whenever(mockMonitorConnectivityUseCase()).thenReturn(flowOf(false))

            shareActionClickHandler().handle(
                mock<ShareMenuAction>(),
                listOf(mockFileNode, mockFolderNode),
                mockMultipleNodesActionProvider
            )
            testScope.advanceUntilIdle()

            verifyNoInteractions(mockExportNodeUseCase)
            verify(mockViewModel).dismiss()
        }

    // RemoveShareAction Tests
    @Test
    fun `test RemoveShareAction canHandle returns true for RemoveShareMenuAction`() {
        val action = RemoveShareActionClickHandler(mockNodeHandlesToJsonMapper)
        val menuAction = mock<RemoveShareMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test RemoveShareAction single node handle calls nodeHandlesToJsonMapper`() {
        val action = RemoveShareActionClickHandler(mockNodeHandlesToJsonMapper)
        val menuAction = mock<RemoveShareMenuAction>()

        whenever(mockNodeHandlesToJsonMapper(anyList())).thenReturn("test")

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)
    }

    // RemoveLinkAction Tests
    @Test
    fun `test RemoveLinkAction canHandle returns true for RemoveLinkMenuAction`() {
        val action = RemoveLinkActionClickHandler()
        val menuAction = mock<RemoveLinkMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test that RemoveLinkAction single node handle navigates via RemoveNodeLinkDialogNavKey`() {
        val action = RemoveLinkActionClickHandler()
        val menuAction = mock<RemoveLinkMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockSingleNodeActionProvider.viewModel).navigateWithNavKey(
            RemoveNodeLinkDialogNavKey(handles = listOf(123L))
        )
    }

    // GetLinkAction Tests
    @Test
    fun `test GetLinkAction canHandle returns true for GetLinkMenuAction`() {
        val action = GetLinkActionClickHandler(mockMegaNavigator)
        val menuAction = mock<GetLinkMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test that GetLinkAction single node handle navigates via ShareLinkNavKey when navigationHandler is not null`() {
        val action = GetLinkActionClickHandler(mockMegaNavigator)
        val menuAction = mock<GetLinkMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockNavigationHandler).navigate(ShareLinkNavKey(handles = listOf(123L)))
    }

    @Test
    fun `test that GetLinkAction single node handle calls megaNavigator when navigationHandler is null`() {
        val action = GetLinkActionClickHandler(mockMegaNavigator)
        val menuAction = mock<GetLinkMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProviderNoHandler)

        verify(mockMegaNavigator).openGetLinkActivity(any<Context>(), anyLong())
    }

    // UnhideAction Tests
    @Test
    fun `test UnhideAction canHandle returns true for UnhideMenuAction`() {
        val action = UnhideActionClickHandler(mockIsHiddenNodesOnboardedUseCase)
        val menuAction = mock<UnhideMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test UnhideAction single node handle calls isHiddenNodesOnboardedUseCase`() = runTest {
        val action = UnhideActionClickHandler(mockIsHiddenNodesOnboardedUseCase)
        val menuAction = mock<UnhideMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockIsHiddenNodesOnboardedUseCase).invoke()
    }

    // RemoveFavouriteAction Tests
    @Test
    fun `test RemoveFavouriteAction canHandle returns true for RemoveFavouriteMenuAction`() {
        val action = RemoveFavouriteActionClickHandler(mockUpdateNodeFavoriteUseCase)
        val menuAction = mock<RemoveFavouriteMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test RemoveFavouriteAction single node handle calls updateNodeFavoriteUseCase`() =
        runTest {
            val action = RemoveFavouriteActionClickHandler(mockUpdateNodeFavoriteUseCase)
            val menuAction = mock<RemoveFavouriteMenuAction>()

            action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

            verify(mockUpdateNodeFavoriteUseCase).invoke(any(), any())
        }

    @Test
    fun `test RemoveFavouriteAction multiple nodes handle calls updateNodeFavoriteUseCase for each node and dismisses`() =
        runTest {
            val action = RemoveFavouriteActionClickHandler(mockUpdateNodeFavoriteUseCase)
            val menuAction = mock<RemoveFavouriteMenuAction>()
            val nodes = listOf(mockFileNode, mockFolderNode)

            action.handle(menuAction, nodes, mockMultipleNodesActionProvider)
            testScope.advanceUntilIdle()

            verify(mockUpdateNodeFavoriteUseCase).invoke(NodeId(123L), false)
            verify(mockUpdateNodeFavoriteUseCase).invoke(NodeId(456L), false)
            verify(mockViewModel).dismiss()
        }

    @Test
    fun `test RemoveFavouriteAction multiple nodes empty list dismisses without calling use case`() =
        runTest {
            val action = RemoveFavouriteActionClickHandler(mockUpdateNodeFavoriteUseCase)
            val menuAction = mock<RemoveFavouriteMenuAction>()

            action.handle(menuAction, emptyList(), mockMultipleNodesActionProvider)
            testScope.advanceUntilIdle()

            verify(mockUpdateNodeFavoriteUseCase, never()).invoke(any(), any())
            verify(mockViewModel).dismiss()
        }

    // FavouriteAction Tests
    @Test
    fun `test FavouriteAction canHandle returns true for FavouriteMenuAction`() {
        val action = FavouriteActionClickHandler(mockUpdateNodeFavoriteUseCase)
        val menuAction = mock<FavouriteMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test FavouriteAction single node handle calls updateNodeFavoriteUseCase`() = runTest {
        val action = FavouriteActionClickHandler(mockUpdateNodeFavoriteUseCase)
        val menuAction = mock<FavouriteMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockUpdateNodeFavoriteUseCase).invoke(any(), any())
    }

    @Test
    fun `test FavouriteAction multiple nodes handle calls updateNodeFavoriteUseCase for each node and dismisses`() =
        runTest {
            val action = FavouriteActionClickHandler(mockUpdateNodeFavoriteUseCase)
            val menuAction = mock<FavouriteMenuAction>()
            val nodes = listOf(mockFileNode, mockFolderNode)

            action.handle(menuAction, nodes, mockMultipleNodesActionProvider)
            testScope.advanceUntilIdle()

            verify(mockUpdateNodeFavoriteUseCase).invoke(NodeId(123L), true)
            verify(mockUpdateNodeFavoriteUseCase).invoke(NodeId(456L), true)
            verify(mockViewModel).dismiss()
        }

    @Test
    fun `test FavouriteAction multiple nodes empty list dismisses without calling use case`() =
        runTest {
            val action = FavouriteActionClickHandler(mockUpdateNodeFavoriteUseCase)
            val menuAction = mock<FavouriteMenuAction>()

            action.handle(menuAction, emptyList(), mockMultipleNodesActionProvider)
            testScope.advanceUntilIdle()

            verify(mockUpdateNodeFavoriteUseCase, never()).invoke(any(), any())
            verify(mockViewModel).dismiss()
        }

    // LeaveShareAction Tests
    @Test
    fun `test LeaveShareAction canHandle returns true for LeaveShareMenuAction`() {
        val action = LeaveShareActionClickHandler(mockNodeHandlesToJsonMapper)
        val menuAction = mock<LeaveShareMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test LeaveShareAction canHandle returns false for other actions`() {
        val action = LeaveShareActionClickHandler(mockNodeHandlesToJsonMapper)
        val otherAction = mock<CopyMenuAction>()

        assertThat(action.canHandle(otherAction)).isFalse()
    }

    @Test
    fun `test LeaveShareAction single node handle calls nodeHandlesToJsonMapper and navigate`() =
        runTest {
            val action = LeaveShareActionClickHandler(mockNodeHandlesToJsonMapper)
            val menuAction = mock<LeaveShareMenuAction>()

            action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

            verify(mockNodeHandlesToJsonMapper).invoke(listOf(123L))
            verify(mockMultipleNodesActionProvider.viewModel).navigateWithNavKey(
                LeaveShareDialogNavKey(handles = "test-json")
            )
        }

    @Test
    fun `test LeaveShareAction multiple nodes handle calls nodeHandlesToJsonMapper and navigate`() =
        runTest {
            val action = LeaveShareActionClickHandler(mockNodeHandlesToJsonMapper)
            val menuAction = mock<LeaveShareMenuAction>()
            val nodes = listOf(mockFileNode, mockFolderNode)

            action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

            verify(mockNodeHandlesToJsonMapper).invoke(listOf(123L, 456L))
            verify(mockMultipleNodesActionProvider.viewModel).navigateWithNavKey(
                LeaveShareDialogNavKey(handles = "test-json")
            )
        }

    @Test
    fun `test LeaveShareAction single node handle does not navigate when nodeHandlesToJsonMapper fails`() =
        runTest {
            val action = LeaveShareActionClickHandler(mockNodeHandlesToJsonMapper)
            val menuAction = mock<LeaveShareMenuAction>()

            whenever(mockNodeHandlesToJsonMapper(any<List<Long>>())).thenThrow(RuntimeException("Mapper failed"))

            action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

            verify(mockNodeHandlesToJsonMapper).invoke(listOf(123L))
            verify(mockNavigationHandler, never()).navigate(any<LeaveShareDialogNavKey>(), anyOrNull())
        }

    @Test
    fun `test LeaveShareAction multiple nodes handle does not navigate when nodeHandlesToJsonMapper fails`() =
        runTest {
            val action = LeaveShareActionClickHandler(mockNodeHandlesToJsonMapper)
            val menuAction = mock<LeaveShareMenuAction>()
            val nodes = listOf(mockFileNode, mockFolderNode)

            whenever(mockNodeHandlesToJsonMapper(any<List<Long>>())).thenThrow(RuntimeException("Mapper failed"))

            action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

            verify(mockNodeHandlesToJsonMapper).invoke(listOf(123L, 456L))
            verify(mockNavigationHandler, never()).navigate(any<LeaveShareDialogNavKey>(), anyOrNull())
        }

    // UnhideAction Tests (already exists, but adding for completeness)
    @Test
    fun `test UnhideAction multiple nodes handle calls isHiddenNodesOnboardedUseCase`() = runTest {
        val action = UnhideActionClickHandler(mockIsHiddenNodesOnboardedUseCase)
        val menuAction = mock<UnhideMenuAction>()
        val nodes = listOf(mockFileNode, mockFolderNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        verify(mockIsHiddenNodesOnboardedUseCase).invoke()
    }

    @Test
    fun `test RenameNodeAction multiple nodes handle with one node calls handleRenameNodeRequest`() {
        val action = RenameNodeActionClickHandler(BatchRenameLaunchSourceHolder())
        val menuAction = mock<RenameMenuAction>()

        action.handle(menuAction, listOf(mockFileNode), mockMultipleNodesActionProvider)

        verify(mockViewModel).handleRenameNodeRequest(NodeId(123L))
    }

    @Test
    fun `test RenameNodeAction multiple nodes handle opens batch rename with the handles in the holder`() {
        val holder = BatchRenameLaunchSourceHolder()
        val action = RenameNodeActionClickHandler(holder)
        val menuAction = mock<RenameMenuAction>()
        val nodes = listOf(mockFileNode, mockFolderNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        val navKey = argumentCaptor<NavKey>()
        verify(mockViewModel).navigateWithNavKey(navKey.capture())
        val launchId = (navKey.firstValue as BatchRenameDialogNavKey).launchId
        assertThat(holder.consume(launchId))
            .containsExactly(mockFileNode.id.longValue, mockFolderNode.id.longValue).inOrder()
        verify(mockViewModel, never()).handleRenameNodeRequest(any())
    }

    @Test
    fun `test RenameNodeAction multiple nodes handle does nothing when no node is given`() {
        val action = RenameNodeActionClickHandler(BatchRenameLaunchSourceHolder())

        action.handle(mock<RenameMenuAction>(), emptyList(), mockMultipleNodesActionProvider)

        verify(mockViewModel, never()).handleRenameNodeRequest(any())
        verify(mockViewModel, never()).navigateWithNavKey(any())
    }

    // GetLinkAction Tests (already exists, but adding multiple nodes test)
    @Test
    fun `test that GetLinkAction multiple nodes handle navigates via ShareLinkNavKey when navigationHandler is not null`() {
        val action = GetLinkActionClickHandler(mockMegaNavigator)
        val menuAction = mock<GetLinkMenuAction>()
        val nodes = listOf(mockFileNode, mockFolderNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        verify(mockNavigationHandler).navigate(ShareLinkNavKey(handles = listOf(123L, 456L)))
    }

    @Test
    fun `test that GetLinkAction multiple nodes handle calls megaNavigator when navigationHandler is null`() {
        val action = GetLinkActionClickHandler(mockMegaNavigator)
        val menuAction = mock<GetLinkMenuAction>()
        val nodes = listOf(mockFileNode, mockFolderNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProviderNoHandler)

        verify(mockMegaNavigator).openGetLinkActivity(any<Context>(), anyLong(), anyLong())
    }

    // RemoveLinkAction Tests (already exists, but adding multiple nodes test)
    @Test
    fun `test that RemoveLinkAction multiple nodes handle navigates via RemoveNodeLinkDialogNavKey`() {
        val action = RemoveLinkActionClickHandler()
        val menuAction = mock<RemoveLinkMenuAction>()
        val nodes = listOf(mockFileNode, mockFolderNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        verify(mockMultipleNodesActionProvider.viewModel).navigateWithNavKey(
            RemoveNodeLinkDialogNavKey(handles = listOf(123L, 456L))
        )
    }

    // SendToChatAction Tests (already exists, but adding multiple nodes test for completeness)
    @Test
    fun `test SendToChatAction multiple nodes handle calls sendToChatLauncher with all node ids for multiple nodes`() {
        val action = SendToChatActionClickHandler(mockGetNodeToAttachUseCase)
        val menuAction = mock<SendToChatMenuAction>()
        val nodes = listOf(mockFileNode, mockFolderNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        verify(mockMultipleNodesActionProvider.sendToChatLauncher).launch(longArrayOf(123L, 456L))
    }

    // ShareFolderAction Tests (already exists, but adding multiple nodes test for completeness)
    @Test
    fun `test ShareFolderAction multiple nodes handle calls verifyShareFolderAction with nodes list for multiple nodes`() {
        val action = ShareFolderActionClickHandler()
        val menuAction = mock<ShareFolderMenuAction>()
        val nodes = listOf(mockFolderNode, mockFileNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        verify(mockViewModel).verifyShareFolderAction(nodes)
    }

    // RemoveShareAction Tests (already exists, but adding multiple nodes test)
    @Test
    fun `test RemoveShareAction multiple nodes handle calls nodeHandlesToJsonMapper`() {
        val action = RemoveShareActionClickHandler(mockNodeHandlesToJsonMapper)
        val menuAction = mock<RemoveShareMenuAction>()
        val nodes = listOf(mockFileNode, mockFolderNode)

        whenever(mockNodeHandlesToJsonMapper(anyList())).thenReturn("test")

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        verify(mockNodeHandlesToJsonMapper).invoke(listOf(123L, 456L))
    }

    // DisputeTakeDownAction Tests (already exists, but adding multiple nodes test)
    @Test
    fun `test DisputeTakeDownAction multiple nodes handle calls megaNavigator`() {
        val action = DisputeTakeDownActionClickHandler(mockMegaNavigator)
        val menuAction = mock<DisputeTakeDownMenuAction>()
        val nodes = listOf(mockFileNode, mockFolderNode)

        action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

        verify(mockMegaNavigator).launchUrl(any<Context>(), any<String>(), anyBoolean())
    }

    // ShareAction Tests (already exists, but adding multiple nodes test)
    @Test
    fun `test ShareAction multiple nodes handle calls getLocalFilePathUseCase for first node`() =
        runTest {
            val action = shareActionClickHandler()
            val menuAction = mock<ShareMenuAction>()
            val nodes = listOf(mockFileNode, mockFolderNode)

            whenever(mockGetLocalFilePathUseCase(any())).thenReturn("/test/path")

            action.handle(menuAction, nodes, mockMultipleNodesActionProvider)

            verify(mockGetLocalFilePathUseCase).invoke(mockFileNode)
        }

    @Test
    fun `test actions return false for wrong menu action types`() {
        val wrongAction = mock<MenuAction>()

        assertThat(VersionsActionClickHandler(mockGetFeatureFlagValueUseCase).canHandle(wrongAction)).isFalse()
        assertThat(MoveActionClickHandler().canHandle(wrongAction)).isFalse()
        assertThat(CopyActionClickHandler().canHandle(wrongAction)).isFalse()
        assertThat(ShareFolderActionClickHandler().canHandle(wrongAction)).isFalse()
        assertThat(
            RestoreActionClickHandler(
                mockCheckNodesNameCollisionUseCase,
                isNodeDeletedFromBackupsUseCase
            ).canHandle(wrongAction)
        ).isFalse()
        assertThat(SendToChatActionClickHandler(mockGetNodeToAttachUseCase).canHandle(wrongAction)).isFalse()
        assertThat(
            OpenWithActionClickHandler(
                mockGetFileUriUseCase,
                mockGetNodePreviewFileUseCase,
                mockHttpServerStartUseCase,
                mockHttpServerIsRunningUseCase,
                mockGetStreamingUriStringForNode
            ).canHandle(wrongAction)
        ).isFalse()
        assertThat(downloadActionClickHandler().canHandle(wrongAction)).isFalse()
        assertThat(AvailableOfflineActionClickHandler().canHandle(wrongAction)).isFalse()
        assertThat(HideActionClickHandler(mockIsHiddenNodesOnboardedUseCase).canHandle(wrongAction)).isFalse()
        assertThat(RenameNodeActionClickHandler(BatchRenameLaunchSourceHolder()).canHandle(wrongAction)).isFalse()
        assertThat(
            MoveToRubbishBinActionClickHandler(mockNodeHandlesToJsonMapper).canHandle(
                wrongAction
            )
        ).isFalse()
        assertThat(ManageLinkActionClickHandler().canHandle(wrongAction)).isFalse()
        assertThat(
            DeletePermanentActionClickHandler(mockNodeHandlesToJsonMapper).canHandle(
                wrongAction
            )
        ).isFalse()
        assertThat(LabelActionClickHandler().canHandle(wrongAction)).isFalse()
        assertThat(
            ManageShareFolderActionClickHandler(
                mockMegaNavigator
            ).canHandle(wrongAction)
        ).isFalse()
        assertThat(infoActionClickHandler().canHandle(wrongAction)).isFalse()
        assertThat(
            EditActionClickHandler(NodeSourceTypeToViewTypeMapper(builtInNodeSourceUiPolicyRegistry())).canHandle(wrongAction)
        ).isFalse()
        assertThat(DisputeTakeDownActionClickHandler(mockMegaNavigator).canHandle(wrongAction)).isFalse()
        assertThat(
            VerifyActionClickHandler(mockGetNodeShareDataUseCase, mockMegaNavigator).canHandle(
                wrongAction
            )
        ).isFalse()
        assertThat(
            shareActionClickHandler().canHandle(wrongAction)
        ).isFalse()
        assertThat(RemoveShareActionClickHandler(mockNodeHandlesToJsonMapper).canHandle(wrongAction)).isFalse()
        assertThat(RemoveLinkActionClickHandler().canHandle(wrongAction)).isFalse()
        assertThat(GetLinkActionClickHandler(mockMegaNavigator).canHandle(wrongAction)).isFalse()
        assertThat(UnhideActionClickHandler(mockIsHiddenNodesOnboardedUseCase).canHandle(wrongAction)).isFalse()
        assertThat(
            RemoveFavouriteActionClickHandler(mockUpdateNodeFavoriteUseCase).canHandle(
                wrongAction
            )
        ).isFalse()
        assertThat(FavouriteActionClickHandler(mockUpdateNodeFavoriteUseCase).canHandle(wrongAction)).isFalse()
        assertThat(LeaveShareActionClickHandler(mockNodeHandlesToJsonMapper).canHandle(wrongAction)).isFalse()
        assertThat(SyncActionClickHandler().canHandle(wrongAction)).isFalse()
    }

    @Test
    fun `test SyncAction canHandle returns true for SyncMenuAction`() {
        val action = SyncActionClickHandler()
        val menuAction = mock<SyncMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test SyncAction canHandle returns false for other actions`() {
        val action = SyncActionClickHandler()
        val otherAction = mock<CopyMenuAction>()

        assertThat(action.canHandle(otherAction)).isFalse()
    }

    @Test
    fun `test SyncAction single node handle calls navigate with correct parameters for folder`() {
        val action = SyncActionClickHandler()
        val menuAction = mock<SyncMenuAction>()

        action.handle(menuAction, mockFolderNode, mockSingleNodeActionProvider)

        verify(mockMultipleNodesActionProvider.viewModel).navigateWithNavKey(
            SyncNewFolderNavKey(
                remoteFolderHandle = mockFolderNode.id.longValue,
                remoteFolderName = mockFolderNode.name,
            )
        )
    }

    @Test
    fun `test AddToMenuAction single node calls launch function invoked`() {
        val action = AddToActionClickHandler()
        val menuAction = mock<AddToMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)
        verify(mockSingleNodeActionProvider.addToAlbumLauncher).launch(
            argThat { pair: Pair<Array<Long>, Int> ->
                pair.first.contentEquals(arrayOf(123L)) && pair.second == 1
            }
        )
    }

    @Test
    fun `test AddToMenuAction multiple node calls launch function invoked`() {
        val action = AddToActionClickHandler()
        val menuAction = mock<AddToMenuAction>()

        action.handle(menuAction, listOf(mockFileNode), mockMultipleNodesActionProvider)
        verify(mockSingleNodeActionProvider.addToAlbumLauncher).launch(
            argThat { pair: Pair<Array<Long>, Int> ->
                pair.first.contentEquals(arrayOf(123L)) && pair.second == 1
            }
        )
        verify(mockMultipleNodesActionProvider.viewModel).dismiss()
    }

    @Test
    fun `test AddToAlbumMenuAction single node calls launch function invoked`() {
        val action = AddToAlbumActionClickHandler()
        val menuAction = mock<AddToAlbumMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)
        verify(mockSingleNodeActionProvider.addToAlbumLauncher).launch(
            argThat { pair: Pair<Array<Long>, Int> ->
                pair.first.contentEquals(arrayOf(123L)) && pair.second == 0
            }
        )
    }

    @Test
    fun `test AddToAlbumMenuAction multiple node calls launch function invoked`() {
        val action = AddToAlbumActionClickHandler()
        val menuAction = mock<AddToAlbumMenuAction>()

        action.handle(menuAction, listOf(mockFileNode), mockMultipleNodesActionProvider)
        verify(mockSingleNodeActionProvider.addToAlbumLauncher).launch(
            argThat { pair: Pair<Array<Long>, Int> ->
                pair.first.contentEquals(arrayOf(123L)) && pair.second == 0
            }
        )
        verify(mockMultipleNodesActionProvider.viewModel).dismiss()
    }

    @Test
    fun `test AddToPlaylistMenuAction single node calls launch function invoked`() {
        val action = AddToPlaylistActionClickHandler()
        val menuAction = mock<AddToPlaylistMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)
        verify(mockSingleNodeActionProvider.videoToPlaylistLauncher).launch(123L)
    }

    @Test
    fun `test that ViewInFolder canHandle returns true when action is ViewInFolderMenuAction`() {
        val action = ViewInFolderActionClickHandler()
        val menuAction = mock<ViewInFolderMenuAction>()

        assertThat(action.canHandle(menuAction)).isTrue()
    }

    @Test
    fun `test that ViewInFolder canHandle returns false when action is other`() {
        val action = ViewInFolderActionClickHandler()
        val menuAction = mock<SyncMenuAction>()

        assertThat(action.canHandle(menuAction)).isFalse()
    }

    @Test
    fun `test that ViewInFolder calls view model method on handle`() {
        val action = ViewInFolderActionClickHandler()
        val menuAction = mock<ViewInFolderMenuAction>()

        action.handle(menuAction, mockFileNode, mockSingleNodeActionProvider)

        verify(mockSingleNodeActionProvider.viewModel).viewFileInFolder(mockFileNode)
    }
}
