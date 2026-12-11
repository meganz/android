package mega.privacy.android.feature.clouddrive.presentation.audio

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.Offline
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.entity.search.SearchCategory
import mega.privacy.android.domain.entity.search.SearchParameters
import mega.privacy.android.domain.entity.search.SearchTarget
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.login.IsMegaApiLoggedInUseCase
import mega.privacy.android.domain.usecase.login.MonitorFetchNodesFinishUseCase
import mega.privacy.android.domain.usecase.network.MonitorOfflineModeEnabledUseCase
import mega.privacy.android.domain.usecase.node.MonitorRootNodeLoadedUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSortCloudOrderUseCase
import mega.privacy.android.domain.usecase.offline.MonitorOfflineNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.search.SearchUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.feature.clouddrive.presentation.audio.model.AudioAction
import mega.privacy.android.feature.clouddrive.presentation.audio.model.AudioUiState
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeViewItem
import mega.privacy.android.shared.nodes.policy.BuiltInNodeSourceUiPolicies
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistryImpl
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@ExtendWith(CoroutineMainDispatcherExtension::class)
class AudioViewModelTest {
    private lateinit var underTest: AudioViewModel

    private val searchUseCase: SearchUseCase = mock()
    private val setViewTypeUseCase: SetViewType = mock()
    private val monitorViewTypeUseCase: MonitorViewType = mock()
    private val nodeViewItemMapper: NodeViewItemMapper = mock()
    private val setCloudSortOrderUseCase: SetCloudSortOrder = mock()
    private val nodeSortConfigurationUiMapper: NodeSortConfigurationUiMapper = mock()
    private val monitorSortCloudOrderUseCase: MonitorSortCloudOrderUseCase = mock()
    private val monitorHiddenNodesEnabledUseCase: MonitorHiddenNodesEnabledUseCase = mock()
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase = mock()
    private val monitorNodeUpdatesUseCase: MonitorNodeUpdatesUseCase = mock()
    private val monitorOfflineNodeUpdatesUseCase: MonitorOfflineNodeUpdatesUseCase = mock()
    private val monitorFetchNodesFinishUseCase: MonitorFetchNodesFinishUseCase = mock()
    private val monitorRootNodeLoadedUseCase: MonitorRootNodeLoadedUseCase = mock()
    private val fetchNodesFinishFlow = MutableSharedFlow<Boolean>()
    private val rootNodeLoadedFlow = MutableStateFlow(true)
    private val monitorOfflineModeEnabledUseCase: MonitorOfflineModeEnabledUseCase = mock()
    private val offlineModeFlow = MutableStateFlow(false)
    private val isMegaApiLoggedInUseCase: IsMegaApiLoggedInUseCase = mock()
    private val nodeSourceUiPolicyRegistry =
        NodeSourceUiPolicyRegistryImpl(BuiltInNodeSourceUiPolicies.policies)

    private val sortOrderFlow = MutableStateFlow(SortOrder.ORDER_MODIFICATION_DESC)

    @BeforeEach
    fun setUpMain() {
        underTest = AudioViewModel(
            searchUseCase = searchUseCase,
            setViewTypeUseCase = setViewTypeUseCase,
            monitorViewTypeUseCase = monitorViewTypeUseCase,
            nodeViewItemMapper = nodeViewItemMapper,
            setCloudSortOrderUseCase = setCloudSortOrderUseCase,
            nodeSortConfigurationUiMapper = nodeSortConfigurationUiMapper,
            monitorSortCloudOrderUseCase = monitorSortCloudOrderUseCase,
            monitorHiddenNodesEnabledUseCase = monitorHiddenNodesEnabledUseCase,
            monitorShowHiddenItemsUseCase = monitorShowHiddenItemsUseCase,
            monitorNodeUpdatesUseCase = monitorNodeUpdatesUseCase,
            monitorOfflineNodeUpdatesUseCase = monitorOfflineNodeUpdatesUseCase,
            nodeSourceUiPolicyRegistry = nodeSourceUiPolicyRegistry,
            monitorFetchNodesFinishUseCase = monitorFetchNodesFinishUseCase,
            monitorRootNodeLoadedUseCase = monitorRootNodeLoadedUseCase,
            monitorOfflineModeEnabledUseCase = monitorOfflineModeEnabledUseCase,
            isMegaApiLoggedInUseCase = isMegaApiLoggedInUseCase,
        )
    }

    @AfterEach
    fun resetMocks() {
        reset(
            searchUseCase,
            setViewTypeUseCase,
            monitorViewTypeUseCase,
            nodeViewItemMapper,
            setCloudSortOrderUseCase,
            nodeSortConfigurationUiMapper,
            monitorSortCloudOrderUseCase,
            monitorHiddenNodesEnabledUseCase,
            monitorShowHiddenItemsUseCase,
            monitorNodeUpdatesUseCase,
            monitorOfflineNodeUpdatesUseCase,
            monitorFetchNodesFinishUseCase,
            monitorRootNodeLoadedUseCase,
            monitorOfflineModeEnabledUseCase,
            isMegaApiLoggedInUseCase,
        )
    }

    private fun setupStubs(
        domainNodes: List<TypedNode> = emptyList(),
        uiNodes: List<NodeViewItem<TypedNode>> = domainNodes.map {
            NodeViewItem(it)
        },
        hiddenNodesEnabled: Boolean = false,
        showHiddenItems: Boolean = false,
        isRootNodeLoaded: Boolean = true,
        isOfflineMode: Boolean = false,
        isMegaApiLoggedIn: Boolean = true,
    ) {
        rootNodeLoadedFlow.value = isRootNodeLoaded
        offlineModeFlow.value = isOfflineMode
        wheneverBlocking { isMegaApiLoggedInUseCase() }.thenReturn(isMegaApiLoggedIn)
        whenever(monitorRootNodeLoadedUseCase()).thenReturn(rootNodeLoadedFlow)
        whenever(monitorOfflineModeEnabledUseCase()).thenReturn(offlineModeFlow)
        whenever(monitorFetchNodesFinishUseCase()).thenReturn(fetchNodesFinishFlow)
        whenever(monitorNodeUpdatesUseCase()).thenReturn(
            flow {
                emit(NodeUpdate(emptyMap()))
                awaitCancellation()
            }
        )
        whenever(monitorOfflineNodeUpdatesUseCase()).thenReturn(
            flow {
                emit(emptyList())
                awaitCancellation()
            }
        )

        setCloudSortOrderUseCase.stub {
            on { invoke(any()) }.thenAnswer { invocation -> sortOrderFlow.tryEmit(invocation.arguments[0] as SortOrder) }
        }

        whenever(monitorSortCloudOrderUseCase()).thenReturn(
            sortOrderFlow
        )
        whenever(nodeSortConfigurationUiMapper(any(), any())).thenReturn(
            NodeSortConfiguration.default
        )
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(hiddenNodesEnabled))
        whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(showHiddenItems))
        searchUseCase.stub {
            on {
                invoke(
                    parentHandle = any(),
                    nodeSourceType = any(),
                    searchParameters = any(),
                )
            } doReturn domainNodes
        }
        nodeViewItemMapper.stub {
            on {
                invoke(
                    nodeList = domainNodes,
                    nodeSourceType = NodeSourceType.AUDIO,
                    highlightedNodeId = null,
                    highlightedNames = null,
                    isContactVerificationOn = false,
                    isHiddenNodesEnabled = hiddenNodesEnabled,
                )
            } doReturn uiNodes
        }
        whenever(monitorViewTypeUseCase()).thenReturn(flowOf(ViewType.LIST))
    }

    @Test
    fun `test that uiState loads items when monitors emit`() =
        runTest {
            setupStubs()

            underTest.uiState
                .filterIsInstance<AudioUiState.Data>()
                .test {
                    val data = awaitItem()
                    assertThat(data.items).isEmpty()
                    assertThat(data.currentViewType).isEqualTo(ViewType.LIST)
                    assertThat(data.selectedSortOrder).isEqualTo(SortOrder.ORDER_MODIFICATION_DESC)
                }
        }

    @Test
    fun `test that uiState stays loading when the search is empty before the root node is loaded`() =
        runTest {
            setupStubs(isRootNodeLoaded = false)

            underTest.uiState.test {
                assertThat(awaitItem()).isEqualTo(AudioUiState.Loading)
                expectNoEvents()
            }
        }

    @Test
    fun `test that uiState stays loading when offline and the SDK is logged in before the root node is loaded`() =
        runTest {
            setupStubs(isRootNodeLoaded = false, isOfflineMode = true, isMegaApiLoggedIn = true)

            underTest.uiState.test {
                assertThat(awaitItem()).isEqualTo(AudioUiState.Loading)
                expectNoEvents()
            }
        }

    @Test
    fun `test that uiState shows an empty result when offline and the SDK is not logged in`() =
        runTest {
            setupStubs(isRootNodeLoaded = false, isOfflineMode = true, isMegaApiLoggedIn = false)

            underTest.uiState
                .filterIsInstance<AudioUiState.Data>()
                .test {
                    assertThat(awaitItem().items).isEmpty()
                }
        }

    @Test
    fun `test that uiState shows an empty result when offline and the logged-in check fails`() =
        runTest {
            setupStubs(isRootNodeLoaded = false, isOfflineMode = true)
            wheneverBlocking { isMegaApiLoggedInUseCase() }.thenThrow(RuntimeException())

            underTest.uiState
                .filterIsInstance<AudioUiState.Data>()
                .test {
                    assertThat(awaitItem().items).isEmpty()
                }
        }

    @Test
    fun `test that uiState returns to loading when the app goes online before the root node is loaded`() =
        runTest {
            setupStubs(isRootNodeLoaded = false, isOfflineMode = true, isMegaApiLoggedIn = false)

            underTest.uiState.test {
                var state = awaitItem()
                while (state is AudioUiState.Loading) state = awaitItem()
                assertThat(state).isInstanceOf(AudioUiState.Data::class.java)

                offlineModeFlow.value = false

                assertThat(awaitItem()).isEqualTo(AudioUiState.Loading)
            }
        }

    @Test
    fun `test that uiState shows an empty result after the root node is loaded`() =
        runTest {
            setupStubs(isRootNodeLoaded = false)

            underTest.uiState.test {
                assertThat(awaitItem()).isEqualTo(AudioUiState.Loading)
                expectNoEvents()

                rootNodeLoadedFlow.value = true

                val data = expectMostRecentItem()
                assertThat(data).isInstanceOf(AudioUiState.Data::class.java)
                assertThat(data.items).isEmpty()
            }
        }

    @Test
    fun `test that uiState shows the items before the root node is reported as loaded`() =
        runTest {
            val node = mock<TypedFileNode> { on { id } doReturn NodeId(1L) }
            setupStubs(domainNodes = listOf(node), isRootNodeLoaded = false)

            underTest.uiState
                .filterIsInstance<AudioUiState.Data>()
                .test {
                    assertThat(awaitItem().items).hasSize(1)
                }
        }

    @Test
    fun `test that uiState sortOptions is the sortOptions of the audio policy`() =
        runTest {
            setupStubs()

            underTest.uiState
                .filterIsInstance<AudioUiState.Data>()
                .test {
                    assertThat(awaitItem().sortOptions).isEqualTo(
                        nodeSourceUiPolicyRegistry[NodeSourceType.AUDIO].sortOptions
                    )
                }
        }

    @Test
    fun `test that uiState falls back to the default sort order when the sort order is null`() =
        runTest {
            setupStubs()
            whenever(monitorSortCloudOrderUseCase()).thenReturn(flowOf<SortOrder?>(null))

            underTest.uiState
                .filterIsInstance<AudioUiState.Data>()
                .test {
                    assertThat(awaitItem().selectedSortOrder).isEqualTo(SortOrder.ORDER_DEFAULT_ASC)
                }
        }

    @Test
    fun `test that uiState falls back to the default sort order when the sort order flow fails`() =
        runTest {
            setupStubs()
            whenever(monitorSortCloudOrderUseCase()).thenReturn(flow { throw RuntimeException() })

            underTest.uiState
                .filterIsInstance<AudioUiState.Data>()
                .test {
                    assertThat(awaitItem().selectedSortOrder).isEqualTo(SortOrder.ORDER_DEFAULT_ASC)
                }
        }

    @Test
    fun `test that uiState maps search results into items`() = runTest {
        val fileNode = mock<TypedFileNode> {
            on { id } doReturn NodeId(42L)
        }
        setupStubs(domainNodes = listOf(fileNode))

        underTest.uiState
            .filterIsInstance<AudioUiState.Data>()
            .test {
                val loaded = awaitItem()
                assertThat(loaded.items).hasSize(1)
                assertThat(loaded.items[0].node.id).isEqualTo(NodeId(42L))
            }
    }

    @Test
    fun `test that processAction ItemClicked then OpenedFileNodeHandled updates openedFileNode`() =
        runTest {
            setupStubs()
            val fileNode = mock<TypedFileNode> {
                on { id } doReturn NodeId(7L)
            }
            underTest.processAction(AudioAction.ItemClicked(fileNode))
            advanceUntilIdle()

            underTest.uiState
                .filterIsInstance<AudioUiState.Data>()
                .test {
                    val opened = awaitItem()
                    assertThat(opened.openedFileNode).isEqualTo(fileNode)

                    underTest.processAction(AudioAction.OpenedFileNodeHandled)
                    val cleared = awaitItem()
                    assertThat(cleared.openedFileNode).isNull()
                }
        }

    @Test
    fun `test that setCloudSortOrder maps configuration and invokes use case`() =
        runTest {
            setupStubs()
            val config = NodeSortConfiguration.default
            val sortOrder = SortOrder.ORDER_MODIFICATION_DESC
            whenever(nodeSortConfigurationUiMapper(config)).thenReturn(sortOrder)

            underTest.setCloudSortOrder(config)
            advanceUntilIdle()

            verify(nodeSortConfigurationUiMapper).invoke(config)
            verify(setCloudSortOrderUseCase).invoke(sortOrder)
        }

    @Test
    fun `test that isHiddenNodesEnabled is passed to the mapper`() =
        runTest {
            setupStubs(
                hiddenNodesEnabled = true
            )

            underTest.uiState
                .filterIsInstance<AudioUiState.Data>()
                .test {
                    awaitItem()
                    verify(nodeViewItemMapper, atLeastOnce()).invoke(
                        nodeList = emptyList(),
                        nodeSourceType = NodeSourceType.AUDIO,
                        highlightedNodeId = null,
                        highlightedNames = null,
                        isContactVerificationOn = false,
                        isHiddenNodesEnabled = true,
                    )
                }
        }

    @Test
    fun `test that uiState filters sensitive nodes when showHiddenItems is false and hiddenNodes is enabled`() =
        runTest {
            val sensitiveNode = mock<TypedFileNode> {
                on { id } doReturn NodeId(1L)
            }
            val normalNode = mock<TypedFileNode> {
                on { id } doReturn NodeId(2L)
            }
            val domainNodes = listOf(sensitiveNode, normalNode)
            val uiNodes = listOf<NodeViewItem<TypedNode>>(
                NodeViewItem(sensitiveNode, isSensitive = true),
                NodeViewItem(normalNode, isSensitive = false),
            )
            setupStubs(
                domainNodes = domainNodes,
                uiNodes = uiNodes,
                hiddenNodesEnabled = true,
                showHiddenItems = false,
            )


            underTest.uiState
                .filterIsInstance<AudioUiState.Data>()
                .test {
                    val loaded = awaitItem()
                    assertThat(loaded.items).hasSize(1)
                    assertThat(loaded.items[0].node.id).isEqualTo(NodeId(2L))
                }
        }

    @Test
    fun `test that uiState does not filter sensitive nodes when showHiddenItems is true and hiddenNodes is enabled`() =
        runTest {
            val sensitiveNode = mock<TypedFileNode> {
                on { id } doReturn NodeId(1L)
            }
            val normalNode = mock<TypedFileNode> {
                on { id } doReturn NodeId(2L)
            }
            val domainNodes = listOf(sensitiveNode, normalNode)
            val uiNodes = listOf<NodeViewItem<TypedNode>>(
                NodeViewItem(sensitiveNode, isSensitive = true),
                NodeViewItem(normalNode, isSensitive = false),
            )
            setupStubs(
                domainNodes = domainNodes,
                uiNodes = uiNodes,
                hiddenNodesEnabled = true,
                showHiddenItems = true,
            )


            underTest.uiState
                .filterIsInstance<AudioUiState.Data>()
                .test {
                    val loaded = awaitItem()
                    assertThat(loaded.items).hasSize(2)
                }
        }

    @Test
    fun `test that audioItems are refreshed when monitorNodeUpdatesUseCase emits`() =
        runTest {
            val nodeUpdateFlow = MutableStateFlow(NodeUpdate(emptyMap()))
            val testNode = mock<FileNode> {
                on { id }.thenReturn(NodeId(1L))
            }
            val fileNode = mock<TypedFileNode> {
                on { id } doReturn NodeId(42L)
            }
            setupStubs(domainNodes = listOf(fileNode))
            monitorNodeUpdatesUseCase.stub {
                on { invoke() }.thenReturn(nodeUpdateFlow)
            }

            underTest.uiState
                .filterIsInstance<AudioUiState.Data>()
                .test {
                    assertThat(awaitItem().items).isNotEmpty()
                    clearInvocations(searchUseCase)

                    nodeUpdateFlow.emit(NodeUpdate(mapOf(testNode to emptyList())))
                    verify(searchUseCase).invoke(
                        NodeId(-1),
                        NodeSourceType.AUDIO,
                        SearchParameters(
                            query = "",
                            searchTarget = SearchTarget.ROOT_NODES,
                            searchCategory = SearchCategory.AUDIO,
                        ),
                    )
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that audioItems are refreshed when monitorOfflineNodeUpdatesUseCase emits`() =
        runTest {
            val offlineUpdatesFlow = MutableSharedFlow<List<Offline>>(extraBufferCapacity = 1)
            val testOffline = mock<Offline> {
                on { id }.thenReturn(1)
            }
            val fileNode = mock<TypedFileNode> {
                on { id } doReturn NodeId(42L)
            }
            setupStubs(domainNodes = listOf(fileNode))
            monitorOfflineNodeUpdatesUseCase.stub {
                on { invoke() }.thenReturn(offlineUpdatesFlow)
            }

            underTest.uiState
                .filterIsInstance<AudioUiState.Data>()
                .test {
                    assertThat(awaitItem().items).isNotEmpty()
                    clearInvocations(searchUseCase)

                    offlineUpdatesFlow.emit(listOf(testOffline))
                    verify(searchUseCase).invoke(
                        NodeId(-1),
                        NodeSourceType.AUDIO,
                        SearchParameters(
                            query = "",
                            searchTarget = SearchTarget.ROOT_NODES,
                            searchCategory = SearchCategory.AUDIO,
                        ),
                    )
                    cancelAndIgnoreRemainingEvents()
                }
        }
}
