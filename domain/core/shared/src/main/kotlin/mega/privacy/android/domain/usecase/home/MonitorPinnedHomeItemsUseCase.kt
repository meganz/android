package mega.privacy.android.domain.usecase.home

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.user.UserChanges
import mega.privacy.android.domain.repository.PinnedItemsRepository
import mega.privacy.android.domain.usecase.MonitorUserUpdates
import mega.privacy.android.domain.usecase.login.MonitorFetchNodesFinishUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import javax.inject.Inject

/**
 * Monitor the items pinned to the Home screen, in the order the user chose.
 *
 * The SDK's node snapshots go stale when a pinned node changes without the pinned items
 * themselves changing, so updates to pinned nodes trigger a re-read as well.
 */
class MonitorPinnedHomeItemsUseCase @Inject constructor(
    private val pinnedItemsRepository: PinnedItemsRepository,
    private val monitorUserUpdates: MonitorUserUpdates,
    private val monitorNodeUpdatesUseCase: MonitorNodeUpdatesUseCase,
    private val monitorFetchNodesFinishUseCase: MonitorFetchNodesFinishUseCase,
) {
    operator fun invoke(): Flow<List<PinnedHomeItem>> = flow {
        val pinnedIds = MutableStateFlow(emptySet<NodeId>())
        merge(
            flowOf(Unit),
            monitorUserUpdates().filter { it == UserChanges.PinnedItems }.map { },
            monitorFetchNodesFinishUseCase().filter { it }.map { },
            monitorNodeUpdatesUseCase()
                .filter { update -> update.changes.keys.any { it.id in pinnedIds.value } }
                .map { },
        ).conflate().collect {
            val items = pinnedItemsRepository.getPinnedItems().sortedBy { it.position }
            pinnedIds.value = items.mapTo(HashSet()) { it.nodeId }
            emit(items)
        }
    }.distinctUntilChanged()
}
