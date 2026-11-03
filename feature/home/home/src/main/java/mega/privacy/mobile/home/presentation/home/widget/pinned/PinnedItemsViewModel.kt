package mega.privacy.mobile.home.presentation.home.widget.pinned

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.home.AddPinnedHomeItemsUseCase
import mega.privacy.android.domain.usecase.home.MonitorPinnedHomeItemsUseCase
import mega.privacy.android.domain.usecase.home.RemovePinnedHomeItemUseCase
import mega.privacy.android.domain.usecase.home.ReorderPinnedHomeItemsUseCase
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.shared.nodes.extension.getIcon
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import mega.privacy.mobile.analytics.event.PinnedItemUnpinnedEvent
import mega.privacy.mobile.analytics.event.PinnedItemsPinnedEvent
import mega.privacy.mobile.home.presentation.pinned.UnpinnedItem
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
internal class PinnedItemsViewModel @Inject constructor(
    private val monitorPinnedHomeItemsUseCase: MonitorPinnedHomeItemsUseCase,
    private val addPinnedHomeItemsUseCase: AddPinnedHomeItemsUseCase,
    private val removePinnedHomeItemUseCase: RemovePinnedHomeItemUseCase,
    private val reorderPinnedHomeItemsUseCase: ReorderPinnedHomeItemsUseCase,
    private val fileTypeIconMapper: FileTypeIconMapper,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : ViewModel() {

    private val itemsPinnedEventChannel = Channel<StateEventWithContent<Int>>(Channel.BUFFERED)
    private val itemUnpinnedEventChannel =
        Channel<StateEventWithContent<UnpinnedItem>>(Channel.BUFFERED)

    val uiState: StateFlow<PinnedItemsUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            monitorPinnedHomeItemsUseCase()
                .map { items ->
                    PinnedItemsUiState(
                        items = items.map { it.toUiItem() }.take(MAX_VISIBLE_ITEMS),
                        pinnedNodeIds = items.map { it.nodeId },
                        isLoading = false,
                    )
                }
                .catch { e ->
                    Timber.e(e, "Failed to load pinned items")
                    emit(PinnedItemsUiState(isLoading = false))
                },
            itemsPinnedEventChannel.receiveAsFlow().onStart { emit(consumed()) },
            itemUnpinnedEventChannel.receiveAsFlow().onStart { emit(consumed()) },
        ) { state, itemsPinnedEvent, itemUnpinnedEvent ->
            state.copy(itemsPinnedEvent = itemsPinnedEvent, itemUnpinnedEvent = itemUnpinnedEvent)
        }.asUiStateFlow(viewModelScope, PinnedItemsUiState())
    }

    fun onItemsPicked(nodeIds: List<NodeId>) {
        viewModelScope.launch {
            runCatching { addPinnedHomeItemsUseCase(nodeIds) }
                .onSuccess {
                    Analytics.tracker.trackEvent(PinnedItemsPinnedEvent(nodeIds.size))
                    itemsPinnedEventChannel.send(triggered(nodeIds.size))
                }
                .onFailure { Timber.e(it, "Failed to pin items") }
        }
    }

    fun onItemsPinnedEventConsumed() {
        itemsPinnedEventChannel.trySend(consumed())
    }

    fun unpin(nodeId: NodeId) {
        val previousOrder = uiState.value.pinnedNodeIds
        viewModelScope.launch {
            runCatching { removePinnedHomeItemUseCase(nodeId) }
                .onSuccess {
                    Analytics.tracker.trackEvent(PinnedItemUnpinnedEvent)
                    itemUnpinnedEventChannel.send(triggered(UnpinnedItem(nodeId, previousOrder)))
                }
                .onFailure { Timber.e(it, "Failed to unpin item") }
        }
    }

    fun onItemUnpinnedEventConsumed() {
        itemUnpinnedEventChannel.trySend(consumed())
    }

    /**
     * Pin [unpinned] again and restore the order it had, because a new pin goes to the end.
     * Runs on the application scope because the Undo snackbar outlives the widget.
     */
    fun undoUnpin(unpinned: UnpinnedItem) {
        applicationScope.launch {
            runCatching {
                addPinnedHomeItemsUseCase(listOf(unpinned.nodeId))
                reorderPinnedHomeItemsUseCase(unpinned.previousOrder)
            }.onFailure { Timber.e(it, "Failed to undo the unpin") }
        }
    }

    private fun PinnedHomeItem.toUiItem(): PinnedItemUiItem {
        // An unreachable node shows nothing of itself, so its snapshot is dropped.
        val node = node?.takeIf { isAccessible }
        return PinnedItemUiItem(
            nodeId = nodeId,
            node = node,
            iconRes = node?.getIcon(fileTypeIconMapper)
                ?: IconPackR.drawable.ic_generic_medium_solid,
        )
    }

    companion object {
        /**
         * The widget shows this many items, the first ones in the order the user arranged.
         */
        const val MAX_VISIBLE_ITEMS = 4
    }
}
