package mega.privacy.android.feature.settings.presentation.helpandfeedback

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.settings.SettingsNavigationItem
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.HelpAndFeedbackSettingsOrdinal
import mega.privacy.android.navigation.contract.settings.HelpAndFeedbackSettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.shared.resources.R as sharedR
import timber.log.Timber

/**
 * Row of the Help and feedback settings screen that opens the page of the app in the app store, so
 * that the user can rate the app.
 */
internal object RateUsSettingsItem : SettingsItem {
    override val key = RATE_US_SETTINGS_ITEM_KEY
    override val preferredOrdinal = HelpAndFeedbackSettingsOrdinal.RATE_US
    override val section = HelpAndFeedbackSettingsSection.Main

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        val uriHandler = LocalUriHandler.current
        RateUsSettingsRow(
            modifier = modifier,
            onClick = {
                // The device can have no app that opens the store link, so the failure is only logged.
                runCatching { uriHandler.openUri(RATE_APP_URL) }
                    .onFailure { Timber.w(it, "No app can open the store page of the app") }
            },
        )
    }
}

@Composable
internal fun RateUsSettingsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsNavigationItem(
        key = RATE_US_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.settings_help_rate_app),
        modifier = modifier,
        onClicked = { onClick() },
    )
}

@CombinedThemePreviews
@Composable
private fun RateUsSettingsRowPreview() {
    AndroidThemeForPreviews {
        RateUsSettingsRow(onClick = {})
    }
}

internal const val RATE_US_SETTINGS_ITEM_KEY = "rate_us"

internal const val RATE_APP_URL = "market://details?id=mega.privacy.android.app"
