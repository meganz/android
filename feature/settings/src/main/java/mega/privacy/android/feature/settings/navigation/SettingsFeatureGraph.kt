package mega.privacy.android.feature.settings.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.feature.settings.presentation.home.settingsHomeScreen
import mega.privacy.android.feature.settings.presentation.security.securitySettingsScreen
import mega.privacy.android.feature.settings.presentation.sortingAndViewModeSettingsDestination
import mega.privacy.android.navigation.contract.FeatureDestination
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler

class SettingsFeatureGraph : FeatureDestination {
    override val navigationGraph: EntryProviderScope<NavKey>.(NavigationHandler, TransferHandler) -> Unit =
        { navigationHandler, _ ->
            settingsHomeScreen(navigationHandler = navigationHandler)
            securitySettingsScreen(navigationHandler = navigationHandler)
            sortingAndViewModeSettingsDestination(onNavigateBack = navigationHandler::remove)
        }
}
