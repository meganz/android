package mega.privacy.android.feature.settings.presentation.appearance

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
import mega.privacy.android.navigation.destination.AppearanceSettingsNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.AppearanceSettingsItemSelectedEvent

/**
 * Row of the settings landing screen that opens the Appearance settings screen.
 */
internal object AppearanceSettingsItem : SettingsItem {
    override val key = APPEARANCE_SETTINGS_ITEM_KEY
    override val preferredOrdinal = RootSettingsOrdinal.APPEARANCE
    override val section = RootSettingsSection.General

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        AppearanceSettingsRow(
            modifier = modifier,
            onClick = {
                Analytics.tracker.trackEvent(AppearanceSettingsItemSelectedEvent)
                navigationHandler.navigate(AppearanceSettingsNavKey)
            },
        )
    }
}

@Composable
internal fun AppearanceSettingsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsNavigationItem(
        key = APPEARANCE_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.settings_appearance),
        modifier = modifier,
        leadingIcon = rememberVectorPainter(IconPack.Medium.Thin.Outline.Palette),
        onClicked = { onClick() },
    )
}

internal const val APPEARANCE_SETTINGS_ITEM_KEY = "appearance"

@CombinedThemePreviews
@Composable
private fun AppearanceSettingsRowPreview() {
    AndroidThemeForPreviews {
        AppearanceSettingsRow(onClick = {})
    }
}
