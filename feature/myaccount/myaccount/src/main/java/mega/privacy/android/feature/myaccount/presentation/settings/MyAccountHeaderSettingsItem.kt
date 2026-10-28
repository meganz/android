package mega.privacy.android.feature.myaccount.presentation.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.feature.myaccount.presentation.settings.model.MyAccountSettingsItemUiState
import mega.privacy.android.feature.myaccount.presentation.settings.view.MyAccountSettingsItemView
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.MyAccountSettingsItem
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.destination.MyAccountNavKey
import mega.privacy.mobile.analytics.event.MyAccountSettingsItemSelectedEvent

/**
 * The My account header of the settings landing screen. It is bound with [MyAccountSettingsItem].
 */
internal class MyAccountHeaderSettingsItem : SettingsItem {
    override val key = "my_account"
    override val preferredOrdinal = 0

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        val viewModel = hiltViewModel<MyAccountSettingsItemViewModel>(key = key)
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        MyAccountHeaderSettingsItemContent(
            uiState = uiState,
            navigationHandler = navigationHandler,
            modifier = modifier,
        )
    }
}

/**
 * Content of [MyAccountHeaderSettingsItem] without the ViewModel, so that a test can set the state.
 */
@Composable
internal fun MyAccountHeaderSettingsItemContent(
    uiState: MyAccountSettingsItemUiState,
    navigationHandler: NavigationHandler,
    modifier: Modifier = Modifier,
) {
    MyAccountSettingsItemView(
        uiState = uiState,
        modifier = modifier,
        onClick = {
            Analytics.tracker.trackEvent(MyAccountSettingsItemSelectedEvent)
            navigationHandler.navigate(MyAccountNavKey())
        },
    )
}
