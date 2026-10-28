package mega.privacy.android.app.presentation.settings.customisenavigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import de.palm.composestateevents.EventEffect
import mega.privacy.android.analytics.decorator.withScreenViewEvent
import mega.privacy.android.app.presentation.settings.SettingsActivity
import mega.privacy.android.app.presentation.settings.customisenavigation.model.CustomiseNavigationUiState
import mega.privacy.android.app.presentation.settings.model.customiseNavigationTargetPreference
import mega.privacy.android.navigation.contract.FeatureDestination
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.metadata.buildMetadata
import mega.privacy.android.navigation.destination.CustomiseNavigationNavKey
import mega.privacy.mobile.analytics.event.CustomiseNavigationScreenEvent

/**
 * Feature destination exposing the Customise navigation settings screen.
 */
class CustomiseNavigationFeatureDestination : FeatureDestination {
    override val navigationGraph: EntryProviderScope<NavKey>.(NavigationHandler, TransferHandler) -> Unit =
        { navigationHandler, _ ->
            customiseNavigationScreen(navigationHandler = navigationHandler)
        }
}

internal fun EntryProviderScope<NavKey>.customiseNavigationScreen(
    navigationHandler: NavigationHandler,
) {
    entry<CustomiseNavigationNavKey>(
        metadata = buildMetadata {
            withScreenViewEvent(CustomiseNavigationScreenEvent)
        }
    ) { key ->
        val viewModel = hiltViewModel<CustomiseNavigationViewModel>()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val exit = rememberExitCustomiseNavigation(key, navigationHandler)

        (uiState as? CustomiseNavigationUiState.Data)?.let { data ->
            EventEffect(
                event = data.savedEvent,
                onConsumed = viewModel::onSavedEventConsumed,
            ) {
                exit()
            }
        }

        BackHandler(enabled = key.returnToSettings) {
            exit()
        }

        CustomiseNavigationScreen(
            state = uiState,
            onBackPressed = exit,
            onSave = viewModel::save,
        )
    }
}

/**
 * Returns the action that leaves the Customise navigation screen.
 *
 * When the screen was opened from Settings, the action opens [SettingsActivity] while this screen
 * is still shown, and [key] is removed only when this screen stops. If [key] is removed first,
 * the destination below it (the Menu screen) shows until [SettingsActivity] covers it.
 */
@Composable
internal fun rememberExitCustomiseNavigation(
    key: CustomiseNavigationNavKey,
    navigationHandler: NavigationHandler,
): () -> Unit {
    val context = LocalContext.current
    var isSettingsOpened by remember { mutableStateOf(false) }

    // Reset `isSettingsOpened` because the composition is kept when an equal key is added
    // again before the next frame, and `exit` must then open `SettingsActivity` again.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (isSettingsOpened) {
            isSettingsOpened = false
            navigationHandler.remove(key)
        }
    }

    return {
        if (!key.returnToSettings) {
            navigationHandler.back()
        } else if (!isSettingsOpened) {
            isSettingsOpened = true
            context.startActivity(
                SettingsActivity.getIntent(context, customiseNavigationTargetPreference)
            )
        }
    }
}
