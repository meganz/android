package mega.privacy.android.feature.cloudexplorer.presentation.nodesexplorer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodesLoadingState
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.search.SearchCategory
import mega.privacy.android.domain.entity.search.SearchParameters
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.usecase.account.MonitorStorageStateUseCase
import mega.privacy.android.domain.usecase.contact.GetContactVerificationWarningUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesByIdUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.search.SearchUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.sortorder.MonitorSortOrderByNodeSourceTypeUseCase
import mega.privacy.android.shared.nodes.mapper.NodeSourceTypeToSearchTargetMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.NodeViewItem
import timber.log.Timber

/**
 * Shared ViewModel for node explorer screens (cloud, incoming shares, favourites). Builds the whole
 * [uiState] reactively from the source's [nodesFlow] plus the shared monitors; subclasses only
 * supply how nodes are fetched plus the folder title/root flags.
 *
 * @param sortOptions the sort options that [NodeExplorerUiState.Data.sortOptions] exposes for this source
 * @param sortOrderNodeSourceType the source whose saved sort order the list header of this screen
 * shows. The nodes are fetched again when that order changes, so that the list follows the header.
 */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class NodeExplorerSharedViewModel(
    monitorNodeUpdatesByIdUseCase: MonitorNodeUpdatesByIdUseCase,
    monitorStorageStateUseCase: MonitorStorageStateUseCase,
    monitorHiddenNodesEnabledUseCase: MonitorHiddenNodesEnabledUseCase,
    monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase,
    private val nodeViewItemMapper: NodeViewItemMapper,
    private val getContactVerificationWarningUseCase: GetContactVerificationWarningUseCase,
    private val searchUseCase: SearchUseCase,
    private val nodeSourceTypeToSearchTargetMapper: NodeSourceTypeToSearchTargetMapper,
    monitorSortOrderByNodeSourceTypeUseCase: MonitorSortOrderByNodeSourceTypeUseCase,
    private val args: Args,
    private val sortOptions: List<NodeSortOption>,
    sortOrderNodeSourceType: NodeSourceType,
) : ViewModel() {

    /** Raw nodes for this source, with the current loading progress. */
    protected abstract val nodesFlow: Flow<NodesResult>

    /** The folder title for this source. Non-cloud sources emit a blank/source-level title. */
    protected abstract val folderNameFlow: Flow<LocalizedText>

    /** Whether the current folder is the source root. Non-cloud sources emit `true`. */
    protected abstract val isRootNodeFlow: Flow<Boolean>

    /** Sources that need a manual refetch on SDK node updates opt in; reactive sources leave `false`. */
    protected open val monitorsNodeUpdates: Boolean = true

    private val searchQueryChannel = Channel<String?>(Channel.CONFLATED)
    private val navigateBackChannel = Channel<StateEvent>(Channel.CONFLATED)
    private val manualRefreshChannel = Channel<Unit>(Channel.CONFLATED)

    private val nodeUpdates: Flow<NodeChanges> by lazy {
        if (monitorsNodeUpdates) {
            monitorNodeUpdatesByIdUseCase(args.nodeId, args.nodeSourceType)
                .catch { Timber.e(it) }
        } else {
            emptyFlow()
        }
    }

    /** Skips the first order because the first fetch of [nodesFlow] already uses it. */
    private val sortOrderChanges: Flow<Unit> =
        monitorSortOrderByNodeSourceTypeUseCase(sortOrderNodeSourceType)
            .distinctUntilChanged()
            .drop(1)
            .map { }
            .catch { Timber.e(it) }

    /**
     * A tick subclasses fold into [nodesFlow] to refetch — fired by pull-to-refresh, by non-removal
     * SDK node updates and by a change of the saved sort order. Node removals route to
     * [navigateBackFlow] instead. Lazy so it is wired after subclass construction (it reads the
     * overridable [monitorsNodeUpdates]).
     */
    protected val refreshSignal: Flow<Unit> by lazy {
        merge(
            manualRefreshChannel.receiveAsFlow(),
            nodeUpdates
                .onEach { if (it == NodeChanges.Remove) navigateBackChannel.trySend(triggered) }
                .filter { it != NodeChanges.Remove }
                .map { },
            sortOrderChanges,
        )
    }

    private val hiddenEnabledFlow = monitorHiddenNodesEnabledUseCase()
        .catch { Timber.e(it) }
        .onStart { emit(false) }

    private val showHiddenFlow = monitorShowHiddenItemsUseCase()
        .catch { Timber.e(it) }
        .onStart { emit(false) }

    private val storageOverQuotaFlow = monitorStorageStateUseCase()
        .map { it == StorageState.Red || it == StorageState.PayWall }
        .catch { Timber.e(it) }
        .onStart { emit(false) }

    private val navigateBackFlow = navigateBackChannel.receiveAsFlow().onStart { emit(consumed) }

    private val searchFlow: Flow<SearchState> = combine(
        searchQueryChannel.receiveAsFlow()
            .onStart { emit(null) }
            .distinctUntilChanged()
            .flatMapLatest { query -> searchResults(query) },
        hiddenEnabledFlow,
    ) { result, isHiddenNodesEnabled ->
        SearchState(
            items = if (result.loadingState == NodesLoadingState.Loading) {
                emptyList()
            } else {
                mapNodes(result.nodes, isHiddenNodesEnabled)
            },
            loadingState = result.loadingState,
            query = result.query,
        )
    }

    private val mappedItemsFlow: Flow<MappedItems> by lazy {
        combine(
            nodesFlow.onStart { emit(NodesResult(emptyList(), NodesLoadingState.Loading)) },
            hiddenEnabledFlow,
        ) { result, isHiddenNodesEnabled ->
            MappedItems(
                items = mapNodes(result.nodes, isHiddenNodesEnabled),
                loadingState = result.loadingState,
            )
        }
    }

    private val folderInfoFlow: Flow<FolderInfo> by lazy {
        combine(folderNameFlow, isRootNodeFlow) { folderName, isRoot ->
            FolderInfo(
                folderName,
                isRoot
            )
        }
    }

    private val globalFlow: Flow<Global> = combine(
        hiddenEnabledFlow,
        showHiddenFlow,
        storageOverQuotaFlow,
    ) { isHiddenNodesEnabled, showHiddenNodes, isStorageOverQuota ->
        Global(isHiddenNodesEnabled, showHiddenNodes, isStorageOverQuota)
    }

    val uiState: StateFlow<NodeExplorerUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            mappedItemsFlow,
            searchFlow,
            folderInfoFlow,
            globalFlow,
            navigateBackFlow,
        ) { items, search, folderInfo, global, navigateBack ->
            if (items.loadingState == NodesLoadingState.Loading) {
                NodeExplorerUiState.Loading
            } else {
                NodeExplorerUiState.Data(
                    currentFolderId = args.nodeId,
                    nodeSourceType = args.nodeSourceType,
                    items = items.items,
                    nodesLoadingState = items.loadingState,
                    searchItems = search.items,
                    searchLoadingState = search.loadingState,
                    searchedQuery = search.query,
                    showHiddenNodes = global.showHiddenNodes,
                    isHiddenNodesEnabled = global.isHiddenNodesEnabled,
                    isStorageOverQuota = global.isStorageOverQuota,
                    navigateBack = navigateBack,
                    folderName = folderInfo.folderName,
                    isRoot = folderInfo.isRoot,
                    sortOptions = sortOptions,
                )
            }
        }.asUiStateFlow(viewModelScope, NodeExplorerUiState.Loading)
    }

    private suspend fun mapNodes(
        nodes: List<TypedNode>,
        isHiddenNodesEnabled: Boolean,
    ): List<NodeViewItem<TypedNode>> = nodeViewItemMapper(
        nodeList = nodes,
        nodeSourceType = args.nodeSourceType,
        highlightedNodeId = null,
        isHiddenNodesEnabled = isHiddenNodesEnabled,
        highlightedNames = null,
        isContactVerificationOn = contactVerificationEnabled(),
    )

    private suspend fun contactVerificationEnabled() =
        runCatching { getContactVerificationWarningUseCase() }.getOrDefault(false)

    private fun searchResults(query: String?): Flow<SearchResult> = when {
        query.isNullOrBlank() -> flowOf(
            SearchResult(
                emptyList(),
                NodesLoadingState.FullyLoaded,
                query
            )
        )

        else -> flow {
            emit(SearchResult(emptyList(), NodesLoadingState.Loading, query))
            val nodes = runCatching {
                searchUseCase(
                    parentHandle = args.nodeId,
                    nodeSourceType = args.nodeSourceType,
                    searchParameters = SearchParameters(
                        query = query,
                        searchTarget = nodeSourceTypeToSearchTargetMapper(args.nodeSourceType),
                        searchCategory = if (args.nodeSourceType == NodeSourceType.FAVOURITES) {
                            SearchCategory.FAVOURITES
                        } else {
                            SearchCategory.ALL
                        },
                        description = query,
                    ),
                )
            }.onFailure { Timber.e(it) }.getOrDefault(emptyList())
            emit(SearchResult(nodes, NodesLoadingState.FullyLoaded, query))
        }
    }

    /**
     * Sets the query whose matches [NodeExplorerUiState.Data.searchItems] exposes. Pass `null`/blank
     * when the search is closed. Re-issuing the same query is ignored ([distinctUntilChanged]) so a
     * configuration change keeps the previous results.
     */
    fun onSearchQuery(query: String?) {
        viewModelScope.launch { searchQueryChannel.send(query) }
    }

    /** Pull-to-refresh: refetches this source's nodes through [refreshSignal]. */
    fun refreshNodes() {
        manualRefreshChannel.trySend(Unit)
    }

    fun onNavigateBackEventConsumed() {
        navigateBackChannel.trySend(consumed)
    }

    /**
     * @property requiredShareAccess The access that the folder with [nodeId] must keep while it
     * is open. The default only requires the folder to exist.
     */
    data class Args(
        val nodeId: NodeId,
        val nodeSourceType: NodeSourceType,
        val requiredShareAccess: AccessPermission = AccessPermission.READ,
    )
}
