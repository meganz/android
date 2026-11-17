package mega.privacy.android.feature.passcode.presentation.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.settings.SettingsNavigationItem
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.SecuritySettingsOrdinal
import mega.privacy.android.navigation.contract.settings.SecuritySettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.destination.PasscodeSettingsNavKey
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Item of the Security settings screen that opens the Passcode lock settings screen.
 */
internal object PasscodeSettingsItem : SettingsItem {
    override val key = PASSCODE_SETTINGS_ITEM_KEY
    override val preferredOrdinal = SecuritySettingsOrdinal.PASSCODE_LOCK
    override val section = SecuritySettingsSection.AppLock

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        PasscodeSettingsRow(
            modifier = modifier,
            onClick = { navigationHandler.navigate(PasscodeSettingsNavKey) },
        )
    }
}

@Composable
internal fun PasscodeSettingsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsNavigationItem(
        key = PASSCODE_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.settings_passcode_lock),
        modifier = modifier,
        onClicked = { onClick() },
    )
}

internal const val PASSCODE_SETTINGS_ITEM_KEY = "passcode_lock"

@CombinedThemePreviews
@Composable
private fun PasscodeSettingsRowPreview() {
    AndroidThemeForPreviews {
        PasscodeSettingsRow(onClick = {})
    }
}
