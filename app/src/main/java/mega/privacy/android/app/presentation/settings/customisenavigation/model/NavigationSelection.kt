package mega.privacy.android.app.presentation.settings.customisenavigation.model

import mega.privacy.android.navigation.contract.MaxOrderableMainNavItems

/**
 * Adds [id] to the end of the pending selection, ignoring it when already selected.
 */
fun List<String>.addNavigationItem(id: String): List<String> =
    if (id in this) this else this + id

/**
 * Removes [id] from the pending selection.
 */
fun List<String>.removeNavigationItem(id: String): List<String> = this - id

/**
 * True when [selectedIds] has more items than [MaxOrderableMainNavItems], so that the selection
 * cannot be persisted.
 */
fun isOverMaxNavigationItems(selectedIds: List<String>): Boolean =
    selectedIds.size > MaxOrderableMainNavItems

/**
 * Moves the item at [fromIndex] to [toIndex], returning the receiver when either index is
 * out of bounds.
 */
fun List<String>.moveNavigationItem(fromIndex: Int, toIndex: Int): List<String> = when {
    fromIndex == toIndex || fromIndex !in indices || toIndex !in indices -> this
    else -> toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
}
