package mega.privacy.android.feature.settings.presentation.about

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.palm.composestateevents.EventEffect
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
 * Row of the About settings screen that opens the MEGA Cookie Policy web page.
 */
internal object CookiePolicySettingsItem : SettingsItem {
    override val key = COOKIE_POLICY_SETTINGS_ITEM_KEY
    override val preferredOrdinal = AboutSettingsOrdinal.COOKIE_POLICY
    override val section = AboutSettingsSection.Legal

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        val viewModel = hiltViewModel<CookiePolicySettingsViewModel>(key = key)
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()

        EventEffect(
            event = uiState.openCookiePolicyEvent,
            onConsumed = viewModel::onOpenCookiePolicyEventConsumed,
        ) { url ->
            navigationHandler.navigate(WebSiteNavKey(url))
        }

        CookiePolicySettingsRow(
            modifier = modifier,
            onClick = viewModel::onClick,
        )
    }
}

@Composable
internal fun CookiePolicySettingsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsNavigationItem(
        key = COOKIE_POLICY_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.settings_about_cookie_policy),
        modifier = modifier,
        onClicked = { onClick() },
    )
}

@CombinedThemePreviews
@Composable
private fun CookiePolicySettingsRowPreview() {
    AndroidThemeForPreviews {
        CookiePolicySettingsRow(onClick = {})
    }
}

internal const val COOKIE_POLICY_SETTINGS_ITEM_KEY = "cookie_policy"
