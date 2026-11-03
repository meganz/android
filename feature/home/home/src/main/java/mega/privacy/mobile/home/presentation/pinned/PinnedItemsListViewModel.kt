package mega.privacy.mobile.home.presentation.pinned

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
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
import mega.privacy.android.domain.usecase.GetParentNodeUseCase
import mega.privacy.android.domain.usecase.GetRootNodeUseCase
import mega.privacy.android.domain.usecase.home.AddPinnedHomeItemsUseCase
import mega.privacy.android.domain.usecase.home.MonitorPinnedHomeItemsUseCase
import mega.privacy.android.domain.usecase.home.RemovePinnedHomeItemUseCase
import mega.privacy.android.domain.usecase.home.ReorderPinnedHomeItemsUseCase
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.shared.nodes.extension.getIcon
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import mega.privacy.mobile.analytics.event.PinnedItemUnpinnedEvent
import mega.privacy.mobile.analytics.event.PinnedItemsPinnedEvent
import mega.privacy.mobile.analytics.event.PinnedItemsReorderedEvent
import mega.privacy.mobile.home.presentation.pinned.mapper.PinnedItemLocationMapper
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
internal class PinnedItemsListViewModel @Inject constructor(
    private val monitorPinnedHomeItemsUseCase: MonitorPinnedHomeItemsUseCase,
    private val addPinnedHomeItemsUseCase: AddPinnedHomeItemsUseCase,
    private val removePinnedHomeItemUseCase: RemovePinnedHomeItemUseCase,
    private val reorderPinnedHomeItemsUseCase: ReorderPinnedHomeItemsUseCase,
    private val getParentNodeUseCase: GetParentNodeUseCase,
    private val getRootNodeUseCase: GetRootNodeUseCase,
    private val pinnedItemLocationMapper: PinnedItemLocationMapper,
    private val fileTypeIconMapper: FileTypeIconMapper,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : ViewModel() {

    private val isEditMode = MutableStateFlow(false)
    private val itemsPinnedEventChannel = Channel<StateEventWithContent<Int>>(Channel.BUFFERED)
    private val itemUnpinnedEventChannel =
        Channel<StateEventWithContent<UnpinnedItem>>(Channel.BUFFERED)
    private val reorderFailedEventChannel = Channel<StateEvent>(Channel.BUFFERED)

    val uiState: StateFlow<PinnedItemsListUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            monitorPinnedHomeItemsUseCase()
                .map { items ->
                    PinnedItemsListUiState(
                        items = items.toListItems(),
                        pinnedNodeIds = items.map { it.nodeId },
                        isLoading = false,
                    )
                }
                .catch { e ->
                    Timber.e(e, "Failed to load pinned items")
                    emit(PinnedItemsListUiState(isLoading = false))
                },
            isEditMode,
            itemsPinnedEventChannel.receiveAsFlow().onStart { emit(consumed()) },
            itemUnpinnedEventChannel.receiveAsFlow().onStart { emit(consumed()) },
            reorderFailedEventChannel.receiveAsFlow().onStart { emit(consumed) },
        ) { state, isEditMode, itemsPinnedEvent, itemUnpinnedEvent, reorderFailedEvent ->
            state.copy(
                // Edit mode has nothing to show once the last item is unpinned.
                isEditMode = isEditMode && state.items.isNotEmpty(),
                itemsPinnedEvent = itemsPinnedEvent,
                itemUnpinnedEvent = itemUnpinnedEvent,
                reorderFailedEvent = reorderFailedEvent,
            )
        }.asUiStateFlow(viewModelScope, PinnedItemsListUiState())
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

    fun enterEditMode() {
        isEditMode.value = true
    }

    fun exitEditMode() {
        isEditMode.value = false
    }

    /**
     * Store [visibleOrder] as the new order. Pinned nodes the list cannot show stay pinned after
     * the visible ones, because the SDK unpins every node missing from the order.
     */
    fun reorder(visibleOrder: List<NodeId>) {
        val newOrder = visibleOrder + (uiState.value.pinnedNodeIds - visibleOrder.toSet())
        viewModelScope.launch {
            runCatching { reorderPinnedHomeItemsUseCase(newOrder) }
                .onSuccess { Analytics.tracker.trackEvent(PinnedItemsReorderedEvent) }
                .onFailure {
                    Timber.e(it, "Failed to reorder pinned items")
                    reorderFailedEventChannel.send(triggered)
                }
        }
    }

    fun onReorderFailedEventConsumed() {
        reorderFailedEventChannel.trySend(consumed)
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
     * Runs on the application scope because the Undo snackbar outlives this screen.
     */
    fun undoUnpin(unpinned: UnpinnedItem) {
        applicationScope.launch {
            runCatching {
                addPinnedHomeItemsUseCase(listOf(unpinned.nodeId))
                reorderPinnedHomeItemsUseCase(unpinned.previousOrder)
            }.onFailure { Timber.e(it, "Failed to undo the unpin") }
        }
    }

    private suspend fun List<PinnedHomeItem>.toListItems(): List<PinnedItemsListItem> {
        val rootNodeId = runCatching { getRootNodeUseCase()?.id }
            .onFailure { Timber.e(it, "Failed to read the root node") }
            .getOrNull()
        return map { item ->
            // An unreachable node shows nothing of itself, so its snapshot is dropped.
            val node = item.node?.takeIf { item.isAccessible }
            PinnedItemsListItem(
                nodeId = item.nodeId,
                node = node,
                iconRes = node?.getIcon(fileTypeIconMapper)
                    ?: IconPackR.drawable.ic_generic_medium_solid,
                location = node?.let {
                    pinnedItemLocationMapper(
                        node = it,
                        parent = getParentNode(item.nodeId),
                        rootNodeId = rootNodeId,
                    )
                },
            )
        }
    }

    private suspend fun getParentNode(nodeId: NodeId) = runCatching { getParentNodeUseCase(nodeId) }
        .onFailure { Timber.e(it, "Failed to read the parent of pinned node $nodeId") }
        .getOrNull()
}
