package mega.privacy.android.feature.settings.presentation.appearance

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import mega.android.core.ui.components.settings.SettingsToggleItem
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.settings.presentation.appearance.model.HideRecentActivitySettingsUiState
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.AppearanceSettingsOrdinal
import mega.privacy.android.navigation.contract.settings.AppearanceSettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Row of the Appearance settings screen that hides or shows the recent activity on the Home
 * screen.
 */
internal object HideRecentActivitySettingsItem : SettingsItem {
    override val key = HIDE_RECENT_ACTIVITY_SETTINGS_ITEM_KEY
    override val preferredOrdinal = AppearanceSettingsOrdinal.HIDE_RECENT_ACTIVITY
    override val section = AppearanceSettingsSection.HomeAndNavigation

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        val viewModel = hiltViewModel<HideRecentActivitySettingsViewModel>(key = key)
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        HideRecentActivitySettingsRow(
            uiState = uiState,
            onCheckedChange = viewModel::setHideRecentActivity,
            modifier = modifier,
        )
    }
}

/**
 * Toggle row of the hide recent activity setting.
 *
 * The row shows while the setting loads, so that the card does not change height when the value
 * arrives. The toggle is disabled until then, so that the user cannot change a value that is not
 * known.
 */
@Composable
internal fun HideRecentActivitySettingsRow(
    uiState: HideRecentActivitySettingsUiState,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val data = uiState as? HideRecentActivitySettingsUiState.Data
    SettingsToggleItem(
        key = HIDE_RECENT_ACTIVITY_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.home_recents_options_menu_hide_activity),
        subtitle = stringResource(sharedR.string.settings_hide_recent_activity_description),
        checked = data?.isRecentActivityHidden ?: false,
        enabled = data != null,
        modifier = modifier,
        onSettingsChanged = { _, checked -> onCheckedChange(checked) },
    )
}

internal const val HIDE_RECENT_ACTIVITY_SETTINGS_ITEM_KEY = "hide_recent_activity"

@CombinedThemePreviews
@Composable
private fun HideRecentActivitySettingsRowPreview() {
    AndroidThemeForPreviews {
        HideRecentActivitySettingsRow(
            uiState = HideRecentActivitySettingsUiState.Data(isRecentActivityHidden = true),
            onCheckedChange = {},
        )
    }
}
