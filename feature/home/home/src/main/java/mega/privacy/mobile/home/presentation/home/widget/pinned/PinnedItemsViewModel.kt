package mega.privacy.mobile.home.presentation.home.widget.pinned

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.usecase.home.AddPinnedHomeItemsUseCase
import mega.privacy.android.domain.usecase.home.MonitorPinnedHomeItemsUseCase
import mega.privacy.android.shared.nodes.extension.getIcon
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
internal class PinnedItemsViewModel @Inject constructor(
    private val monitorPinnedHomeItemsUseCase: MonitorPinnedHomeItemsUseCase,
    private val addPinnedHomeItemsUseCase: AddPinnedHomeItemsUseCase,
    private val fileTypeIconMapper: FileTypeIconMapper,
) : ViewModel() {

    private val itemsPinnedEventChannel = Channel<StateEventWithContent<Int>>(Channel.BUFFERED)

    val uiState: StateFlow<PinnedItemsUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            monitorPinnedHomeItemsUseCase()
                .map { items ->
                    PinnedItemsUiState(
                        items = items.mapNotNull { it.toUiItem() }.take(MAX_VISIBLE_ITEMS),
                        pinnedNodeIds = items.map { it.nodeId },
                        isLoading = false,
                    )
                }
                .catch { e ->
                    Timber.e(e, "Failed to load pinned items")
                    emit(PinnedItemsUiState(isLoading = false))
                },
            itemsPinnedEventChannel.receiveAsFlow().onStart { emit(consumed()) },
        ) { state, itemsPinnedEvent ->
            state.copy(itemsPinnedEvent = itemsPinnedEvent)
        }.asUiStateFlow(viewModelScope, PinnedItemsUiState())
    }

    fun onItemsPicked(nodeIds: List<NodeId>) {
        viewModelScope.launch {
            runCatching { addPinnedHomeItemsUseCase(nodeIds) }
                .onSuccess { itemsPinnedEventChannel.send(triggered(nodeIds.size)) }
                .onFailure { Timber.e(it, "Failed to pin items") }
        }
    }

    fun onItemsPinnedEventConsumed() {
        itemsPinnedEventChannel.trySend(consumed())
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
         * The widget shows this many items, the first ones in the order the user arranged.
         */
        const val MAX_VISIBLE_ITEMS = 4
    }
}
