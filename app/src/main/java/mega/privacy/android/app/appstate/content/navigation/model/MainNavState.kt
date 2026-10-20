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

@Stable
sealed interface MainNavState {
    data object Loading : MainNavState

    data class Data(
        val mainNavItems: ImmutableList<NavigationItem>,
        val mainNavScreens: ImmutableSet<EntryProviderScope<NavKey>.(navigationHandler: NavigationHandler, NavigationUiController, TransferHandler) -> Unit>,
        val initialDestination: MainNavItemNavKey,
        val isConnected: Boolean,
        val isCustomisedArrangement: Boolean,
        /** Whether Offline Mode Phase 1 is on; the app must behave as before when it is off. */
        val isOfflineModeEnabled: Boolean,
    ) : MainNavState
}