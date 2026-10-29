package mega.privacy.android.domain.usecase.home

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.home.PinnedHomeItemsSortField
import mega.privacy.android.domain.entity.node.SortDirection
import javax.inject.Inject

/**
 * Monitor the items pinned to the Home screen in the order the user chose on the View all
 * page, so the Home widget and the View all page always agree.
 */
class MonitorSortedPinnedHomeItemsUseCase @Inject constructor(
    private val monitorPinnedHomeItemsUseCase: MonitorPinnedHomeItemsUseCase,
    private val monitorPinnedItemsSortPreferenceUseCase: MonitorPinnedItemsSortPreferenceUseCase,
) {
    operator fun invoke(): Flow<List<PinnedHomeItem>> = combine(
        monitorPinnedHomeItemsUseCase(),
        monitorPinnedItemsSortPreferenceUseCase(),
    ) { items, (sortField, sortDirection) ->
        val ascending = when (sortField) {
            PinnedHomeItemsSortField.Custom -> items.sortedBy { it.position }
            PinnedHomeItemsSortField.Name -> items.sortedBy { it.node?.name?.lowercase() }
            PinnedHomeItemsSortField.DateAdded -> items.sortedBy { it.pinnedAt }
        }
        if (sortDirection == SortDirection.Descending) ascending.asReversed() else ascending
    }
}
