package mega.privacy.android.feature.settings.presentation.about

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.settings.SettingsNavigationItem
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.AboutSettingsOrdinal
import mega.privacy.android.navigation.contract.settings.AboutSettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.destination.WebSiteNavKey
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Row of the About settings screen that opens the MEGA Privacy Policy web page.
 */
internal object PrivacyPolicySettingsItem : SettingsItem {
    override val key = PRIVACY_POLICY_SETTINGS_ITEM_KEY
    override val preferredOrdinal = AboutSettingsOrdinal.PRIVACY_POLICY
    override val section = AboutSettingsSection.Legal

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        PrivacyPolicySettingsRow(
            modifier = modifier,
            onClick = { navigationHandler.navigate(WebSiteNavKey(PRIVACY_POLICY_URL)) },
        )
    }
}

@Composable
internal fun PrivacyPolicySettingsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsNavigationItem(
        key = PRIVACY_POLICY_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.settings_about_privacy_policy),
        modifier = modifier,
        onClicked = { onClick() },
    )
}

@CombinedThemePreviews
@Composable
private fun PrivacyPolicySettingsRowPreview() {
    AndroidThemeForPreviews {
        PrivacyPolicySettingsRow(onClick = {})
    }
}

internal const val PRIVACY_POLICY_SETTINGS_ITEM_KEY = "privacy_policy"

internal const val PRIVACY_POLICY_URL = "https://mega.io/privacy"
