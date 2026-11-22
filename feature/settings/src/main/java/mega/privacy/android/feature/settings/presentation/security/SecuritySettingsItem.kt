package mega.privacy.android.feature.settings.presentation.security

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
import mega.privacy.android.navigation.destination.SecuritySettingsNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.SecuritySettingsItemSelectedEvent

/**
 * Row of the settings landing screen that opens the Security and privacy settings screen.
 */
internal object SecuritySettingsItem : SettingsItem {
    override val key = SECURITY_SETTINGS_ITEM_KEY
    override val preferredOrdinal = RootSettingsOrdinal.SECURITY
    override val section = RootSettingsSection.Account

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        SecuritySettingsRow(
            modifier = modifier,
            onClick = {
                Analytics.tracker.trackEvent(SecuritySettingsItemSelectedEvent)
                navigationHandler.navigate(SecuritySettingsNavKey)
            },
        )
    }
}

@Composable
internal fun SecuritySettingsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsNavigationItem(
        key = SECURITY_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.settings_security_and_privacy_title),
        modifier = modifier,
        leadingIcon = rememberVectorPainter(IconPack.Medium.Thin.Outline.Lock),
        onClicked = { onClick() },
    )
}

internal const val SECURITY_SETTINGS_ITEM_KEY = "security"

@CombinedThemePreviews
@Composable
private fun SecuritySettingsRowPreview() {
    AndroidThemeForPreviews {
        SecuritySettingsRow(onClick = {})
    }
}
