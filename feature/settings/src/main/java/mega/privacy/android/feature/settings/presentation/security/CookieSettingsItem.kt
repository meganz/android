package mega.privacy.android.feature.settings.presentation.security

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.settings.SettingsNavigationItem
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.SecuritySettingsOrdinal
import mega.privacy.android.navigation.contract.settings.SecuritySettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.destination.CookieSettingsNavKey
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Row of the Security and privacy settings screen that opens the cookie settings.
 */
internal object CookieSettingsItem : SettingsItem {
    override val key = COOKIE_SETTINGS_ITEM_KEY
    override val preferredOrdinal = SecuritySettingsOrdinal.COOKIE_SETTINGS
    override val section = SecuritySettingsSection.CookiesAndAds

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        CookieSettingsRow(
            modifier = modifier,
            onClick = { navigationHandler.navigate(CookieSettingsNavKey) },
        )
    }
}

@Composable
internal fun CookieSettingsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsNavigationItem(
        key = COOKIE_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.settings_item_cookie_settings),
        modifier = modifier,
        onClicked = { onClick() },
    )
}

internal const val COOKIE_SETTINGS_ITEM_KEY = "cookie_settings"

@CombinedThemePreviews
@Composable
private fun CookieSettingsRowPreview() {
    AndroidThemeForPreviews {
        CookieSettingsRow(onClick = {})
    }
}
