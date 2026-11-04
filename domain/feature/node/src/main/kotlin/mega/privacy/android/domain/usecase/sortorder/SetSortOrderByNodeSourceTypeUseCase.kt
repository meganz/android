package mega.privacy.android.domain.usecase.sortorder

import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.SortOrderPreference
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.node.NodeSourcePolicyRegistry
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.SetOfflineSortOrder
import mega.privacy.android.domain.usecase.SetOthersSortOrder
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import javax.inject.Inject

/**
 * Saves a sort order as the stored sort order that the [SortOrderPreference] of a node source
 * names, so that [GetSortOrderByNodeSourceTypeUseCase] reads the saved order back.
 */
class SetSortOrderByNodeSourceTypeUseCase @Inject constructor(
    private val nodeSourcePolicyRegistry: NodeSourcePolicyRegistry,
    private val setCloudSortOrder: SetCloudSortOrder,
    private val setOthersSortOrder: SetOthersSortOrder,
    private val setOfflineSortOrder: SetOfflineSortOrder,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
) {

    /**
     * Saves [order] for [nodeSource]. A source with a [SortOrderPreference.Fixed] order saves
     * nothing, because the user cannot change that order.
     *
     * @param nodeSource The source of the nodes
     * @param order The sort order to save
     */
    suspend operator fun invoke(nodeSource: NodeSourceType, order: SortOrder) {
        when (nodeSourcePolicyRegistry[nodeSource].sortOrderPreference) {
            SortOrderPreference.Cloud -> setCloudSortOrder(order)
            SortOrderPreference.Others -> setOthersSortOrder(order)
            SortOrderPreference.Links,
            SortOrderPreference.OutgoingShares,
                -> setSharedItemsSortOrder(order)

            SortOrderPreference.Offline -> setOfflineSortOrder(order)
            is SortOrderPreference.Fixed -> Unit
        }
    }

    /**
     * The Links and Outgoing shares orders are the Shared Items order (the others sort order) when
     * [ApiFeatures.SharedItemsSortOrder] is enabled. Otherwise both are read from the Cloud Drive
     * order, so they are saved there.
     */
    private suspend fun setSharedItemsSortOrder(order: SortOrder) =
        if (getFeatureFlagValueUseCase(ApiFeatures.SharedItemsSortOrder)) {
            setOthersSortOrder(order)
        } else {
            setCloudSortOrder(order)
        }
}
