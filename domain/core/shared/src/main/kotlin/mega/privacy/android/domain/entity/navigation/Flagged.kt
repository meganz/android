package mega.privacy.android.domain.entity.navigation

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.entity.Feature

/**
 * Flagged
 *
 * Represents a feature that is flagged for navigation purposes.
 */
interface Flagged {
    val feature: Feature
}

/**
 * A [Flagged] item that depends on more than one feature. The item is enabled only when [feature]
 * and every feature in [additionalFeatures] are on.
 */
interface MultiFlagged : Flagged {
    val additionalFeatures: Set<Feature>
}

/**
 * An item that also depends on a condition that is not a feature flag, for example an account
 * setting. The item is enabled only while the last value of [monitorEnabled] is true.
 */
interface ConditionallyEnabled {

    /**
     * Monitors the condition of the item.
     *
     * The flow must emit an initial value immediately when it is collected, because no items are
     * shown until every conditional item has emitted. Emit false while the condition is unknown.
     * The flow must then emit a new value when the condition changes, because the condition can be
     * unknown when the flow is collected for the first time, for example before the account
     * settings are loaded. If the flow throws, the item is disabled.
     *
     * @return a flow that emits true while the condition is met
     */
    fun monitorEnabled(): Flow<Boolean>
}
