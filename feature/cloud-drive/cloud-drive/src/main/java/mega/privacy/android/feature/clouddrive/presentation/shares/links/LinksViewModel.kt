package mega.privacy.android.feature.clouddrive.presentation.shares.links

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.preference.FolderPreferenceKeys
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderViewTypeUseCase
import mega.privacy.android.domain.usecase.folderpreference.SetFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.folderpreference.SetFolderViewTypeUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesByIdUseCase
import mega.privacy.android.domain.usecase.node.publiclink.GetPublicLinksUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorLinksSortOrderUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSharedItemsSortOrderUseCase
import mega.privacy.android.domain.usecase.node.sort.SetSharedItemsSortOrderUseCase
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.feature.clouddrive.presentation.shares.links.model.LinksAction
import mega.privacy.android.feature.clouddrive.presentation.shares.links.model.LinksUiState
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.mapper.SharedItemsTabSortOrderMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class LinksViewModel @Inject constructor(
    private val getPublicLinksUseCase: GetPublicLinksUseCase,
    private val monitorNodeUpdatesByIdUseCase: MonitorNodeUpdatesByIdUseCase,
    private val setViewTypeUseCase: SetViewType,
    private val monitorViewTypeUseCase: MonitorViewType,
    private val monitorFolderViewTypeUseCase: MonitorFolderViewTypeUseCase,
    private val setFolderViewTypeUseCase: SetFolderViewTypeUseCase,
    private val monitorFolderSortOrderUseCase: MonitorFolderSortOrderUseCase,
    private val setFolderSortOrderUseCase: SetFolderSortOrderUseCase,
    private val nodeViewItemMapper: NodeViewItemMapper,
    private val monitorLinksSortOrderUseCase: MonitorLinksSortOrderUseCase,
    private val setCloudSortOrder: SetCloudSortOrder,
    private val nodeSortConfigurationUiMapper: NodeSortConfigurationUiMapper,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val sharedItemsTabSortOrderMapper: SharedItemsTabSortOrderMapper,
    private val monitorSharedItemsSortOrderUseCase: MonitorSharedItemsSortOrderUseCase,
    private val setSharedItemsSortOrderUseCase: SetSharedItemsSortOrderUseCase,
    nodeSourceUiPolicyRegistry: NodeSourceUiPolicyRegistry,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LinksUiState(
            sortOptions = nodeSourceUiPolicyRegistry[NodeSourceType.LINKS].sortOptions,
        )
    )
    internal val uiState = _uiState.asStateFlow()

    init {
        monitorViewType()
        monitorSortOrder()
        monitorNodeUpdates()
    }

    /**
     * Process links actions and call relevant methods
     */
    fun processAction(action: LinksAction) {
        when (action) {
            is LinksAction.ChangeViewTypeClicked -> onChangeViewTypeClicked()
        }
    }

    private fun monitorSortOrder() {
        viewModelScope.launch {
            val sortOrders = if (isSharedItemsSortOrderEnabled()) {
                monitorSharedItemsSortOrderUseCase()
                    .map { sharedItemsTabSortOrderMapper(it, uiState.value.sortOptions) }
            } else {
                monitorFolderSortOrderUseCase(
                    folderKey = FolderPreferenceKeys.LINKS,
                    orElse = monitorLinksSortOrderUseCase().filterNotNull(),
                ).map { it.toLinkCreationOrder() }
            }
            sortOrders
                .distinctUntilChanged()
                .catch { Timber.e(it) }
                .collectLatest { sortOrder ->
                    _uiState.update {
                        it.copy(
                            selectedSortConfiguration = nodeSortConfigurationUiMapper(sortOrder),
                            selectedSortOrder = sortOrder,
                        )
                    }
                    loadNodes(sortOrder)
                }
        }
    }

    private fun monitorNodeUpdates() {
        viewModelScope.launch {
            monitorNodeUpdatesByIdUseCase(
                nodeId = NodeId(-1L),
                nodeSourceType = NodeSourceType.LINKS,
            )
                .catch { Timber.e(it) }
                .collectLatest { loadNodes(uiState.value.selectedSortOrder) }
        }
    }

    private suspend fun loadNodes(sortOrder: SortOrder) {
        runCatching {
            val nodeItems = nodeViewItemMapper(
                nodeList = getPublicLinksUseCase(sortOrder),
                nodeSourceType = NodeSourceType.LINKS,
                isContactVerificationOn = false,
                highlightedNodeId = null,
                highlightedNames = null,
                isHiddenNodesEnabled = false,
            )
            _uiState.update { state ->
                state.copy(
                    items = nodeItems,
                    isLoading = false,
                )
            }
        }.onFailure {
            if (it is CancellationException) throw it
            Timber.e(it)
        }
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
                setFolderViewTypeUseCase(
                    folderKey = FolderPreferenceKeys.LINKS,
                    viewType = toggledViewType,
                    currentSortOrder = uiState.value.selectedSortOrder,
                    orElse = { setViewTypeUseCase(it) },
                )
            }.onFailure {
                Timber.e(it, "Failed to change view type")
            }
        }
    }

    private fun monitorViewType() {
        viewModelScope.launch {
            monitorFolderViewTypeUseCase(
                folderKey = FolderPreferenceKeys.LINKS,
                orElse = monitorViewTypeUseCase(),
            )
                .catch { Timber.e(it) }
                .collect { viewType ->
                    _uiState.update { it.copy(currentViewType = viewType) }
                }
        }
    }

    /**
     * Set sort order
     */
    fun setSortOrder(sortConfiguration: NodeSortConfiguration) {
        viewModelScope.launch {
            runCatching {
                val order = nodeSortConfigurationUiMapper(sortConfiguration).toLinkCreationOrder()
                if (isSharedItemsSortOrderEnabled()) {
                    setSharedItemsSortOrderUseCase(order)
                } else {
                    setFolderSortOrderUseCase(
                        folderKey = FolderPreferenceKeys.LINKS,
                        sortOrder = order,
                        currentViewType = uiState.value.currentViewType,
                        orElse = { setCloudSortOrder(it.toCreationOrder()) },
                    )
                }
            }.onFailure {
                Timber.e(it, "Failed to set sort order")
            }
        }
    }

    private suspend fun isSharedItemsSortOrderEnabled() = runCatching {
        getFeatureFlagValueUseCase(ApiFeatures.SharedItemsSortOrder)
    }.getOrDefault(false)
}

/**
 * The Links tab offers Link created instead of Created, so a creation order means the link
 * creation order.
 */
private fun SortOrder.toLinkCreationOrder(): SortOrder = when (this) {
    SortOrder.ORDER_CREATION_ASC -> SortOrder.ORDER_LINK_CREATION_ASC
    SortOrder.ORDER_CREATION_DESC -> SortOrder.ORDER_LINK_CREATION_DESC
    else -> this
}

/**
 * The cloud sort order stores the link creation order as the creation order, because the Links
 * order is read from it with the creation order converted to the link creation order.
 */
private fun SortOrder.toCreationOrder(): SortOrder = when (this) {
    SortOrder.ORDER_LINK_CREATION_ASC -> SortOrder.ORDER_CREATION_ASC
    SortOrder.ORDER_LINK_CREATION_DESC -> SortOrder.ORDER_CREATION_DESC
    else -> this
}
