package mega.privacy.android.feature.settings.presentation.filemanagement

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.settings.SettingsNavigationItem
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.RootSettingsOrdinal
import mega.privacy.android.navigation.contract.settings.RootSettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.destination.FileManagementSettingsNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.FileManagementSettingsItemSelectedEvent

/**
 * Row of the settings landing screen that opens the File management settings screen.
 */
internal object FileManagementSettingsItem : SettingsItem {
    override val key = FILE_MANAGEMENT_SETTINGS_ITEM_KEY
    override val preferredOrdinal = RootSettingsOrdinal.FILE_MANAGEMENT
    override val section = RootSettingsSection.General

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        FileManagementSettingsRow(
            modifier = modifier,
            onClick = {
                Analytics.tracker.trackEvent(FileManagementSettingsItemSelectedEvent)
                navigationHandler.navigate(FileManagementSettingsNavKey)
            },
        )
    }
}

@Composable
internal fun FileManagementSettingsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsNavigationItem(
        key = FILE_MANAGEMENT_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.settings_section_file_management),
        modifier = modifier,
        leadingIcon = rememberVectorPainter(IconPack.Medium.Thin.Outline.Folder),
        onClicked = { onClick() },
    )
}

internal const val FILE_MANAGEMENT_SETTINGS_ITEM_KEY = "file_management"

@CombinedThemePreviews
@Composable
private fun FileManagementSettingsRowPreview() {
    AndroidThemeForPreviews {
        FileManagementSettingsRow(onClick = {})
    }
}
