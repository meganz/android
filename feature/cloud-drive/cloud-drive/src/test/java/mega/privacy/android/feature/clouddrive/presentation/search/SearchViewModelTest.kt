package mega.privacy.android.feature.clouddrive.presentation.search

import androidx.lifecycle.viewModelScope
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodePage
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodesLoadingState
import mega.privacy.android.domain.entity.node.PageRequest
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.entity.search.SearchCategory
import mega.privacy.android.domain.entity.search.SearchParameters
import mega.privacy.android.domain.entity.search.SearchTarget
import mega.privacy.android.domain.entity.search.TypeFilterOption
import mega.privacy.android.domain.node.BuiltInNodeSourcePolicies
import mega.privacy.android.domain.node.NodeSourcePolicyRegistryImpl
import mega.privacy.android.domain.usecase.GetNodeInfoByIdUseCase
import mega.privacy.android.domain.usecase.GetRootNodeIdUseCase
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.contact.GetContactVerificationWarningUseCase
import mega.privacy.android.domain.usecase.folderlink.GetPublicChildNodeFromIdUseCase
import mega.privacy.android.domain.usecase.node.GetAllNodeTagsUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesByIdUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSortCloudOrderUseCase
import mega.privacy.android.domain.usecase.search.ClearRecentSearchesUseCase
import mega.privacy.android.domain.usecase.search.MonitorRecentSearchesUseCase
import mega.privacy.android.domain.usecase.search.SaveRecentSearchUseCase
import mega.privacy.android.domain.usecase.search.SearchNodesPageUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.feature.clouddrive.presentation.search.SearchViewModel.Companion.PAGE_SIZE
import mega.privacy.android.feature.clouddrive.presentation.search.mapper.SearchParametersMapper
import mega.privacy.android.feature.clouddrive.presentation.search.mapper.SearchPlaceholderMapper
import mega.privacy.android.feature.clouddrive.presentation.search.mapper.TypeFilterToSearchMapper
import mega.privacy.android.feature.clouddrive.presentation.search.model.SearchFilterType
import mega.privacy.android.feature.clouddrive.presentation.search.model.SearchUiAction
import mega.privacy.android.shared.nodes.components.previewdata.previewFileNodeUiItem
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.mapper.NodeSourceTypeToSearchTargetMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.policy.BuiltInNodeSourceUiPolicies
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistryImpl
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SearchViewModelTest {

    private val searchNodesPageUseCase = mock<SearchNodesPageUseCase>()
    private val typeFilterToSearchMapper = mock<TypeFilterToSearchMapper>()
    private val nodeSourceTypeToSearchTargetMapper = mock<NodeSourceTypeToSearchTargetMapper>()
    private val nodeViewItemMapper = mock<NodeViewItemMapper>()
    private val setViewTypeUseCase = mock<SetViewType>()
    private val monitorViewTypeUseCase = mock<MonitorViewType>()
    private val monitorSortCloudOrderUseCase = mock<MonitorSortCloudOrderUseCase>()
    private val nodeSortConfigurationUiMapper = mock<NodeSortConfigurationUiMapper>()
    private val setCloudSortOrderUseCase = mock<SetCloudSortOrder>()
    private val monitorHiddenNodesEnabledUseCase = mock<MonitorHiddenNodesEnabledUseCase>()
    private val monitorShowHiddenItemsUseCase = mock<MonitorShowHiddenItemsUseCase>()
    private val monitorNodeUpdatesByIdUseCase = mock<MonitorNodeUpdatesByIdUseCase>()
    private val searchPlaceholderMapper = mock<SearchPlaceholderMapper>()
    private val getNodeInfoByIdUseCase = mock<GetNodeInfoByIdUseCase>()
    private val saveRecentSearchUseCase = mock<SaveRecentSearchUseCase>()
    private val monitorRecentSearchesUseCase = mock<MonitorRecentSearchesUseCase>()
    private val clearRecentSearchesUseCase = mock<ClearRecentSearchesUseCase>()
    private val getAllNodeTagsUseCase = mock<GetAllNodeTagsUseCase>()
    private val getRootNodeIdUseCase = mock<GetRootNodeIdUseCase>()
    private val getPublicChildNodeFromIdUseCase = mock<GetPublicChildNodeFromIdUseCase>()
    private val getContactVerificationWarningUseCase = mock<GetContactVerificationWarningUseCase>()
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

    private val placeholder = LocalizedText.StringRes(sharedR.string.search_bar_placeholder_text)
    private val nodeUpdates = MutableSharedFlow<NodeChanges>(extraBufferCapacity = 8)
    private val sortOrders = MutableStateFlow(SortOrder.ORDER_DEFAULT_ASC)
    private val hiddenNodesEnabled = MutableStateFlow(false)
    private val showHiddenItems = MutableStateFlow(false)
    private val requests = mutableListOf<Request>()
    private var source: List<TypedNode> = emptyList()
    private var failNextPage = false
    private val createdViewModels = mutableListOf<SearchViewModel>()

    /**
     * One call of the paged search, with what the view model asked for
     */
    private data class Request(
        val parameters: SearchParameters,
        val sortOrder: SortOrder,
        val excludeSensitives: Boolean,
        val page: PageRequest,
    )

    @BeforeEach
    fun setUp() {
        reset(
            searchNodesPageUseCase, typeFilterToSearchMapper, nodeSourceTypeToSearchTargetMapper,
            nodeViewItemMapper, setViewTypeUseCase, monitorViewTypeUseCase,
            monitorSortCloudOrderUseCase, nodeSortConfigurationUiMapper, setCloudSortOrderUseCase,
            monitorHiddenNodesEnabledUseCase, monitorShowHiddenItemsUseCase,
            monitorNodeUpdatesByIdUseCase, searchPlaceholderMapper, getNodeInfoByIdUseCase,
            saveRecentSearchUseCase, monitorRecentSearchesUseCase, clearRecentSearchesUseCase,
            getAllNodeTagsUseCase, getRootNodeIdUseCase, getPublicChildNodeFromIdUseCase,
            getContactVerificationWarningUseCase,
        )
        requests.clear()
        failNextPage = false
        source = nodes(1L..PAGE_SIZE + 10L)
        sortOrders.value = SortOrder.ORDER_DEFAULT_ASC
        hiddenNodesEnabled.value = false
        showHiddenItems.value = false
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
        whenever(typeFilterToSearchMapper(anyOrNull(), any())).thenReturn(SearchCategory.ALL)
        whenever(nodeSourceTypeToSearchTargetMapper(any())).thenReturn(SearchTarget.ROOT_NODES)
        whenever(monitorViewTypeUseCase()).thenReturn(MutableStateFlow(ViewType.LIST))
        whenever(monitorSortCloudOrderUseCase()).thenReturn(sortOrders)
        whenever(nodeSortConfigurationUiMapper(any<SortOrder>(), any()))
            .thenReturn(NodeSortConfiguration.default)
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(hiddenNodesEnabled)
        whenever(monitorShowHiddenItemsUseCase()).thenReturn(showHiddenItems)
        whenever(monitorNodeUpdatesByIdUseCase(any(), any(), any())).thenReturn(nodeUpdates)
        whenever(monitorRecentSearchesUseCase()).thenReturn(emptyFlow())
        whenever(searchPlaceholderMapper(any(), anyOrNull()))
            .thenReturn(placeholder)
        wheneverBlocking { getRootNodeIdUseCase() }.thenReturn(NodeId(1L))
        wheneverBlocking { getAllNodeTagsUseCase(any()) }.thenReturn(emptyList())
        wheneverBlocking { getContactVerificationWarningUseCase() }.thenReturn(false)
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
            nodes.map { node -> previewFileNodeUiItem(id = node.id.longValue).copy(node = node) }
        }
        wheneverBlocking {
            searchNodesPageUseCase(any(), any(), any(), any(), any(), any())
        }.thenAnswer { invocation ->
            if (failNextPage) {
                failNextPage = false
                throw IllegalStateException("page failed")
            }
            val request = Request(
                parameters = invocation.getArgument(2),
                sortOrder = invocation.getArgument(3),
                excludeSensitives = invocation.getArgument(4),
                page = invocation.getArgument(5),
            )
            requests += request
            pageOf(request.page)
        }
    }

    private fun pageOf(page: PageRequest): NodePage<TypedNode> {
        val rows = source.drop(page.offset).take(page.limit)
        return NodePage(
            nodes = rows,
            nextOffset = page.offset + rows.size,
            hasMore = source.size > page.offset + page.limit,
        )
    }

    private fun nodes(ids: LongRange): List<TypedNode> =
        ids.map { previewFileNodeUiItem(id = it).node }

    private fun createViewModel(
        nodeSourceType: NodeSourceType = NodeSourceType.CLOUD_DRIVE,
    ) = SearchViewModel(
        args = SearchViewModel.Args(
            parentHandle = -1L,
            nodeSourceType = nodeSourceType,
        ),
        searchNodesPageUseCase = searchNodesPageUseCase,
        searchParametersMapper = SearchParametersMapper(
            typeFilterToSearchMapper = typeFilterToSearchMapper,
            nodeSourceTypeToSearchTargetMapper = nodeSourceTypeToSearchTargetMapper,
        ),
        nodeViewItemMapper = nodeViewItemMapper,
        nodeSourcePolicyRegistry = nodeSourcePolicyRegistry,
        setViewTypeUseCase = setViewTypeUseCase,
        monitorViewTypeUseCase = monitorViewTypeUseCase,
        monitorSortCloudOrderUseCase = monitorSortCloudOrderUseCase,
        nodeSortConfigurationUiMapper = nodeSortConfigurationUiMapper,
        setCloudSortOrderUseCase = setCloudSortOrderUseCase,
        monitorHiddenNodesEnabledUseCase = monitorHiddenNodesEnabledUseCase,
        monitorShowHiddenItemsUseCase = monitorShowHiddenItemsUseCase,
        monitorNodeUpdatesByIdUseCase = monitorNodeUpdatesByIdUseCase,
        searchPlaceholderMapper = searchPlaceholderMapper,
        getNodeInfoByIdUseCase = getNodeInfoByIdUseCase,
        saveRecentSearchUseCase = saveRecentSearchUseCase,
        monitorRecentSearchesUseCase = monitorRecentSearchesUseCase,
        clearRecentSearchesUseCase = clearRecentSearchesUseCase,
        getAllNodeTagsUseCase = getAllNodeTagsUseCase,
        getRootNodeIdUseCase = getRootNodeIdUseCase,
        getPublicChildNodeFromIdUseCase = getPublicChildNodeFromIdUseCase,
        getContactVerificationWarningUseCase = getContactVerificationWarningUseCase,
        nodeSourceUiPolicyRegistry = nodeSourceUiPolicyRegistry,
    ).also { createdViewModels += it }

    /** Keeps [SearchViewModel.uiState] collected so the pager's re-read gate is open */
    private fun TestScope.observe(underTest: SearchViewModel) {
        backgroundScope.launch { underTest.uiState.collect {} }
        runCurrent()
    }

    private fun SearchViewModel.search(text: String) =
        processAction(SearchUiAction.UpdateSearchText(text))

    private fun SearchViewModel.itemIds() = uiState.value.items.map { it.id.longValue }

    @Test
    fun `test that nothing is searched before a text, a tag or a filter is set`() = runTest {
        val underTest = createViewModel()
        advanceUntilIdle()

        assertThat(requests).isEmpty()
        assertThat(underTest.uiState.value.nodesLoadingState).isEqualTo(NodesLoadingState.Idle)
        assertThat(underTest.uiState.value.isPreSearch).isTrue()
        assertThat(underTest.uiState.value.isPaged).isTrue()
    }

    @Test
    fun `test that sortOptions is the sortOptions of the node source policy`() = runTest {
        val underTest = createViewModel(NodeSourceType.INCOMING_SHARES)

        assertThat(underTest.uiState.value.sortOptions).isEqualTo(
            nodeSourceUiPolicyRegistry[NodeSourceType.INCOMING_SHARES].sortOptions
        )
    }

    @Test
    fun `test that the landing state does not wait for the hidden node settings`() = runTest {
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(MutableSharedFlow())
        val underTest = createViewModel()
        advanceUntilIdle()

        assertThat(underTest.uiState.value.isLoading).isFalse()
        assertThat(underTest.uiState.value.isPreSearch).isTrue()
    }

    @Test
    fun `test that a typed text searches the first page in the cloud sort order`() = runTest {
        val underTest = createViewModel()
        underTest.search("report")
        advanceUntilIdle()

        val request = requests.single()
        assertThat(request.page).isEqualTo(PageRequest(offset = 0, limit = PAGE_SIZE))
        assertThat(request.parameters.query).isEqualTo("report")
        assertThat(request.sortOrder).isEqualTo(SortOrder.ORDER_DEFAULT_ASC)
        assertThat(underTest.itemIds()).isEqualTo((1L..PAGE_SIZE).toList())
        assertThat(underTest.uiState.value.searchedQuery).isEqualTo("report")
        assertThat(underTest.uiState.value.nodesLoadingState)
            .isEqualTo(NodesLoadingState.FullyLoaded)
    }

    @Test
    fun `test that typing searches once for the last text after the debounce`() = runTest {
        val underTest = createViewModel()
        advanceUntilIdle()

        underTest.search("r")
        advanceTimeBy(SearchViewModel.SEARCH_DEBOUNCE_MS / 2)
        underTest.search("re")
        advanceTimeBy(SearchViewModel.SEARCH_DEBOUNCE_MS / 2)
        underTest.search("rep")
        advanceTimeBy(SearchViewModel.SEARCH_DEBOUNCE_MS - 1)
        assertThat(requests).isEmpty()

        advanceUntilIdle()

        assertThat(requests.map { it.parameters.query }).containsExactly("rep")
    }

    @Test
    fun `test that a filter searches at once with an empty text`() = runTest {
        val underTest = createViewModel()
        advanceUntilIdle()

        underTest.processAction(
            SearchUiAction.SelectFilterOption(SearchFilterType.TYPE.name, TypeFilterOption.Images.name)
        )
        runCurrent()

        assertThat(requests).hasSize(1)
        verify(typeFilterToSearchMapper).invoke(TypeFilterOption.Images, NodeSourceType.CLOUD_DRIVE)
    }

    @Test
    fun `test that a visible range near the end loads the next page`() = runTest {
        val underTest = createViewModel()
        underTest.search("report")
        advanceUntilIdle()

        underTest.processAction(SearchUiAction.VisibleRangeChanged(PAGE_SIZE - 5..PAGE_SIZE - 1))
        advanceUntilIdle()

        assertThat(requests.last().page.offset).isEqualTo(PAGE_SIZE)
        assertThat(underTest.itemIds()).hasSize(source.size)
    }

    @Test
    fun `test that a node update re-reads the loaded rows in one call`() = runTest {
        val underTest = createViewModel()
        observe(underTest)
        underTest.search("report")
        advanceUntilIdle()
        source = source.filter { it.id.longValue != 3L }

        nodeUpdates.emit(NodeChanges.Attributes)
        advanceUntilIdle()

        assertThat(requests.last().page).isEqualTo(PageRequest(offset = 0, limit = PAGE_SIZE))
        assertThat(underTest.itemIds()).doesNotContain(3L)
        assertThat(underTest.uiState.value.reconcileVersion).isEqualTo(1)
    }

    @Test
    fun `test that a removed search folder navigates back and the consumed action resets it`() =
        runTest {
            val underTest = createViewModel()
            advanceUntilIdle()

            nodeUpdates.emit(NodeChanges.Remove)
            advanceUntilIdle()
            assertThat(underTest.uiState.value.navigateBack).isEqualTo(triggered)

            underTest.processAction(SearchUiAction.NavigateBackEventConsumed)
            assertThat(underTest.uiState.value.navigateBack).isEqualTo(consumed)
        }

    @Test
    fun `test that a failed first page shows no results for the text`() = runTest {
        failNextPage = true
        val underTest = createViewModel()
        underTest.search("report")
        advanceUntilIdle()

        val state = underTest.uiState.value
        assertThat(state.items).isEmpty()
        assertThat(state.searchedQuery).isEqualTo("report")
        assertThat(state.nodesLoadingState).isEqualTo(NodesLoadingState.FullyLoaded)
        assertThat(state.isEmpty).isTrue()
    }

    @Test
    fun `test that a failed page keeps the loaded rows and can be retried`() = runTest {
        source = nodes(1L..(PAGE_SIZE * 3L))
        val underTest = createViewModel()
        underTest.search("report")
        advanceUntilIdle()
        failNextPage = true

        underTest.processAction(SearchUiAction.VisibleRangeChanged(PAGE_SIZE - 5..PAGE_SIZE - 1))
        advanceUntilIdle()
        assertThat(underTest.uiState.value.isNextPageFailed).isTrue()
        assertThat(underTest.itemIds()).hasSize(PAGE_SIZE)

        underTest.processAction(SearchUiAction.RetryLoadClicked)
        advanceUntilIdle()

        assertThat(underTest.uiState.value.isNextPageFailed).isFalse()
        assertThat(underTest.itemIds()).hasSize(PAGE_SIZE * 2)
    }

    @Test
    fun `test that hidden nodes are left out of the SDK search when enabled and not shown`() =
        runTest {
            hiddenNodesEnabled.value = true
            val underTest = createViewModel(NodeSourceType.FAVOURITES)
            underTest.search("report")
            advanceUntilIdle()

            assertThat(requests.single().excludeSensitives).isTrue()
        }

    @Test
    fun `test that hidden nodes are kept in the SDK search when they are shown`() = runTest {
        hiddenNodesEnabled.value = true
        showHiddenItems.value = true
        val underTest = createViewModel()
        underTest.search("report")
        advanceUntilIdle()

        assertThat(requests.single().excludeSensitives).isFalse()
    }

    @Test
    fun `test that hidden nodes are kept in the SDK search of a shared source`() = runTest {
        hiddenNodesEnabled.value = true
        val underTest = createViewModel(NodeSourceType.INCOMING_SHARES)
        underTest.search("report")
        advanceUntilIdle()

        assertThat(requests.single().excludeSensitives).isFalse()
    }

    @Test
    fun `test that a folder link search never reads the hidden node settings`() = runTest {
        val underTest = createViewModel(NodeSourceType.FOLDER_LINK)
        underTest.search("report")
        advanceUntilIdle()

        assertThat(requests.single().excludeSensitives).isFalse()
        verify(monitorHiddenNodesEnabledUseCase, never()).invoke()
    }

    @Test
    fun `test that a search reads public nodes when the source policy searches public nodes`() =
        runTest {
            val underTest = createViewModel(publicNodeSourceType)
            underTest.search("report")
            advanceUntilIdle()

            assertThat(underTest.uiState.value.searchesPublicNodes).isTrue()
            assertThat(requests.single().excludeSensitives).isFalse()
            verify(monitorHiddenNodesEnabledUseCase, never()).invoke()
            verify(monitorNodeUpdatesByIdUseCase, never()).invoke(any(), any(), any())
            verify(nodeViewItemMapper, atLeastOnce()).invoke(
                nodeList = any(),
                nodeSourceType = any(),
                highlightedNodeId = anyOrNull(),
                isHiddenNodesEnabled = any(),
                highlightedNames = anyOrNull(),
                isContactVerificationOn = any(),
                isPublicNodes = eq(true),
            )
        }

    @Test
    fun `test that the first page waits for the hidden node settings`() = runTest {
        val settings = MutableSharedFlow<Boolean>()
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(settings)
        val underTest = createViewModel()
        underTest.search("report")
        advanceUntilIdle()
        assertThat(requests).isEmpty()
        assertThat(underTest.uiState.value.items).isEmpty()

        settings.emit(false)
        advanceUntilIdle()

        assertThat(requests).hasSize(1)
    }

    @Test
    fun `test that a hidden node settings change searches again`() = runTest {
        hiddenNodesEnabled.value = true
        val underTest = createViewModel()
        underTest.search("report")
        advanceUntilIdle()

        showHiddenItems.value = true
        advanceUntilIdle()

        assertThat(requests.map { it.excludeSensitives }).containsExactly(true, false).inOrder()
    }

    @Test
    fun `test that the text is saved as a recent search after the first page only`() = runTest {
        val underTest = createViewModel()
        observe(underTest)
        underTest.search("report")
        advanceUntilIdle()

        underTest.processAction(SearchUiAction.VisibleRangeChanged(PAGE_SIZE - 5..PAGE_SIZE - 1))
        advanceUntilIdle()
        nodeUpdates.emit(NodeChanges.Attributes)
        advanceUntilIdle()

        verify(saveRecentSearchUseCase, times(1)).invoke("report")
    }

    @Test
    fun `test that a tag search with an empty text saves no recent search`() = runTest {
        val underTest = createViewModel()
        underTest.processAction(SearchUiAction.SelectTag("work"))
        advanceUntilIdle()

        assertThat(requests.single().parameters.tag).isEqualTo("work")
        verify(saveRecentSearchUseCase, never()).invoke(any())
    }

    @Test
    fun `test that a sort change keeps the rows until the new first page lands`() = runTest {
        val underTest = createViewModel()
        underTest.search("report")
        advanceUntilIdle()
        val hold = CompletableDeferred<Unit>()
        wheneverBlocking {
            searchNodesPageUseCase(any(), any(), any(), eq(SortOrder.ORDER_SIZE_DESC), any(), any())
        }.doSuspendableAnswer { invocation ->
            hold.await()
            pageOf(invocation.getArgument(5)).let { it.copy(nodes = it.nodes.reversed()) }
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
    fun `test that a sort change keeps the rows however many are loaded`() = runTest {
        source = nodes(1L..(PAGE_SIZE * 3L))
        val underTest = createViewModel()
        underTest.search("report")
        advanceUntilIdle()
        underTest.processAction(SearchUiAction.VisibleRangeChanged(PAGE_SIZE - 5..PAGE_SIZE - 1))
        advanceUntilIdle()
        underTest.processAction(
            SearchUiAction.VisibleRangeChanged(PAGE_SIZE * 2 - 5..PAGE_SIZE * 2 - 1)
        )
        advanceUntilIdle()
        val loaded = underTest.itemIds()
        assertThat(loaded).hasSize(PAGE_SIZE * 3)
        val hold = CompletableDeferred<Unit>()
        val sortedPages = mutableListOf<PageRequest>()
        wheneverBlocking {
            searchNodesPageUseCase(any(), any(), any(), eq(SortOrder.ORDER_SIZE_DESC), any(), any())
        }.doSuspendableAnswer { invocation ->
            hold.await()
            val page = invocation.getArgument<PageRequest>(5)
            sortedPages += page
            pageOf(page)
        }

        sortOrders.value = SortOrder.ORDER_SIZE_DESC
        runCurrent()

        assertThat(underTest.uiState.value.isLoading).isFalse()
        assertThat(underTest.itemIds()).isEqualTo(loaded)
        hold.complete(Unit)
        advanceUntilIdle()

        assertThat(sortedPages).containsExactly(PageRequest(offset = 0, limit = PAGE_SIZE))
        assertThat(underTest.itemIds()).hasSize(PAGE_SIZE)
    }

    @Test
    fun `test that a new text clears the rows of the previous search`() = runTest {
        val underTest = createViewModel()
        underTest.search("report")
        advanceUntilIdle()
        val hold = CompletableDeferred<Unit>()
        wheneverBlocking { searchNodesPageUseCase(any(), any(), any(), any(), any(), any()) }
            .doSuspendableAnswer { invocation ->
                hold.await()
                pageOf(invocation.getArgument(5))
            }

        underTest.search("invoice")
        advanceUntilIdle()

        assertThat(underTest.uiState.value.items).isEmpty()
        assertThat(underTest.uiState.value.isLoading).isTrue()
        hold.complete(Unit)
    }

    @Test
    fun `test that a superseded search cannot publish its rows`() = runTest {
        val first = CompletableDeferred<Unit>()
        wheneverBlocking {
            searchNodesPageUseCase(any(), any(), any(), any(), any(), any())
        }.doSuspendableAnswer { invocation ->
            val parameters = invocation.getArgument<SearchParameters>(2)
            if (parameters.query == "report") first.await()
            NodePage(
                nodes = if (parameters.query == "report") nodes(900L..901L) else nodes(1L..2L),
                nextOffset = 2,
                hasMore = false,
            )
        }
        val underTest = createViewModel()
        underTest.search("report")
        advanceUntilIdle()

        underTest.search("invoice")
        advanceUntilIdle()
        first.complete(Unit)
        advanceUntilIdle()

        assertThat(underTest.itemIds()).containsExactly(1L, 2L).inOrder()
        assertThat(underTest.uiState.value.searchedQuery).isEqualTo("invoice")
    }

    @Test
    fun `test that clearing the text returns to the pre-search state`() = runTest {
        val underTest = createViewModel()
        underTest.search("report")
        advanceUntilIdle()

        underTest.search("")
        advanceUntilIdle()

        assertThat(underTest.uiState.value.items).isEmpty()
        assertThat(underTest.uiState.value.nodesLoadingState).isEqualTo(NodesLoadingState.Idle)
        assertThat(underTest.uiState.value.isPreSearch).isTrue()
    }

    @Test
    fun `test that a node update refreshes the placeholder and the tags`() = runTest {
        val underTest = createViewModel()
        advanceUntilIdle()

        nodeUpdates.emit(NodeChanges.Attributes)
        advanceUntilIdle()

        verify(searchPlaceholderMapper, times(2)).invoke(any(), anyOrNull())
        verify(getAllNodeTagsUseCase, times(2)).invoke(any())
        assertThat(underTest.uiState.value.placeholderText).isEqualTo(placeholder)
    }

    @Test
    fun `test that contact verification is never checked outside a shared source`() = runTest {
        val underTest = createViewModel()
        underTest.search("report")
        advanceUntilIdle()

        verify(getContactVerificationWarningUseCase, never()).invoke()
        verifyMapperContactVerification(false)
    }

    @Test
    fun `test that contact verification is never checked for the links source`() = runTest {
        wheneverBlocking { getContactVerificationWarningUseCase() }.thenReturn(true)
        val underTest = createViewModel(NodeSourceType.LINKS)
        underTest.search("report")
        advanceUntilIdle()

        verify(getContactVerificationWarningUseCase, never()).invoke()
    }

    @Test
    fun `test that contact verification is passed to the mapper for a shared source`() = runTest {
        wheneverBlocking { getContactVerificationWarningUseCase() }.thenReturn(true)
        val underTest = createViewModel(NodeSourceType.INCOMING_SHARES)
        underTest.search("report")
        advanceUntilIdle()

        verifyMapperContactVerification(true)
    }

    private suspend fun verifyMapperContactVerification(isContactVerificationOn: Boolean) {
        verify(nodeViewItemMapper).invoke(
            nodeList = any(),
            nodeSourceType = any(),
            highlightedNodeId = anyOrNull(),
            isHiddenNodesEnabled = any(),
            highlightedNames = anyOrNull(),
            isContactVerificationOn = eq(isContactVerificationOn),
            isPublicNodes = any(),
        )
    }
}
