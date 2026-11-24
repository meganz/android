package mega.privacy.android.feature.sync.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.settings.SettingsNavigationItem
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.RootSettingsOrdinal
import mega.privacy.android.navigation.contract.settings.RootSettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.destination.SyncSettingsNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.SyncSettingsItemSelectedEvent

/**
 * Row of the settings landing screen that opens the Sync and backup settings screen.
 */
internal object SyncSettingsItem : SettingsItem {
    override val key = SYNC_SETTINGS_ITEM_KEY
    override val preferredOrdinal = RootSettingsOrdinal.SYNC
    override val section = RootSettingsSection.Features

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        SyncSettingsRow(
            modifier = modifier,
            onClick = {
                Analytics.tracker.trackEvent(SyncSettingsItemSelectedEvent)
                navigationHandler.navigate(SyncSettingsNavKey)
            },
        )
    }
}

@Composable
internal fun SyncSettingsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsNavigationItem(
        key = SYNC_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.settings_sync_and_backup_title),
        modifier = modifier,
        onClicked = { onClick() },
    )
}

internal const val SYNC_SETTINGS_ITEM_KEY = "sync"

@CombinedThemePreviews
@Composable
private fun SyncSettingsRowPreview() {
    AndroidThemeForPreviews {
        SyncSettingsRow(onClick = {})
    }
}
