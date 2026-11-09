package mega.privacy.android.domain.usecase.featureflag

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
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

    /**
     * Invoke
     *
     * The feature flags are read once. The condition of a [ConditionallyEnabled] item is monitored,
     * so that the flow emits again when the condition changes.
     *
     * @param items the items to filter
     * @return a flow that emits the items whose features are on and whose condition is met
     */
    operator fun <T> invoke(items: Set<T>): Flow<Set<T>> = flow {
        val flagEnabledItems = items.filter { item ->
            item !is Flagged || requiredFeatures(item).all { getFeatureFlagValueUseCase(it) }
        }
        // A failed condition disables only its own item, so that it cannot remove the other items.
        val conditions = flagEnabledItems.mapNotNull { item ->
            (item as? ConditionallyEnabled)?.monitorEnabled()
                ?.catch { emit(false) }
                ?.map { isEnabled -> item to isEnabled }
        }
        if (conditions.isEmpty()) {
            emit(flagEnabledItems.toSet())
            awaitCancellation()
        } else {
            emitAll(
                combine(conditions) { results ->
                    val disabledItems = results.filterNot { it.second }.map { it.first }.toSet()
                    flagEnabledItems.filterNot { it in disabledItems }.toSet()
                }.distinctUntilChanged()
            )
        }
    }

    private fun requiredFeatures(item: Flagged): List<Feature> =
        listOf(item.feature) + ((item as? MultiFlagged)?.additionalFeatures.orEmpty())
}
