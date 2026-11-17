package mega.privacy.android.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.settings.SettingsNavigationItem
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.app.R
import mega.privacy.android.app.presentation.settings.QASettingsHome
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.RootSettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.mobile.analytics.event.QASettingsItemSelectedEvent

internal object QaSettingsItem : SettingsItem {
    override val key = "qa"
    override val preferredOrdinal = -1
    override val section = RootSettingsSection.Features

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        SettingsNavigationItem(
            key = key,
            title = stringResource(R.string.settings_qa),
            modifier = modifier,
            onClicked = {
                Analytics.tracker.trackEvent(QASettingsItemSelectedEvent)
                navigationHandler.navigate(QASettingsHome)
            },
        )
    }
}
