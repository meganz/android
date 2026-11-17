package mega.privacy.android.feature.transfers.presentation.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.settings.SettingsNavigationItem
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.AdvancedSettingsOrdinal
import mega.privacy.android.navigation.contract.settings.AdvancedSettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.destination.TransfersSettingsNavKey
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Row of the Advanced settings screen that opens the Transfers settings screen.
 */
internal object TransfersSettingsItem : SettingsItem {
    override val key = TRANSFERS_SETTINGS_ITEM_KEY
    override val preferredOrdinal = AdvancedSettingsOrdinal.TRANSFERS
    override val section = AdvancedSettingsSection.TransferConnections

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        TransfersSettingsRow(
            modifier = modifier,
            onClick = { navigationHandler.navigate(TransfersSettingsNavKey) },
        )
    }
}

@Composable
internal fun TransfersSettingsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsNavigationItem(
        key = TRANSFERS_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.general_section_transfers),
        modifier = modifier,
        onClicked = { onClick() },
    )
}

internal const val TRANSFERS_SETTINGS_ITEM_KEY = "transfers"

@CombinedThemePreviews
@Composable
private fun TransfersSettingsRowPreview() {
    AndroidThemeForPreviews {
        TransfersSettingsRow(onClick = {})
    }
}
