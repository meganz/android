package mega.privacy.mobile.home.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.navigation.contract.FeatureDestination
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.mobile.home.presentation.configuration.homeConfigurationScreen
import mega.privacy.mobile.home.presentation.continuewhereleftoff.continueWhereLeftOffScreen
import mega.privacy.mobile.home.presentation.home.widget.viewedlinks.viewedLinksScreen
import mega.privacy.mobile.home.presentation.pinned.pinnedItemsScreen
import mega.privacy.mobile.home.presentation.recents.bucket.recentsBucketScreen
import mega.privacy.mobile.home.presentation.recents.recentsScreen
class HomeFeatureGraph : FeatureDestination {
    override val navigationGraph: EntryProviderScope<NavKey>.(NavigationHandler, TransferHandler) -> Unit
        get() = { navigationHandler, transferHandler ->
            homeConfigurationScreen(
                navigationHandler = navigationHandler
            )

            recentsScreen(
                navigationHandler = navigationHandler,
                transferHandler = transferHandler
            )

            recentsBucketScreen(
                navigationHandler = navigationHandler,
                transferHandler = transferHandler
            )

            continueWhereLeftOffScreen(
                navigationHandler = navigationHandler,
                transferHandler = transferHandler
            )

            viewedLinksScreen(
                navigationHandler = navigationHandler,
                transferHandler = transferHandler,
            )

            pinnedItemsScreen(
                navigationHandler = navigationHandler,
                transferHandler = transferHandler,
            )
        }
}
