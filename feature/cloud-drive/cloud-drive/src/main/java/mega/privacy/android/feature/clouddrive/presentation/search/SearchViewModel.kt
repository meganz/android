package mega.privacy.android.feature.clouddrive.presentation.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.entity.search.DateFilterOption
import mega.privacy.android.domain.entity.search.TypeFilterOption
import mega.privacy.android.domain.node.NodeSourcePolicyRegistry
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
import mega.privacy.android.feature.clouddrive.presentation.search.mapper.SearchParametersMapper
import mega.privacy.android.feature.clouddrive.presentation.search.mapper.SearchPlaceholderMapper
import mega.privacy.android.feature.clouddrive.presentation.search.model.SearchFilterResult
import mega.privacy.android.feature.clouddrive.presentation.search.model.SearchUiAction
import mega.privacy.android.feature.clouddrive.presentation.search.model.SearchUiState
import mega.privacy.android.feature.clouddrive.presentation.search.model.toShellState
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.paging.NodeListPager
import mega.privacy.android.shared.nodes.paging.NodeListPagerInputs
import mega.privacy.android.shared.nodes.paging.PagedLoadState
import mega.privacy.android.shared.nodes.paging.PagedNodes
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.android.shared.search.presentation.model.SearchShellState
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

/**
 * Searches page by page.
 *
 * One [NodeListPager] per [SearchKey]: a key change cancels the pager session and starts a new
 * pager at page 0. The search text is debounced, the other inputs apply at once. Nothing is
 * searched before a text, a tag or a filter is set.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = SearchViewModel.Factory::class)
class SearchViewModel @AssistedInject constructor(
    @Assisted private val args: Args,
    private val searchNodesPageUseCase: SearchNodesPageUseCase,
    private val searchParametersMapper: SearchParametersMapper,
    private val nodeViewItemMapper: NodeViewItemMapper,
    private val nodeSourcePolicyRegistry: NodeSourcePolicyRegistry,
    private val setViewTypeUseCase: SetViewType,
    private val monitorViewTypeUseCase: MonitorViewType,
    private val monitorSortCloudOrderUseCase: MonitorSortCloudOrderUseCase,
    private val nodeSortConfigurationUiMapper: NodeSortConfigurationUiMapper,
    private val setCloudSortOrderUseCase: SetCloudSortOrder,
    private val monitorHiddenNodesEnabledUseCase: MonitorHiddenNodesEnabledUseCase,
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase,
    private val monitorNodeUpdatesByIdUseCase: MonitorNodeUpdatesByIdUseCase,
    private val searchPlaceholderMapper: SearchPlaceholderMapper,
    private val getNodeInfoByIdUseCase: GetNodeInfoByIdUseCase,
    private val saveRecentSearchUseCase: SaveRecentSearchUseCase,
    private val monitorRecentSearchesUseCase: MonitorRecentSearchesUseCase,
    private val clearRecentSearchesUseCase: ClearRecentSearchesUseCase,
    private val getAllNodeTagsUseCase: GetAllNodeTagsUseCase,
    private val getRootNodeIdUseCase: GetRootNodeIdUseCase,
    private val getPublicChildNodeFromIdUseCase: GetPublicChildNodeFromIdUseCase,
    private val getContactVerificationWarningUseCase: GetContactVerificationWarningUseCase,
    nodeSourceUiPolicyRegistry: NodeSourceUiPolicyRegistry,
) : ViewModel() {

    val uiState: StateFlow<SearchUiState>
        field = MutableStateFlow(
            SearchUiState(
                nodeSourceType = args.nodeSourceType,
                folderLinkUrl = args.folderLinkUrl,
                sortOptions = nodeSourceUiPolicyRegistry[args.nodeSourceType].sortOptions,
                isPaged = true,
                // The settings are part of the search key, so no row is shown before they are
                // known, and the landing state has nothing to wait for
                isHiddenNodeSettingsLoading = false,
            )
        )

    /**
     * State consumed by the shared search shell, derived from [uiState].
     */
    val shellState: StateFlow<SearchShellState> = uiState
        .map { it.toShellState() }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(SHELL_STATE_STOP_TIMEOUT_MS),
            uiState.value.toShellState(),
        )

    private val pagerInputs = NodeListPagerInputs()

    // Folder link nodes belong to another account, so account node updates don't apply
    private val nodeUpdates: SharedFlow<NodeChanges> =
        if (args.nodeSourceType == NodeSourceType.FOLDER_LINK) {
            emptyFlow()
        } else {
            monitorNodeUpdatesByIdUseCase(
                nodeId = NodeId(args.parentHandle),
                nodeSourceType = args.nodeSourceType,
                // Search results span nodes at any depth, so any update is relevant
                acceptAllUpdates = true,
            )
        }
            .catch { Timber.e(it) }
            .shareIn(viewModelScope, SharingStarted.Eagerly)

    private val searchChanges: Flow<Unit> = nodeUpdates
        .filterNot { it == NodeChanges.Remove }
        .map { }

    init {
        viewModelScope.launch { observeSearch() }
    }

    fun processAction(action: SearchUiAction) {
        when (action) {
            is SearchUiAction.UpdateSearchText -> uiState.update { it.copy(searchText = action.text) }
            is SearchUiAction.SelectFilterOption -> SearchFilterResult.of(
                action.filterId,
                action.optionId
            )?.let(::updateFilter)

            is SearchUiAction.SetSortOrder -> setSortOrder(action.sortConfiguration)
            is SearchUiAction.ChangeViewTypeClicked -> onChangeViewTypeClicked()
            is SearchUiAction.NavigateBackEventConsumed ->
                uiState.update { it.copy(navigateBack = consumed) }

            is SearchUiAction.SelectRecentSearch ->
                uiState.update { it.copy(searchText = action.query) }

            is SearchUiAction.ClearRecentSearches -> onClearRecentSearches()
            is SearchUiAction.SelectTag -> uiState.update { it.copy(tagFilterOption = action.tag) }
            is SearchUiAction.ClearTagFilter -> uiState.update { it.copy(tagFilterOption = null) }
            is SearchUiAction.VisibleRangeChanged -> pagerInputs.onVisibleRangeChanged(action.range)
            is SearchUiAction.RetryLoadClicked -> pagerInputs.retry()
        }
    }

    private fun updateFilter(result: SearchFilterResult) {
        uiState.update { state ->
            when (result) {
                is SearchFilterResult.Type -> state.copy(typeFilterOption = result.option)
                is SearchFilterResult.DateModified -> state.copy(dateModifiedFilterOption = result.option)
                is SearchFilterResult.DateAdded -> state.copy(dateAddedFilterOption = result.option)
            }
        }
    }

    private suspend fun observeSearch(): Unit = coroutineScope {
        // A folder link has no policy of its own, and its nodes are never shares of this account
        val isSharedSource = args.nodeSourceType != NodeSourceType.FOLDER_LINK &&
                nodeSourcePolicyRegistry[args.nodeSourceType].isShared
        // Only drives the verified badge of shared nodes, so other sources never ask the SDK
        val isContactVerificationOn = isSharedSource && runCatching {
            getContactVerificationWarningUseCase()
        }.logAndSwallowExceptions().getOrDefault(false)

        launch {
            searchChanges.onStart { emit(Unit) }.collectLatest { refreshSearchDetails() }
        }
        launch {
            nodeUpdates.filter { it == NodeChanges.Remove }.collect {
                uiState.update { it.copy(navigateBack = triggered) }
            }
        }
        launch {
            monitorViewTypeUseCase()
                .catch { Timber.e(it) }
                .collect { viewType -> uiState.update { it.copy(currentViewType = viewType) } }
        }
        launch {
            monitorRecentSearchesUseCase()
                .catch { Timber.e(it) }
                .collect { recentSearches ->
                    uiState.update {
                        it.copy(recentSearches = recentSearches, isRecentSearchesLoading = false)
                    }
                }
        }

        var previous: SearchKey? = null
        searchKeys(isSharedSource).collectLatest { key ->
            // A new order or new hidden node settings answer the same search, so the rows already
            // shown stay until the new first page lands; that page costs the same however many rows
            // were loaded
            val keepsItems = previous?.criteria == key.criteria
            previous = key
            if (key.criteria.isPreSearch) {
                showPreSearch(key.criteria)
            } else {
                runPagerSession(key, keepsItems, isContactVerificationOn)
            }
        }
    }

    private fun searchKeys(isSharedSource: Boolean): Flow<SearchKey> = combine(
        searchCriteria(),
        sortOrders(),
        hiddenNodesSettings(isSharedSource),
    ) { criteria, sortOrder, hiddenNodes ->
        SearchKey(
            criteria = criteria,
            sortOrder = sortOrder,
            isHiddenNodesEnabled = hiddenNodes.isEnabled,
            excludeSensitives = hiddenNodes.excludeSensitives,
        )
    }.distinctUntilChanged()

    private fun searchCriteria(): Flow<SearchCriteria> = combine(
        uiState
            .map { it.searchText }
            .distinctUntilChanged()
            .debounce(SEARCH_DEBOUNCE_MS.milliseconds),
        uiState
            .map { state ->
                SearchFilters(
                    tag = state.tagFilterOption,
                    typeFilterOption = state.typeFilterOption,
                    dateModifiedFilterOption = state.dateModifiedFilterOption,
                    dateAddedFilterOption = state.dateAddedFilterOption,
                )
            }
            .distinctUntilChanged(),
    ) { query, filters -> SearchCriteria(query, filters) }

    private fun sortOrders(): Flow<SortOrder> = monitorSortCloudOrderUseCase()
        .catch { Timber.e(it) }
        .filterNotNull()
        .onEach { sortOrder ->
            uiState.update {
                it.copy(
                    selectedSortOrder = sortOrder,
                    selectedSortConfiguration = nodeSortConfigurationUiMapper(sortOrder),
                )
            }
        }

    /**
     * Whether hidden nodes are enabled for the account, and whether the SDK must leave them out of
     * the search. Shares and links show hidden nodes, and a folder link has no hidden nodes
     * settings, so they never leave them out.
     */
    private fun hiddenNodesSettings(isSharedSource: Boolean): Flow<HiddenNodes> =
        if (args.nodeSourceType == NodeSourceType.FOLDER_LINK) {
            flowOf(HiddenNodes(isEnabled = false, excludeSensitives = false))
        } else {
            combine(
                monitorHiddenNodesEnabledUseCase().catch { Timber.e(it) },
                monitorShowHiddenItemsUseCase().catch { Timber.e(it) },
            ) { isEnabled, showHidden ->
                HiddenNodes(
                    isEnabled = isEnabled,
                    excludeSensitives = isEnabled && !showHidden && !isSharedSource,
                )
            }
        }

    private fun showPreSearch(criteria: SearchCriteria) {
        uiState.update { it.copy(paged = null, searchedQuery = criteria.query) }
    }

    /**
     * One pager for one key: runs it, mirrors its state, and suspends until the session is
     * cancelled by the next key
     */
    private suspend fun runPagerSession(
        key: SearchKey,
        keepsItems: Boolean,
        isContactVerificationOn: Boolean,
    ): Unit = coroutineScope {
        if (!keepsItems) {
            uiState.update { it.copy(paged = PagedNodes()) }
        }
        val pager = createPager(key, isContactVerificationOn)
        launch {
            pager.run(
                changes = searchChanges,
                inputs = pagerInputs,
                observers = uiState.subscriptionCount,
            )
        }
        var isFirstPageLoaded = false
        pager.state
            .filterNot { keepsItems && it.loadState == PagedLoadState.FirstPage }
            .collect { paged ->
                // A failed first page then shows the empty result for the query
                uiState.update { it.copy(paged = paged, searchedQuery = key.criteria.query) }
                // Appends and re-reads return to Idle too, but only the search itself is recent
                if (!isFirstPageLoaded && paged.loadState == PagedLoadState.Idle) {
                    isFirstPageLoaded = true
                    saveRecentSearch(key.criteria.query)
                }
            }
    }

    private fun createPager(
        key: SearchKey,
        isContactVerificationOn: Boolean,
    ): NodeListPager<TypedNode> {
        val criteria = key.criteria
        val parameters = searchParametersMapper(
            query = criteria.query,
            tag = criteria.filters.tag,
            nodeSourceType = args.nodeSourceType,
            typeFilterOption = criteria.filters.typeFilterOption,
            dateModifiedFilterOption = criteria.filters.dateModifiedFilterOption,
            dateAddedFilterOption = criteria.filters.dateAddedFilterOption,
        )
        return NodeListPager(
            pageSize = PAGE_SIZE,
            load = { page ->
                searchNodesPageUseCase(
                    parentHandle = NodeId(args.parentHandle),
                    nodeSourceType = args.nodeSourceType,
                    searchParameters = parameters,
                    sortOrder = key.sortOrder,
                    excludeSensitives = key.excludeSensitives,
                    page = page,
                )
            },
            map = { nodes ->
                nodeViewItemMapper(
                    nodeList = nodes,
                    nodeSourceType = args.nodeSourceType,
                    highlightedNodeId = null,
                    isHiddenNodesEnabled = key.isHiddenNodesEnabled,
                    highlightedNames = null,
                    isContactVerificationOn = isContactVerificationOn,
                    isPublicNodes = args.nodeSourceType == NodeSourceType.FOLDER_LINK,
                )
            },
        )
    }

    private suspend fun saveRecentSearch(query: String) {
        if (query.isEmpty()) return
        runCatching { saveRecentSearchUseCase(query) }.logAndSwallowExceptions()
    }

    private fun onChangeViewTypeClicked() {
        viewModelScope.launch {
            runCatching {
                val toggledViewType = when (uiState.value.currentViewType) {
                    ViewType.LIST -> ViewType.GRID
                    ViewType.GRID -> ViewType.LIST
                }
                setViewTypeUseCase(toggledViewType)
            }.onFailure {
                Timber.e(it, "Failed to change view type")
            }
        }
    }

    private fun setSortOrder(sortConfiguration: NodeSortConfiguration) {
        viewModelScope.launch {
            runCatching {
                setCloudSortOrderUseCase(nodeSortConfigurationUiMapper(sortConfiguration))
            }.onFailure {
                Timber.e(it, "Failed to set cloud sort order")
            }
        }
    }

    /**
     * Asked once and again whenever the searched nodes change, so the placeholder follows a renamed
     * parent and the pre-search tags follow tag changes
     */
    private suspend fun refreshSearchDetails() {
        val placeholder = searchPlaceholder()
        val tags = nodeTags()
        uiState.update { it.copy(placeholderText = placeholder, tags = tags ?: it.tags) }
    }

    private suspend fun searchPlaceholder(): LocalizedText = runCatching {
        val nodeId = NodeId(args.parentHandle)
        val nodeName = args.parentHandle
            .takeIf { it != -1L }
            ?.let {
                if (args.nodeSourceType == NodeSourceType.FOLDER_LINK) {
                    getPublicChildNodeFromIdUseCase(nodeId)?.name
                } else {
                    getNodeInfoByIdUseCase(nodeId)?.name
                }
            }
        searchPlaceholderMapper(nodeSourceType = args.nodeSourceType, nodeName = nodeName)
    }.logAndSwallowExceptions()
        .getOrElse { LocalizedText.StringRes(sharedR.string.search_bar_placeholder_text) }

    /**
     * The tags shown in the pre-search state, only offered at the Cloud Drive root where tag-only
     * search is supported; null when they cannot be read, so the tags shown stay
     */
    private suspend fun nodeTags(): List<String>? {
        if (args.nodeSourceType != NodeSourceType.CLOUD_DRIVE) return emptyList()
        return runCatching {
            val isCloudDriveRoot = args.parentHandle == -1L ||
                    args.parentHandle == getRootNodeIdUseCase()?.longValue
            if (isCloudDriveRoot) getAllNodeTagsUseCase(searchString = "").orEmpty() else emptyList()
        }.logAndSwallowExceptions().getOrNull()
    }

    private fun onClearRecentSearches() {
        viewModelScope.launch {
            runCatching {
                clearRecentSearchesUseCase()
            }.onFailure { Timber.e(it) }
        }
    }

    /**
     * What the user searches for
     */
    private data class SearchCriteria(
        val query: String,
        val filters: SearchFilters,
    ) {
        val isPreSearch: Boolean
            get() = query.isEmpty() && filters == SearchFilters()
    }

    private data class SearchFilters(
        val tag: String? = null,
        val typeFilterOption: TypeFilterOption? = null,
        val dateModifiedFilterOption: DateFilterOption? = null,
        val dateAddedFilterOption: DateFilterOption? = null,
    )

    /**
     * Everything that changes the rows of a search: one pager runs per key
     */
    private data class SearchKey(
        val criteria: SearchCriteria,
        val sortOrder: SortOrder,
        val isHiddenNodesEnabled: Boolean,
        val excludeSensitives: Boolean,
    )

    private data class HiddenNodes(
        val isEnabled: Boolean,
        val excludeSensitives: Boolean,
    )

    /**
     * Factory
     */
    @AssistedFactory
    interface Factory {
        /**
         * @param args where the search starts
         */
        fun create(args: Args): SearchViewModel
    }

    /**
     * @property parentHandle the folder the search runs in, -1 at a root
     * @property nodeSourceType the screen the search started from
     * @property folderLinkUrl the link, when the search runs in a folder link
     */
    data class Args(
        val parentHandle: Long,
        val nodeSourceType: NodeSourceType,
        val folderLinkUrl: String? = null,
    )

    companion object {
        const val SEARCH_DEBOUNCE_MS = 300L
        internal const val PAGE_SIZE = 500
        private const val SHELL_STATE_STOP_TIMEOUT_MS = 5_000L
    }
}
