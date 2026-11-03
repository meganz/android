package mega.privacy.android.feature.auth.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.feature.auth.presentation.addaccount.addAccountLoginScreen
import mega.privacy.android.navigation.contract.FeatureDestination
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler

/**
 * Registers the destinations of this module into the Navigation3 graph of the app.
 */
class AuthFeatureGraph : FeatureDestination {
    override val navigationGraph: EntryProviderScope<NavKey>.(NavigationHandler, TransferHandler) -> Unit
        get() = { navigationHandler, _ ->
            addAccountLoginScreen(navigationHandler = navigationHandler)
        }
}
