package mega.privacy.android.feature.clouddrive.presentation.folderbrowser

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.analytics.test.AnalyticsTestExtension
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.FolderChildInfo
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeInfo
import mega.privacy.android.domain.entity.node.NodePage
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.PageRequest
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.node.BuiltInNodeSourcePolicies
import mega.privacy.android.domain.node.NodeSourcePolicyRegistryImpl
import mega.privacy.android.domain.usecase.GetNodeInfoByIdUseCase
import mega.privacy.android.domain.usecase.node.backup.GetDeviceFolderNameUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.network.MonitorOfflineModeEnabledUseCase
import mega.privacy.android.domain.usecase.RootNodeExistsUseCase
import mega.privacy.android.domain.usecase.login.IsMegaApiLoggedInUseCase
import mega.privacy.android.domain.usecase.login.MonitorFetchNodesFinishUseCase
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.contact.AreCredentialsVerifiedUseCase
import mega.privacy.android.domain.usecase.contact.GetContactVerificationWarningUseCase
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderViewTypeUseCase
import mega.privacy.android.domain.usecase.folderpreference.SetFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.folderpreference.SetFolderViewTypeUseCase
import mega.privacy.android.domain.usecase.node.GetFolderChildInfoUseCase
import mega.privacy.android.domain.usecase.node.GetNodeListPageUseCase
import mega.privacy.android.domain.usecase.node.GetNodeSourceParentIdUseCase
import mega.privacy.android.domain.usecase.node.HandleToBase64UseCase
import mega.privacy.android.domain.usecase.node.IsNodeInBackupsUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesByIdUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSortCloudOrderUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.shares.GetIncomingShareParentUserEmailUseCase
import mega.privacy.android.domain.usecase.shares.GetNodeAccessPermission
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.feature.clouddrive.presentation.folderbrowser.FolderBrowserViewModel.Companion.LOADED_COUNT_KEY
import mega.privacy.android.feature.clouddrive.presentation.folderbrowser.FolderBrowserViewModel.Companion.PAGE_SIZE
import mega.privacy.android.feature.clouddrive.presentation.folderbrowser.model.FolderBrowserAction
import mega.privacy.android.shared.nodes.components.previewdata.previewFileNodeUiItem
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.paging.PagedLoadState
import mega.privacy.android.shared.nodes.policy.BuiltInNodeSourceUiPolicies
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistryImpl
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.ViewModeGridMenuItemEvent
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.isNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking
import java.util.stream.Stream

/**
 * The pager publishes re-reads only while something collects [FolderBrowserViewModel.uiState],
 * so every test about a folder change collects the state (Turbine or [observe]).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FolderBrowserViewModelTest {

    @JvmField
    @RegisterExtension
    val analyticsExtension = AnalyticsTestExtension()

    private val getNodeInfoByIdUseCase = mock<GetNodeInfoByIdUseCase>()
    private val getNodeListPageUseCase = mock<GetNodeListPageUseCase>()
    private val getFolderChildInfoUseCase = mock<GetFolderChildInfoUseCase>()
    private val setViewTypeUseCase = mock<SetViewType>()
    private val monitorViewTypeUseCase = mock<MonitorViewType>()
    private val monitorShowHiddenItemsUseCase = mock<MonitorShowHiddenItemsUseCase>()
    private val monitorNodeUpdatesByIdUseCase = mock<MonitorNodeUpdatesByIdUseCase>()
    private val monitorHiddenNodesEnabledUseCase = mock<MonitorHiddenNodesEnabledUseCase>()
    private val nodeViewItemMapper = mock<NodeViewItemMapper>()
    private val getNodeSourceParentIdUseCase = mock<GetNodeSourceParentIdUseCase>()
    private val rootNodeExistsUseCase = mock<RootNodeExistsUseCase>()
    private val monitorFetchNodesFinishUseCase = mock<MonitorFetchNodesFinishUseCase>()
    private val setCloudSortOrderUseCase = mock<SetCloudSortOrder>()
    private val nodeSortConfigurationUiMapper = mock<NodeSortConfigurationUiMapper>()
    private val getContactVerificationWarningUseCase = mock<GetContactVerificationWarningUseCase>()
    private val areCredentialsVerifiedUseCase = mock<AreCredentialsVerifiedUseCase>()
    private val getIncomingShareParentUserEmailUseCase =
        mock<GetIncomingShareParentUserEmailUseCase>()
    private val getNodeAccessPermission = mock<GetNodeAccessPermission>()
    private val isNodeInBackupsUseCase = mock<IsNodeInBackupsUseCase>()
    private val monitorSortCloudOrderUseCase = mock<MonitorSortCloudOrderUseCase>()
    private val handleToBase64UseCase = mock<HandleToBase64UseCase>()
    private val monitorFolderViewTypeUseCase = mock<MonitorFolderViewTypeUseCase>()
    private val monitorFolderSortOrderUseCase = mock<MonitorFolderSortOrderUseCase>()
    private val setFolderViewTypeUseCase = mock<SetFolderViewTypeUseCase>()
    private val setFolderSortOrderUseCase = mock<SetFolderSortOrderUseCase>()
    private val monitorOfflineModeEnabledUseCase = mock<MonitorOfflineModeEnabledUseCase>()
    private val isMegaApiLoggedInUseCase = mock<IsMegaApiLoggedInUseCase>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val getDeviceFolderNameUseCase = mock<GetDeviceFolderNameUseCase>()
    private val nodeSourceUiPolicyRegistry =
        NodeSourceUiPolicyRegistryImpl(BuiltInNodeSourceUiPolicies.policies)
    private val nodeSourcePolicyRegistry =
        NodeSourcePolicyRegistryImpl(BuiltInNodeSourcePolicies.policies)

    private val folderId = NodeId(100L)
    private val rootId = NodeId(7L)
    private val nodeUpdates = MutableSharedFlow<NodeChanges>(extraBufferCapacity = 8)
    private val sortOrders = MutableStateFlow(SortOrder.ORDER_DEFAULT_ASC)
    private val viewTypes = MutableStateFlow(ViewType.LIST)
    private val hiddenNodesEnabled = MutableStateFlow(false)
    private val showHiddenItems = MutableStateFlow(false)
    private val pageRequests = mutableListOf<PageRequest>()
    private var source: List<TypedNode> = emptyList()
    private var highlightedId: NodeId? = null
    private var failNextPage = false
    private val createdViewModels = mutableListOf<FolderBrowserViewModel>()
    private val offlineMode = MutableStateFlow(false)

    @BeforeEach
    fun setUp() {
        reset(
            getNodeInfoByIdUseCase, getNodeListPageUseCase,
            getFolderChildInfoUseCase, setViewTypeUseCase, monitorViewTypeUseCase,
            monitorShowHiddenItemsUseCase, monitorNodeUpdatesByIdUseCase,
            monitorHiddenNodesEnabledUseCase, nodeViewItemMapper, getNodeSourceParentIdUseCase,
            rootNodeExistsUseCase, monitorFetchNodesFinishUseCase,
            setCloudSortOrderUseCase, nodeSortConfigurationUiMapper,
            getContactVerificationWarningUseCase, areCredentialsVerifiedUseCase,
            getIncomingShareParentUserEmailUseCase, getNodeAccessPermission, isNodeInBackupsUseCase,
            monitorSortCloudOrderUseCase, handleToBase64UseCase,
            monitorFolderViewTypeUseCase, monitorFolderSortOrderUseCase, setFolderViewTypeUseCase,
            setFolderSortOrderUseCase, monitorOfflineModeEnabledUseCase, getFeatureFlagValueUseCase,
            getDeviceFolderNameUseCase, isMegaApiLoggedInUseCase,
        )
        pageRequests.clear()
        failNextPage = false
        source = nodes(1L..PAGE_SIZE + 10L)
        highlightedId = null
        sortOrders.value = SortOrder.ORDER_DEFAULT_ASC
        viewTypes.value = ViewType.LIST
        hiddenNodesEnabled.value = false
        showHiddenItems.value = false
        offlineMode.value = false
        stubDefaults()
    }

    /**
     * A ViewModel's collectors outlive its test on the unconfined Main dispatcher and would keep
     * reacting to the shared stub flows, so every ViewModel is cancelled when its test ends
     */
    @AfterEach
    fun tearDown() {
        createdViewModels.forEach { it.viewModelScope.cancel() }
        createdViewModels.clear()
    }

    private fun stubDefaults() {
        whenever(monitorOfflineModeEnabledUseCase()).thenReturn(offlineMode)
        wheneverBlocking { isMegaApiLoggedInUseCase() }.thenReturn(true)
        wheneverBlocking { getFeatureFlagValueUseCase(any()) }.thenReturn(false)
        wheneverBlocking { rootNodeExistsUseCase() }.thenReturn(true)
        whenever(monitorFetchNodesFinishUseCase()).thenReturn(MutableSharedFlow())
        wheneverBlocking { getNodeSourceParentIdUseCase(any(), any()) }.thenReturn(rootId)
        val folderInfo = nodeInfo("Test folder", decrypted = true)
        wheneverBlocking { getNodeInfoByIdUseCase(any()) }.thenReturn(folderInfo)
        wheneverBlocking { getDeviceFolderNameUseCase(any()) }.thenReturn(null)
        wheneverBlocking { getNodeAccessPermission(any()) }.thenReturn(AccessPermission.OWNER)
        wheneverBlocking { isNodeInBackupsUseCase(any()) }.thenReturn(false)
        whenever(monitorNodeUpdatesByIdUseCase(any(), any(), any())).thenReturn(nodeUpdates)
        whenever(monitorFolderSortOrderUseCase(folderKey = anyOrNull(), orElse = any())).thenReturn(
            sortOrders
        )
        whenever(monitorSortCloudOrderUseCase()).thenReturn(sortOrders)
        whenever(nodeSortConfigurationUiMapper(any<SortOrder>(), any())).thenReturn(
            NodeSortConfiguration.default
        )
        whenever(nodeSortConfigurationUiMapper(any<NodeSortConfiguration>())).thenReturn(SortOrder.ORDER_SIZE_DESC)
        whenever(monitorFolderViewTypeUseCase(folderKey = anyOrNull(), orElse = any())).thenReturn(
            viewTypes
        )
        whenever(monitorViewTypeUseCase()).thenReturn(viewTypes)
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(hiddenNodesEnabled)
        whenever(monitorShowHiddenItemsUseCase()).thenReturn(showHiddenItems)
        wheneverBlocking { getContactVerificationWarningUseCase() }.thenReturn(false)
        wheneverBlocking { areCredentialsVerifiedUseCase(any()) }.thenReturn(true)
        wheneverBlocking { getIncomingShareParentUserEmailUseCase(any()) }.thenReturn(null)
        wheneverBlocking { getFolderChildInfoUseCase(any(), any(), any()) }
            .thenAnswer { folderChildInfo(total = source.size) }
        wheneverBlocking { handleToBase64UseCase(any()) }.thenReturn("folderKey")
        wheneverBlocking {
            nodeViewItemMapper(
                nodeList = any(),
                nodeSourceType = any(),
                highlightedNodeId = anyOrNull(),
                isHiddenNodesEnabled = any(),
                highlightedNames = anyOrNull(),
                isContactVerificationOn = any(),
                isPublicNodes = any(),
            )
        }.thenAnswer { invocation ->
            @Suppress("UNCHECKED_CAST")
            val nodes = invocation.arguments[0] as List<TypedNode>
            nodes.map { node ->
                previewFileNodeUiItem(id = node.id.longValue).copy(
                    node = node,
                    isHighlighted = node.id == highlightedId,
                )
            }
        }
        wheneverBlocking {
            getNodeListPageUseCase(
                any(),
                any(),
                any(),
                any(),
                any()
            )
        }.thenAnswer { invocation ->
            val request = invocation.arguments[4] as PageRequest
            if (failNextPage) {
                failNextPage = false
                throw IllegalStateException("page failed")
            }
            pageRequests += request
            val rows = source.drop(request.offset).take(request.limit)
            NodePage(
                nodes = rows,
                nextOffset = request.offset + rows.size,
                hasMore = source.size > request.offset + request.limit,
            )
        }
    }

    private fun nodes(ids: LongRange): List<TypedNode> =
        ids.map { previewFileNodeUiItem(id = it).node }

    private fun nodeInfo(name: String, decrypted: Boolean) = mock<NodeInfo> {
        on { this.name } doReturn name
        on { isNodeKeyDecrypted } doReturn decrypted
    }

    private fun createViewModel(
        currentFolderId: NodeId = folderId,
        nodeSourceType: NodeSourceType = NodeSourceType.CLOUD_DRIVE,
        highlightedNodeId: NodeId? = null,
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
    ) = FolderBrowserViewModel(
        getNodeInfoByIdUseCase = getNodeInfoByIdUseCase,
        getNodeListPageUseCase = getNodeListPageUseCase,
        getFolderChildInfoUseCase = getFolderChildInfoUseCase,
        setViewTypeUseCase = setViewTypeUseCase,
        monitorViewTypeUseCase = monitorViewTypeUseCase,
        monitorShowHiddenItemsUseCase = monitorShowHiddenItemsUseCase,
        monitorNodeUpdatesByIdUseCase = monitorNodeUpdatesByIdUseCase,
        monitorHiddenNodesEnabledUseCase = monitorHiddenNodesEnabledUseCase,
        nodeViewItemMapper = nodeViewItemMapper,
        getNodeSourceParentIdUseCase = getNodeSourceParentIdUseCase,
        rootNodeExistsUseCase = rootNodeExistsUseCase,
        monitorFetchNodesFinishUseCase = monitorFetchNodesFinishUseCase,
        setCloudSortOrderUseCase = setCloudSortOrderUseCase,
        nodeSortConfigurationUiMapper = nodeSortConfigurationUiMapper,
        getContactVerificationWarningUseCase = getContactVerificationWarningUseCase,
        areCredentialsVerifiedUseCase = areCredentialsVerifiedUseCase,
        getIncomingShareParentUserEmailUseCase = getIncomingShareParentUserEmailUseCase,
        getNodeAccessPermission = getNodeAccessPermission,
        isNodeInBackupsUseCase = isNodeInBackupsUseCase,
        monitorSortCloudOrderUseCase = monitorSortCloudOrderUseCase,
        handleToBase64UseCase = handleToBase64UseCase,
        monitorFolderViewTypeUseCase = monitorFolderViewTypeUseCase,
        monitorFolderSortOrderUseCase = monitorFolderSortOrderUseCase,
        setFolderViewTypeUseCase = setFolderViewTypeUseCase,
        setFolderSortOrderUseCase = setFolderSortOrderUseCase,
        savedStateHandle = savedStateHandle,
        monitorOfflineModeEnabledUseCase = monitorOfflineModeEnabledUseCase,
        isMegaApiLoggedInUseCase = isMegaApiLoggedInUseCase,
        getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
        nodeSourceUiPolicyRegistry = nodeSourceUiPolicyRegistry,
        nodeSourcePolicyRegistry = nodeSourcePolicyRegistry,
        getDeviceFolderNameUseCase = getDeviceFolderNameUseCase,
        args = FolderBrowserViewModel.Args(
            currentFolderId = currentFolderId,
            title = LocalizedText.Literal("Initial"),
            nodeSourceType = nodeSourceType,
            highlightedNodeId = highlightedNodeId,
            highlightedNodeNames = null,
        ),
    ).also { createdViewModels += it }

    /** Keeps [FolderBrowserViewModel.uiState] collected so the pager's publish gate is open */
    private fun TestScope.observe(underTest: FolderBrowserViewModel) {
        backgroundScope.launch { underTest.uiState.collect {} }
        runCurrent()
    }

    private fun FolderBrowserViewModel.itemIds() = uiState.value.items.map { it.id.longValue }

    private fun folderChildInfo(total: Int, mediaFiles: Int? = 0) = FolderChildInfo(
        total = total,
        files = total,
        folders = 0,
        mediaFiles = mediaFiles,
    )

    @Test
    fun `test that the folder stays unresolved while the nodes are not fetched`() = runTest {
        wheneverBlocking { rootNodeExistsUseCase() }.thenReturn(false)

        val underTest = createViewModel(currentFolderId = NodeId(-1L))
        advanceUntilIdle()

        assertThat(underTest.uiState.value.currentFolderId).isNull()
        verifyNoInteractions(getNodeSourceParentIdUseCase)
    }

    @Test
    fun `test that the folder resolves once the nodes are fetched`() = runTest {
        val fetchNodesFinish = MutableSharedFlow<Boolean>()
        whenever(monitorFetchNodesFinishUseCase()) doReturn fetchNodesFinish
        var nodesFetched = false
        wheneverBlocking { rootNodeExistsUseCase() }.doSuspendableAnswer { nodesFetched }

        val underTest = createViewModel(currentFolderId = NodeId(-1L))
        advanceUntilIdle()
        assertThat(underTest.uiState.value.currentFolderId).isNull()

        nodesFetched = true
        fetchNodesFinish.emit(true)
        advanceUntilIdle()

        assertThat(underTest.uiState.value.currentFolderId).isEqualTo(rootId)
    }

    @Test
    fun `test that a fetch that finishes during the first read is not lost`() = runTest {
        val fetchNodesFinish = MutableSharedFlow<Boolean>()
        whenever(monitorFetchNodesFinishUseCase()) doReturn fetchNodesFinish
        var reads = 0
        wheneverBlocking { rootNodeExistsUseCase() }.doSuspendableAnswer {
            if (reads++ == 0) {
                // The window a collector that subscribed after this read would miss.
                fetchNodesFinish.emit(true)
                false
            } else {
                true
            }
        }

        val underTest = createViewModel(currentFolderId = NodeId(-1L))
        advanceUntilIdle()

        assertThat(underTest.uiState.value.currentFolderId).isEqualTo(rootId)
    }

    @Test
    fun `test that initial state shows the title from the arguments while loading`() = runTest {
        wheneverBlocking { getNodeSourceParentIdUseCase(any(), any()) }.doSuspendableAnswer { CompletableDeferred<NodeId>().await() }
        val underTest = createViewModel(currentFolderId = NodeId(-1L))

        val state = underTest.uiState.value
        assertThat(state.title).isEqualTo(LocalizedText.Literal("Initial"))
        assertThat(state.isLoading).isTrue()
        assertThat(state.isRoot).isTrue()
        assertThat(state.currentFolderId).isNull()
    }

    @Test
    fun `test that the folder stops loading when offline`() = runTest {
        wheneverBlocking { getNodeSourceParentIdUseCase(any(), any()) }.doSuspendableAnswer { CompletableDeferred<NodeId>().await() }
        offlineMode.value = true
        val underTest = createViewModel(currentFolderId = NodeId(-1L))
        advanceUntilIdle()

        val state = underTest.uiState.value
        assertThat(state.isOfflineMode).isTrue()
        assertThat(state.isLoading).isFalse()
        assertThat(state.currentFolderId).isNull()
    }

    @Test
    fun `test that the folder keeps loading when it is not in offline mode`() = runTest {
        wheneverBlocking { getNodeSourceParentIdUseCase(any(), any()) }.doSuspendableAnswer { CompletableDeferred<NodeId>().await() }
        offlineMode.value = false
        val underTest = createViewModel(currentFolderId = NodeId(-1L))
        advanceUntilIdle()

        val state = underTest.uiState.value
        assertThat(state.isOfflineMode).isFalse()
        assertThat(state.isLoading).isTrue()
    }

    @Test
    fun `test that areNodesUnavailableOffline is true when offline and the SDK is not logged in`() =
        runTest {
            wheneverBlocking { getNodeSourceParentIdUseCase(any(), any()) }.doSuspendableAnswer { CompletableDeferred<NodeId>().await() }
            wheneverBlocking { isMegaApiLoggedInUseCase() }.thenReturn(false)
            offlineMode.value = true
            val underTest = createViewModel(currentFolderId = NodeId(-1L))
            runCurrent()

            assertThat(underTest.uiState.value.areNodesUnavailableOffline).isTrue()
        }

    @Test
    fun `test that areNodesUnavailableOffline is false when offline and the SDK is logged in`() =
        runTest {
            wheneverBlocking { getNodeSourceParentIdUseCase(any(), any()) }.doSuspendableAnswer { CompletableDeferred<NodeId>().await() }
            wheneverBlocking { isMegaApiLoggedInUseCase() }.thenReturn(true)
            offlineMode.value = true
            val underTest = createViewModel(currentFolderId = NodeId(-1L))
            runCurrent()

            assertThat(underTest.uiState.value.areNodesUnavailableOffline).isFalse()
        }

    @Test
    fun `test that areNodesUnavailableOffline is false when online and the SDK is not logged in`() =
        runTest {
            wheneverBlocking { getNodeSourceParentIdUseCase(any(), any()) }.doSuspendableAnswer { CompletableDeferred<NodeId>().await() }
            wheneverBlocking { isMegaApiLoggedInUseCase() }.thenReturn(false)
            offlineMode.value = false
            val underTest = createViewModel(currentFolderId = NodeId(-1L))
            runCurrent()

            assertThat(underTest.uiState.value.areNodesUnavailableOffline).isFalse()
        }

    @Test
    fun `test that areNodesUnavailableOffline becomes false when the app goes online`() = runTest {
        wheneverBlocking { getNodeSourceParentIdUseCase(any(), any()) }.doSuspendableAnswer { CompletableDeferred<NodeId>().await() }
        wheneverBlocking { isMegaApiLoggedInUseCase() }.thenReturn(false)
        offlineMode.value = true
        val underTest = createViewModel(currentFolderId = NodeId(-1L))
        runCurrent()

        offlineMode.value = false
        runCurrent()

        assertThat(underTest.uiState.value.areNodesUnavailableOffline).isFalse()
    }

    @Test
    fun `test that areNodesUnavailableOffline is true when offline and the logged-in check fails`() =
        runTest {
            wheneverBlocking { getNodeSourceParentIdUseCase(any(), any()) }.doSuspendableAnswer { CompletableDeferred<NodeId>().await() }
            wheneverBlocking { isMegaApiLoggedInUseCase() }.thenThrow(RuntimeException())
            offlineMode.value = true
            val underTest = createViewModel(currentFolderId = NodeId(-1L))
            runCurrent()

            assertThat(underTest.uiState.value.areNodesUnavailableOffline).isTrue()
        }

    @Test
    fun `test that the first page is requested at offset 0 with PAGE_SIZE rows and shown as fully loaded`() =
        runTest {
            val underTest = createViewModel()
            advanceUntilIdle()

            assertThat(pageRequests).containsExactly(PageRequest(offset = 0, limit = PAGE_SIZE))
            assertThat(underTest.itemIds()).isEqualTo((1L..PAGE_SIZE).toList())
            assertThat(underTest.uiState.value.paged.loadState).isEqualTo(PagedLoadState.Idle)
            assertThat(underTest.uiState.value.hasMore).isTrue()
            assertThat(underTest.uiState.value.currentFolderId).isEqualTo(folderId)
        }

    @Test
    fun `test that the root folder is resolved through the source policy and paged under its id`() =
        runTest {
            val underTest = createViewModel(currentFolderId = NodeId(-1L))
            advanceUntilIdle()

            assertThat(underTest.uiState.value.currentFolderId).isEqualTo(rootId)
            assertThat(underTest.uiState.value.isRoot).isTrue()
            verify(getNodeListPageUseCase).invoke(any(), eq(rootId), any(), any(), any())
        }

    @Test
    fun `test that the root falls back to NodeId(-1) when the source has no root`() =
        runTest {
            wheneverBlocking { getNodeSourceParentIdUseCase(any(), any()) }.thenReturn(null)
            val underTest = createViewModel(currentFolderId = NodeId(-1L))
            advanceUntilIdle()

            assertThat(underTest.uiState.value.currentFolderId).isEqualTo(NodeId(-1L))
        }

    @Test
    fun `test that the rubbish bin root is resolved through the source policy and its updates are monitored under the resolved id`() =
        runTest {
            val rubbishRootId = NodeId(9L)
            wheneverBlocking {
                getNodeSourceParentIdUseCase(NodeSourceType.RUBBISH_BIN, NodeId(-1L))
            }.thenReturn(rubbishRootId)
            val underTest = createViewModel(
                currentFolderId = NodeId(-1L),
                nodeSourceType = NodeSourceType.RUBBISH_BIN,
            )
            advanceUntilIdle()

            assertThat(underTest.uiState.value.currentFolderId).isEqualTo(rubbishRootId)
            verify(getNodeListPageUseCase).invoke(any(), eq(rubbishRootId), any(), any(), any())
            verify(monitorNodeUpdatesByIdUseCase).invoke(
                eq(rubbishRootId), eq(NodeSourceType.RUBBISH_BIN), any()
            )
        }

    @Test
    fun `test that the node updates of the Cloud Drive root are monitored under the resolved id`() =
        runTest {
            createViewModel(currentFolderId = NodeId(-1L))
            advanceUntilIdle()

            verify(monitorNodeUpdatesByIdUseCase).invoke(
                eq(rootId), eq(NodeSourceType.CLOUD_DRIVE), any()
            )
        }

    @Test
    fun `test that a category source pages through its source type at the invalid handle`() =
        runTest {
            wheneverBlocking { getNodeSourceParentIdUseCase(any(), any()) }.thenReturn(null)
            createViewModel(
                currentFolderId = NodeId(-1L),
                nodeSourceType = NodeSourceType.FAVOURITES,
            )
            advanceUntilIdle()

            verify(getNodeListPageUseCase).invoke(
                eq(NodeSourceType.FAVOURITES), eq(NodeId(-1L)), any(), any(), any()
            )
        }

    @Test
    fun `test that no folder preference key is computed at the invalid handle`() = runTest {
        wheneverBlocking { getNodeSourceParentIdUseCase(any(), any()) }.thenReturn(null)
        createViewModel(
            currentFolderId = NodeId(-1L),
            nodeSourceType = NodeSourceType.FAVOURITES,
        )
        advanceUntilIdle()

        verify(handleToBase64UseCase, never()).invoke(any())
        verify(monitorFolderSortOrderUseCase).invoke(folderKey = isNull(), orElse = any())
        verify(monitorFolderViewTypeUseCase).invoke(folderKey = isNull(), orElse = any())
    }

    @ParameterizedTest(name = "flag enabled {0}, folder {1}, source {2}: {3}")
    @MethodSource("provideImportFromAnotherCloudParameters")
    fun `test that showsImportFromAnotherCloud is true only at the Cloud Drive root with the migration tool flag enabled`(
        isMigrationToolEnabled: Boolean,
        currentFolderHandle: Long,
        nodeSourceType: NodeSourceType,
        expected: Boolean,
    ) = runTest {
        wheneverBlocking { getFeatureFlagValueUseCase(ApiFeatures.MigrationTool) }
            .thenReturn(isMigrationToolEnabled)

        val underTest = createViewModel(
            currentFolderId = NodeId(currentFolderHandle),
            nodeSourceType = nodeSourceType,
        )
        advanceUntilIdle()

        assertThat(underTest.uiState.value.showsImportFromAnotherCloud).isEqualTo(expected)
    }

    private fun provideImportFromAnotherCloudParameters() = Stream.of(
        Arguments.of(true, -1L, NodeSourceType.CLOUD_DRIVE, true),
        Arguments.of(false, -1L, NodeSourceType.CLOUD_DRIVE, false),
        Arguments.of(true, folderId.longValue, NodeSourceType.CLOUD_DRIVE, false),
        Arguments.of(false, folderId.longValue, NodeSourceType.CLOUD_DRIVE, false),
        Arguments.of(true, -1L, NodeSourceType.RUBBISH_BIN, false),
        Arguments.of(false, -1L, NodeSourceType.RUBBISH_BIN, false),
        Arguments.of(true, folderId.longValue, NodeSourceType.INCOMING_SHARES, false),
        Arguments.of(false, folderId.longValue, NodeSourceType.INCOMING_SHARES, false),
    )

    @Test
    fun `test that showsImportFromAnotherCloud is false when the migration tool flag cannot be read`() =
        runTest {
            wheneverBlocking { getFeatureFlagValueUseCase(ApiFeatures.MigrationTool) }
                .thenThrow(RuntimeException())

            val underTest = createViewModel(currentFolderId = NodeId(-1L))
            advanceUntilIdle()

            assertThat(underTest.uiState.value.showsImportFromAnotherCloud).isFalse()
        }

    @Test
    fun `test that isRoot is false for a folder`() = runTest {
        val underTest = createViewModel()
        advanceUntilIdle()

        assertThat(underTest.uiState.value.isRoot).isFalse()
        verify(getNodeSourceParentIdUseCase, never()).invoke(any(), any())
    }

    @Test
    fun `test that sortOptions is the folderSortOptions of the node source policy`() = runTest {
        val underTest = createViewModel(nodeSourceType = NodeSourceType.INCOMING_SHARES)
        advanceUntilIdle()

        assertThat(underTest.uiState.value.sortOptions).isEqualTo(
            nodeSourceUiPolicyRegistry[NodeSourceType.INCOMING_SHARES].folderSortOptions
        )
    }

    @Test
    fun `test that the title is the folder name when the node key is decrypted`() = runTest {
        val underTest = createViewModel()
        advanceUntilIdle()

        assertThat(underTest.uiState.value.title).isEqualTo(LocalizedText.Literal("Test folder"))
    }

    @Test
    fun `test that the title is the undecrypted folder text when the node key is not decrypted`() =
        runTest {
            val undecrypted = nodeInfo("x", decrypted = false)
            wheneverBlocking { getNodeInfoByIdUseCase(any()) }.thenReturn(undecrypted)
            val underTest = createViewModel()
            advanceUntilIdle()

            assertThat(underTest.uiState.value.title)
                .isEqualTo(LocalizedText.StringRes(sharedR.string.shared_items_verify_credentials_undecrypted_folder))
        }

    @Test
    fun `test that write permission is granted for OWNER READWRITE and FULL`() = runTest {
        listOf(
            AccessPermission.OWNER,
            AccessPermission.READWRITE,
            AccessPermission.FULL
        ).forEach { permission ->
            wheneverBlocking { getNodeAccessPermission(any()) }.thenReturn(permission)
            val underTest = createViewModel()
            advanceUntilIdle()

            assertThat(underTest.uiState.value.hasWritePermission).isTrue()
        }
    }

    @Test
    fun `test that write permission is denied for READ, no permission and a failing check`() =
        runTest {
            wheneverBlocking { getNodeAccessPermission(any()) }.thenReturn(AccessPermission.READ)
            assertThat(createViewModel().also { advanceUntilIdle() }.uiState.value.hasWritePermission).isFalse()

            wheneverBlocking { getNodeAccessPermission(any()) }.thenReturn(null)
            assertThat(createViewModel().also { advanceUntilIdle() }.uiState.value.hasWritePermission).isFalse()

            wheneverBlocking { getNodeAccessPermission(any()) }.thenThrow(IllegalStateException())
            assertThat(createViewModel().also { advanceUntilIdle() }.uiState.value.hasWritePermission).isFalse()
        }

    @ParameterizedTest(name = "source {0}: {1}")
    @MethodSource("provideOptionsSheetExpandsPartiallyParameters")
    fun `test that optionsSheetExpandsPartially is false only in the rubbish bin`(
        nodeSourceType: NodeSourceType,
        expected: Boolean,
    ) = runTest {
        val underTest = createViewModel(nodeSourceType = nodeSourceType)
        advanceUntilIdle()

        assertThat(underTest.uiState.value.optionsSheetExpandsPartially).isEqualTo(expected)
    }

    private fun provideOptionsSheetExpandsPartiallyParameters() = Stream.of(
        Arguments.of(NodeSourceType.RUBBISH_BIN, false),
        Arguments.of(NodeSourceType.CLOUD_DRIVE, true),
        Arguments.of(NodeSourceType.INCOMING_SHARES, true),
        Arguments.of(NodeSourceType.FAVOURITES, true),
        Arguments.of(NodeSourceType.AUDIO, true),
    )

    @Test
    fun `test that a rubbish bin folder never allows upload`() = runTest {
        val underTest = createViewModel(nodeSourceType = NodeSourceType.RUBBISH_BIN)
        advanceUntilIdle()

        assertThat(underTest.uiState.value.hasWritePermission).isTrue()
        assertThat(underTest.uiState.value.isUploadAllowed).isFalse()
    }

    @Test
    fun `test that isNodeInBackups is read for the folder`() = runTest {
        wheneverBlocking { isNodeInBackupsUseCase(folderId.longValue) }.thenReturn(true)
        val underTest = createViewModel()
        advanceUntilIdle()

        assertThat(underTest.uiState.value.isNodeInBackups).isTrue()
        assertThat(underTest.uiState.value.isUploadAllowed).isFalse()
    }

    @Test
    fun `test that a Remove update triggers navigateBack and the consumed action resets it`() =
        runTest {
            val underTest = createViewModel()
            advanceUntilIdle()

            nodeUpdates.emit(NodeChanges.Remove)
            runCurrent()
            assertThat(underTest.uiState.value.navigateBack).isEqualTo(triggered)

            underTest.processAction(FolderBrowserAction.NavigateBackEventConsumed)
            assertThat(underTest.uiState.value.navigateBack).isEqualTo(consumed)
        }

    @Test
    fun `test that an Attributes update re-reads the loaded prefix in one call and replaces the items`() =
        runTest {
            val underTest = createViewModel()
            observe(underTest)
            advanceUntilIdle()
            source = source.filter { it.id.longValue != 3L }

            nodeUpdates.emit(NodeChanges.Attributes)
            advanceUntilIdle()

            assertThat(pageRequests.last()).isEqualTo(PageRequest(offset = 0, limit = PAGE_SIZE))
            assertThat(underTest.itemIds()).doesNotContain(3L)
            assertThat(underTest.itemIds()).hasSize(PAGE_SIZE)
            assertThat(underTest.uiState.value.reconcileVersion).isEqualTo(1)
            assertThat(underTest.uiState.value.navigateBack).isEqualTo(consumed)
        }

    @Test
    fun `test that the child info sets the total and the media flag once the first page lands`() =
        runTest {
            wheneverBlocking { getFolderChildInfoUseCase(any(), any(), any()) }
                .thenReturn(folderChildInfo(total = 213_456, mediaFiles = 7))
            val underTest = createViewModel()
            advanceUntilIdle()

            assertThat(underTest.uiState.value.total).isEqualTo(213_456)
            assertThat(underTest.uiState.value.hasMediaItems).isTrue()
            assertThat(underTest.uiState.value.isMediaDiscoveryAllowed).isTrue()
            verify(getFolderChildInfoUseCase, times(1)).invoke(
                nodeId = folderId,
                excludeSensitives = false,
                includeMediaCount = true,
            )
        }

    @Test
    fun `test that a child info query of the previous filter cannot write a stale total`() =
        runTest {
            val first = CompletableDeferred<FolderChildInfo?>()
            wheneverBlocking { getFolderChildInfoUseCase(any(), any(), any()) }
                .doSuspendableAnswer { first.await() }
                .thenReturn(folderChildInfo(total = 2, mediaFiles = 0))
            val underTest = createViewModel()
            advanceUntilIdle()

            hiddenNodesEnabled.value = true
            showHiddenItems.value = false
            advanceUntilIdle()
            first.complete(folderChildInfo(total = 1, mediaFiles = 5))
            advanceUntilIdle()

            assertThat(underTest.uiState.value.total).isEqualTo(2)
            assertThat(underTest.uiState.value.hasMediaItems).isFalse()
        }

    @Test
    fun `test that a sort change does not count the folder again`() = runTest {
        val underTest = createViewModel()
        observe(underTest)
        advanceUntilIdle()

        sortOrders.value = SortOrder.ORDER_SIZE_DESC
        advanceUntilIdle()

        verify(getFolderChildInfoUseCase, times(1)).invoke(any(), any(), any())
    }

    @Test
    fun `test that the child info is read without waiting for the first page`() = runTest {
        val page = CompletableDeferred<NodePage<TypedNode>>()
        wheneverBlocking { getNodeListPageUseCase(any(), any(), any(), any(), any()) }
            .doSuspendableAnswer { page.await() }
        wheneverBlocking { getFolderChildInfoUseCase(any(), any(), any()) }
            .thenReturn(folderChildInfo(total = 9, mediaFiles = 3))
        val underTest = createViewModel()
        advanceUntilIdle()

        assertThat(underTest.uiState.value.isLoading).isTrue()
        assertThat(underTest.uiState.value.total).isEqualTo(9)
        assertThat(underTest.uiState.value.hasMediaItems).isTrue()

        page.complete(NodePage(nodes = source, nextOffset = source.size, hasMore = false))
        advanceUntilIdle()
    }

    @Test
    fun `test that a failed first page is reported and can be retried`() = runTest {
        failNextPage = true
        val underTest = createViewModel()
        observe(underTest)
        advanceUntilIdle()
        assertThat(underTest.uiState.value.isLoadFailed).isTrue()
        assertThat(underTest.uiState.value.items).isEmpty()

        underTest.processAction(FolderBrowserAction.RetryLoadClicked)
        advanceUntilIdle()

        assertThat(underTest.uiState.value.isLoadFailed).isFalse()
        assertThat(underTest.itemIds()).hasSize(PAGE_SIZE)
    }

    @Test
    fun `test that a failed page keeps the loaded rows and can be retried`() = runTest {
        source = nodes(1L..(PAGE_SIZE * 3L))
        val underTest = createViewModel()
        observe(underTest)
        advanceUntilIdle()
        failNextPage = true

        underTest.processAction(
            FolderBrowserAction.VisibleRangeChanged(PAGE_SIZE - 5..PAGE_SIZE - 1)
        )
        advanceUntilIdle()
        assertThat(underTest.uiState.value.isNextPageFailed).isTrue()
        assertThat(underTest.itemIds()).hasSize(PAGE_SIZE)

        underTest.processAction(FolderBrowserAction.RetryLoadClicked)
        advanceUntilIdle()

        assertThat(underTest.uiState.value.isNextPageFailed).isFalse()
        assertThat(underTest.itemIds()).hasSize(PAGE_SIZE * 2)
        assertThat(underTest.uiState.value.hasMore).isTrue()
    }

    @Test
    fun `test that a folder without media does not offer media discovery`() = runTest {
        wheneverBlocking { getFolderChildInfoUseCase(any(), any(), any()) }
            .thenReturn(folderChildInfo(total = 10, mediaFiles = 0))
        val underTest = createViewModel()
        advanceUntilIdle()

        assertThat(underTest.uiState.value.hasMediaItems).isFalse()
        assertThat(underTest.uiState.value.isMediaDiscoveryAllowed).isFalse()
    }

    @Test
    fun `test that media discovery is not allowed when the source does not offer it and the folder has media`() =
        runTest {
            wheneverBlocking { getFolderChildInfoUseCase(any(), any(), any()) }
                .thenReturn(folderChildInfo(total = 10, mediaFiles = 7))
            val underTest = createViewModel(nodeSourceType = NodeSourceType.INCOMING_SHARES)
            advanceUntilIdle()

            assertThat(underTest.uiState.value.hasMediaItems).isTrue()
            assertThat(underTest.uiState.value.isMediaDiscoveryAllowed).isFalse()
        }

    @Test
    fun `test that an unanswered child info query leaves the total unknown`() = runTest {
        wheneverBlocking { getFolderChildInfoUseCase(any(), any(), any()) }.thenReturn(null)
        val underTest = createViewModel()
        advanceUntilIdle()

        assertThat(underTest.uiState.value.total).isNull()
        assertThat(underTest.uiState.value.hasMediaItems).isFalse()
    }

    @Test
    fun `test that the child info is read again when the folder changes and not after a page`() =
        runTest {
            val underTest = createViewModel()
            observe(underTest)
            advanceUntilIdle()
            verify(getFolderChildInfoUseCase, times(1)).invoke(any(), any(), any())

            underTest.processAction(
                FolderBrowserAction.VisibleRangeChanged(PAGE_SIZE - 5..PAGE_SIZE - 1)
            )
            advanceUntilIdle()
            verify(getFolderChildInfoUseCase, times(1)).invoke(any(), any(), any())

            nodeUpdates.emit(NodeChanges.Attributes)
            advanceUntilIdle()

            verify(getFolderChildInfoUseCase, times(2)).invoke(any(), any(), any())
        }

    @Test
    fun `test that the media count is not asked for where media discovery can never show`() =
        runTest {
            createViewModel(nodeSourceType = NodeSourceType.INCOMING_SHARES)
            createViewModel(currentFolderId = NodeId(-1L))
            advanceUntilIdle()

            verify(getFolderChildInfoUseCase, never()).invoke(
                nodeId = any(),
                excludeSensitives = any(),
                includeMediaCount = eq(true),
            )
        }

    @Test
    fun `test that the title is the device name when the folder is a device folder`() = runTest {
        val deviceFolderInfo = nodeInfo("WpLfcjlbW0yT1EyV", decrypted = true)
        wheneverBlocking { getNodeInfoByIdUseCase(any()) }.thenReturn(deviceFolderInfo)
        wheneverBlocking { getDeviceFolderNameUseCase(folderId) }.thenReturn("OnePlus")

        val underTest = createViewModel()
        observe(underTest)
        advanceUntilIdle()

        assertThat(underTest.uiState.value.title).isEqualTo(LocalizedText.Literal("OnePlus"))
    }

    @Test
    fun `test that an Attributes update refreshes the title and write permission`() = runTest {
        val underTest = createViewModel()
        observe(underTest)
        advanceUntilIdle()
        val renamed = nodeInfo("Renamed", decrypted = true)
        wheneverBlocking { getNodeInfoByIdUseCase(any()) }.thenReturn(renamed)

        nodeUpdates.emit(NodeChanges.Attributes)
        advanceUntilIdle()

        assertThat(underTest.uiState.value.title).isEqualTo(LocalizedText.Literal("Renamed"))
        verify(getNodeAccessPermission, times(2)).invoke(folderId)
    }

    @Test
    fun `test that a folder change while the state is not collected is re-read once it is`() =
        runTest {
            val underTest = createViewModel()
            advanceUntilIdle()
            val requestsBefore = pageRequests.size

            nodeUpdates.emit(NodeChanges.Attributes)
            advanceUntilIdle()
            assertThat(pageRequests).hasSize(requestsBefore)

            observe(underTest)
            advanceUntilIdle()
            assertThat(pageRequests).hasSize(requestsBefore + 1)
        }

    @Test
    fun `test that the view type follows the folder view type flow`() = runTest {
        val underTest = createViewModel()
        advanceUntilIdle()
        assertThat(underTest.uiState.value.currentViewType).isEqualTo(ViewType.LIST)

        viewTypes.value = ViewType.GRID
        runCurrent()

        assertThat(underTest.uiState.value.currentViewType).isEqualTo(ViewType.GRID)
    }

    @Test
    fun `test that ChangeViewTypeClicked stores the view type for the folder and tracks the event`() =
        runTest {
            val underTest = createViewModel()
            advanceUntilIdle()

            underTest.processAction(FolderBrowserAction.ChangeViewTypeClicked(ViewType.GRID))
            advanceUntilIdle()

            verify(setFolderViewTypeUseCase).invoke(
                folderKey = eq("folderKey"),
                viewType = eq(ViewType.GRID),
                currentSortOrder = eq(SortOrder.ORDER_DEFAULT_ASC),
                orElse = any(),
            )
            assertThat(analyticsExtension.events).contains(ViewModeGridMenuItemEvent)
        }

    @Test
    fun `test that the sort order and its configuration follow the folder sort order flow`() =
        runTest {
            val sizeConfiguration =
                NodeSortConfiguration.default.copy(sortOption = NodeSortOption.Size)
            whenever(
                nodeSortConfigurationUiMapper(
                    eq(SortOrder.ORDER_SIZE_DESC),
                    any()
                )
            ).thenReturn(sizeConfiguration)
            val underTest = createViewModel()
            advanceUntilIdle()

            sortOrders.value = SortOrder.ORDER_SIZE_DESC
            advanceUntilIdle()

            assertThat(underTest.uiState.value.selectedSortOrder).isEqualTo(SortOrder.ORDER_SIZE_DESC)
            assertThat(underTest.uiState.value.selectedSortConfiguration).isEqualTo(
                sizeConfiguration
            )
        }

    @Test
    fun `test that a sort order change starts paging again at offset 0 with the new order`() =
        runTest {
            val underTest = createViewModel()
            advanceUntilIdle()

            sortOrders.value = SortOrder.ORDER_SIZE_DESC
            advanceUntilIdle()

            verify(getNodeListPageUseCase).invoke(
                any(),
                eq(folderId),
                eq(SortOrder.ORDER_SIZE_DESC),
                any(),
                eq(PageRequest(offset = 0, limit = PAGE_SIZE)),
            )
            assertThat(underTest.itemIds()).hasSize(PAGE_SIZE)
        }

    @Test
    fun `test that a sort order change keeps the items until the new first page lands`() = runTest {
        val underTest = createViewModel()
        advanceUntilIdle()
        val hold = CompletableDeferred<Unit>()
        wheneverBlocking {
            getNodeListPageUseCase(
                any(),
                any(),
                eq(SortOrder.ORDER_SIZE_DESC),
                any(),
                any()
            )
        }
            .doSuspendableAnswer { invocation ->
                hold.await()
                val request = invocation.getArgument<PageRequest>(4)
                NodePage(
                    nodes = source.take(request.limit).reversed(),
                    nextOffset = request.limit,
                    hasMore = false
                )
            }

        sortOrders.value = SortOrder.ORDER_SIZE_DESC
        runCurrent()

        assertThat(underTest.uiState.value.isLoading).isFalse()
        assertThat(underTest.itemIds()).isEqualTo((1L..PAGE_SIZE).toList())

        hold.complete(Unit)
        advanceUntilIdle()

        assertThat(underTest.itemIds().first()).isEqualTo(PAGE_SIZE.toLong())
    }

    @Test
    fun `test that setCloudSortOrder stores the mapped order for the folder`() = runTest {
        val underTest = createViewModel()
        advanceUntilIdle()

        underTest.setCloudSortOrder(NodeSortConfiguration.default.copy(sortOption = NodeSortOption.Size))
        advanceUntilIdle()

        verify(setFolderSortOrderUseCase).invoke(
            folderKey = eq("folderKey"),
            sortOrder = eq(SortOrder.ORDER_SIZE_DESC),
            currentViewType = eq(ViewType.LIST),
            orElse = any(),
        )
    }

    @Test
    fun `test that a folder inside incoming shares pages by the cloud sort order when no folder order is stored`() =
        runTest {
            whenever(monitorFolderSortOrderUseCase(folderKey = anyOrNull(), orElse = any()))
                .thenAnswer { it.getArgument<Flow<SortOrder>>(1) }
            whenever(monitorSortCloudOrderUseCase())
                .thenReturn(MutableStateFlow(SortOrder.ORDER_SIZE_DESC))

            val underTest = createViewModel(nodeSourceType = NodeSourceType.INCOMING_SHARES)
            advanceUntilIdle()

            assertThat(underTest.uiState.value.selectedSortOrder).isEqualTo(SortOrder.ORDER_SIZE_DESC)
            verify(getNodeListPageUseCase).invoke(
                eq(NodeSourceType.INCOMING_SHARES),
                eq(folderId),
                eq(SortOrder.ORDER_SIZE_DESC),
                any(),
                eq(PageRequest(offset = 0, limit = PAGE_SIZE)),
            )
        }

    @Test
    fun `test that setCloudSortOrder saves the cloud sort order for a folder inside incoming shares when no folder order is stored`() =
        runTest {
            wheneverBlocking { setFolderSortOrderUseCase(any(), any(), any(), any()) }
                .doSuspendableAnswer { invocation ->
                    invocation.getArgument<suspend (SortOrder) -> Unit>(3)
                        .invoke(invocation.getArgument(1))
                }
            val underTest = createViewModel(nodeSourceType = NodeSourceType.INCOMING_SHARES)
            advanceUntilIdle()

            underTest.setCloudSortOrder(NodeSortConfiguration.default.copy(sortOption = NodeSortOption.Size))
            advanceUntilIdle()

            verify(setCloudSortOrderUseCase).invoke(SortOrder.ORDER_SIZE_DESC)
        }

    @Test
    fun `test that hidden nodes are excluded from the SDK query when enabled and not shown`() =
        runTest {
            hiddenNodesEnabled.value = true
            showHiddenItems.value = false
            val underTest = createViewModel()
            advanceUntilIdle()

            verify(getNodeListPageUseCase).invoke(any(), eq(folderId), any(), eq(true), any())
            verify(getFolderChildInfoUseCase).invoke(
                nodeId = folderId,
                excludeSensitives = true,
                includeMediaCount = true,
            )
        }

    @Test
    fun `test that hidden nodes are included and the total is read when the feature is off`() =
        runTest {
            val underTest = createViewModel()
            advanceUntilIdle()

            verify(getNodeListPageUseCase).invoke(any(), eq(folderId), any(), eq(false), any())
            assertThat(underTest.uiState.value.total).isEqualTo(source.size)
        }

    @Test
    fun `test that hidden nodes are never excluded in a shared folder`() = runTest {
        hiddenNodesEnabled.value = true
        showHiddenItems.value = false
        createViewModel(nodeSourceType = NodeSourceType.INCOMING_SHARES)
        advanceUntilIdle()

        verify(getNodeListPageUseCase).invoke(any(), eq(folderId), any(), eq(false), any())
    }

    @Test
    fun `test that hidden nodes are never excluded in a linked folder`() = runTest {
        hiddenNodesEnabled.value = true
        showHiddenItems.value = false
        createViewModel(nodeSourceType = NodeSourceType.LINKS)
        advanceUntilIdle()

        verify(getNodeListPageUseCase).invoke(any(), eq(folderId), any(), eq(false), any())
    }

    @Test
    fun `test that hidden nodes are never excluded in the rubbish bin`() = runTest {
        hiddenNodesEnabled.value = true
        showHiddenItems.value = false
        createViewModel(nodeSourceType = NodeSourceType.RUBBISH_BIN)
        advanceUntilIdle()

        verify(getNodeListPageUseCase).invoke(any(), eq(folderId), any(), eq(false), any())
    }

    @Test
    fun `test that the contact banner is shown for an incoming share from an unverified contact`() =
        runTest {
            wheneverBlocking { getContactVerificationWarningUseCase() }.thenReturn(true)
            wheneverBlocking { getIncomingShareParentUserEmailUseCase(folderId) }.thenReturn("owner@mega.nz")
            wheneverBlocking { areCredentialsVerifiedUseCase("owner@mega.nz") }.thenReturn(false)
            val underTest = createViewModel(nodeSourceType = NodeSourceType.INCOMING_SHARES)
            advanceUntilIdle()

            assertThat(underTest.uiState.value.showContactNotVerifiedBanner).isTrue()
        }

    @Test
    fun `test that the contact banner is hidden for an incoming share from a verified contact`() =
        runTest {
            wheneverBlocking { getContactVerificationWarningUseCase() }.thenReturn(true)
            wheneverBlocking { getIncomingShareParentUserEmailUseCase(folderId) }.thenReturn("owner@mega.nz")
            wheneverBlocking { areCredentialsVerifiedUseCase("owner@mega.nz") }.thenReturn(true)
            val underTest = createViewModel(nodeSourceType = NodeSourceType.INCOMING_SHARES)
            advanceUntilIdle()

            assertThat(underTest.uiState.value.showContactNotVerifiedBanner).isFalse()
        }

    @Test
    fun `test that contact verification is never checked for Cloud Drive`() = runTest {
        wheneverBlocking { getContactVerificationWarningUseCase() }.thenReturn(true)
        val underTest = createViewModel()
        advanceUntilIdle()

        assertThat(underTest.uiState.value.showContactNotVerifiedBanner).isFalse()
        verify(getContactVerificationWarningUseCase, never()).invoke()
        verify(getIncomingShareParentUserEmailUseCase, never()).invoke(any())
    }

    @Test
    fun `test that contact verification is never checked for a linked folder`() = runTest {
        wheneverBlocking { getContactVerificationWarningUseCase() }.thenReturn(true)
        createViewModel(nodeSourceType = NodeSourceType.LINKS)
        advanceUntilIdle()

        verify(getContactVerificationWarningUseCase, never()).invoke()
    }

    @Test
    fun `test that contact verification is passed to the mapper for a shared folder`() = runTest {
        wheneverBlocking { getContactVerificationWarningUseCase() }.thenReturn(true)
        createViewModel(nodeSourceType = NodeSourceType.OUTGOING_SHARES)
        advanceUntilIdle()

        verify(nodeViewItemMapper).invoke(
            nodeList = any(),
            nodeSourceType = eq(NodeSourceType.OUTGOING_SHARES),
            highlightedNodeId = anyOrNull(),
            isHiddenNodesEnabled = any(),
            highlightedNames = anyOrNull(),
            isContactVerificationOn = eq(true),
            isPublicNodes = any(),
        )
    }

    @Test
    fun `test that a visible range near the end loads the next page`() = runTest {
        val underTest = createViewModel()
        advanceUntilIdle()

        underTest.processAction(FolderBrowserAction.VisibleRangeChanged(PAGE_SIZE - 5..PAGE_SIZE - 1))
        advanceUntilIdle()

        assertThat(pageRequests.last().offset).isEqualTo(PAGE_SIZE)
        assertThat(underTest.itemIds()).hasSize(source.size)
        assertThat(underTest.uiState.value.hasMore).isFalse()
    }

    @Test
    fun `test that pages keep loading until the highlighted node is in the list`() = runTest {
        source = nodes(1L..(PAGE_SIZE * 3L))
        highlightedId = NodeId(PAGE_SIZE * 2L + 1)
        val underTest = createViewModel(highlightedNodeId = highlightedId)
        advanceUntilIdle()

        assertThat(underTest.itemIds()).contains(PAGE_SIZE * 2L + 1)
        assertThat(underTest.uiState.value.items.any { it.isHighlighted }).isTrue()
        // The second request is widened to reach the node, so two requests cover it
        assertThat(pageRequests.map { it.offset }).containsExactly(0, PAGE_SIZE).inOrder()
    }

    @Test
    fun `test that highlight paging stops when the folder ends without the node`() = runTest {
        source = nodes(1L..(PAGE_SIZE * 2L))
        val underTest = createViewModel(highlightedNodeId = NodeId(999_999L))
        advanceUntilIdle()

        assertThat(underTest.itemIds()).hasSize(PAGE_SIZE * 2)
        assertThat(underTest.uiState.value.hasMore).isFalse()
    }

    @Test
    fun `test that a cancelled folder details refresh publishes nothing`() = runTest {
        val underTest = createViewModel()
        observe(underTest)
        advanceUntilIdle()
        val hold = CompletableDeferred<AccessPermission>()
        wheneverBlocking { getNodeAccessPermission(any()) }
            .doSuspendableAnswer { hold.await() }
            .thenReturn(AccessPermission.OWNER)

        nodeUpdates.emit(NodeChanges.Attributes)
        runCurrent()
        // A second change cancels the refresh that is still waiting on the permission
        nodeUpdates.emit(NodeChanges.Attributes)
        advanceUntilIdle()

        assertThat(underTest.uiState.value.hasWritePermission).isTrue()
    }

    @Test
    fun `test that the title given for the root is kept when the root node cannot be read`() = runTest {
        wheneverBlocking { getNodeInfoByIdUseCase(any()) }.thenReturn(null)
        val underTest = createViewModel(currentFolderId = NodeId(-1L))
        advanceUntilIdle()

        assertThat(underTest.uiState.value.title).isEqualTo(LocalizedText.Literal("Initial"))
        verify(getNodeInfoByIdUseCase).invoke(rootId)
    }

    @Test
    fun `test that the loaded row count is saved as pages land`() = runTest {
        val savedStateHandle = SavedStateHandle()
        val underTest = createViewModel(savedStateHandle = savedStateHandle)
        advanceUntilIdle()
        assertThat(savedStateHandle.get<Int>(LOADED_COUNT_KEY)).isEqualTo(PAGE_SIZE)

        underTest.processAction(FolderBrowserAction.VisibleRangeChanged(PAGE_SIZE - 5..PAGE_SIZE - 1))
        advanceUntilIdle()

        assertThat(savedStateHandle.get<Int>(LOADED_COUNT_KEY)).isEqualTo(source.size)
    }

    @Test
    fun `test that a saved row count is reloaded in one request after process death`() = runTest {
        source = nodes(1L..(PAGE_SIZE * 3L))
        val savedStateHandle = SavedStateHandle(mapOf(LOADED_COUNT_KEY to PAGE_SIZE + 120))
        val underTest = createViewModel(savedStateHandle = savedStateHandle)
        advanceUntilIdle()

        assertThat(pageRequests.first()).isEqualTo(PageRequest(offset = 0, limit = PAGE_SIZE + 120))
        assertThat(underTest.itemIds()).hasSize(PAGE_SIZE + 120)
    }

    @Test
    fun `test that a saved row count applies to the first pager only`() = runTest {
        source = nodes(1L..(PAGE_SIZE * 3L))
        val savedStateHandle = SavedStateHandle(mapOf(LOADED_COUNT_KEY to PAGE_SIZE * 2))
        createViewModel(savedStateHandle = savedStateHandle)
        advanceUntilIdle()

        sortOrders.value = SortOrder.ORDER_SIZE_DESC
        advanceUntilIdle()

        assertThat(pageRequests.last()).isEqualTo(PageRequest(offset = 0, limit = PAGE_SIZE))
    }

    @Test
    fun `test that uiState emits loading then the loaded page`() = runTest {
        val underTest = createViewModel()

        underTest.uiState.test {
            val loaded = expectMostRecentItem()
            assertThat(loaded.isLoading).isFalse()
            assertThat(loaded.items).hasSize(PAGE_SIZE)
        }
    }
}
