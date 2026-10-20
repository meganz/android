package mega.privacy.android.feature.clouddrive.presentation.clouddrive.view

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.prompt.ErrorPrompt
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Shows [topBar] with the no-connection prompt above it while offline, so that every Cloud Drive
 * screen reports a missing connection in the same place as Home.
 *
 * The prompt takes the space of the status bar, so the column must pad for it while the prompt
 * is shown.
 */
@Composable
internal fun TopBarWithNoConnectionPrompt(
    isOfflineMode: Boolean,
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit,
) {
    Column(
        modifier = if (isOfflineMode) modifier.statusBarsPadding() else modifier,
    ) {
        AnimatedVisibility(visible = isOfflineMode) {
            ErrorPrompt(
                message = stringResource(sharedR.string.sync_no_network_state),
                modifier = Modifier.testTag(NO_CONNECTION_PROMPT_TAG),
            )
        }
        topBar()
    }
}

internal const val NO_CONNECTION_PROMPT_TAG = "cloud_drive:no_connection_prompt"

@CombinedThemePreviews
@Composable
private fun TopBarWithNoConnectionPromptOfflinePreview() {
    AndroidThemeForPreviews {
        TopBarWithNoConnectionPrompt(isOfflineMode = true) {
            MegaTopAppBar(
                title = "Cloud drive",
                navigationType = AppBarNavigationType.None,
            )
        }
    }
}

@CombinedThemePreviews
@Composable
private fun TopBarWithNoConnectionPromptOnlinePreview() {
    AndroidThemeForPreviews {
        TopBarWithNoConnectionPrompt(isOfflineMode = false) {
            MegaTopAppBar(
                title = "Cloud drive",
                navigationType = AppBarNavigationType.None,
            )
        }
    }
}
