package mega.privacy.android.domain.usecase.sortorder

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.SortOrderPreference
import mega.privacy.android.domain.node.NodeSourcePolicyRegistry
import mega.privacy.android.domain.usecase.GetOfflineSortOrder
import mega.privacy.android.domain.usecase.node.sort.GetOutgoingSharesSortOrderUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorLinksSortOrderUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorOthersSortOrderUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSortCloudOrderUseCase
import javax.inject.Inject

/**
 * Monitors the stored sort order that the [SortOrderPreference] of a node source names. It emits
 * the same values that [GetSortOrderByNodeSourceTypeUseCase] returns.
 */
class MonitorSortOrderByNodeSourceTypeUseCase @Inject constructor(
    private val nodeSourcePolicyRegistry: NodeSourcePolicyRegistry,
    private val monitorSortCloudOrderUseCase: MonitorSortCloudOrderUseCase,
    private val monitorOthersSortOrderUseCase: MonitorOthersSortOrderUseCase,
    private val monitorLinksSortOrderUseCase: MonitorLinksSortOrderUseCase,
    private val getOutgoingSharesSortOrderUseCase: GetOutgoingSharesSortOrderUseCase,
    private val getOfflineSortOrder: GetOfflineSortOrder,
) {

    /**
     * Monitors the sort order of [nodeSource].
     *
     * The outgoing shares order is read again when the Cloud Drive order or the others order
     * changes, because [GetOutgoingSharesSortOrderUseCase] selects one of them. The offline order
     * is read again when the Cloud Drive order changes, because it is derived from it.
     *
     * @param nodeSource The source of the nodes
     */
    operator fun invoke(nodeSource: NodeSourceType): Flow<SortOrder> =
        when (val preference = nodeSourcePolicyRegistry[nodeSource].sortOrderPreference) {
            SortOrderPreference.Cloud -> monitorSortCloudOrderUseCase().filterNotNull()
            SortOrderPreference.Others -> monitorOthersSortOrderUseCase().filterNotNull()
            SortOrderPreference.Links -> monitorLinksSortOrderUseCase().filterNotNull()
            SortOrderPreference.OutgoingShares ->
                merge(monitorSortCloudOrderUseCase(), monitorOthersSortOrderUseCase())
                    .map { getOutgoingSharesSortOrderUseCase() }
                    .distinctUntilChanged()

            SortOrderPreference.Offline -> monitorSortCloudOrderUseCase()
                .map { getOfflineSortOrder() }
                .distinctUntilChanged()

            is SortOrderPreference.Fixed -> flowOf(preference.sortOrder)
        }
}
