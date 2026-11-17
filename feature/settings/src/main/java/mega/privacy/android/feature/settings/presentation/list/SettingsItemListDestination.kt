package mega.privacy.android.feature.settings.presentation.list

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.feature.settings.presentation.list.view.SettingsItemListScreen
import mega.privacy.android.navigation.contract.NavigationHandler

/**
 * Registers a settings screen that shows the items of the ViewModel [VM] in
 * [SettingsItemListScreen], for the destination [K].
 *
 * @param titleId String resource of the title of the screen
 * @param navigationHandler Handler that the screen and its items use to navigate
 */
internal inline fun <reified K : NavKey, reified VM : SettingsItemListViewModel> EntryProviderScope<NavKey>.settingsItemListScreen(
    @StringRes titleId: Int,
    navigationHandler: NavigationHandler,
) {
    entry<K> {
        val viewModel = hiltViewModel<VM>()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()

        SettingsItemListScreen(
            title = stringResource(titleId),
            sections = uiState.sections,
            onBack = navigationHandler::back,
            itemContent = { item, modifier -> item.Content(navigationHandler, modifier) },
        )
    }
}
