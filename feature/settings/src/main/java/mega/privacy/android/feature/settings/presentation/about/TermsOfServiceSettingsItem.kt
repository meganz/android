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
 * Row of the About settings screen that opens the MEGA Terms of Service web page.
 */
internal object TermsOfServiceSettingsItem : SettingsItem {
    override val key = TERMS_OF_SERVICE_SETTINGS_ITEM_KEY
    override val preferredOrdinal = AboutSettingsOrdinal.TERMS_OF_SERVICE
    override val section = AboutSettingsSection.Legal

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        TermsOfServiceSettingsRow(
            modifier = modifier,
            onClick = { navigationHandler.navigate(WebSiteNavKey(TERMS_OF_SERVICE_URL)) },
        )
    }
}

@Composable
internal fun TermsOfServiceSettingsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsNavigationItem(
        key = TERMS_OF_SERVICE_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.settings_about_terms_of_service),
        modifier = modifier,
        onClicked = { onClick() },
    )
}

@CombinedThemePreviews
@Composable
private fun TermsOfServiceSettingsRowPreview() {
    AndroidThemeForPreviews {
        TermsOfServiceSettingsRow(onClick = {})
    }
}

internal const val TERMS_OF_SERVICE_SETTINGS_ITEM_KEY = "terms_of_service"

internal const val TERMS_OF_SERVICE_URL = "https://mega.io/terms"
