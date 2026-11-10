package mega.privacy.android.feature.clouddrive.presentation.rubbishbin

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.AccountSubscriptionCycle
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.account.AccountDetail
import mega.privacy.android.domain.entity.account.AccountLevelDetail
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.entity.node.SortDirection
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.usecase.GetBusinessStatusUseCase
import mega.privacy.android.domain.usecase.GetCloudSortOrder
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.GetParentNodeUseCase
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.account.MonitorAccountDetailUseCase
import mega.privacy.android.domain.usecase.network.IsConnectedToInternetUseCase
import mega.privacy.android.domain.usecase.network.MonitorOfflineModeEnabledUseCase
import mega.privacy.android.domain.usecase.node.CleanRubbishBinUseCase
import mega.privacy.android.domain.usecase.node.GetNodesByIdInChunkUseCase
import mega.privacy.android.domain.usecase.node.IsNodeDeletedFromBackupsUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.rubbishbin.GetRubbishBinFolderUseCase
import mega.privacy.android.domain.usecase.rubbishbin.GetRubbishBinNodeChildrenUseCase
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.feature.clouddrive.presentation.rubbishbin.model.RubbishBinAction
import mega.privacy.android.navigation.destination.RubbishBinNavKey
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.NodeViewItem
import mega.privacy.android.shared.nodes.policy.BuiltInNodeSourceUiPolicies
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistryImpl
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NewRubbishBinViewModelTest {

    private lateinit var underTest: NewRubbishBinViewModel

    private val monitorNodeUpdatesFakeFlow = MutableSharedFlow<NodeUpdate>()
    private val monitorNodeUpdatesUseCase = mock<MonitorNodeUpdatesUseCase>()
    private val getParentNodeUseCase = mock<GetParentNodeUseCase>()
    private val isNodeDeletedFromBackupsUseCase = mock<IsNodeDeletedFromBackupsUseCase>()
    private val setViewType = mock<SetViewType>()
    private val monitorViewType = mock<MonitorViewType>()
    private val getCloudSortOrder = mock<GetCloudSortOrder>()
    private val setCloudSortOrder = mock<SetCloudSortOrder>()
    private val getRubbishBinFolderUseCase = mock<GetRubbishBinFolderUseCase>()
    private val getRubbishBinNodeChildrenUseCase = mock<GetRubbishBinNodeChildrenUseCase>()
    private val monitorAccountDetailUseCase = mock<MonitorAccountDetailUseCase>()
    private val accountDetailFakeFlow = MutableSharedFlow<AccountDetail>()
    private val getBusinessStatusUseCase = mock<GetBusinessStatusUseCase>()
    private val isConnectedToInternetUseCase = mock<IsConnectedToInternetUseCase>()
    private val monitorOfflineModeEnabledUseCase = mock<MonitorOfflineModeEnabledUseCase>()
    private val getNodeByIdUseCase = mock<GetNodeByIdUseCase>()
    private val nodeViewItemMapper = mock<NodeViewItemMapper>()
    private val nodeSortConfigurationUiMapper = mock<NodeSortConfigurationUiMapper>()
    private val cleanRubbishBinUseCase = mock<CleanRubbishBinUseCase>()
    private val getNodesByIdInChunkUseCase = mock<GetNodesByIdInChunkUseCase>()
    private val nodeSourceUiPolicyRegistry =
        NodeSourceUiPolicyRegistryImpl(BuiltInNodeSourceUiPolicies.policies)

    @BeforeEach
    fun setUp() {
        runBlocking {
            stubCommon()
        }
        initViewModel()
    }

    @AfterEach
    fun reset() {
        reset(
            getParentNodeUseCase,
            isNodeDeletedFromBackupsUseCase,
            setViewType,
            getCloudSortOrder,
            setCloudSortOrder,
            getRubbishBinFolderUseCase,
            getRubbishBinNodeChildrenUseCase,
            getBusinessStatusUseCase,
            isConnectedToInternetUseCase,
            getNodeByIdUseCase,
            nodeViewItemMapper,
            nodeSortConfigurationUiMapper,
        )
    }

    private fun initViewModel() {
        underTest = NewRubbishBinViewModel(
            monitorNodeUpdatesUseCase = monitorNodeUpdatesUseCase,
            getParentNodeUseCase = getParentNodeUseCase,
            getRubbishBinNodeChildrenUseCase = getRubbishBinNodeChildrenUseCase,
            isNodeDeletedFromBackupsUseCase = isNodeDeletedFromBackupsUseCase,
            setViewType = setViewType,
            monitorViewType = monitorViewType,
            getCloudSortOrder = getCloudSortOrder,
            setCloudSortOrder = setCloudSortOrder,
            getRubbishBinFolderUseCase = getRubbishBinFolderUseCase,
            monitorAccountDetailUseCase = monitorAccountDetailUseCase,
            getBusinessStatusUseCase = getBusinessStatusUseCase,
            isConnectedToInternetUseCase = isConnectedToInternetUseCase,
            monitorOfflineModeEnabledUseCase = monitorOfflineModeEnabledUseCase,
            getNodeByIdUseCase = getNodeByIdUseCase,
            nodeViewItemMapper = nodeViewItemMapper,
            nodeSortConfigurationUiMapper = nodeSortConfigurationUiMapper,
            cleanRubbishBinUseCase = cleanRubbishBinUseCase,
            nodeSourceUiPolicyRegistry = nodeSourceUiPolicyRegistry,
            navKey = RubbishBinNavKey(null),
            getNodesByIdInChunkUseCase = getNodesByIdInChunkUseCase,
        )
    }

    @Test
    fun `test that initial state is returned`() = runTest {
        underTest.uiState.test {
            val initial = awaitItem()
            assertThat(initial.currentFolderId.longValue).isEqualTo(-1L)
            assertThat(initial.parentFolderId).isNull()
            assertThat(initial.items).isEmpty()
            assertThat(initial.currentViewType).isEqualTo(ViewType.LIST)
            assertThat(initial.sortConfiguration).isEqualTo(NodeSortConfiguration.default)
            assertThat(initial.isHiddenNodesEnabled).isFalse()
        }
    }

    @Test
    fun `test that the screen is not in offline mode with a connection`() = runTest {
        underTest.uiState.test {
            assertThat(awaitItem().isOfflineMode).isFalse()
        }
    }

    @Test
    fun `test that the screen is in offline mode when offline mode is enabled`() = runTest {
        whenever(monitorOfflineModeEnabledUseCase()).thenReturn(flowOf(true))
        initViewModel()

        underTest.uiState.map { it.isOfflineMode }.distinctUntilChanged().test {
            assertThat(awaitItem()).isTrue()
        }
    }

    @Test
    fun `test that sortOptions is the sortOptions of the rubbish bin policy`() = runTest {
        underTest.uiState.test {
            assertThat(awaitItem().sortOptions).isEqualTo(
                nodeSourceUiPolicyRegistry[NodeSourceType.RUBBISH_BIN].sortOptions
            )
        }
    }

    @Test
    fun `test that rubbish bin handle is updated if new value provided`() = runTest {
        underTest.uiState.map { it.currentFolderId.longValue }.distinctUntilChanged()
            .test {
                val newValue = 123456789L
                assertThat(awaitItem()).isEqualTo(-1L)
                underTest.setRubbishBinHandle(newValue)
                assertThat(awaitItem()).isEqualTo(newValue)
                cancelAndIgnoreRemainingEvents()
            }
    }

    @Test
    fun `test that on setting rubbish bin handle rubbish bin node returns empty list`() =
        runTest {
            val newValue = 123456789L
            whenever(getRubbishBinNodeChildrenUseCase.invoke(newValue)).thenReturn(ArrayList())
            whenever(
                nodeViewItemMapper(
                    nodeList = any(),
                    nodeSourceType = eq(NodeSourceType.RUBBISH_BIN),
                    highlightedNodeId = eq(null),
                    isHiddenNodesEnabled = any(),
                    highlightedNames = eq(null),
                    isContactVerificationOn = eq(false),
                    isPublicNodes = eq(false),
                )
            ).thenReturn(emptyList())
            monitorNodeUpdatesFakeFlow.emit(NodeUpdate(emptyMap()))
            underTest.setRubbishBinHandle(newValue)
            assertThat(underTest.uiState.value.items.size).isEqualTo(0)
        }

    @Test
    fun `test that on clicking on change view type to Grid it calls setViewType atleast once`() =
        runTest {
            underTest.processAction(RubbishBinAction.ChangeViewTypeClicked)
            verify(setViewType, times(1)).invoke(ViewType.GRID)
        }

    @Test
    fun `test that isHiddenNodesEnabled is true and items are remapped when a paid account detail is emitted`() = runTest {
        stubCommon()
        initViewModel()
        val newAccountDetail = AccountDetail(
            levelDetail = AccountLevelDetail(
                accountType = AccountType.PRO_I,
                subscriptionStatus = null,
                subscriptionRenewTime = 0,
                accountSubscriptionCycle = AccountSubscriptionCycle.YEARLY,
                proExpirationTime = 0L,
                accountPlanDetail = null,
                accountSubscriptionDetailList = listOf(),
            )
        )
        val remappedItems = listOf(NodeViewItem<TypedNode>(node = mock<TypedFolderNode>()))
        whenever(
            nodeViewItemMapper(
                nodeList = any(),
                nodeSourceType = eq(NodeSourceType.RUBBISH_BIN),
                highlightedNodeId = eq(null),
                isHiddenNodesEnabled = eq(true),
                highlightedNames = eq(null),
                isContactVerificationOn = eq(false),
                isPublicNodes = eq(false),
            )
        ).thenReturn(remappedItems)

        accountDetailFakeFlow.emit(newAccountDetail)

        val state = underTest.uiState.value
        assertThat(state.isHiddenNodesEnabled).isTrue()
        assertThat(state.items).isEqualTo(remappedItems)
    }

    @Test
    fun `test that the remap does not overwrite items loaded while it runs`() = runTest {
        val chunkFlow = MutableSharedFlow<Pair<List<TypedNode>, Boolean>>()
        val chunkNode = mock<TypedFolderNode>()
        val chunkItems = listOf(NodeViewItem<TypedNode>(node = chunkNode))
        val remapGate = CompletableDeferred<Unit>()
        stubCommon()
        whenever(getNodesByIdInChunkUseCase(any(), any())).thenReturn(chunkFlow)
        whenever(
            nodeViewItemMapper(
                nodeList = eq(emptyList()),
                nodeSourceType = eq(NodeSourceType.RUBBISH_BIN),
                highlightedNodeId = eq(null),
                isHiddenNodesEnabled = eq(true),
                highlightedNames = eq(null),
                isContactVerificationOn = eq(false),
                isPublicNodes = eq(false),
            )
        ).doSuspendableAnswer {
            remapGate.await()
            emptyList()
        }
        whenever(
            nodeViewItemMapper(
                nodeList = eq(listOf(chunkNode)),
                nodeSourceType = eq(NodeSourceType.RUBBISH_BIN),
                highlightedNodeId = eq(null),
                isHiddenNodesEnabled = any(),
                highlightedNames = eq(null),
                isContactVerificationOn = eq(false),
                isPublicNodes = eq(false),
            )
        ).thenReturn(chunkItems)
        initViewModel()

        accountDetailFakeFlow.emit(paidAccountDetail())
        chunkFlow.emit(listOf<TypedNode>(chunkNode) to false)
        remapGate.complete(Unit)

        assertThat(underTest.uiState.value.items).isEqualTo(chunkItems)
    }

    private fun paidAccountDetail() = AccountDetail(
        levelDetail = AccountLevelDetail(
            accountType = AccountType.PRO_I,
            subscriptionStatus = null,
            subscriptionRenewTime = 0,
            accountSubscriptionCycle = AccountSubscriptionCycle.YEARLY,
            proExpirationTime = 0L,
            accountPlanDetail = null,
            accountSubscriptionDetailList = listOf(),
        )
    )

    @Test
    fun `test that SetSortOrder updates sort configuration and refreshes nodes`() =
        runTest {
            val newSortConfig = NodeSortConfiguration(NodeSortOption.Name, SortDirection.Descending)
            whenever(nodeSortConfigurationUiMapper.invoke(newSortConfig)).thenReturn(SortOrder.ORDER_DEFAULT_DESC)
            whenever(
                nodeViewItemMapper(
                    nodeList = any(),
                    nodeSourceType = eq(NodeSourceType.RUBBISH_BIN),
                    highlightedNodeId = eq(null),
                    isHiddenNodesEnabled = any(),
                    highlightedNames = eq(null),
                    isContactVerificationOn = eq(false),
                    isPublicNodes = eq(false),
                )
            ).thenReturn(emptyList())

            underTest.processAction(RubbishBinAction.SetSortOrder(newSortConfig))

            verify(setCloudSortOrder).invoke(SortOrder.ORDER_DEFAULT_DESC)
            underTest.uiState.test {
                assertThat(awaitItem().sortConfiguration).isEqualTo(newSortConfig)
            }
        }

    @Test
    fun `test that isConnected returns connection status`() = runTest {
        whenever(isConnectedToInternetUseCase()).thenReturn(true)
        assertThat(underTest.isConnected).isTrue()

        whenever(isConnectedToInternetUseCase()).thenReturn(false)
        assertThat(underTest.isConnected).isFalse()
    }

    @Test
    fun `test that title is updated when current node name is available`() = runTest {
        val nodeName = "Test Folder"
        val mockNode = mock<TypedNode>()
        whenever(mockNode.name).thenReturn(nodeName)
        whenever(getNodeByIdUseCase(any(), any())).thenReturn(mockNode)
        whenever(
            nodeViewItemMapper(
                nodeList = any(),
                nodeSourceType = eq(NodeSourceType.RUBBISH_BIN),
                highlightedNodeId = eq(null),
                isHiddenNodesEnabled = any(),
                highlightedNames = eq(null),
                isContactVerificationOn = eq(false),
                isPublicNodes = eq(false),
            )
        ).thenReturn(emptyList())

        underTest.refreshNodes()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.title).isEqualTo(LocalizedText.Literal(nodeName))
        }
    }

    private suspend fun stubCommon() {
        whenever(monitorNodeUpdatesUseCase()).thenReturn(monitorNodeUpdatesFakeFlow)
        whenever(monitorViewType()).thenReturn(emptyFlow())
        whenever(getRubbishBinNodeChildrenUseCase(any())).thenReturn(emptyList())
        whenever(getParentNodeUseCase(NodeId(any()))).thenReturn(null)
        whenever(getCloudSortOrder()).thenReturn(SortOrder.ORDER_NONE)
        whenever(getRubbishBinFolderUseCase()).thenReturn(null)
        whenever(monitorAccountDetailUseCase()).thenReturn(accountDetailFakeFlow)
        whenever(isConnectedToInternetUseCase()).thenReturn(true)
        whenever(monitorOfflineModeEnabledUseCase()).thenReturn(flowOf(false))
        whenever(getNodeByIdUseCase(any(), any())).thenReturn(null)
        whenever(
            nodeViewItemMapper(
                nodeList = any(),
                nodeSourceType = eq(NodeSourceType.RUBBISH_BIN),
                highlightedNodeId = eq(null),
                isHiddenNodesEnabled = any(),
                highlightedNames = eq(null),
                isContactVerificationOn = eq(false),
                isPublicNodes = eq(false),
            )
        ).thenReturn(emptyList())
        whenever(nodeSortConfigurationUiMapper.invoke(SortOrder.ORDER_NONE)).thenReturn(
            NodeSortConfiguration.default
        )
    }

    @AfterEach
    fun resetMocks() {
        reset(
            monitorNodeUpdatesUseCase,
            getParentNodeUseCase,
            isNodeDeletedFromBackupsUseCase,
            setViewType,
            monitorViewType,
            getCloudSortOrder,
            setCloudSortOrder,
            getRubbishBinFolderUseCase,
            getRubbishBinNodeChildrenUseCase,
            monitorAccountDetailUseCase,
            getBusinessStatusUseCase,
            isConnectedToInternetUseCase,
            monitorOfflineModeEnabledUseCase,
            getNodeByIdUseCase,
            nodeViewItemMapper,
            nodeSortConfigurationUiMapper,
        )
    }
}