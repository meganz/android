package mega.privacy.android.app.appstate.content.navigation

import androidx.navigation3.runtime.NavKey

/**
 * Whether the entries on top of this back stack are instances of the types of [destinations],
 * which means the destinations are the ones on screen.
 *
 * Entries are matched by type rather than by equality, so a destination reaches the screen it
 * belongs to even when its arguments differ from the ones the entry was created with.
 */
internal fun List<NavKey>.isTopMatchedByType(destinations: List<NavKey>): Boolean {
    val top = takeLast(destinations.size)
    if (top.size != destinations.size) return false
    return top.zip(destinations).all { (entry, destination) ->
        destination::class.isInstance(entry)
    }
}
