package mega.privacy.android.feature.myaccount.presentation.settings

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
import mega.privacy.android.navigation.destination.ChangePasswordNavKey
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Item of the Security and privacy settings screen that opens the Change password screen.
 */
internal object ChangePasswordSettingsItem : SettingsItem {
    override val key = CHANGE_PASSWORD_SETTINGS_ITEM_KEY
    override val preferredOrdinal = SecuritySettingsOrdinal.CHANGE_PASSWORD
    override val section = SecuritySettingsSection.SignIn

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        ChangePasswordSettingsRow(
            modifier = modifier,
            onClick = { navigationHandler.navigate(ChangePasswordNavKey) },
        )
    }
}

@Composable
internal fun ChangePasswordSettingsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsNavigationItem(
        key = CHANGE_PASSWORD_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.edit_profile_change_password_option),
        modifier = modifier,
        onClicked = { onClick() },
    )
}

internal const val CHANGE_PASSWORD_SETTINGS_ITEM_KEY = "change_password"

@CombinedThemePreviews
@Composable
private fun ChangePasswordSettingsRowPreview() {
    AndroidThemeForPreviews {
        ChangePasswordSettingsRow(onClick = {})
    }
}
