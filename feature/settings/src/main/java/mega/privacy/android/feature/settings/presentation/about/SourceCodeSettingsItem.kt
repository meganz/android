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
 * Row of the About settings screen that opens the public source code of the app on GitHub.
 */
internal object SourceCodeSettingsItem : SettingsItem {
    override val key = SOURCE_CODE_SETTINGS_ITEM_KEY
    override val preferredOrdinal = AboutSettingsOrdinal.SOURCE_CODE
    override val section = AboutSettingsSection.Legal

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        SourceCodeSettingsRow(
            modifier = modifier,
            onClick = { navigationHandler.navigate(WebSiteNavKey(SOURCE_CODE_URL)) },
        )
    }
}

@Composable
internal fun SourceCodeSettingsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsNavigationItem(
        key = SOURCE_CODE_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.settings_about_code_link_title),
        modifier = modifier,
        onClicked = { onClick() },
    )
}

@CombinedThemePreviews
@Composable
private fun SourceCodeSettingsRowPreview() {
    AndroidThemeForPreviews {
        SourceCodeSettingsRow(onClick = {})
    }
}

internal const val SOURCE_CODE_SETTINGS_ITEM_KEY = "source_code"

internal const val SOURCE_CODE_URL = "https://github.com/meganz/android"
