package mega.privacy.android.feature.clouddrive.presentation.offline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.offline.OfflineFileInformation
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.usecase.GetOfflineNodesByParentIdUseCase
import mega.privacy.android.domain.usecase.SetOfflineSortOrder
import mega.privacy.android.domain.usecase.folderpreference.GetOfflineFolderPreferenceKeyUseCase
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.folderpreference.SetFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.offline.MonitorOfflineNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.offline.MonitorOfflineWarningMessageVisibilityUseCase
import mega.privacy.android.domain.usecase.offline.RemoveOfflineNodesUseCase
import mega.privacy.android.domain.usecase.offline.SetOfflineWarningMessageVisibilityUseCase
import mega.privacy.android.domain.usecase.sortorder.MonitorSortOrderByNodeSourceTypeUseCase
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.feature.clouddrive.presentation.offline.model.OfflineNodeUiItem
import mega.privacy.android.feature.clouddrive.presentation.offline.model.OfflineUiState
import mega.privacy.android.navigation.destination.OfflineNavKey
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import timber.log.Timber
import java.io.File

/**
 * ViewModel for the OfflineScreen
 */
@HiltViewModel(assistedFactory = OfflineViewModel.Factory::class)
class OfflineViewModel @AssistedInject constructor(
    private val getOfflineNodesByParentIdUseCase: GetOfflineNodesByParentIdUseCase,
    private val setOfflineWarningMessageVisibilityUseCase: SetOfflineWarningMessageVisibilityUseCase,
    private val monitorOfflineWarningMessageVisibilityUseCase: MonitorOfflineWarningMessageVisibilityUseCase,
    private val monitorOfflineNodeUpdatesUseCase: MonitorOfflineNodeUpdatesUseCase,
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase,
    private val monitorViewType: MonitorViewType,
    private val setViewType: SetViewType,
    @Assisted private val navKey: OfflineNavKey,
    private val removeOfflineNodesUseCase: RemoveOfflineNodesUseCase,
    private val setOfflineSortOrder: SetOfflineSortOrder,
    private val monitorSortOrderByNodeSourceTypeUseCase: MonitorSortOrderByNodeSourceTypeUseCase,
    private val monitorFolderSortOrderUseCase: MonitorFolderSortOrderUseCase,
    private val setFolderSortOrderUseCase: SetFolderSortOrderUseCase,
    private val getOfflineFolderPreferenceKeyUseCase: GetOfflineFolderPreferenceKeyUseCase,
    private val nodeSortConfigurationUiMapper: NodeSortConfigurationUiMapper,
    nodeSourceUiPolicyRegistry: NodeSourceUiPolicyRegistry,
) : ViewModel() {

    private val sortOptions = nodeSourceUiPolicyRegistry[NodeSourceType.OFFLINE].sortOptions

    private val highlightedFiles = navKey.highlightedFiles?.split(",")?.toSet() ?: emptySet()

    private val pathSegments = navKey.path
        ?.takeUnless { it.isBlank() || it == File.separator }
        ?.split(File.separator)
        ?.filterNot { it.isBlank() }

    private val searchQueryChannel = Channel<String?>(Channel.UNLIMITED)
    private val reloadChannel = Channel<Unit>(Channel.CONFLATED)
    private val selectionChannel = Channel<SelectionChange>(Channel.UNLIMITED)
    private val openFolderInPageEventChannel =
        Channel<StateEventWithContent<OfflineFileInformation>>(Channel.BUFFERED)
    private val openOfflineNodeEventChannel =
        Channel<StateEventWithContent<OfflineFileInformation>>(Channel.BUFFERED)
    private val removeNodesSuccessEventChannel =
        Channel<StateEventWithContent<Int>>(Channel.BUFFERED)

    /**
     * Flow of [OfflineUiState] UI State
     */
    val uiState: StateFlow<OfflineUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            folderContentFlow(),
            monitorConnectivityUseCase()
                .catch { Timber.e(it) }
                .onStart { emit(false) },
            monitorOfflineWarningMessageVisibilityUseCase()
                .catch { Timber.e(it) }
                .onStart { emit(false) },
            monitorViewType()
                .catch { Timber.e(it) }
                .onStart { emit(ViewType.LIST) },
            eventsFlow(),
        ) { content, isOnline, showOfflineWarning, viewType, events ->
            OfflineUiState(
                sortOptions = sortOptions,
                isLoadingCurrentFolder = content.nodes == null,
                isLoadingChildFolders = content.isLoadingChildFolders,
                showOfflineWarning = showOfflineWarning,
                offlineNodes = content.nodes.orEmpty().withSelection(content.selectedNodeHandles),
                selectedNodeHandles = content.selectedNodeHandles,
                nodeId = navKey.nodeId,
                title = navKey.title,
                path = navKey.path,
                highlightedFiles = highlightedFiles,
                currentViewType = viewType,
                isOnline = isOnline,
                searchQuery = content.searchQuery,
                openFolderInPageEvent = events.openFolderInPageEvent,
                openOfflineNodeEvent = events.openOfflineNodeEvent,
                selectedSortOrder = content.sortOrder ?: SortOrder.ORDER_DEFAULT_ASC,
                selectedSortConfiguration = content.sortOrder
                    ?.let { nodeSortConfigurationUiMapper(it) }
                    ?: NodeSortConfiguration.default,
                removeNodesSuccessEvent = events.removeNodesSuccessEvent,
            )
        }.asUiStateFlow(
            viewModelScope,
            OfflineUiState(
                sortOptions = sortOptions,
                isLoadingCurrentFolder = true,
                isLoadingChildFolders = pathSegments != null,
                showOfflineWarning = false,
                offlineNodes = emptyList(),
                selectedNodeHandles = emptyList(),
                nodeId = navKey.nodeId,
                title = navKey.title,
                path = navKey.path,
                highlightedFiles = highlightedFiles,
                currentViewType = ViewType.LIST,
                isOnline = false,
                searchQuery = null,
                openFolderInPageEvent = consumed(),
                openOfflineNodeEvent = consumed(),
                selectedSortOrder = SortOrder.ORDER_DEFAULT_ASC,
                selectedSortConfiguration = NodeSortConfiguration.default,
                removeNodesSuccessEvent = consumed(),
            ),
        )
    }

    private fun folderContentFlow(): Flow<FolderContent> = combine(
        sortOrderFlow,
        searchQueryFlow,
        loadedNodesFlow,
        selectedNodeHandlesFlow,
        isLoadingChildFoldersFlow,
        ::FolderContent,
    )

    private fun eventsFlow(): Flow<Events> = combine(
        openFolderInPageEventChannel.receiveAsFlow().onStart { emit(consumed()) },
        openOfflineNodeEventChannel.receiveAsFlow().onStart { emit(consumed()) },
        removeNodesSuccessEventChannel.receiveAsFlow().onStart { emit(consumed()) },
        ::Events,
    )

    /*
     * The folder content, the search query and the selection use SharingStarted.Lazily, so that
     * they are kept when uiState stops while the screen is in the background, and so that the path
     * of the nav key is opened only once.
     */

    private val sortOrderFlow: StateFlow<SortOrder?> by lazy(LazyThreadSafetyMode.NONE) {
        flow {
            emitAll(
                monitorFolderSortOrderUseCase(
                    folderKey = folderKey(),
                    orElse = monitorSortOrderByNodeSourceTypeUseCase(NodeSourceType.OFFLINE),
                )
            )
        }
            .map { shownSortOrder(it) }
            .distinctUntilChanged()
            .catch { Timber.e(it, "Failed to monitor offline sort order") }
            .stateIn(viewModelScope, SharingStarted.Lazily, null)
    }

    private val searchQueryFlow: StateFlow<String?> by lazy(LazyThreadSafetyMode.NONE) {
        searchQueryChannel.receiveAsFlow()
            .stateIn(viewModelScope, SharingStarted.Lazily, null)
    }

    /**
     * The nodes are null until the first load ends
     */
    private val loadedNodesFlow: StateFlow<List<OfflineNodeUiItem>?> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            sortOrderFlow.filterNotNull(),
            searchQueryFlow,
            merge(
                monitorOfflineNodeUpdatesUseCase()
                    .catch { Timber.e(it) }
                    .conflate()
                    .map { },
                reloadChannel.receiveAsFlow(),
            ).onStart { emit(Unit) },
        ) { sortOrder, searchQuery, _ -> sortOrder to searchQuery }
            .mapLatest { (sortOrder, searchQuery) ->
                getOfflineNodes(sortOrder = sortOrder, searchQuery = searchQuery)
                    .map { file ->
                        OfflineNodeUiItem(
                            offlineFileInformation = file,
                            isHighlighted = file.name in highlightedFiles,
                        )
                    }
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, null)
    }

    private val selectedNodeHandlesFlow: StateFlow<List<Long>> by lazy(LazyThreadSafetyMode.NONE) {
        selectionChannel.receiveAsFlow()
            .scan(emptyList<Long>()) { selectedHandles, change ->
                change.selectedHandles(
                    loadedNodesFlow.value.orEmpty().withSelection(selectedHandles)
                )
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    }

    private val isLoadingChildFoldersFlow: StateFlow<Boolean> by lazy(LazyThreadSafetyMode.NONE) {
        flow {
            pathSegments?.let { openPath(it) }
            emit(false)
        }.stateIn(viewModelScope, SharingStarted.Lazily, pathSegments != null)
    }

    private suspend fun openPath(segments: List<String>) {
        segments.forEach { child ->
            getOfflineNodes(
                sortOrder = sortOrderFlow.value ?: SortOrder.ORDER_DEFAULT_ASC,
                searchQuery = searchQueryFlow.value,
            ).find { it.name == child }
                ?.let { openFolderInPageEventChannel.send(triggered(it)) }
        }
    }

    private suspend fun getOfflineNodes(
        sortOrder: SortOrder,
        searchQuery: String?,
    ): List<OfflineFileInformation> = runCatching {
        getOfflineNodesByParentIdUseCase(
            parentId = navKey.nodeId,
            searchQuery = searchQuery,
            sortOrder = sortOrder,
        )
    }.onFailure {
        Timber.e(it)
    }.getOrDefault(emptyList()).distinctBy { it.id }

    fun updateViewType() {
        viewModelScope.launch {
            val viewType = if (uiState.value.currentViewType == ViewType.LIST) {
                ViewType.GRID
            } else {
                ViewType.LIST
            }

            runCatching {
                setViewType(viewType)
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    /**
     * Set search query
     */
    fun setSearchQuery(query: String?) {
        searchQueryChannel.trySend(query)
    }

    /**
     * Dismiss showing the Offline warning message
     */
    fun dismissOfflineWarning() {
        viewModelScope.launch {
            setOfflineWarningMessageVisibilityUseCase(isVisible = false)
        }
    }

    /**
     * Handle on clicked of item
     */
    fun onItemClicked(offlineNodeUIItem: OfflineNodeUiItem) {
        if (selectedNodeHandlesFlow.value.isEmpty()) {
            val file = offlineNodeUIItem.offlineFileInformation
            if (file.isFolder) {
                openFolderInPageEventChannel.trySend(triggered(file))
                reloadChannel.trySend(Unit)
            } else {
                openOfflineNodeEventChannel.trySend(triggered(file))
            }
        } else {
            onLongItemClicked(offlineNodeUIItem)
        }
    }

    /**
     * On Open Offline Node Event Consumed
     */
    fun onOpenOfflineNodeEventConsumed() {
        openOfflineNodeEventChannel.trySend(consumed())
    }

    /**
     * On Long item clicked
     */
    fun onLongItemClicked(offlineNodeUIItem: OfflineNodeUiItem) {
        selectionChannel.trySend(SelectionChange.Toggle(offlineNodeUIItem))
    }

    /**
     * Clear Selected nodes
     */
    fun clearSelection() {
        selectionChannel.trySend(SelectionChange.Clear)
    }

    /**
     * Select All nodes
     */
    fun selectAll() {
        selectionChannel.trySend(SelectionChange.SelectAll)
    }

    /**
     * On Open Folder In Page Event Consumed
     */
    fun onOpenFolderInPageEventConsumed() {
        openFolderInPageEventChannel.trySend(consumed())
    }

    /**
     * Remove offline nodes
     */
    fun removeOfflineNodes(handles: List<Long>) {
        viewModelScope.launch {
            if (handles.isEmpty()) return@launch
            val nodeHandles = handles.map { NodeId(it) }

            runCatching {
                removeOfflineNodesUseCase(nodeHandles)
            }.onFailure {
                Timber.e(it)
            }.onSuccess {
                removeNodesSuccessEventChannel.send(triggered(handles.size))
            }
        }
    }

    /**
     * Save the sort order of the folder that the screen shows
     */
    fun setSortOrder(sortConfiguration: NodeSortConfiguration) {
        viewModelScope.launch {
            runCatching {
                setFolderSortOrderUseCase(
                    folderKey = folderKey(),
                    sortOrder = nodeSortConfigurationUiMapper(sortConfiguration),
                    currentViewType = uiState.value.currentViewType,
                    orElse = { setOfflineSortOrder(it) },
                )
            }.onFailure {
                Timber.e(it, "Failed to set offline sort order")
            }
        }
    }

    /**
     * A saved sort order that the Offline sort menu does not offer shows the nodes by name,
     * ascending, as the global Offline sort order does
     */
    private fun shownSortOrder(savedSortOrder: SortOrder): SortOrder =
        if (nodeSortConfigurationUiMapper(savedSortOrder).sortOption in sortOptions) {
            savedSortOrder
        } else {
            SortOrder.ORDER_DEFAULT_ASC
        }

    /**
     * The key is null when no Offline row exists for the folder, so that the global Offline sort
     * order applies and the sort order of the Offline root does not change
     */
    private suspend fun folderKey(): String? =
        runCatching { getOfflineFolderPreferenceKeyUseCase(navKey.nodeId) }
            .onFailure { Timber.e(it, "Failed to get offline folder preference key") }
            .getOrNull()

    fun consumeRemoveNodesEvent() {
        removeNodesSuccessEventChannel.trySend(consumed())
    }

    private fun List<OfflineNodeUiItem>.withSelection(selectedHandles: List<Long>) =
        map { it.copy(isSelected = it.handleOrInvalid() in selectedHandles) }

    private data class FolderContent(
        val sortOrder: SortOrder?,
        val searchQuery: String?,
        val nodes: List<OfflineNodeUiItem>?,
        val selectedNodeHandles: List<Long>,
        val isLoadingChildFolders: Boolean,
    )

    private data class Events(
        val openFolderInPageEvent: StateEventWithContent<OfflineFileInformation>,
        val openOfflineNodeEvent: StateEventWithContent<OfflineFileInformation>,
        val removeNodesSuccessEvent: StateEventWithContent<Int>,
    )

    private sealed interface SelectionChange {
        fun selectedHandles(nodes: List<OfflineNodeUiItem>): List<Long>

        /**
         * The item toggles only when it is in [nodes], because the nodes can reload between the
         * click and this change
         */
        data class Toggle(val item: OfflineNodeUiItem) : SelectionChange {
            override fun selectedHandles(nodes: List<OfflineNodeUiItem>): List<Long> {
                val index = nodes.indexOfFirst {
                    it.offlineFileInformation.handle == item.offlineFileInformation.handle
                }
                return nodes.toMutableList()
                    .apply { if (index >= 0) set(index, item.copy(isSelected = !item.isSelected)) }
                    .filter { it.isSelected }
                    .map { it.handleOrInvalid() }
            }
        }

        data object SelectAll : SelectionChange {
            override fun selectedHandles(nodes: List<OfflineNodeUiItem>) =
                nodes.map { it.handleOrInvalid() }
        }

        data object Clear : SelectionChange {
            override fun selectedHandles(nodes: List<OfflineNodeUiItem>) = emptyList<Long>()
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(navKey: OfflineNavKey): OfflineViewModel
    }
}

private fun OfflineNodeUiItem.handleOrInvalid(): Long =
    offlineFileInformation.handle.toLongOrNull() ?: -1L
