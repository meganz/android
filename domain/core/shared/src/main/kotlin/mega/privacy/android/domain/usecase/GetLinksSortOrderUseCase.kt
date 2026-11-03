package mega.privacy.android.domain.usecase

import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.repository.SortOrderRepository
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import javax.inject.Inject

/**
 * GetLinksSortOrderUseCase
 *
 * @property sortOrderRepository
 * @property getFeatureFlagValueUseCase
 */
class GetLinksSortOrderUseCase @Inject constructor(
    private val sortOrderRepository: SortOrderRepository,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
) {

    /**
     * Returns the persisted Links sort order, or [SortOrder.ORDER_DEFAULT_ASC] when none is stored.
     *
     * When [ApiFeatures.SharedItemsSortOrder] is enabled, the Links tab uses the Shared Items
     * order, which is stored as the others sort order.
     */
    @Suppress("UNUSED_PARAMETER")
    suspend operator fun invoke(isSingleActivityEnabled: Boolean = true): SortOrder =
        if (getFeatureFlagValueUseCase(ApiFeatures.SharedItemsSortOrder)) {
            sortOrderRepository.getOthersSortOrder()
        } else {
            sortOrderRepository.getLinksSortOrder()
        } ?: SortOrder.ORDER_DEFAULT_ASC
}
