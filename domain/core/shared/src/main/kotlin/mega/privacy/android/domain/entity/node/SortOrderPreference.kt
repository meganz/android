package mega.privacy.android.domain.entity.node

import mega.privacy.android.domain.entity.SortOrder

/**
 * Identifies which stored sort order applies to the nodes of a [NodeSourceType].
 */
sealed interface SortOrderPreference {

    /**
     * The sort order that the user selected for the Cloud Drive.
     */
    data object Cloud : SortOrderPreference

    /**
     * The sort order that the user selected for incoming shares.
     */
    data object Others : SortOrderPreference

    /**
     * The sort order that the user selected for links.
     */
    data object Links : SortOrderPreference

    /**
     * The sort order that applies to outgoing shares: the Shared Items order when it is enabled,
     * otherwise the sort order that the user selected for the Cloud Drive.
     */
    data object OutgoingShares : SortOrderPreference

    /**
     * The sort order that the user selected for offline files.
     */
    data object Offline : SortOrderPreference

    /**
     * A sort order that the user cannot change.
     *
     * @property sortOrder The sort order that always applies
     */
    data class Fixed(val sortOrder: SortOrder) : SortOrderPreference
}
