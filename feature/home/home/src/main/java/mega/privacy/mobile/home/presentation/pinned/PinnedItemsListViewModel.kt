package mega.privacy.mobile.home.presentation.pinned

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.usecase.GetParentNodeUseCase
import mega.privacy.android.domain.usecase.GetRootNodeUseCase
import mega.privacy.android.domain.usecase.home.MonitorPinnedHomeItemsUseCase
import mega.privacy.android.shared.nodes.extension.getIcon
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import mega.privacy.mobile.home.presentation.pinned.mapper.PinnedItemLocationMapper
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
internal class PinnedItemsListViewModel @Inject constructor(
    private val monitorPinnedHomeItemsUseCase: MonitorPinnedHomeItemsUseCase,
    private val getParentNodeUseCase: GetParentNodeUseCase,
    private val getRootNodeUseCase: GetRootNodeUseCase,
    private val pinnedItemLocationMapper: PinnedItemLocationMapper,
    private val fileTypeIconMapper: FileTypeIconMapper,
) : ViewModel() {

    val uiState: StateFlow<PinnedItemsListUiState> by lazy(LazyThreadSafetyMode.NONE) {
        monitorPinnedHomeItemsUseCase()
            .map { items -> PinnedItemsListUiState(items = items.toListItems(), isLoading = false) }
            .catch { e ->
                Timber.e(e, "Failed to load pinned items")
                emit(PinnedItemsListUiState(isLoading = false))
            }
            .asUiStateFlow(viewModelScope, PinnedItemsListUiState())
    }

    private suspend fun List<PinnedHomeItem>.toListItems(): List<PinnedItemsListItem> {
        val rootNodeId = runCatching { getRootNodeUseCase()?.id }
            .onFailure { Timber.e(it, "Failed to read the root node") }
            .getOrNull()
        // Drop an item whose node is null because the name and icon come from the node.
        return mapNotNull { item ->
            item.node?.let { node ->
                PinnedItemsListItem(
                    nodeId = item.nodeId,
                    node = node,
                    iconRes = node.getIcon(fileTypeIconMapper),
                    location = pinnedItemLocationMapper(
                        node = node,
                        parent = getParentNode(item.nodeId),
                        rootNodeId = rootNodeId,
                    ),
                    isAccessible = item.isAccessible,
                )
            }
        }
    }

    private suspend fun getParentNode(nodeId: NodeId) = runCatching { getParentNodeUseCase(nodeId) }
        .onFailure { Timber.e(it, "Failed to read the parent of pinned node $nodeId") }
        .getOrNull()
}
