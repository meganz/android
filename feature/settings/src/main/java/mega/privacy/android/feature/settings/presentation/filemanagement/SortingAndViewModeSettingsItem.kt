package mega.privacy.android.feature.settings.presentation.filemanagement

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.settings.SettingsNavigationItem
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.FileManagementSettingsOrdinal
import mega.privacy.android.navigation.contract.settings.FileManagementSettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.destination.SortingAndViewModeSettingsNavKey
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Row of the File management settings screen that opens the Sorting and view mode settings
 * screen.
 */
internal object SortingAndViewModeSettingsItem : SettingsItem {
    override val key = SORTING_AND_VIEW_MODE_SETTINGS_ITEM_KEY
    override val preferredOrdinal = FileManagementSettingsOrdinal.SORTING_AND_VIEW_MODE
    override val section = FileManagementSettingsSection.FolderView

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        SortingAndViewModeSettingsRow(
            modifier = modifier,
            onClick = { navigationHandler.navigate(SortingAndViewModeSettingsNavKey) },
        )
    }
}

@Composable
internal fun SortingAndViewModeSettingsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsNavigationItem(
        key = SORTING_AND_VIEW_MODE_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.settings_sorting_and_view_mode_title),
        modifier = modifier,
        onClicked = { onClick() },
    )
}

internal const val SORTING_AND_VIEW_MODE_SETTINGS_ITEM_KEY = "sorting_and_view_mode"

@CombinedThemePreviews
@Composable
private fun SortingAndViewModeSettingsRowPreview() {
    AndroidThemeForPreviews {
        SortingAndViewModeSettingsRow(onClick = {})
    }
}
