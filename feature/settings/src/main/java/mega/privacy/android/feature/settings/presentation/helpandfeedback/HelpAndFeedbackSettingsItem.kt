package mega.privacy.android.feature.settings.presentation.helpandfeedback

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
import mega.privacy.android.navigation.destination.HelpAndFeedbackSettingsNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.HelpAndFeedbackSettingsItemSelectedEvent

/**
 * Row of the settings landing screen that opens the Help and feedback settings screen.
 */
internal object HelpAndFeedbackSettingsItem : SettingsItem {
    override val key = HELP_AND_FEEDBACK_SETTINGS_ITEM_KEY
    override val preferredOrdinal = RootSettingsOrdinal.HELP_AND_FEEDBACK
    override val section = RootSettingsSection.Support

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        HelpAndFeedbackSettingsRow(
            modifier = modifier,
            onClick = {
                Analytics.tracker.trackEvent(HelpAndFeedbackSettingsItemSelectedEvent)
                navigationHandler.navigate(HelpAndFeedbackSettingsNavKey)
            },
        )
    }
}

@Composable
internal fun HelpAndFeedbackSettingsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsNavigationItem(
        key = HELP_AND_FEEDBACK_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.settings_help_and_feedback_title),
        modifier = modifier,
        leadingIcon = rememberVectorPainter(IconPack.Medium.Thin.Outline.HelpCircle),
        onClicked = { onClick() },
    )
}

internal const val HELP_AND_FEEDBACK_SETTINGS_ITEM_KEY = "help_and_feedback"

@CombinedThemePreviews
@Composable
private fun HelpAndFeedbackSettingsRowPreview() {
    AndroidThemeForPreviews {
        HelpAndFeedbackSettingsRow(onClick = {})
    }
}
