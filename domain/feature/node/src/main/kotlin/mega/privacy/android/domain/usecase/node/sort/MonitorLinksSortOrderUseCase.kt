package mega.privacy.android.domain.usecase.node.sort

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.repository.SortOrderRepository
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import javax.inject.Inject

/**
 * Monitor the links sort order.
 *
 * When [ApiFeatures.SharedItemsSortOrder] is enabled, the Links tab uses the Shared Items order,
 * which is stored as the others sort order.
 */
class MonitorLinksSortOrderUseCase @Inject constructor(
    private val sortOrderRepository: SortOrderRepository,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
) {
    operator fun invoke(): Flow<SortOrder?> = flow {
        emitAll(
            if (getFeatureFlagValueUseCase(ApiFeatures.SharedItemsSortOrder)) {
                sortOrderRepository.monitorOthersSortOrder()
            } else {
                sortOrderRepository.monitorLinksSortOrder()
            }
        )
    }
}
