package mega.privacy.android.app.presentation.settings.compose.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import mega.privacy.android.app.presentation.settings.compose.home.view.SettingsHomeView

/**
 * This is used while we do not have a global graph to which we can add the settings home destination
 */
@Composable
fun SettingsHomeDestinationWrapper(
    onBackPressed: () -> Unit,
) {
    val viewModel = hiltViewModel<SettingHomeViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    SettingsHomeView(
        state = state,
        onBackPressed = onBackPressed,
    )
}
