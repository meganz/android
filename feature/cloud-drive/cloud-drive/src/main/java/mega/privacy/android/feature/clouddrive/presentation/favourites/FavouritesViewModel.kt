package mega.privacy.android.feature.clouddrive.presentation.favourites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.favourites.GetAllFavoritesUseCase
import mega.privacy.android.domain.usecase.login.MonitorFetchNodesFinishUseCase
import mega.privacy.android.domain.usecase.network.MonitorOfflineModeEnabledUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSortCloudOrderUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.feature.clouddrive.presentation.favourites.model.FavouritesAction
import mega.privacy.android.feature.clouddrive.presentation.favourites.model.FavouritesUiState
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeViewItem
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import timber.log.Timber
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FavouritesViewModel @Inject constructor(
    private val getAllFavoritesUseCase: GetAllFavoritesUseCase,
    private val setViewTypeUseCase: SetViewType,
    private val monitorViewTypeUseCase: MonitorViewType,
    private val nodeViewItemMapper: NodeViewItemMapper,
    private val setCloudSortOrderUseCase: SetCloudSortOrder,
    private val nodeSortConfigurationUiMapper: NodeSortConfigurationUiMapper,
    private val monitorSortCloudOrderUseCase: MonitorSortCloudOrderUseCase,
    private val monitorHiddenNodesEnabledUseCase: MonitorHiddenNodesEnabledUseCase,
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase,
    private val monitorOfflineModeEnabledUseCase: MonitorOfflineModeEnabledUseCase,
    private val monitorFetchNodesFinishUseCase: MonitorFetchNodesFinishUseCase,
    private val nodeSourceUiPolicyRegistry: NodeSourceUiPolicyRegistry,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        FavouritesUiState(
            sortOptions = nodeSourceUiPolicyRegistry[NodeSourceType.FAVOURITES].sortOptions,
        )
    )
    internal val uiState = _uiState.asStateFlow()

    init {
        monitorViewType()
        monitorFavourites()
        monitorCloudSortOrder()
        monitorOfflineMode()
        monitorFetchNodesFinish()
    }

    /**
     * The SDK reports the first fetch of the nodes with an update that carries no node list,
     * which [GetAllFavoritesUseCase] never receives, so the favourites of an offline start must
     * reload on this signal.
     */
    private fun monitorFetchNodesFinish() {
        monitorFetchNodesFinishUseCase()
            .catch { Timber.e(it) }
            .onEach { loadNodes() }
            .launchIn(viewModelScope)
    }

    private fun monitorOfflineMode() {
        monitorOfflineModeEnabledUseCase()
            .catch { Timber.e(it) }
            .onEach { isOfflineMode ->
                _uiState.update { it.copy(isOfflineMode = isOfflineMode) }
            }
            .launchIn(viewModelScope)
    }

    private fun hiddenNodesFlow(): Flow<HiddenNodes> = combine(
        monitorHiddenNodesEnabledUseCase().catch { Timber.e(it) },
        monitorShowHiddenItemsUseCase().catch { Timber.e(it) },
    ) { isHiddenNodesEnabled, showHiddenNodes ->
        HiddenNodes(
            isEnabled = isHiddenNodesEnabled,
            excludeSensitives = isHiddenNodesEnabled && !showHiddenNodes,
        )
    }.distinctUntilChanged()

    /**
     * Process FavouritesAction and call relevant methods
     */
    fun processAction(action: FavouritesAction) {
        when (action) {
            is FavouritesAction.ChangeViewTypeClicked -> onChangeViewTypeClicked()
        }
    }

    private suspend fun loadNodes() {
        runCatching {
            val hiddenNodes = hiddenNodesFlow().first()
            val nodes = getAllFavoritesUseCase(excludeSensitives = hiddenNodes.excludeSensitives).first()
            val items = mapItems(nodes, hiddenNodes.isEnabled)
            _uiState.update { state ->
                state.copy(
                    items = items,
                    isLoading = false,
                )
            }
        }.onFailure {
            Timber.e(it)
        }
    }

    private fun monitorFavourites() {
        viewModelScope.launch {
            hiddenNodesFlow()
                .flatMapLatest { hiddenNodes ->
                    getAllFavoritesUseCase(excludeSensitives = hiddenNodes.excludeSensitives)
                        .catch { Timber.e(it) }
                        .map { nodes -> hiddenNodes.isEnabled to nodes }
                }
                .collectLatest { (isHiddenNodesEnabled, nodes) ->
                    val items = mapItems(nodes, isHiddenNodesEnabled)
                    _uiState.update { state ->
                        state.copy(
                            items = items,
                            isLoading = false
                        )
                    }
                }
        }
    }

    private suspend fun mapItems(
        nodes: List<TypedNode>,
        isHiddenNodesEnabled: Boolean,
    ): List<NodeViewItem<TypedNode>> = nodeViewItemMapper(
        nodeList = nodes,
        nodeSourceType = NodeSourceType.FAVOURITES,
        highlightedNodeId = null,
        isHiddenNodesEnabled = isHiddenNodesEnabled,
        highlightedNames = null,
        isContactVerificationOn = false,
    )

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

    private fun updateSortOrder(sortOrder: SortOrder) {
        val sortOrderPair = nodeSortConfigurationUiMapper(sortOrder)
        _uiState.update {
            it.copy(
                selectedSortConfiguration = sortOrderPair,
                selectedSortOrder = sortOrder
            )
        }
    }

    private fun monitorCloudSortOrder() {
        monitorSortCloudOrderUseCase()
            .catch { Timber.e(it) }
            .filterNotNull()
            .onEach {
                updateSortOrder(it)
                loadNodes()
            }
            .launchIn(viewModelScope)
    }

    /**
     * This method will toggle node view type between list and grid.
     */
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

    private fun monitorViewType() {
        viewModelScope.launch {
            monitorViewTypeUseCase()
                .catch { Timber.e(it) }
                .collect { viewType ->
                    _uiState.update { it.copy(currentViewType = viewType) }
                }
        }
    }

    private data class HiddenNodes(val isEnabled: Boolean, val excludeSensitives: Boolean)
}
