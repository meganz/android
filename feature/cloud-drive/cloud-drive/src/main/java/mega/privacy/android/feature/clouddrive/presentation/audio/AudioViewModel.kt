package mega.privacy.android.feature.clouddrive.presentation.audio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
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
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class AudioViewModel @Inject constructor(
    private val searchUseCase: SearchUseCase,
    private val setViewTypeUseCase: SetViewType,
    private val monitorViewTypeUseCase: MonitorViewType,
    private val nodeViewItemMapper: NodeViewItemMapper,
    private val setCloudSortOrderUseCase: SetCloudSortOrder,
    private val nodeSortConfigurationUiMapper: NodeSortConfigurationUiMapper,
    private val monitorSortCloudOrderUseCase: MonitorSortCloudOrderUseCase,
    private val monitorHiddenNodesEnabledUseCase: MonitorHiddenNodesEnabledUseCase,
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase,
    private val monitorNodeUpdatesUseCase: MonitorNodeUpdatesUseCase,
    private val monitorOfflineNodeUpdatesUseCase: MonitorOfflineNodeUpdatesUseCase,
    private val nodeSourceUiPolicyRegistry: NodeSourceUiPolicyRegistry,
    private val monitorFetchNodesFinishUseCase: MonitorFetchNodesFinishUseCase,
    private val monitorRootNodeLoadedUseCase: MonitorRootNodeLoadedUseCase,
    private val monitorOfflineModeEnabledUseCase: MonitorOfflineModeEnabledUseCase,
    private val isMegaApiLoggedInUseCase: IsMegaApiLoggedInUseCase,
) : ViewModel() {

    private val sortOptions = nodeSourceUiPolicyRegistry[NodeSourceType.AUDIO].sortOptions

    private val openedFileNode = MutableStateFlow<TypedFileNode?>(null)

    private val audioSearchParameters: SearchParameters
        get() = SearchParameters(
            query = "",
            searchTarget = SearchTarget.ROOT_NODES,
            searchCategory = SearchCategory.AUDIO,
        )

    private fun hiddenNodesFlow() = combine(
        monitorHiddenNodesEnabledUseCase().catch { Timber.e(it) },
        monitorShowHiddenItemsUseCase().catch { Timber.e(it) },
        ::Pair
    )

    private fun nodeUpdatesTriggerFlow() = merge(
        monitorNodeUpdatesUseCase().map { }.catch { Timber.e(it) },
        monitorOfflineNodeUpdatesUseCase().map { }.catch { Timber.e(it) },
        monitorFetchNodesFinishUseCase().map { }.catch { Timber.e(it) },
    ).onStart { emit(Unit) }

    /**
     * Emits true while the app is offline and the SDK is not logged in, so the nodes cannot load.
     */
    private fun nodesUnavailableOfflineFlow() = monitorOfflineModeEnabledUseCase()
        .catch { Timber.e(it); emit(false) }
        .map { isOfflineMode ->
            isOfflineMode && !runCatching { isMegaApiLoggedInUseCase() }
                .onFailure { Timber.e(it) }
                .getOrDefault(false)
        }

    private fun audioItemsFlow() = combine(
        monitorSortCloudOrderUseCase()
            .map { it ?: SortOrder.ORDER_DEFAULT_ASC }
            .catch { Timber.e(it); emit(SortOrder.ORDER_DEFAULT_ASC) },
        hiddenNodesFlow(),
        nodeUpdatesTriggerFlow(),
    ) { sortOrder, (hiddenNodesEnabled, showHiddenNodes), _ ->
        val nodes = runCatching {
            searchUseCase(
                parentHandle = NodeId(-1),
                nodeSourceType = NodeSourceType.AUDIO,
                searchParameters = audioSearchParameters,
            )
        }.onFailure { Timber.e(it) }
            .getOrDefault(emptyList())
        val nodeViewItems = nodeViewItemMapper(
            nodeList = nodes,
            nodeSourceType = NodeSourceType.AUDIO,
            highlightedNodeId = null,
            isHiddenNodesEnabled = hiddenNodesEnabled,
            highlightedNames = null,
            isContactVerificationOn = false,
        )

        val filteredNodes = if (hiddenNodesEnabled && showHiddenNodes.not()) {
            nodeViewItems.filter { !it.isSensitive }
        } else {
            nodeViewItems
        }

        filteredNodes to sortOrder
    }

    val uiState by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            monitorViewTypeUseCase().catch { Timber.e(it); emit(ViewType.LIST) },
            audioItemsFlow(),
            openedFileNode,
            monitorRootNodeLoadedUseCase().catch { Timber.e(it); emit(false) },
            nodesUnavailableOfflineFlow(),
        ) { viewType, (items, sortOrder), opened, isRootNodeLoaded, areNodesUnavailableOffline ->
            if (items.isEmpty() && !isRootNodeLoaded && !areNodesUnavailableOffline) {
                return@combine AudioUiState.Loading
            }
            AudioUiState.Data(
                items = items,
                currentViewType = viewType,
                openedFileNode = opened,
                selectedSortOrder = sortOrder,
                selectedSortConfiguration = nodeSortConfigurationUiMapper(sortOrder),
                sortOptions = sortOptions,
            )
        }.asUiStateFlow(
            viewModelScope,
            AudioUiState.Loading,
        )
    }

    /**
     * Process AudioAction and call relevant methods
     */
    fun processAction(action: AudioAction) {
        when (action) {
            is AudioAction.ItemClicked -> onItemClicked(action.node as? TypedFileNode)
            is AudioAction.ChangeViewTypeClicked -> onChangeViewTypeClicked()
            is AudioAction.OpenedFileNodeHandled -> onOpenedFileNodeHandled()
        }
    }

    internal fun setCloudSortOrder(sortConfiguration: NodeSortConfiguration) {
        viewModelScope.launch {
            runCatching {
                val order = nodeSortConfigurationUiMapper(sortConfiguration)
                setCloudSortOrderUseCase(order)
            }.onFailure {
                Timber.e(it, "Failed to set cloud sort order")
            }
        }
    }

    /**
     * Handle item click - open the audio file
     */
    private fun onItemClicked(fileNode: TypedFileNode?) {
        fileNode ?: return
        openedFileNode.value = fileNode
    }

    /**
     * This method will toggle node view type between list and grid.
     */
    private fun onChangeViewTypeClicked() {
        viewModelScope.launch {
            runCatching {
                val currentViewType = when (val state = uiState.value) {
                    is AudioUiState.Data -> state.currentViewType
                    is AudioUiState.Loading -> ViewType.LIST
                }
                val toggledViewType = when (currentViewType) {
                    ViewType.LIST -> ViewType.GRID
                    ViewType.GRID -> ViewType.LIST
                }
                setViewTypeUseCase(toggledViewType)
            }.onFailure {
                Timber.e(it, "Failed to change view type")
            }
        }
    }

    /**
     * Handle the event when a file node is opened
     */
    private fun onOpenedFileNodeHandled() {
        openedFileNode.value = null
    }
}
