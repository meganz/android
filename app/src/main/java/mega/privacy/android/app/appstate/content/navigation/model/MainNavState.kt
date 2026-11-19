package mega.privacy.android.app.appstate.content.navigation.model

import androidx.compose.runtime.Stable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.NavigationUiController
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import mega.privacy.mobile.navigation.snowflake.model.NavigationItem
import kotlin.reflect.KClass

@Stable
sealed interface MainNavState {
    data object Loading : MainNavState

    data class Data(
        val mainNavItems: ImmutableList<NavigationItem>,
        val mainNavScreens: ImmutableSet<EntryProviderScope<NavKey>.(navigationHandler: NavigationHandler, NavigationUiController, TransferHandler) -> Unit>,
        /** The destinations of all enabled items, including items not in the bar. */
        val mainNavDestinations: ImmutableSet<MainNavItemNavKey>,
        val initialDestination: MainNavItemNavKey,
        val isConnected: Boolean,
        val isCustomisedArrangement: Boolean,
        /** The sections that work without a connection, including sections not in the bar. */
        val offlineCapableDestinations: ImmutableSet<KClass<out MainNavItemNavKey>>,
    ) : MainNavState
}