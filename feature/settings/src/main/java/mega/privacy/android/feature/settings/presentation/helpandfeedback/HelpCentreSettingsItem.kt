package mega.privacy.android.feature.settings.presentation.helpandfeedback

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.settings.SettingsNavigationItem
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.HelpAndFeedbackSettingsOrdinal
import mega.privacy.android.navigation.contract.settings.HelpAndFeedbackSettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.destination.WebSiteNavKey
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Row of the Help and feedback settings screen that opens the MEGA Help Centre for the mobile apps.
 */
internal object HelpCentreSettingsItem : SettingsItem {
    override val key = HELP_CENTRE_SETTINGS_ITEM_KEY
    override val preferredOrdinal = HelpAndFeedbackSettingsOrdinal.HELP_CENTRE
    override val section = HelpAndFeedbackSettingsSection.Main

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        HelpCentreSettingsRow(
            modifier = modifier,
            onClick = { navigationHandler.navigate(WebSiteNavKey(HELP_CENTRE_URL)) },
        )
    }
}

@Composable
internal fun HelpCentreSettingsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsNavigationItem(
        key = HELP_CENTRE_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.general_help_centre),
        modifier = modifier,
        onClicked = { onClick() },
    )
}

@CombinedThemePreviews
@Composable
private fun HelpCentreSettingsRowPreview() {
    AndroidThemeForPreviews {
        HelpCentreSettingsRow(onClick = {})
    }
}

internal const val HELP_CENTRE_SETTINGS_ITEM_KEY = "help_centre"

internal const val HELP_CENTRE_URL = "https://help.mega.io/mobile-apps"
