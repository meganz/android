package mega.privacy.android.feature.clouddrive.presentation.shares.outgoingshares

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.mapper.SharedItemsTabSortOrderMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.preference.FolderPreferenceKeys
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.contact.GetContactVerificationWarningUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderViewTypeUseCase
import mega.privacy.android.domain.usecase.folderpreference.SetFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.folderpreference.SetFolderViewTypeUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesByIdUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSharedItemsSortOrderUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSortCloudOrderUseCase
import mega.privacy.android.domain.usecase.node.sort.SetSharedItemsSortOrderUseCase
import mega.privacy.android.domain.usecase.shares.GetOutgoingSharesChildrenNodeUseCase
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.feature.clouddrive.presentation.shares.outgoingshares.model.OutgoingSharesAction
import mega.privacy.android.feature.clouddrive.presentation.shares.outgoingshares.model.OutgoingSharesUiState
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class OutgoingSharesViewModel @Inject constructor(
    private val getOutgoingSharesChildrenNodeUseCase: GetOutgoingSharesChildrenNodeUseCase,
    private val setViewTypeUseCase: SetViewType,
    private val monitorViewTypeUseCase: MonitorViewType,
    private val monitorFolderViewTypeUseCase: MonitorFolderViewTypeUseCase,
    private val setFolderViewTypeUseCase: SetFolderViewTypeUseCase,
    private val monitorFolderSortOrderUseCase: MonitorFolderSortOrderUseCase,
    private val setFolderSortOrderUseCase: SetFolderSortOrderUseCase,
    private val monitorNodeUpdatesByIdUseCase: MonitorNodeUpdatesByIdUseCase,
    private val nodeViewItemMapper: NodeViewItemMapper,
    private val monitorSortCloudOrderUseCase: MonitorSortCloudOrderUseCase,
    private val setCloudSortOrderUseCase: SetCloudSortOrder,
    private val nodeSortConfigurationUiMapper: NodeSortConfigurationUiMapper,
    private val getContactVerificationWarningUseCase: GetContactVerificationWarningUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val sharedItemsTabSortOrderMapper: SharedItemsTabSortOrderMapper,
    private val monitorSharedItemsSortOrderUseCase: MonitorSharedItemsSortOrderUseCase,
    private val setSharedItemsSortOrderUseCase: SetSharedItemsSortOrderUseCase,
    nodeSourceUiPolicyRegistry: NodeSourceUiPolicyRegistry,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OutgoingSharesUiState(
            sortOptions = nodeSourceUiPolicyRegistry[NodeSourceType.OUTGOING_SHARES].sortOptions,
        )
    )
    val uiState = _uiState.asStateFlow()

    init {
        monitorViewType()
        monitorSortOrder()
        monitorNodeUpdates()
    }

    /**
     * Process OutgoingSharesAction and call relevant methods
     */
    fun processAction(action: OutgoingSharesAction) {
        when (action) {
            is OutgoingSharesAction.ChangeViewTypeClicked -> onChangeViewTypeClicked()
            is OutgoingSharesAction.NavigateBackEventConsumed -> onNavigateBackEventConsumed()
        }
    }

    private suspend fun loadNodes(sortOrder: SortOrder) {
        val folderId = uiState.value.currentFolderId
        runCatching {
            val isContactVerificationOn = runCatching {
                getContactVerificationWarningUseCase()
            }.getOrDefault(false)
            val nodes = getOutgoingSharesChildrenNodeUseCase(
                parentHandle = folderId.longValue,
                sortOrder = sortOrder,
            )
            val nodeItems = nodeViewItemMapper(
                nodeList = nodes,
                nodeSourceType = NodeSourceType.OUTGOING_SHARES,
                isContactVerificationOn = isContactVerificationOn,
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
            Timber.e(it)
        }
    }

    private fun monitorNodeUpdates() {
        viewModelScope.launch {
            monitorNodeUpdatesByIdUseCase(
                nodeId = NodeId(-1L),
                nodeSourceType = NodeSourceType.OUTGOING_SHARES
            ).collectLatest { change ->
                if (change == NodeChanges.Remove) {
                    // If current folder is moved to rubbish bin, navigate back
                    _uiState.update {
                        it.copy(navigateBack = triggered)
                    }
                } else {
                    loadNodes(uiState.value.selectedSortOrder)
                }
            }
        }
    }

    /**
     * Consume navigate back event
     */
    private fun onNavigateBackEventConsumed() {
        _uiState.update { state ->
            state.copy(navigateBack = consumed)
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
                    folderKey = FolderPreferenceKeys.OUTGOING_SHARES,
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
                folderKey = FolderPreferenceKeys.OUTGOING_SHARES,
                orElse = monitorViewTypeUseCase(),
            )
                .catch { Timber.e(it) }
                .collect { viewType ->
                    _uiState.update { it.copy(currentViewType = viewType) }
                }
        }
    }

    private fun monitorSortOrder() {
        viewModelScope.launch {
            val sortOrders = if (isSharedItemsSortOrderEnabled()) {
                monitorSharedItemsSortOrderUseCase()
                    .map { sharedItemsTabSortOrderMapper(it, uiState.value.sortOptions) }
            } else {
                monitorFolderSortOrderUseCase(
                    folderKey = FolderPreferenceKeys.OUTGOING_SHARES,
                    orElse = monitorSortCloudOrderUseCase().filterNotNull(),
                )
            }
            sortOrders
                .distinctUntilChanged()
                .catch { Timber.e(it) }
                .collectLatest { sortOrder ->
                    _uiState.update {
                        it.copy(
                            selectedSortConfiguration = nodeSortConfigurationUiMapper(
                                order = sortOrder,
                                nodeSourceType = NodeSourceType.OUTGOING_SHARES
                            ),
                            selectedSortOrder = sortOrder,
                        )
                    }
                    loadNodes(sortOrder)
                }
        }
    }

    /**
     * Set sort order
     */
    fun setSortOrder(sortConfiguration: NodeSortConfiguration) {
        viewModelScope.launch {
            runCatching {
                val order = nodeSortConfigurationUiMapper(sortConfiguration)
                if (isSharedItemsSortOrderEnabled()) {
                    setSharedItemsSortOrderUseCase(order.toShareCreationOrder())
                } else {
                    setFolderSortOrderUseCase(
                        folderKey = FolderPreferenceKeys.OUTGOING_SHARES,
                        sortOrder = order,
                        currentViewType = uiState.value.currentViewType,
                        orElse = { setCloudSortOrderUseCase(it) },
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
 * The Outgoing shares tab offers Share created instead of Created, so a creation order means the
 * share creation order. The Shared Items order stores the share creation order, so that the
 * Incoming shares tab, which offers Created, does not show it as Created.
 */
private fun SortOrder.toShareCreationOrder(): SortOrder = when (this) {
    SortOrder.ORDER_CREATION_ASC -> SortOrder.ORDER_SHARE_CREATION_ASC
    SortOrder.ORDER_CREATION_DESC -> SortOrder.ORDER_SHARE_CREATION_DESC
    else -> this
}
