package mega.privacy.android.app.appstate.content.navigation

import androidx.navigation3.runtime.NavKey
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import mega.privacy.mobile.home.presentation.home.Home
import kotlin.reflect.KClass

/**
 * The change to the top level back stack when the connection is lost.
 */
internal sealed interface OfflineNavigation {

    /**
     * The shown section works offline, so the back stack does not change.
     */
    data object Stay : OfflineNavigation

    /**
     * The selected top level section does not work offline, so the user goes to [destination].
     */
    data class SwitchTopLevel(val destination: MainNavItemNavKey) : OfflineNavigation

    /**
     * A section that does not work offline is pushed on the selected stack, so the stack keeps
     * only [keys] above its root.
     */
    data class TrimStack(val keys: List<NavKey>) : OfflineNavigation
}

/**
 * Gets the change to the top level back stack when the connection is lost.
 *
 * A section can be the root of a top level stack, or be pushed on a stack, for example when the
 * user opens, from the Menu, a section that is not in the navigation bar.
 *
 * @param topLevelKey the selected top level destination
 * @param currentStack the back stack of [topLevelKey], with [topLevelKey] first
 * @param barDestinations the navigation bar destinations, in display order
 * @param offlineCapableDestinations the sections that work without a connection
 */
internal fun offlineNavigation(
    topLevelKey: MainNavItemNavKey,
    currentStack: List<NavKey>,
    barDestinations: List<MainNavItemNavKey>,
    offlineCapableDestinations: Set<KClass<out MainNavItemNavKey>>,
): OfflineNavigation {
    if (topLevelKey::class !in offlineCapableDestinations) {
        return OfflineNavigation.SwitchTopLevel(
            firstOfflineCapableDestination(barDestinations, offlineCapableDestinations)
        )
    }
    val pushedSectionIndex = currentStack.indexOfFirst {
        it is MainNavItemNavKey && it::class !in offlineCapableDestinations
    }
    if (pushedSectionIndex < 1) return OfflineNavigation.Stay
    return OfflineNavigation.TrimStack(currentStack.subList(1, pushedSectionIndex).toList())
}

/**
 * Gets the first navigation bar destination that works without a connection.
 *
 * If no bar destination works offline, the function returns [Home], because [Home] always works
 * offline, also when the user removed [Home] from the navigation bar.
 */
internal fun firstOfflineCapableDestination(
    barDestinations: List<MainNavItemNavKey>,
    offlineCapableDestinations: Set<KClass<out MainNavItemNavKey>>,
): MainNavItemNavKey =
    barDestinations.firstOrNull { it::class in offlineCapableDestinations } ?: Home
