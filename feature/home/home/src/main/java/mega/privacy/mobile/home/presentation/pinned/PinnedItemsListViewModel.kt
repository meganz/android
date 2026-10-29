package mega.privacy.mobile.home.presentation.pinned

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.usecase.home.MonitorPinnedItemsSortPreferenceUseCase
import mega.privacy.android.domain.usecase.home.MonitorSortedPinnedHomeItemsUseCase
import mega.privacy.android.domain.usecase.home.SetPinnedItemsSortUseCase
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.shared.nodes.extension.getIcon
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.mobile.home.presentation.home.widget.pinned.PinnedItemUiItem
import mega.privacy.mobile.home.presentation.pinned.mapper.PinnedItemsSortMapper
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
internal class PinnedItemsListViewModel @Inject constructor(
    private val monitorSortedPinnedHomeItemsUseCase: MonitorSortedPinnedHomeItemsUseCase,
    private val monitorPinnedItemsSortPreferenceUseCase: MonitorPinnedItemsSortPreferenceUseCase,
    private val setPinnedItemsSortUseCase: SetPinnedItemsSortUseCase,
    private val monitorViewTypeUseCase: MonitorViewType,
    private val setViewTypeUseCase: SetViewType,
    private val pinnedItemsSortMapper: PinnedItemsSortMapper,
    private val fileTypeIconMapper: FileTypeIconMapper,
) : ViewModel() {

    val uiState: StateFlow<PinnedItemsListUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            monitorSortedPinnedHomeItemsUseCase().catch { e ->
                Timber.e(e, "Failed to load pinned items")
                emit(emptyList())
            },
            monitorPinnedItemsSortPreferenceUseCase()
                .map { (field, direction) -> pinnedItemsSortMapper(field, direction) }
                .catch { e ->
                    Timber.e(e, "Failed to read the pinned items sort preference")
                    emit(PinnedItemsListUiState().sortConfiguration)
                },
            monitorViewTypeUseCase().catch { e ->
                Timber.e(e, "Failed to read the view type")
                emit(ViewType.LIST)
            },
        ) { items, sortConfiguration, viewType ->
            PinnedItemsListUiState(
                items = items.mapNotNull { it.toUiItem() },
                sortConfiguration = sortConfiguration,
                currentViewType = viewType,
                isLoading = false,
            )
        }.asUiStateFlow(viewModelScope, PinnedItemsListUiState())
    }

    fun updateSortConfiguration(configuration: NodeSortConfiguration) {
        viewModelScope.launch {
            runCatching {
                setPinnedItemsSortUseCase(
                    sortField = pinnedItemsSortMapper(configuration.sortOption),
                    sortDirection = configuration.sortDirection,
                )
            }.onFailure { Timber.e(it, "Failed to persist the pinned items sort preference") }
        }
    }

    fun changeViewType() {
        viewModelScope.launch {
            val toViewType = if (uiState.value.currentViewType == ViewType.LIST) {
                ViewType.GRID
            } else {
                ViewType.LIST
            }
            runCatching { setViewTypeUseCase(toViewType) }
                .onFailure { Timber.e(it, "Failed to persist the view type") }
        }
    }

    // Drop an item whose node is null because the name and icon come from the node.
    private fun PinnedHomeItem.toUiItem() = node?.let {
        PinnedItemUiItem(
            nodeId = nodeId,
            node = it,
            iconRes = it.getIcon(fileTypeIconMapper),
            isAccessible = isAccessible,
        )
    }
}
