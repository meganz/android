package mega.privacy.android.domain.usecase.sortorder

import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.SortOrderPreference
import mega.privacy.android.domain.node.NodeSourcePolicyRegistry
import mega.privacy.android.domain.usecase.GetCloudSortOrder
import mega.privacy.android.domain.usecase.GetLinksSortOrderUseCase
import mega.privacy.android.domain.usecase.GetOfflineSortOrder
import mega.privacy.android.domain.usecase.GetOthersSortOrder
import mega.privacy.android.domain.usecase.node.sort.GetOutgoingSharesSortOrderUseCase
import javax.inject.Inject

/**
 * Use case to get the sort order based on the node source type.
 */
class GetSortOrderByNodeSourceTypeUseCase @Inject constructor(
    private val nodeSourcePolicyRegistry: NodeSourcePolicyRegistry,
    private val getCloudSortOrder: GetCloudSortOrder,
    private val getLinksSortOrderUseCase: GetLinksSortOrderUseCase,
    private val getOthersSortOrder: GetOthersSortOrder,
    private val getOfflineSortOrder: GetOfflineSortOrder,
    private val getOutgoingSharesSortOrderUseCase: GetOutgoingSharesSortOrderUseCase,
) {

    /**
     * Gets the sort order based on the node source.
     *
     * @param nodeSource The source of the node.
     * @return The sort order for the specified node source.
     */
    @Suppress("UNUSED_PARAMETER")
    suspend operator fun invoke(
        nodeSource: NodeSourceType,
        isSingleActivityEnabled: Boolean = true,
    ): SortOrder =
        when (val preference = nodeSourcePolicyRegistry[nodeSource].sortOrderPreference) {
            SortOrderPreference.Cloud -> getCloudSortOrder()
            SortOrderPreference.Links -> getLinksSortOrderUseCase()
            SortOrderPreference.Others -> getOthersSortOrder()
            SortOrderPreference.OutgoingShares -> getOutgoingSharesSortOrderUseCase()
            SortOrderPreference.Offline -> getOfflineSortOrder()
            is SortOrderPreference.Fixed -> preference.sortOrder
        }
}
