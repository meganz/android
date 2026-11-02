package mega.privacy.android.domain.usecase.featureflag

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import mega.privacy.android.domain.entity.Feature
import mega.privacy.android.domain.entity.navigation.ConditionallyEnabled
import mega.privacy.android.domain.entity.navigation.Flagged
import mega.privacy.android.domain.entity.navigation.MultiFlagged
import javax.inject.Inject

/**
 * Get enabled flagged items use case
 *
 * @property getFeatureFlagValueUseCase
 */
class GetEnabledFlaggedItemsUseCase @Inject constructor(
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
) {

    operator fun <T> invoke(items: Set<T>): Flow<Set<T>> = flow {
        val filteredItems = items.filter { item ->
            val isFlagEnabled = if (item is Flagged) {
                requiredFeatures(item).all { getFeatureFlagValueUseCase(it) }
            } else {
                true
            }
            isFlagEnabled && (item !is ConditionallyEnabled || item.isEnabled())
        }.toSet()
        emit(filteredItems)
        awaitCancellation()
    }

    private fun requiredFeatures(item: Flagged): List<Feature> =
        listOf(item.feature) + ((item as? MultiFlagged)?.additionalFeatures.orEmpty())
}
