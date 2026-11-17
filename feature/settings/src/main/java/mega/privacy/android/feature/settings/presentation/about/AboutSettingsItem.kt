package mega.privacy.android.feature.settings.presentation.about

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
import mega.privacy.android.navigation.contract.settings.RootSettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.destination.AboutSettingsNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.AboutSettingsItemSelectedEvent

/**
 * Row of the "More" section of the settings landing screen that opens the About settings screen.
 *
 * The item is not bound with `@RootSettings`, because the landing screen shows the rows of the
 * "More" section itself, below the "Features" section.
 */
internal object AboutSettingsItem : SettingsItem {
    override val key = ABOUT_SETTINGS_ITEM_KEY
    override val preferredOrdinal = 0
    override val section = RootSettingsSection.Support

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        AboutSettingsRow(
            modifier = modifier,
            onClick = {
                Analytics.tracker.trackEvent(AboutSettingsItemSelectedEvent)
                navigationHandler.navigate(AboutSettingsNavKey)
            },
        )
    }
}

@Composable
internal fun AboutSettingsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsNavigationItem(
        key = ABOUT_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.settings_section_about),
        modifier = modifier,
        leadingIcon = rememberVectorPainter(IconPack.Medium.Thin.Outline.Info),
        onClicked = { onClick() },
    )
}

internal const val ABOUT_SETTINGS_ITEM_KEY = "about"

@CombinedThemePreviews
@Composable
private fun AboutSettingsRowPreview() {
    AndroidThemeForPreviews {
        AboutSettingsRow(onClick = {})
    }
}
