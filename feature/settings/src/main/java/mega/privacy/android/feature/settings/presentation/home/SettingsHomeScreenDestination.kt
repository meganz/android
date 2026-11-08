package mega.privacy.android.feature.settings.presentation.home

import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.analytics.decorator.withScreenViewEvent
import mega.privacy.android.feature.settings.presentation.home.view.SettingsHomeScreen
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.metadata.buildMetadata
import mega.privacy.android.navigation.destination.LogoutConfirmationDialogM3NavKey
import mega.privacy.android.navigation.destination.SettingsHomeNavKey
import mega.privacy.android.navigation.destination.TestPasswordNavKey
import mega.privacy.mobile.analytics.event.SettingsScreenEvent

/**
 * Registers the settings landing screen.
 */
fun EntryProviderScope<NavKey>.settingsHomeScreen(
    navigationHandler: NavigationHandler,
) {
    entry<SettingsHomeNavKey>(
        metadata = buildMetadata {
            withScreenViewEvent(SettingsScreenEvent)
        }
    ) {
        val viewModel = hiltViewModel<SettingsHomeViewModel>()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()

        SettingsHomeScreen(
            uiState = uiState,
            itemContent = { item, modifier -> item.Content(navigationHandler, modifier) },
            onLogoutClick = viewModel::onLogoutClick,
            onLogoutEventConsumed = viewModel::onLogoutEventConsumed,
            onNavigateToTestPassword = {
                navigationHandler.navigate(TestPasswordNavKey(isLogoutMode = true))
            },
            onNavigateToLogoutConfirmation = {
                navigationHandler.navigate(LogoutConfirmationDialogM3NavKey)
            },
            onNavigateBack = navigationHandler::back,
        )
    }
}
