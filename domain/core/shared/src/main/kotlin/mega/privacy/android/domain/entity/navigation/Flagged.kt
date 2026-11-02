package mega.privacy.android.domain.entity.navigation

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
 * setting. The item is enabled only when [isEnabled] returns true.
 */
interface ConditionallyEnabled {
    suspend fun isEnabled(): Boolean
}
