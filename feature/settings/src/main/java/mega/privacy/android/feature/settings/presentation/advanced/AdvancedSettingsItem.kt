package mega.privacy.android.feature.settings.presentation.advanced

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
import mega.privacy.android.navigation.destination.AdvancedSettingsNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.AdvancedSettingsItemSelectedEvent

/**
 * Row of the settings landing screen that opens the Data and storage settings screen.
 */
internal object AdvancedSettingsItem : SettingsItem {
    override val key = ADVANCED_SETTINGS_ITEM_KEY
    override val preferredOrdinal = RootSettingsOrdinal.ADVANCED
    override val section = RootSettingsSection.General

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        AdvancedSettingsRow(
            modifier = modifier,
            onClick = {
                Analytics.tracker.trackEvent(AdvancedSettingsItemSelectedEvent)
                navigationHandler.navigate(AdvancedSettingsNavKey)
            },
        )
    }
}

@Composable
internal fun AdvancedSettingsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsNavigationItem(
        key = ADVANCED_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.settings_data_and_storage_title),
        modifier = modifier,
        leadingIcon = rememberVectorPainter(IconPack.Medium.Thin.Outline.HardDrive),
        onClicked = { onClick() },
    )
}

internal const val ADVANCED_SETTINGS_ITEM_KEY = "advanced"

@CombinedThemePreviews
@Composable
private fun AdvancedSettingsRowPreview() {
    AndroidThemeForPreviews {
        AdvancedSettingsRow(onClick = {})
    }
}
