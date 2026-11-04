package mega.privacy.android.domain.usecase.node.sort

import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.repository.SortOrderRepository
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import javax.inject.Inject

/**
 * Get the sort order of the outgoing shares.
 *
 * When [ApiFeatures.SharedItemsSortOrder] is enabled, the Outgoing shares tab uses the Shared Items
 * order, which is stored as the others sort order. Otherwise it uses the Cloud Drive order.
 */
class GetOutgoingSharesSortOrderUseCase @Inject constructor(
    private val sortOrderRepository: SortOrderRepository,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
) {

    /**
     * Returns the outgoing shares sort order, or [SortOrder.ORDER_DEFAULT_ASC] when none is stored.
     */
    suspend operator fun invoke(): SortOrder =
        if (getFeatureFlagValueUseCase(ApiFeatures.SharedItemsSortOrder)) {
            sortOrderRepository.getOthersSortOrder()
        } else {
            sortOrderRepository.getCloudSortOrder()
        } ?: SortOrder.ORDER_DEFAULT_ASC
}
