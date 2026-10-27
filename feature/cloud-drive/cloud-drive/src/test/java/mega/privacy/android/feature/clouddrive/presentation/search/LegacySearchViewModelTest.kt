package mega.privacy.android.feature.clouddrive.presentation.search

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeInfo
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodesLoadingState
import mega.privacy.android.domain.entity.node.SortDirection
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.entity.search.DateFilterOption
import mega.privacy.android.domain.entity.search.SearchCategory
import mega.privacy.android.domain.entity.search.SearchTarget
import mega.privacy.android.domain.entity.search.TypeFilterOption
import mega.privacy.android.domain.node.BuiltInNodeSourcePolicies
import mega.privacy.android.domain.node.NodeSourcePolicyRegistryImpl
import mega.privacy.android.domain.usecase.GetNodeInfoByIdUseCase
import mega.privacy.android.domain.usecase.GetRootNodeIdUseCase
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.canceltoken.CancelCancelTokenUseCase
import mega.privacy.android.domain.usecase.folderlink.GetPublicChildNodeFromIdUseCase
import mega.privacy.android.domain.usecase.node.GetAllNodeTagsUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesByIdUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSortCloudOrderUseCase
import mega.privacy.android.domain.usecase.search.ClearRecentSearchesUseCase
import mega.privacy.android.domain.usecase.search.MonitorRecentSearchesUseCase
import mega.privacy.android.domain.usecase.search.SaveRecentSearchUseCase
import mega.privacy.android.domain.usecase.search.SearchUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.feature.clouddrive.presentation.search.mapper.SearchParametersMapper
import mega.privacy.android.feature.clouddrive.presentation.search.mapper.SearchPlaceholderMapper
import mega.privacy.android.feature.clouddrive.presentation.search.mapper.TypeFilterToSearchMapper
import mega.privacy.android.feature.clouddrive.presentation.search.model.SearchFilterResult
import mega.privacy.android.feature.clouddrive.presentation.search.model.SearchFilterType
import mega.privacy.android.feature.clouddrive.presentation.search.model.SearchUiAction
import mega.privacy.android.feature.clouddrive.presentation.search.model.filterOptionsFor
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.mapper.NodeSourceTypeToSearchTargetMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.NodeViewItem
import mega.privacy.android.shared.nodes.policy.BuiltInNodeSourceUiPolicies
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistryImpl
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.atLeast
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class LegacySearchViewModelTest {
    private val searchUseCase: SearchUseCase = mock()
    private val cancelCancelTokenUseCase: CancelCancelTokenUseCase = mock()
    private val nodeViewItemMapper: NodeViewItemMapper = mock()
    private val typeFilterToSearchMapper: TypeFilterToSearchMapper = mock()
    private val setCloudSortOrderUseCase: SetCloudSortOrder = mock()
    private val nodeSortConfigurationUiMapper: NodeSortConfigurationUiMapper = mock()
    private val monitorSortCloudOrderUseCase: MonitorSortCloudOrderUseCase = mock()
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase = mock()
    private val monitorHiddenNodesEnabledUseCase: MonitorHiddenNodesEnabledUseCase = mock()
    private val monitorNodeUpdatesByIdUseCase: MonitorNodeUpdatesByIdUseCase = mock()
    private val setViewTypeUseCase: SetViewType = mock()
    private val monitorViewTypeUseCase: MonitorViewType = mock()
    private val nodeSourceTypeToSearchTargetMapper: NodeSourceTypeToSearchTargetMapper = mock()
    private val searchPlaceholderMapper: SearchPlaceholderMapper = mock()
    private val getNodeInfoByIdUseCase: GetNodeInfoByIdUseCase = mock()
    private val saveRecentSearchUseCase: SaveRecentSearchUseCase = mock()
    private val monitorRecentSearchesUseCase: MonitorRecentSearchesUseCase = mock()
    private val clearRecentSearchesUseCase: ClearRecentSearchesUseCase = mock()
    private val getAllNodeTagsUseCase: GetAllNodeTagsUseCase = mock()
    private val getRootNodeIdUseCase: GetRootNodeIdUseCase = mock()
    private val getPublicChildNodeFromIdUseCase: GetPublicChildNodeFromIdUseCase = mock()
    private val publicNodeSourceType = NodeSourceType("TEST_PUBLIC")
    private val nodeSourcePolicyRegistry = NodeSourcePolicyRegistryImpl(
        BuiltInNodeSourcePolicies.policies + BuiltInNodeSourcePolicies.policies
            .single { it.type == NodeSourceType.FOLDER_LINK }
            .copy(type = publicNodeSourceType)
    )
    private val nodeSourceUiPolicyRegistry = NodeSourceUiPolicyRegistryImpl(
        BuiltInNodeSourceUiPolicies.policies + BuiltInNodeSourceUiPolicies.policies
            .single { it.type == NodeSourceType.FOLDER_LINK }
            .copy(type = publicNodeSourceType)
    )
    private val nodeSourceType = NodeSourceType.CLOUD_DRIVE
    private val parentHandle = 123L
    private val args = SearchViewModel.Args(
        parentHandle = parentHandle,
        nodeSourceType = nodeSourceType
    )

    @AfterEach
    fun tearDown() {
        reset(
            searchUseCase,
            cancelCancelTokenUseCase,
            nodeViewItemMapper,
            monitorNodeUpdatesByIdUseCase,
            nodeSourceTypeToSearchTargetMapper,
            saveRecentSearchUseCase,
            monitorRecentSearchesUseCase,
            clearRecentSearchesUseCase,
            getAllNodeTagsUseCase,
            getRootNodeIdUseCase,
            getPublicChildNodeFromIdUseCase,
            getNodeInfoByIdUseCase,
        )
    }

    private fun createViewModel(
        args: SearchViewModel.Args = this.args,
    ) = LegacySearchViewModel(
        args = args,
        searchUseCase = searchUseCase,
        cancelCancelTokenUseCase = cancelCancelTokenUseCase,
        nodeViewItemMapper = nodeViewItemMapper,
        searchParametersMapper = SearchParametersMapper(
            typeFilterToSearchMapper = typeFilterToSearchMapper,
            nodeSourceTypeToSearchTargetMapper = nodeSourceTypeToSearchTargetMapper,
        ),
        setCloudSortOrderUseCase = setCloudSortOrderUseCase,
        nodeSortConfigurationUiMapper = nodeSortConfigurationUiMapper,
        monitorSortCloudOrderUseCase = monitorSortCloudOrderUseCase,
        setViewTypeUseCase = setViewTypeUseCase,
        monitorViewTypeUseCase = monitorViewTypeUseCase,
        monitorShowHiddenItemsUseCase = monitorShowHiddenItemsUseCase,
        monitorHiddenNodesEnabledUseCase = monitorHiddenNodesEnabledUseCase,
        monitorNodeUpdatesByIdUseCase = monitorNodeUpdatesByIdUseCase,
        searchPlaceholderMapper = searchPlaceholderMapper,
        getNodeInfoByIdUseCase = getNodeInfoByIdUseCase,
        saveRecentSearchUseCase = saveRecentSearchUseCase,
        monitorRecentSearchesUseCase = monitorRecentSearchesUseCase,
        clearRecentSearchesUseCase = clearRecentSearchesUseCase,
        getAllNodeTagsUseCase = getAllNodeTagsUseCase,
        getRootNodeIdUseCase = getRootNodeIdUseCase,
        getPublicChildNodeFromIdUseCase = getPublicChildNodeFromIdUseCase,
        nodeSourcePolicyRegistry = nodeSourcePolicyRegistry,
        nodeSourceUiPolicyRegistry = nodeSourceUiPolicyRegistry,
    )

    private fun setupTestData(
        items: List<TypedNode> = emptyList(),
    ) {
        val nodeItems = items.map { node -> NodeViewItem(node = node) }
        runBlocking {
            whenever(
                nodeViewItemMapper(
                    nodeList = any(),
                    nodeSourceType = any(),
                    highlightedNodeId = anyOrNull(),
                    isHiddenNodesEnabled = any(),
                    highlightedNames = anyOrNull(),
                    isContactVerificationOn = any(),
                    isPublicNodes = any(),
                )
            ).thenReturn(nodeItems)
            whenever(searchUseCase(any(), any(), any())).thenReturn(items)
        }

        whenever(monitorViewTypeUseCase()).thenReturn(flowOf(ViewType.LIST))
        whenever(monitorSortCloudOrderUseCase()).thenReturn(flowOf(SortOrder.ORDER_DEFAULT_ASC))
        whenever(nodeSortConfigurationUiMapper(SortOrder.ORDER_DEFAULT_ASC)).thenReturn(
            NodeSortConfiguration.default
        )
        whenever(
            monitorNodeUpdatesByIdUseCase(
                NodeId(parentHandle),
                nodeSourceType,
                acceptAllUpdates = true
            )
        ).thenReturn(flowOf())
        whenever(nodeSourceTypeToSearchTargetMapper(any())).thenReturn(SearchTarget.ROOT_NODES)
        runBlocking {
            whenever(getNodeInfoByIdUseCase(any())).thenReturn(null)
            whenever(
                searchPlaceholderMapper(
                    nodeSourceType = any(),
                    nodeName = anyOrNull()
                )
            ).thenReturn(LocalizedText.StringRes(sharedR.string.search_bar_placeholder_text))
        }
        whenever(monitorRecentSearchesUseCase()).thenReturn(flowOf(emptyList()))
    }

    @Test
    fun `test that sortOptions is the sortOptions of the node source policy`() = runTest {
        val incomingSharesArgs = SearchViewModel.Args(
            parentHandle = parentHandle,
            nodeSourceType = NodeSourceType.INCOMING_SHARES
        )
        val underTest = createViewModel(incomingSharesArgs)

        underTest.uiState.test {
            assertThat(awaitItem().sortOptions).isEqualTo(
                nodeSourceUiPolicyRegistry[NodeSourceType.INCOMING_SHARES].sortOptions
            )
        }
    }

    @Test
    fun `test that initial state has empty search text and idle loading state`() = runTest {
        val underTest = createViewModel()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.searchText).isEmpty()
            assertThat(state.searchedQuery).isEmpty()
            assertThat(state.items).isEmpty()
            assertThat(state.nodesLoadingState).isEqualTo(NodesLoadingState.Idle)
        }
    }

    @Test
    fun `test that UpdateSearchText action updates searchText immediately`() = runTest {
        val underTest = createViewModel()

        underTest.uiState.test {
            val initialState = awaitItem()
            assertThat(initialState.searchText).isEmpty()

            underTest.processAction(SearchUiAction.UpdateSearchText("test"))
            val updatedState = awaitItem()
            assertThat(updatedState.searchText).isEqualTo("test")
        }
    }

    @Test
    fun `test that search is performed after debounce time when query is not empty`() = runTest {
        val typedFileNode = mock<TypedFileNode> {
            on { id }.thenReturn(NodeId(123L))
            on { name }.thenReturn("file.txt")
        }
        whenever(
            searchUseCase(
                parentHandle = any(),
                nodeSourceType = any(),
                searchParameters = any(),
            )
        ).thenReturn(listOf(typedFileNode))
        setupTestData(listOf(typedFileNode))

        val underTest = createViewModel()

        underTest.processAction(SearchUiAction.UpdateSearchText("test"))

        advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.items).hasSize(1)
            assertThat(state.searchedQuery).isEqualTo("test")
            assertThat(state.nodesLoadingState).isEqualTo(NodesLoadingState.FullyLoaded)
        }
    }

    @Test
    fun `test that sort order change shows loading state immediately when item count is large`() =
        runTest {
            val typedFileNode = mock<TypedFileNode> {
                on { id }.thenReturn(NodeId(123L))
                on { name }.thenReturn("file.txt")
            }
            val nodes = List(LegacySearchViewModel.SORT_LOADING_ITEMS_THRESHOLD + 1) { typedFileNode }
            setupTestData(nodes)
            whenever(
                searchUseCase(
                    parentHandle = any(),
                    nodeSourceType = any(),
                    searchParameters = any(),
                )
            ).thenReturn(nodes).doSuspendableAnswer { awaitCancellation() }
            val sortOrderFlow = MutableSharedFlow<SortOrder>()
            whenever(monitorSortCloudOrderUseCase()).thenReturn(sortOrderFlow)
            whenever(nodeSortConfigurationUiMapper(SortOrder.ORDER_MODIFICATION_DESC))
                .thenReturn(NodeSortConfiguration.default)

            val underTest = createViewModel()
            underTest.processAction(SearchUiAction.UpdateSearchText("test"))
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().nodesLoadingState)
                    .isEqualTo(NodesLoadingState.FullyLoaded)

                sortOrderFlow.emit(SortOrder.ORDER_MODIFICATION_DESC)
                advanceUntilIdle()

                val state = expectMostRecentItem()
                assertThat(state.nodesLoadingState).isEqualTo(NodesLoadingState.Loading)
                assertThat(state.items).isEmpty()
            }
        }

    @Test
    fun `test that sort order change keeps current results when item count is small`() =
        runTest {
            val typedFileNode = mock<TypedFileNode> {
                on { id }.thenReturn(NodeId(123L))
                on { name }.thenReturn("file.txt")
            }
            setupTestData(listOf(typedFileNode))
            whenever(
                searchUseCase(
                    parentHandle = any(),
                    nodeSourceType = any(),
                    searchParameters = any(),
                )
            ).thenReturn(listOf(typedFileNode)).doSuspendableAnswer { awaitCancellation() }
            val sortOrderFlow = MutableSharedFlow<SortOrder>()
            whenever(monitorSortCloudOrderUseCase()).thenReturn(sortOrderFlow)
            whenever(nodeSortConfigurationUiMapper(SortOrder.ORDER_MODIFICATION_DESC))
                .thenReturn(NodeSortConfiguration.default)

            val underTest = createViewModel()
            underTest.processAction(SearchUiAction.UpdateSearchText("test"))
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().nodesLoadingState)
                    .isEqualTo(NodesLoadingState.FullyLoaded)

                sortOrderFlow.emit(SortOrder.ORDER_MODIFICATION_DESC)
                advanceUntilIdle()

                val state = expectMostRecentItem()
                assertThat(state.nodesLoadingState).isEqualTo(NodesLoadingState.FullyLoaded)
                assertThat(state.items).hasSize(1)
            }
        }

    @Test
    fun `test that sort order emission does not show loading state when no search is active`() =
        runTest {
            val sortOrderFlow = MutableSharedFlow<SortOrder>()
            whenever(monitorSortCloudOrderUseCase()).thenReturn(sortOrderFlow)
            whenever(nodeSortConfigurationUiMapper(SortOrder.ORDER_MODIFICATION_DESC))
                .thenReturn(NodeSortConfiguration.default)

            val underTest = createViewModel()
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().nodesLoadingState).isEqualTo(NodesLoadingState.Idle)

                sortOrderFlow.emit(SortOrder.ORDER_MODIFICATION_DESC)
                advanceUntilIdle()

                assertThat(expectMostRecentItem().nodesLoadingState)
                    .isEqualTo(NodesLoadingState.Idle)
            }
        }

    @Test
    fun `test that empty query clears items and sets state to idle`() = runTest {
        val typedFileNode = mock<TypedFileNode> {
            on { id }.thenReturn(NodeId(123L))
            on { name }.thenReturn("file.txt")
        }
        whenever(
            searchUseCase(
                parentHandle = any(),
                nodeSourceType = any(),
                searchParameters = any(),
            )
        ).thenReturn(listOf(typedFileNode))
        setupTestData(listOf(typedFileNode))

        val underTest = createViewModel()
        advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
        advanceUntilIdle()
        reset(searchUseCase, nodeViewItemMapper, typeFilterToSearchMapper)
        whenever(
            searchUseCase(
                parentHandle = any(),
                nodeSourceType = any(),
                searchParameters = any(),
            )
        ).thenReturn(listOf(typedFileNode))
        whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)
        setupTestData(listOf(typedFileNode))

        underTest.uiState.test {
            skipItems(1)
            underTest.processAction(SearchUiAction.UpdateSearchText("test"))
            skipItems(1)
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()
            val stateWithResults = awaitItem()
            assertThat(stateWithResults.items).hasSize(1)
            assertThat(stateWithResults.searchedQuery).isEqualTo("test")

            underTest.processAction(SearchUiAction.UpdateSearchText(""))
            val textClearedState = awaitItem()
            assertThat(textClearedState.searchText).isEmpty()

            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            val stateAfterClear = awaitItem()
            assertThat(stateAfterClear.searchText).isEmpty()
            assertThat(stateAfterClear.items).isEmpty()
            assertThat(stateAfterClear.searchedQuery).isEmpty()
            assertThat(stateAfterClear.nodesLoadingState).isEqualTo(NodesLoadingState.Idle)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that cancelCancelTokenUseCase is called before performing search`() = runTest {
        val typedFileNode = mock<TypedFileNode> {
            on { id }.thenReturn(NodeId(123L))
            on { name }.thenReturn("file.txt")
        }
        whenever(
            searchUseCase(
                parentHandle = any(),
                nodeSourceType = any(),
                searchParameters = any(),
            )
        ).thenReturn(listOf(typedFileNode))
        setupTestData(emptyList())

        val underTest = createViewModel()

        underTest.processAction(SearchUiAction.UpdateSearchText("test"))
        advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)

        verify(cancelCancelTokenUseCase).invoke()
    }

    @Test
    fun `test that items are cleared when search fails with non-cancellation exception`() =
        runTest {
            whenever(
                searchUseCase(
                    parentHandle = any(),
                    nodeSourceType = any(),
                    searchParameters = any(),
                )
            ).thenThrow(RuntimeException("Search failed"))

            val underTest = createViewModel()

            underTest.processAction(SearchUiAction.UpdateSearchText("test"))
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.items).isEmpty()
                assertThat(state.nodesLoadingState).isEqualTo(NodesLoadingState.FullyLoaded)
            }
        }

    @Test
    fun `test that multiple rapid updates only trigger one search after debounce`() = runTest {
        val typedFileNode = mock<TypedFileNode> {
            on { id }.thenReturn(NodeId(123L))
            on { name }.thenReturn("file.txt")
        }
        whenever(
            searchUseCase(
                parentHandle = any(),
                nodeSourceType = any(),
                searchParameters = any(),
            )
        ).thenReturn(listOf(typedFileNode))
        setupTestData(listOf(typedFileNode))

        val underTest = createViewModel()

        underTest.processAction(SearchUiAction.UpdateSearchText("t"))
        advanceTimeBy(100)
        underTest.processAction(SearchUiAction.UpdateSearchText("te"))
        advanceTimeBy(100)
        underTest.processAction(SearchUiAction.UpdateSearchText("tes"))
        advanceTimeBy(100)
        underTest.processAction(SearchUiAction.UpdateSearchText("test"))

        advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.searchText).isEqualTo("test")
            assertThat(state.searchedQuery).isEqualTo("test")
        }
    }

    @Test
    fun `test that typeFilterToSearchMapper is called with correct parameters when performing search`() =
        runTest {
            val query = "test query"
            val typeFilterOption = TypeFilterOption.Audio
            val expectedSearchCategory = SearchCategory.AUDIO

            whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(
                SearchCategory.ALL
            )

            setupTestData(emptyList())

            val underTest = createViewModel()
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()
            reset(typeFilterToSearchMapper)
            whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(
                SearchCategory.ALL
            )

            underTest.processAction(SearchUiAction.UpdateSearchText(query))
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            verify(typeFilterToSearchMapper, times(1)).invoke(
                typeFilterOption = null,
                nodeSourceType = nodeSourceType
            )
        }

    @Test
    fun `test that typeFilterToSearchMapper is called with selected type filter option`() =
        runTest {
            val query = "test query"
            val typeFilterOption = TypeFilterOption.Video
            val expectedSearchCategory = SearchCategory.VIDEO

            whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)
            whenever(typeFilterToSearchMapper(typeFilterOption, nodeSourceType)).thenReturn(
                expectedSearchCategory
            )

            setupTestData(emptyList())

            val underTest = createViewModel()
            underTest.processAction(SearchUiAction.UpdateSearchText(query))
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            underTest.processAction(
                SearchUiAction.SelectFilterOption(
                    filterId = SearchFilterType.TYPE.name,
                    optionId = typeFilterOption.name,
                )
            )
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            verify(typeFilterToSearchMapper, times(1)).invoke(
                typeFilterOption = typeFilterOption,
                nodeSourceType = nodeSourceType
            )
        }

    @Test
    fun `test that SearchParameters is constructed correctly with type filter`() = runTest {
        val query = "test query"
        val typeFilterOption = TypeFilterOption.Documents
        val expectedSearchCategory = SearchCategory.DOCUMENTS

        whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)
        whenever(typeFilterToSearchMapper(typeFilterOption, nodeSourceType)).thenReturn(
            expectedSearchCategory
        )

        setupTestData(emptyList())

        val underTest = createViewModel()
        underTest.processAction(SearchUiAction.UpdateSearchText(query))
        advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
        advanceUntilIdle()

        underTest.processAction(SearchUiAction.SelectFilterOption(
                    filterId = SearchFilterType.TYPE.name,
                    optionId = typeFilterOption.name,
                ))
        advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
        advanceUntilIdle()

        verify(searchUseCase, atLeast(1)).invoke(
            parentHandle = any(),
            nodeSourceType = any(),
            searchParameters = argThat { params ->
                params.query == query &&
                        params.searchCategory == expectedSearchCategory &&
                        params.modificationDate == null &&
                        params.creationDate == null
            },
        )
    }

    @Test
    fun `test that SearchParameters is constructed correctly with date modified filter`() =
        runTest {
            val query = "test query"
            val dateModifiedFilter = DateFilterOption.Last7Days

            whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)

            setupTestData(emptyList())

            val underTest = createViewModel()
            underTest.processAction(SearchUiAction.UpdateSearchText(query))
            underTest.processAction(
                SearchUiAction.SelectFilterOption(
                    filterId = SearchFilterType.LAST_MODIFIED.name,
                    optionId = dateModifiedFilter.name,
                )
            )
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            verify(searchUseCase, atLeast(1)).invoke(
                parentHandle = any(),
                nodeSourceType = any(),
                searchParameters = argThat { params ->
                    params.query == query &&
                            params.modificationDate == dateModifiedFilter &&
                            params.creationDate == null
                },
            )
        }

    @Test
    fun `test that SearchParameters is constructed correctly with date added filter`() =
        runTest {
            val query = "test query"
            val dateAddedFilter = DateFilterOption.Today

            whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)

            setupTestData(emptyList())

            val underTest = createViewModel()
            underTest.processAction(SearchUiAction.UpdateSearchText(query))
            underTest.processAction(
                SearchUiAction.SelectFilterOption(
                    filterId = SearchFilterType.DATE_ADDED.name,
                    optionId = dateAddedFilter.name,
                )
            )
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            verify(searchUseCase, atLeast(1)).invoke(
                parentHandle = any(),
                nodeSourceType = any(),
                searchParameters = argThat { params ->
                    params.query == query &&
                            params.modificationDate == null &&
                            params.creationDate == dateAddedFilter
                },
            )
        }

    @Test
    fun `test that SearchParameters is constructed correctly with all filters`() = runTest {
        val query = "test query"
        val typeFilterOption = TypeFilterOption.Images
        val dateModifiedFilter = DateFilterOption.Last30Days
        val dateAddedFilter = DateFilterOption.ThisYear
        val expectedSearchCategory = SearchCategory.IMAGES

        whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)
        whenever(typeFilterToSearchMapper(typeFilterOption, nodeSourceType)).thenReturn(
            expectedSearchCategory
        )

        setupTestData(emptyList())

        val underTest = createViewModel()
        underTest.processAction(SearchUiAction.UpdateSearchText(query))
        underTest.processAction(SearchUiAction.SelectFilterOption(
                    filterId = SearchFilterType.TYPE.name,
                    optionId = typeFilterOption.name,
                ))
        underTest.processAction(
            SearchUiAction.SelectFilterOption(
                    filterId = SearchFilterType.LAST_MODIFIED.name,
                    optionId = dateModifiedFilter.name,
                )
        )
        underTest.processAction(
            SearchUiAction.SelectFilterOption(
                    filterId = SearchFilterType.DATE_ADDED.name,
                    optionId = dateAddedFilter.name,
                )
        )
        advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
        advanceUntilIdle()

        verify(searchUseCase, atLeast(1)).invoke(
            parentHandle = any(),
            nodeSourceType = any(),
            searchParameters = argThat { params ->
                params.query == query &&
                        params.searchCategory == expectedSearchCategory &&
                        params.modificationDate == dateModifiedFilter &&
                        params.creationDate == dateAddedFilter
            },
        )
    }

    @Test
    fun `test that typeFilterToSearchMapper is called with correct nodeSourceType for FAVOURITES`() =
        runTest {
            val query = "test query"
            val favouritesArgs = SearchViewModel.Args(
                parentHandle = parentHandle,
                nodeSourceType = NodeSourceType.FAVOURITES
            )
            val expectedSearchCategory = SearchCategory.FAVOURITES

            whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(
                expectedSearchCategory
            )

            setupTestData(emptyList())

            val underTest = createViewModel(favouritesArgs)
            underTest.processAction(SearchUiAction.UpdateSearchText(query))
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            verify(typeFilterToSearchMapper, times(1)).invoke(
                typeFilterOption = null,
                nodeSourceType = NodeSourceType.FAVOURITES
            )

            verify(searchUseCase, times(1)).invoke(
                parentHandle = any(),
                nodeSourceType = any(),
                searchParameters = argThat { params ->
                    params.searchCategory == expectedSearchCategory
                },
            )
        }

    @Test
    fun `test that typeFilterToSearchMapper is called with correct nodeSourceType for DOCUMENTS`() =
        runTest {
            val query = "test query"
            val documentsArgs = SearchViewModel.Args(
                parentHandle = parentHandle,
                nodeSourceType = NodeSourceType.DOCUMENTS
            )
            val expectedSearchCategory = SearchCategory.ALL_DOCUMENTS

            whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(
                expectedSearchCategory
            )

            setupTestData(emptyList())

            val underTest = createViewModel(documentsArgs)
            underTest.processAction(SearchUiAction.UpdateSearchText(query))
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            verify(typeFilterToSearchMapper, times(1)).invoke(
                typeFilterOption = null,
                nodeSourceType = NodeSourceType.DOCUMENTS
            )

            verify(searchUseCase, times(1)).invoke(
                parentHandle = any(),
                nodeSourceType = any(),
                searchParameters = argThat { params ->
                    params.searchCategory == expectedSearchCategory
                },
            )
        }

    @Test
    fun `test that filter update triggers new search with updated parameters`() = runTest {
        val query = "test query"
        val initialTypeFilter = TypeFilterOption.Audio
        val updatedTypeFilter = TypeFilterOption.Video
        val initialSearchCategory = SearchCategory.AUDIO
        val updatedSearchCategory = SearchCategory.VIDEO

        whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)
        whenever(typeFilterToSearchMapper(initialTypeFilter, nodeSourceType)).thenReturn(
            initialSearchCategory
        )
        whenever(typeFilterToSearchMapper(updatedTypeFilter, nodeSourceType)).thenReturn(
            updatedSearchCategory
        )

        setupTestData(emptyList())

        val underTest = createViewModel()
        advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
        advanceUntilIdle()
        reset(typeFilterToSearchMapper)
        whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)
        whenever(typeFilterToSearchMapper(initialTypeFilter, nodeSourceType)).thenReturn(
            initialSearchCategory
        )
        whenever(typeFilterToSearchMapper(updatedTypeFilter, nodeSourceType)).thenReturn(
            updatedSearchCategory
        )

        underTest.processAction(SearchUiAction.UpdateSearchText(query))
        advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
        advanceUntilIdle()

        underTest.processAction(
            SearchUiAction.SelectFilterOption(
                    filterId = SearchFilterType.TYPE.name,
                    optionId = initialTypeFilter.name,
                )
        )
        advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
        advanceUntilIdle()

        underTest.processAction(
            SearchUiAction.SelectFilterOption(
                    filterId = SearchFilterType.TYPE.name,
                    optionId = updatedTypeFilter.name,
                )
        )
        advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
        advanceUntilIdle()

        verify(typeFilterToSearchMapper, times(1)).invoke(initialTypeFilter, nodeSourceType)
        verify(typeFilterToSearchMapper, times(1)).invoke(updatedTypeFilter, nodeSourceType)

        verify(searchUseCase, atLeast(1)).invoke(
            parentHandle = any(),
            nodeSourceType = any(),
            searchParameters = argThat { params ->
                params.searchCategory == updatedSearchCategory
            },
        )
    }

    @Test
    fun `test that search maps items as public nodes when source type is folder link`() =
        runTest {
            val typedFileNode = mock<TypedFileNode> {
                on { id }.thenReturn(NodeId(123L))
                on { name }.thenReturn("file.txt")
            }
            setupTestData(listOf(typedFileNode))
            whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)
            val underTest = createViewModel(
                args = SearchViewModel.Args(
                    parentHandle = parentHandle,
                    nodeSourceType = NodeSourceType.FOLDER_LINK,
                    folderLinkUrl = "https://mega.nz/folder/abc#key",
                )
            )

            underTest.processAction(SearchUiAction.UpdateSearchText("test"))
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            verify(nodeViewItemMapper)(
                nodeList = any(),
                nodeSourceType = eq(NodeSourceType.FOLDER_LINK),
                highlightedNodeId = anyOrNull(),
                isHiddenNodesEnabled = any(),
                highlightedNames = anyOrNull(),
                isContactVerificationOn = any(),
                isPublicNodes = eq(true),
            )
        }

    @Test
    fun `test that search placeholder is resolved from public node when source type is folder link`() =
        runTest {
            setupTestData()
            val underTest = createViewModel(
                args = SearchViewModel.Args(
                    parentHandle = parentHandle,
                    nodeSourceType = NodeSourceType.FOLDER_LINK,
                    folderLinkUrl = "https://mega.nz/folder/abc#key",
                )
            )
            advanceUntilIdle()

            verify(getPublicChildNodeFromIdUseCase)(NodeId(parentHandle))
            verify(getNodeInfoByIdUseCase, never())(any())
            underTest.uiState.test {
                awaitItem()
            }
        }

    @Test
    fun `test that hidden node settings are not monitored and hidden nodes are shown when source type is folder link`() =
        runTest {
            setupTestData()
            // Not covered by tearDown; clear interactions leaked from earlier tests
            reset(monitorHiddenNodesEnabledUseCase, monitorShowHiddenItemsUseCase)
            val underTest = createViewModel(
                args = SearchViewModel.Args(
                    parentHandle = parentHandle,
                    nodeSourceType = NodeSourceType.FOLDER_LINK,
                    folderLinkUrl = "https://mega.nz/folder/abc#key",
                )
            )
            advanceUntilIdle()

            verifyNoInteractions(monitorHiddenNodesEnabledUseCase)
            verifyNoInteractions(monitorShowHiddenItemsUseCase)
            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.isHiddenNodeSettingsLoading).isFalse()
                assertThat(state.isHiddenNodesEnabled).isFalse()
                assertThat(state.showHiddenNodes).isTrue()
            }
        }

    @Test
    fun `test that search reads public nodes when the source policy searches public nodes`() =
        runTest {
            val typedFileNode = mock<TypedFileNode> {
                on { id }.thenReturn(NodeId(123L))
                on { name }.thenReturn("file.txt")
            }
            setupTestData(listOf(typedFileNode))
            whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)
            reset(monitorHiddenNodesEnabledUseCase, monitorShowHiddenItemsUseCase)
            val underTest = createViewModel(
                args = SearchViewModel.Args(
                    parentHandle = parentHandle,
                    nodeSourceType = publicNodeSourceType,
                    folderLinkUrl = "https://mega.nz/folder/abc#key",
                )
            )

            underTest.processAction(SearchUiAction.UpdateSearchText("test"))
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            assertThat(underTest.uiState.value.searchesPublicNodes).isTrue()
            verify(nodeViewItemMapper)(
                nodeList = any(),
                nodeSourceType = eq(publicNodeSourceType),
                highlightedNodeId = anyOrNull(),
                isHiddenNodesEnabled = any(),
                highlightedNames = anyOrNull(),
                isContactVerificationOn = any(),
                isPublicNodes = eq(true),
            )
            verify(getPublicChildNodeFromIdUseCase)(NodeId(parentHandle))
            verify(getNodeInfoByIdUseCase, never())(any())
            verifyNoInteractions(monitorHiddenNodesEnabledUseCase)
            verifyNoInteractions(monitorShowHiddenItemsUseCase)
            verify(monitorNodeUpdatesByIdUseCase, never()).invoke(any(), any(), any())
        }

    @Test
    fun `test that setCloudSortOrder calls use case and refetches sort order`() = runTest {
        val sortConfiguration =
            NodeSortConfiguration(NodeSortOption.Name, SortDirection.Ascending)
        val expectedSortOrder = SortOrder.ORDER_DEFAULT_ASC

        whenever(nodeSortConfigurationUiMapper(sortConfiguration)).thenReturn(expectedSortOrder)
        whenever(monitorSortCloudOrderUseCase()).thenReturn(flowOf(expectedSortOrder))

        val underTest = createViewModel()
        advanceUntilIdle()

        underTest.processAction(SearchUiAction.SetSortOrder(sortConfiguration))
        advanceUntilIdle()

        verify(setCloudSortOrderUseCase).invoke(expectedSortOrder)
    }

    @Test
    fun `test that ChangeViewTypeClicked action toggles from LIST to GRID`() = runTest {
        setupTestData(emptyList())
        whenever(monitorViewTypeUseCase()).thenReturn(flowOf(ViewType.LIST))
        val underTest = createViewModel()

        underTest.processAction(SearchUiAction.ChangeViewTypeClicked)
        advanceUntilIdle()

        verify(setViewTypeUseCase).invoke(ViewType.GRID)
    }

    @Test
    fun `test that ChangeViewTypeClicked action toggles from GRID to LIST`() = runTest {
        setupTestData(emptyList())
        whenever(monitorViewTypeUseCase()).thenReturn(flowOf(ViewType.GRID))
        val underTest = createViewModel()

        underTest.processAction(SearchUiAction.ChangeViewTypeClicked)
        advanceUntilIdle()

        verify(setViewTypeUseCase).invoke(ViewType.LIST)
    }

    @Test
    fun `test that monitorViewType updates currentViewType in UI state`() = runTest {
        setupTestData(emptyList())
        whenever(monitorViewTypeUseCase()).thenReturn(flowOf(ViewType.LIST))
        val underTest = createViewModel()

        underTest.uiState.test {
            val updatedState = awaitItem() // State after monitorViewType flow emits
            assertThat(updatedState.currentViewType).isEqualTo(ViewType.LIST)
        }
    }

    @Test
    fun `test that monitorShowHiddenNodesSettings updates showHiddenNodes`() =
        runTest {
            setupTestData(emptyList())
            whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(true))
            whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(false))

            val underTest = createViewModel()

            underTest.uiState.test {
                val finalState = awaitItem()
                assertThat(finalState.isHiddenNodeSettingsLoading).isFalse()
                assertThat(finalState.isLoading).isFalse()
                assertThat(finalState.showHiddenNodes).isTrue()
            }
        }

    @Test
    fun `test that monitorHiddenNodesEnabledUseCase handles disabled state gracefully`() = runTest {
        setupTestData(emptyList())
        whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(false))

        val underTest = createViewModel()
        advanceUntilIdle()

        underTest.uiState.test {
            val finalState = awaitItem()
            assertThat(finalState.isHiddenNodesEnabled).isFalse()
        }
    }

    @Test
    fun `test that monitorHiddenNodesEnabledUseCase handles enabled state correctly`() = runTest {
        setupTestData(emptyList())
        whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(true))

        val underTest = createViewModel()
        advanceUntilIdle()

        underTest.uiState.test {
            val finalState = awaitItem()
            assertThat(finalState.isHiddenNodesEnabled).isTrue()
        }
    }

    @Test
    fun `test that all hidden nodes properties are updated correctly`() =
        runTest {
            setupTestData(emptyList())
            whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(true))
            whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(true))

            val underTest = createViewModel()
            advanceUntilIdle()

            underTest.uiState.test {
                val finalState = awaitItem()
                assertThat(finalState.showHiddenNodes).isTrue()
                assertThat(finalState.isHiddenNodesEnabled).isTrue()
            }
        }

    @Test
    fun `test that monitorNodeUpdates triggers navigateBack when NodeChanges_Remove is received`() =
        runTest {
            setupTestData(emptyList())
            whenever(
                monitorNodeUpdatesByIdUseCase(
                    NodeId(parentHandle),
                    nodeSourceType,
                    acceptAllUpdates = true
                )
            ).thenReturn(flowOf(NodeChanges.Remove))

            val underTest = createViewModel()
            advanceUntilIdle()

            underTest.uiState.test {
                val updatedState = awaitItem()
                assertThat(updatedState.navigateBack).isEqualTo(triggered)
            }
        }

    @Test
    fun `test that monitorNodeUpdates does not trigger performSearch when nodes are loading`() =
        runTest {
            setupTestData(emptyList())

            whenever(
                monitorNodeUpdatesByIdUseCase(
                    NodeId(parentHandle),
                    nodeSourceType,
                    acceptAllUpdates = true
                )
            ).thenReturn(flowOf(NodeChanges.Attributes))

            val underTest = createViewModel()
            underTest.processAction(SearchUiAction.UpdateSearchText("test"))

            advanceTimeBy(100)

            verify(searchUseCase, times(0)).invoke(
                parentHandle = any(),
                nodeSourceType = any(),
                searchParameters = any(),
            )
        }

    @Test
    fun `test that monitorNodeUpdates does not trigger navigateBack for Attributes`() = runTest {
        setupTestData(emptyList())
        whenever(
            monitorNodeUpdatesByIdUseCase(
                NodeId(parentHandle),
                nodeSourceType,
                acceptAllUpdates = true
            )
        ).thenReturn(flowOf(NodeChanges.Attributes))

        val underTest = createViewModel()
        advanceUntilIdle()

        underTest.uiState.test {
            val updatedState = awaitItem()
            assertThat(updatedState.navigateBack).isEqualTo(consumed)
        }
    }

    @Test
    fun `test that monitorNodeUpdates handles multiple NodeChanges correctly`() = runTest {
        setupTestData(emptyList())
        val nodeChangesFlow = flowOf(NodeChanges.Attributes, NodeChanges.Remove)
        whenever(
            monitorNodeUpdatesByIdUseCase(
                NodeId(parentHandle),
                nodeSourceType,
                acceptAllUpdates = true
            )
        ).thenReturn(nodeChangesFlow)

        val underTest = createViewModel()
        advanceUntilIdle()

        underTest.uiState.test {
            val finalState = awaitItem()
            assertThat(finalState.navigateBack).isEqualTo(triggered)
        }
    }

    @Test
    fun `test that NavigateBackEventConsumed action consumes the navigate back event`() = runTest {
        setupTestData(emptyList())
        whenever(monitorNodeUpdatesByIdUseCase(NodeId(parentHandle), acceptAllUpdates = true)).thenReturn(flowOf(NodeChanges.Remove))

        val underTest = createViewModel()

        underTest.uiState.test {
            val stateAfterRemove = awaitItem() // State after Remove triggers navigateBack
            assertThat(stateAfterRemove.navigateBack).isEqualTo(triggered)

            underTest.processAction(SearchUiAction.NavigateBackEventConsumed)
            val stateAfterConsume = awaitItem() // State after consuming the event
            assertThat(stateAfterConsume.navigateBack).isEqualTo(consumed)
        }
    }

    @Test
    fun `test that SearchParameters includes description and tag when nodeSourceType is not RUBBISH_BIN`() =
        runTest {
            val query = "#test"
            whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)
            val typedFileNode = mock<TypedFileNode> {
                on { id }.thenReturn(NodeId(123L))
                on { name }.thenReturn("file.txt")
            }
            setupTestData(listOf(typedFileNode))

            val underTest = createViewModel()
            underTest.processAction(SearchUiAction.UpdateSearchText(query))
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            verify(searchUseCase, atLeast(1)).invoke(
                parentHandle = any(),
                nodeSourceType = any(),
                searchParameters = argThat { params ->
                    params.description == query && params.tag == "test"
                },
            )
        }

    @Test
    fun `test that SearchParameters includes description but tag is null when nodeSourceType is RUBBISH_BIN`() =
        runTest {
            val query = "#test"
            whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)
            val rubbishBinArgs = SearchViewModel.Args(
                parentHandle = parentHandle,
                nodeSourceType = NodeSourceType.RUBBISH_BIN
            )
            val typedFileNode = mock<TypedFileNode> {
                on { id }.thenReturn(NodeId(123L))
                on { name }.thenReturn("file.txt")
            }
            setupTestData(listOf(typedFileNode))
            whenever(
                monitorNodeUpdatesByIdUseCase(
                    NodeId(parentHandle),
                    NodeSourceType.RUBBISH_BIN,
                    acceptAllUpdates = true
                )
            ).thenReturn(flowOf())

            val underTest = createViewModel(rubbishBinArgs)
            underTest.processAction(SearchUiAction.UpdateSearchText(query))
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            verify(searchUseCase, atLeast(1)).invoke(
                parentHandle = any(),
                nodeSourceType = any(),
                searchParameters = argThat { params ->
                    params.description == query && params.tag == null
                },
            )
        }

    @Test
    fun `test that init loads node tags when searching from the cloud drive root`() = runTest {
        setupTestData()
        whenever(
            monitorNodeUpdatesByIdUseCase(
                NodeId(-1L),
                NodeSourceType.CLOUD_DRIVE,
                acceptAllUpdates = true
            )
        ).thenReturn(flowOf())
        whenever(getAllNodeTagsUseCase(searchString = "")).thenReturn(listOf("marketing", "2026"))

        val underTest = createViewModel(
            SearchViewModel.Args(
                parentHandle = -1L,
                nodeSourceType = NodeSourceType.CLOUD_DRIVE
            )
        )
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().tags).containsExactly("marketing", "2026").inOrder()
        }
    }

    @Test
    fun `test that init loads node tags when parent handle is the root node id`() = runTest {
        setupTestData()
        whenever(getRootNodeIdUseCase()).thenReturn(NodeId(parentHandle))
        whenever(getAllNodeTagsUseCase(searchString = "")).thenReturn(listOf("marketing"))

        val underTest = createViewModel()
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().tags).containsExactly("marketing")
        }
    }

    @Test
    fun `test that init does not call getAllNodeTagsUseCase when parent is not the root node`() =
        runTest {
            setupTestData()
            whenever(getRootNodeIdUseCase()).thenReturn(NodeId(999L))

            createViewModel()
            advanceUntilIdle()

            verify(getAllNodeTagsUseCase, never()).invoke(any())
        }

    @Test
    fun `test that init does not call getAllNodeTagsUseCase when nodeSourceType is not CLOUD_DRIVE`() =
        runTest {
            setupTestData()
            whenever(
                monitorNodeUpdatesByIdUseCase(
                    NodeId(-1L),
                    NodeSourceType.FAVOURITES,
                    acceptAllUpdates = true
                )
            ).thenReturn(flowOf())

            createViewModel(
                SearchViewModel.Args(
                    parentHandle = -1L,
                    nodeSourceType = NodeSourceType.FAVOURITES
                )
            )
            advanceUntilIdle()

            verify(getAllNodeTagsUseCase, never()).invoke(any())
        }

    @Test
    fun `test that SelectTag action searches by tag only and keeps the search field untouched`() =
        runTest {
            whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)
            val typedFileNode = mock<TypedFileNode> {
                on { id }.thenReturn(NodeId(123L))
                on { name }.thenReturn("file.txt")
            }
            setupTestData(listOf(typedFileNode))

            val underTest = createViewModel()
            underTest.processAction(SearchUiAction.SelectTag("marketing"))
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            assertThat(underTest.uiState.value.searchText).isEmpty()
            assertThat(underTest.uiState.value.tagFilterOption).isEqualTo("marketing")
            verify(searchUseCase, atLeast(1)).invoke(
                parentHandle = any(),
                nodeSourceType = any(),
                searchParameters = argThat { params ->
                    params.query.isEmpty() &&
                            params.description == null &&
                            params.tag == "marketing" &&
                            params.useAndForTextQuery == true
                },
            )
        }

    @Test
    fun `test that UpdateSearchText action searches within the tag when a tag filter is active`() =
        runTest {
            whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)
            val typedFileNode = mock<TypedFileNode> {
                on { id }.thenReturn(NodeId(123L))
                on { name }.thenReturn("file.txt")
            }
            setupTestData(listOf(typedFileNode))

            val underTest = createViewModel()
            underTest.processAction(SearchUiAction.SelectTag("marketing"))
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            underTest.processAction(SearchUiAction.UpdateSearchText("holiday"))
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            verify(searchUseCase, atLeast(1)).invoke(
                parentHandle = any(),
                nodeSourceType = any(),
                searchParameters = argThat { params ->
                    params.query == "holiday" &&
                            params.description == null &&
                            params.tag == "marketing" &&
                            params.useAndForTextQuery == true
                },
            )
        }

    @Test
    fun `test that SelectFilter action performs search instantly when query is empty`() =
        runTest {
            whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.IMAGES)
            val typedFileNode = mock<TypedFileNode> {
                on { id }.thenReturn(NodeId(123L))
                on { name }.thenReturn("photo.jpg")
            }
            setupTestData(listOf(typedFileNode))

            val underTest = createViewModel()
            underTest.processAction(
                SearchUiAction.SelectFilterOption(
            filterId = SearchFilterType.TYPE.name,
            optionId = TypeFilterOption.Images.name,
        )
            )
            advanceUntilIdle()

            verify(searchUseCase, atLeast(1)).invoke(
                parentHandle = any(),
                nodeSourceType = any(),
                searchParameters = argThat { params ->
                    params.query.isEmpty() && params.description == null && params.tag == null
                },
            )
            verify(saveRecentSearchUseCase, never()).invoke(any())
            assertThat(underTest.uiState.value.isPreSearch).isFalse()
            assertThat(underTest.uiState.value.items).hasSize(1)
        }

    @Test
    fun `test that clearing the last filter with empty query returns to pre-search state`() =
        runTest {
            whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.IMAGES)
            val typedFileNode = mock<TypedFileNode> {
                on { id }.thenReturn(NodeId(123L))
                on { name }.thenReturn("photo.jpg")
            }
            setupTestData(listOf(typedFileNode))

            val underTest = createViewModel()
            underTest.processAction(
                SearchUiAction.SelectFilterOption(
                    filterId = SearchFilterType.TYPE.name,
                    optionId = TypeFilterOption.Images.name,
                )
            )
            advanceUntilIdle()
            assertThat(underTest.uiState.value.isPreSearch).isFalse()

            underTest.processAction(
                SearchUiAction.SelectFilterOption(
                    filterId = SearchFilterType.TYPE.name,
                    optionId = null,
                )
            )
            advanceUntilIdle()

            with(underTest.uiState.value) {
                assertThat(isPreSearch).isTrue()
                assertThat(items).isEmpty()
            }
        }

    @Test
    fun `test that a new search cancels the search in flight when triggered from another path`() =
        runTest {
            whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)
            val slowNode = mock<TypedFileNode> {
                on { id }.thenReturn(NodeId(1L))
                on { name }.thenReturn("slow.txt")
            }
            val fastNode = mock<TypedFileNode> {
                on { id }.thenReturn(NodeId(2L))
                on { name }.thenReturn("fast.txt")
            }
            setupTestData()
            var searchCount = 0
            whenever(searchUseCase(any(), any(), any())).doSuspendableAnswer {
                if (searchCount++ == 0) {
                    delay(10_000)
                    listOf(slowNode)
                } else {
                    listOf(fastNode)
                }
            }
            whenever(
                nodeViewItemMapper(
                    nodeList = any(),
                    nodeSourceType = any(),
                    highlightedNodeId = anyOrNull(),
                    isHiddenNodesEnabled = any(),
                    highlightedNames = anyOrNull(),
                    isContactVerificationOn = any(),
                    isPublicNodes = any(),
                )
            ).doSuspendableAnswer { invocation ->
                invocation.getArgument<List<TypedNode>>(0)
                    .map { NodeViewItem(node = it) }
            }

            val underTest = createViewModel()
            underTest.processAction(SearchUiAction.UpdateSearchText("query"))
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)

            underTest.processAction(SearchUiAction.SelectTag("marketing"))
            advanceUntilIdle()

            val itemIds = underTest.uiState.value.items.map { it.node.id }
            assertThat(itemIds).containsExactly(NodeId(2L))
        }

    @Test
    fun `test that ClearTagFilter action returns to pre-search state when query is empty`() =
        runTest {
            whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)
            val typedFileNode = mock<TypedFileNode> {
                on { id }.thenReturn(NodeId(123L))
                on { name }.thenReturn("file.txt")
            }
            setupTestData(listOf(typedFileNode))

            val underTest = createViewModel()
            underTest.processAction(SearchUiAction.SelectTag("marketing"))
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()
            assertThat(underTest.uiState.value.isPreSearch).isFalse()

            underTest.processAction(SearchUiAction.ClearTagFilter)
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            with(underTest.uiState.value) {
                assertThat(tagFilterOption).isNull()
                assertThat(isPreSearch).isTrue()
                assertThat(items).isEmpty()
            }
        }

    @Test
    fun `test that SelectTag action does not save the search to recent searches`() = runTest {
        whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)
        val typedFileNode = mock<TypedFileNode> {
            on { id }.thenReturn(NodeId(123L))
            on { name }.thenReturn("file.txt")
        }
        setupTestData(listOf(typedFileNode))

        val underTest = createViewModel()
        underTest.processAction(SearchUiAction.SelectTag("marketing"))
        advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
        advanceUntilIdle()

        verify(searchUseCase, atLeast(1)).invoke(any(), any(), any())
        verify(saveRecentSearchUseCase, never()).invoke(any())
    }

    @Test
    fun `test that UpdateSearchText action saves the search to recent searches when typed after a tag search`() =
        runTest {
            whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)
            val typedFileNode = mock<TypedFileNode> {
                on { id }.thenReturn(NodeId(123L))
                on { name }.thenReturn("file.txt")
            }
            setupTestData(listOf(typedFileNode))

            val underTest = createViewModel()
            underTest.processAction(SearchUiAction.SelectTag("marketing"))
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            underTest.processAction(SearchUiAction.UpdateSearchText("holiday"))
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            verify(saveRecentSearchUseCase).invoke("holiday")
        }

    @Test
    fun `test that SearchParameters tag removes hash prefix correctly`() = runTest {
        val query = "test"
        whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)
        val typedFileNode = mock<TypedFileNode> {
            on { id }.thenReturn(NodeId(123L))
            on { name }.thenReturn("file.txt")
        }
        setupTestData(listOf(typedFileNode))

        val underTest = createViewModel()
        underTest.processAction(SearchUiAction.UpdateSearchText(query))
        advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
        advanceUntilIdle()

        verify(searchUseCase, atLeast(1)).invoke(
            parentHandle = any(),
            nodeSourceType = any(),
            searchParameters = argThat { params ->
                params.description == query && params.tag == query
            },
        )
    }

    @Test
    fun `test that nodeSourceTypeToSearchTargetMapper is called with correct nodeSourceType and SearchTarget is used in SearchParameters`() =
        runTest {
            val query = "test query"
            val incomingSharesArgs = SearchViewModel.Args(
                parentHandle = parentHandle,
                nodeSourceType = NodeSourceType.INCOMING_SHARES
            )
            val expectedSearchTarget = SearchTarget.INCOMING_SHARE

            whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)
            setupTestData(emptyList())
            whenever(
                monitorNodeUpdatesByIdUseCase(
                    NodeId(parentHandle),
                    NodeSourceType.INCOMING_SHARES,
                    acceptAllUpdates = true
                )
            ).thenReturn(flowOf())
            whenever(nodeSourceTypeToSearchTargetMapper(NodeSourceType.INCOMING_SHARES)).thenReturn(
                expectedSearchTarget
            )

            val underTest = createViewModel(incomingSharesArgs)
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()
            reset(nodeSourceTypeToSearchTargetMapper)
            whenever(nodeSourceTypeToSearchTargetMapper(NodeSourceType.INCOMING_SHARES)).thenReturn(
                expectedSearchTarget
            )

            underTest.processAction(SearchUiAction.UpdateSearchText(query))
            advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
            advanceUntilIdle()

            verify(nodeSourceTypeToSearchTargetMapper, atLeast(1)).invoke(
                nodeSourceType = NodeSourceType.INCOMING_SHARES
            )

            verify(searchUseCase, atLeast(1)).invoke(
                parentHandle = any(),
                nodeSourceType = any(),
                searchParameters = argThat { params ->
                    params.searchTarget == expectedSearchTarget
                },
            )
        }

    @Test
    fun `test that updateSearchPlaceholder sets placeholder when parentHandle is -1L`() = runTest {
        val args = SearchViewModel.Args(
            parentHandle = -1L,
            nodeSourceType = NodeSourceType.CLOUD_DRIVE
        )
        val expectedPlaceholder =
            LocalizedText.StringRes(sharedR.string.search_placeholder_cloud_drive)
        setupTestData(emptyList())
        whenever(monitorNodeUpdatesByIdUseCase(any(), any(), any())).thenReturn(flowOf())
        whenever(
            searchPlaceholderMapper(
                nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                nodeName = null
            )
        ).thenReturn(expectedPlaceholder)

        val underTest = createViewModel(args)
        advanceUntilIdle()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.placeholderText).isEqualTo(expectedPlaceholder)
        }
    }

    @Test
    fun `test that updateSearchPlaceholder sets placeholder when node name is available`() =
        runTest {
            val nodeName = "My Folder"
            val nodeInfo = NodeInfo(name = nodeName, isNodeKeyDecrypted = true)
            val expectedPlaceholder = LocalizedText.StringRes(
                resId = sharedR.string.search_placeholder_folder,
                formatArgs = listOf(nodeName)
            )
            setupTestData(emptyList())
            whenever(monitorNodeUpdatesByIdUseCase(any(), any(), any())).thenReturn(flowOf())
            whenever(getNodeInfoByIdUseCase(NodeId(parentHandle))).thenReturn(nodeInfo)
            whenever(
                searchPlaceholderMapper(
                    nodeSourceType = nodeSourceType,
                    nodeName = nodeName
                )
            ).thenReturn(expectedPlaceholder)

            val underTest = createViewModel()
            advanceUntilIdle()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.placeholderText).isEqualTo(expectedPlaceholder)
            }
        }

    @Test
    fun `test that updateSearchPlaceholder sets placeholder when node info is null`() = runTest {
        val expectedPlaceholder =
            LocalizedText.StringRes(sharedR.string.search_bar_placeholder_text)
        setupTestData(emptyList())
        whenever(monitorNodeUpdatesByIdUseCase(any(), any(), any())).thenReturn(flowOf())
        whenever(getNodeInfoByIdUseCase(NodeId(parentHandle))).thenReturn(null)
        whenever(
            searchPlaceholderMapper(
                nodeSourceType = nodeSourceType,
                nodeName = null
            )
        ).thenReturn(expectedPlaceholder)

        val underTest = createViewModel()
        advanceUntilIdle()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.placeholderText).isEqualTo(expectedPlaceholder)
        }
    }

    @Test
    fun `test that updateSearchPlaceholder falls back to default when mapper throws exception`() =
        runTest {
            val nodeInfo = NodeInfo(name = "My Folder", isNodeKeyDecrypted = true)
            val expectedPlaceholder =
                LocalizedText.StringRes(sharedR.string.search_bar_placeholder_text)
            setupTestData(emptyList())
            whenever(monitorNodeUpdatesByIdUseCase(any(), any(), any())).thenReturn(flowOf())
            whenever(getNodeInfoByIdUseCase(NodeId(parentHandle))).thenReturn(nodeInfo)
            whenever(
                searchPlaceholderMapper(
                    nodeSourceType = nodeSourceType,
                    nodeName = nodeInfo.name
                )
            ).thenThrow(RuntimeException("Mapper error"))

            val underTest = createViewModel()
            advanceUntilIdle()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.placeholderText).isEqualTo(expectedPlaceholder)
            }
        }

    @Test
    fun `test that monitorRecentSearches updates UI state with recent searches`() = runTest {
        val recentSearches = listOf("query1", "query2", "query3")
        setupTestData(emptyList())
        reset(monitorRecentSearchesUseCase)
        whenever(monitorRecentSearchesUseCase()).thenReturn(flowOf(recentSearches))

        val underTest = createViewModel()
        advanceUntilIdle()

        verify(monitorRecentSearchesUseCase).invoke()
        assertThat(underTest.uiState.value.recentSearches).isEqualTo(recentSearches)
        assertThat(underTest.uiState.value.isRecentSearchesLoading).isFalse()
    }

    @Test
    fun `test that SelectRecentSearch action updates search text and triggers search`() = runTest {
        val query = "recent query"
        val typedFileNode = mock<TypedFileNode> {
            on { id }.thenReturn(NodeId(123L))
            on { name }.thenReturn("file.txt")
        }
        whenever(
            searchUseCase(
                parentHandle = any(),
                nodeSourceType = any(),
                searchParameters = any(),
            )
        ).thenReturn(listOf(typedFileNode))
        setupTestData(listOf(typedFileNode))

        val underTest = createViewModel()
        advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
        advanceUntilIdle()

        underTest.processAction(SearchUiAction.SelectRecentSearch(query))

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.searchText).isEqualTo(query)
        }

        advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
        advanceUntilIdle()

        verify(searchUseCase).invoke(
            parentHandle = any(),
            nodeSourceType = any(),
            searchParameters = any(),
        )
    }

    @Test
    fun `test that ClearRecentSearches action calls clearRecentSearchesUseCase`() = runTest {
        setupTestData(emptyList())

        val underTest = createViewModel()
        advanceUntilIdle()

        underTest.processAction(SearchUiAction.ClearRecentSearches)
        advanceUntilIdle()

        verify(clearRecentSearchesUseCase).invoke()
    }

    @Test
    fun `test that saveRecentSearchUseCase is called after successful search`() = runTest {
        val query = "test query"
        val typedFileNode = mock<TypedFileNode> {
            on { id }.thenReturn(NodeId(123L))
            on { name }.thenReturn("file.txt")
        }
        whenever(
            searchUseCase(
                parentHandle = any(),
                nodeSourceType = any(),
                searchParameters = any(),
            )
        ).thenReturn(listOf(typedFileNode))
        setupTestData(listOf(typedFileNode))

        val underTest = createViewModel()
        underTest.processAction(SearchUiAction.UpdateSearchText(query))
        advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
        advanceUntilIdle()

        verify(saveRecentSearchUseCase).invoke(query)
    }

    @Test
    fun `test that saveRecentSearchUseCase is not called when search fails`() = runTest {
        val query = "test query"
        setupTestData(emptyList())
        reset(searchUseCase, saveRecentSearchUseCase)
        whenever(
            searchUseCase(
                parentHandle = any(),
                nodeSourceType = any(),
                searchParameters = any(),
            )
        ).thenThrow(RuntimeException("Search failed"))

        val underTest = createViewModel()
        advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
        advanceUntilIdle()

        underTest.processAction(SearchUiAction.UpdateSearchText(query))
        advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
        advanceUntilIdle()

        verify(saveRecentSearchUseCase, never()).invoke(any())
    }

    @Test
    fun `test that saveRecentSearchUseCase is not called for empty query`() = runTest {
        val query = ""
        setupTestData(emptyList())

        val underTest = createViewModel()
        underTest.processAction(SearchUiAction.UpdateSearchText(query))
        advanceTimeBy(LegacySearchViewModel.SEARCH_DEBOUNCE_MS + 100)
        advanceUntilIdle()

        verify(saveRecentSearchUseCase, times(0)).invoke(any())
    }

    @Test
    fun `test that shellState exposes the filter chips for cloud drive`() = runTest {
        setupTestData()
        whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(false))
        val underTest = createViewModel()
        advanceUntilIdle()

        assertThat(underTest.shellState.value.filters.map { it.id }).containsExactly(
            SearchFilterType.TYPE.name,
            SearchFilterType.LAST_MODIFIED.name,
            SearchFilterType.DATE_ADDED.name,
        )
    }

    @Test
    fun `test that filterOptions returns the type options`() = runTest {
        setupTestData()
        whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(false))
        val underTest = createViewModel()
        advanceUntilIdle()

        val options = underTest.uiState.value.filterOptionsFor(SearchFilterType.TYPE.name)

        assertThat(options).isNotNull()
        assertThat(options!!.options.map { it.id })
            .containsExactlyElementsIn(TypeFilterOption.entries.map { it.name })
    }

    @Test
    fun `test that onFilterOptionSelected applies the selected filter`() = runTest {
        setupTestData()
        whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(false))
        val underTest = createViewModel()
        advanceUntilIdle()

        underTest.processAction(
            SearchUiAction.SelectFilterOption(
                filterId = SearchFilterType.TYPE.name,
                optionId = TypeFilterOption.Video.name,
            )
        )
        advanceUntilIdle()

        assertThat(underTest.uiState.value.typeFilterOption).isEqualTo(TypeFilterOption.Video)
    }

    @Test
    fun `test that search results exclude sensitive items when hidden nodes are enabled and not shown`() =
        runTest {
            val visibleNode = mock<TypedFileNode> { on { id } doReturn NodeId(1L) }
            val sensitiveNode = mock<TypedFileNode> { on { id } doReturn NodeId(2L) }
            stubSensitiveResults(visibleNode, sensitiveNode)
            whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(true))
            whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))

            val underTest = createViewModel()
            underTest.processAction(SearchUiAction.UpdateSearchText("test"))
            advanceUntilIdle()

            assertThat(underTest.uiState.value.items.map { it.node.id }).containsExactly(NodeId(1L))
        }

    @Test
    fun `test that search results keep sensitive items when hidden items are shown`() = runTest {
        val visibleNode = mock<TypedFileNode> { on { id } doReturn NodeId(1L) }
        val sensitiveNode = mock<TypedFileNode> { on { id } doReturn NodeId(2L) }
        stubSensitiveResults(visibleNode, sensitiveNode)
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(true))
        whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(true))

        val underTest = createViewModel()
        underTest.processAction(SearchUiAction.UpdateSearchText("test"))
        advanceUntilIdle()

        assertThat(underTest.uiState.value.items.map { it.node.id })
            .containsExactly(NodeId(1L), NodeId(2L)).inOrder()
    }

    @Test
    fun `test that search runs again when hidden node settings change after results are shown`() =
        runTest {
            val node = mock<TypedFileNode> { on { id } doReturn NodeId(1L) }
            setupTestData(listOf(node))
            val showHiddenItems = MutableSharedFlow<Boolean>(replay = 1)
            showHiddenItems.emit(false)
            whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(true))
            whenever(monitorShowHiddenItemsUseCase()).thenReturn(showHiddenItems)

            val underTest = createViewModel()
            underTest.processAction(SearchUiAction.UpdateSearchText("test"))
            advanceUntilIdle()
            showHiddenItems.emit(true)
            advanceUntilIdle()

            verify(searchUseCase, times(2)).invoke(
                parentHandle = any(),
                nodeSourceType = any(),
                searchParameters = any(),
            )
            assertThat(underTest.uiState.value.showHiddenNodes).isTrue()
        }

    private fun stubSensitiveResults(visibleNode: TypedFileNode, sensitiveNode: TypedFileNode) {
        val items = listOf(
            NodeViewItem<TypedNode>(node = visibleNode),
            NodeViewItem<TypedNode>(node = sensitiveNode, isSensitive = true),
        )
        setupTestData(listOf(visibleNode, sensitiveNode))
        runBlocking {
            whenever(
                nodeViewItemMapper(
                    nodeList = any(),
                    nodeSourceType = any(),
                    highlightedNodeId = anyOrNull(),
                    isHiddenNodesEnabled = any(),
                    highlightedNames = anyOrNull(),
                    isContactVerificationOn = any(),
                    isPublicNodes = any(),
                )
            ).thenReturn(items)
        }
    }
}
