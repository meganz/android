package mega.privacy.android.shared.nodes.model

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.node.NodeSourcePolicyRegistry
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.sortorder.GetSortOrderByNodeSourceTypeUseCase
import mega.privacy.android.domain.usecase.sortorder.MonitorSortOrderByNodeSourceTypeUseCase
import mega.privacy.android.domain.usecase.sortorder.SetSortOrderByNodeSourceTypeUseCase
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.mapper.SharedItemsTabSortOrderMapper
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import timber.log.Timber

/**
 * ViewModel for the node explorer header: view type (list/grid) and sort configuration.
 * Use [Factory] to create with [NodeSourceType]. The header shows and saves the stored sort order
 * that the node source policy of the [NodeSourceType] names.
 *
 * When [ApiFeatures.SharedItemsSortOrder] is enabled, a shared source (incoming shares, outgoing
 * shares or links) shows the one Shared Items order. If the source does not offer that order in
 * its sort options, the header shows name ascending and does not save it, so that the list and the
 * header agree.
 */
@HiltViewModel(assistedFactory = NodeHeaderItemViewModel.Factory::class)
class NodeHeaderItemViewModel @AssistedInject constructor(
    private val monitorViewTypeUseCase: MonitorViewType,
    private val setViewTypeUseCase: SetViewType,
    private val monitorSortOrderByNodeSourceTypeUseCase: MonitorSortOrderByNodeSourceTypeUseCase,
    private val getSortOrderByNodeSourceTypeUseCase: GetSortOrderByNodeSourceTypeUseCase,
    private val setSortOrderByNodeSourceTypeUseCase: SetSortOrderByNodeSourceTypeUseCase,
    private val nodeSortConfigurationUiMapper: NodeSortConfigurationUiMapper,
    private val nodeSourcePolicyRegistry: NodeSourcePolicyRegistry,
    private val nodeSourceUiPolicyRegistry: NodeSourceUiPolicyRegistry,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val sharedItemsTabSortOrderMapper: SharedItemsTabSortOrderMapper,
    @Assisted private val nodeSourceType: NodeSourceType,
) : ViewModel() {

    /**
     * The sort order that is read back after a save. The offline setter and a fixed order do not
     * make the monitored order emit, so the header gets the order that applies from this flow.
     */
    private val savedSortOrderFlow = MutableSharedFlow<SortOrder>(extraBufferCapacity = 1)

    val uiState: StateFlow<NodeHeaderItemUiState> by lazy {
        val viewTypeFlow = monitorViewTypeUseCase()
            .catch { Timber.e(it) }
        val monitoredSortConfigFlow = monitorSortOrderByNodeSourceTypeUseCase(nodeSourceType)
            .map { nodeSortConfigurationUiMapper(sortOrderToShow(it)) }
            .catch {
                Timber.e(it, "Failed to monitor sort order")
                emit(NodeSortConfiguration.default)
            }
        val sortConfigFlow = merge(
            monitoredSortConfigFlow,
            savedSortOrderFlow.map { nodeSortConfigurationUiMapper(it) },
        )
        combine(
            viewTypeFlow,
            sortConfigFlow,
        ) { viewType, nodeSortConfiguration ->
            NodeHeaderItemUiState.Data(
                viewType = viewType,
                nodeSortConfiguration = nodeSortConfiguration,
            )
        }.asUiStateFlow(
            scope = viewModelScope,
            initialValue = NodeHeaderItemUiState.Loading,
        )
    }

    fun updateViewType() {
        viewModelScope.launch {
            runCatching {
                val viewType = (uiState.value as NodeHeaderItemUiState.Data).viewType
                val toggled = when (viewType) {
                    ViewType.LIST -> ViewType.GRID
                    ViewType.GRID -> ViewType.LIST
                }
                setViewTypeUseCase(toggled)
                toggled
            }.onFailure { Timber.e(it, "Failed to change view type") }
        }
    }

    fun updateNodeSortConfiguration(nodeSortConfiguration: NodeSortConfiguration) {
        viewModelScope.launch {
            runCatching {
                setSortOrderByNodeSourceTypeUseCase(
                    nodeSource = nodeSourceType,
                    order = nodeSortConfigurationUiMapper(nodeSortConfiguration),
                )
                savedSortOrderFlow.emit(
                    sortOrderToShow(getSortOrderByNodeSourceTypeUseCase(nodeSourceType))
                )
            }.onFailure { Timber.e(it, "Failed to set sort order") }
        }
    }

    private suspend fun sortOrderToShow(savedSortOrder: SortOrder): SortOrder =
        if (nodeSourcePolicyRegistry[nodeSourceType].isShared && isSharedItemsSortOrderEnabled()) {
            sharedItemsTabSortOrderMapper(
                savedSortOrder = savedSortOrder,
                sortOptions = nodeSourceUiPolicyRegistry[nodeSourceType].sortOptions,
            )
        } else {
            savedSortOrder
        }

    private suspend fun isSharedItemsSortOrderEnabled() = runCatching {
        getFeatureFlagValueUseCase(ApiFeatures.SharedItemsSortOrder)
    }.getOrDefault(false)

    @AssistedFactory
    interface Factory {
        fun create(nodeSourceType: NodeSourceType): NodeHeaderItemViewModel
    }
}
