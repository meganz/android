package mega.privacy.android.feature.settings.presentation.security

import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.feature.settings.presentation.list.view.SettingsItemListScreen
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.SecuritySettingsNavKey
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Registers the Security settings screen.
 */
fun EntryProviderScope<NavKey>.securitySettingsScreen(
    navigationHandler: NavigationHandler,
) {
    entry<SecuritySettingsNavKey> {
        val viewModel = hiltViewModel<SecuritySettingsViewModel>()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()

        SettingsItemListScreen(
            title = stringResource(sharedR.string.settings_section_security),
            items = uiState.items,
            onBack = navigationHandler::back,
            itemContent = { item, modifier -> item.Content(navigationHandler, modifier) },
        )
    }
}
