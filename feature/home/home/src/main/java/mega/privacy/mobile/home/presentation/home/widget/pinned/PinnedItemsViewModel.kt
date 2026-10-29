package mega.privacy.mobile.home.presentation.home.widget.pinned

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.usecase.home.AddPinnedHomeItemsUseCase
import mega.privacy.android.domain.usecase.home.MonitorSortedPinnedHomeItemsUseCase
import mega.privacy.android.shared.nodes.extension.getIcon
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
internal class PinnedItemsViewModel @Inject constructor(
    private val monitorSortedPinnedHomeItemsUseCase: MonitorSortedPinnedHomeItemsUseCase,
    private val addPinnedHomeItemsUseCase: AddPinnedHomeItemsUseCase,
    private val fileTypeIconMapper: FileTypeIconMapper,
) : ViewModel() {

    val uiState: StateFlow<PinnedItemsUiState> by lazy(LazyThreadSafetyMode.NONE) {
        monitorSortedPinnedHomeItemsUseCase()
            .map { items ->
                PinnedItemsUiState(
                    items = items.mapNotNull { it.toUiItem() }.take(MAX_VISIBLE_ITEMS),
                    isLoading = false,
                )
            }
            .catch { e ->
                Timber.e(e, "Failed to load pinned items")
                emit(PinnedItemsUiState(isLoading = false))
            }
            .asUiStateFlow(viewModelScope, PinnedItemsUiState())
    }

    fun onItemsPicked(nodeIds: List<NodeId>) {
        viewModelScope.launch {
            runCatching { addPinnedHomeItemsUseCase(nodeIds) }
                .onFailure { Timber.e(it, "Failed to pin items") }
        }
    }

    // Without a node the SDK reports no name or type, so there is nothing to render.
    private fun PinnedHomeItem.toUiItem() = node?.let {
        PinnedItemUiItem(
            nodeId = nodeId,
            node = it,
            iconRes = it.getIcon(fileTypeIconMapper),
            isAccessible = isAccessible,
        )
    }

    companion object {
        /**
         * The widget shows this many items, the first ones in the View all page's order.
         */
        const val MAX_VISIBLE_ITEMS = 4
    }
}
