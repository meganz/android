package mega.privacy.android.feature.myaccount.presentation.editprofile.view

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.button.MegaOutlinedButton
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.shared.resources.R as sharedR

/**
 * "Log out" button of the edit profile screen. If offline files or transfers exist, a warning
 * below the button tells the user that logout deletes the offline files, cancels the
 * transfers, or both.
 *
 * @param offlineFilesExist
 * @param transfersExist
 * @param onLogoutClick
 * @param modifier
 */
@Composable
internal fun LogoutSection(
    offlineFilesExist: Boolean,
    transfersExist: Boolean,
    onLogoutClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        MegaOutlinedButton(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, top = 18.dp, end = 20.dp)
                .testTag(LOGOUT_SECTION_BUTTON_TAG),
            text = stringResource(sharedR.string.action_logout),
            onClick = onLogoutClick,
        )
        logoutWarning(offlineFilesExist, transfersExist)?.let {
            MegaText(
                modifier = Modifier
                    .padding(start = 20.dp, top = 4.dp, end = 20.dp, bottom = 20.dp)
                    .testTag(LOGOUT_SECTION_WARNING_TAG),
                text = stringResource(it),
                textColor = TextColor.Secondary,
                style = AppTheme.typography.bodySmall,
            )
        }
    }
}

@StringRes
private fun logoutWarning(offlineFilesExist: Boolean, transfersExist: Boolean): Int? = when {
    offlineFilesExist && transfersExist -> sharedR.string.edit_profile_logout_warning_offline_and_transfers
    offlineFilesExist -> sharedR.string.edit_profile_logout_warning_offline
    transfersExist -> sharedR.string.edit_profile_logout_warning_transfers
    else -> null
}

internal const val LOGOUT_SECTION_BUTTON_TAG = "logout_section:button_logout"
internal const val LOGOUT_SECTION_WARNING_TAG = "logout_section:text_warning"

@CombinedThemePreviews
@Composable
private fun LogoutSectionPreview() {
    AndroidThemeForPreviews {
        LogoutSection(offlineFilesExist = false, transfersExist = false, onLogoutClick = {})
    }
}

@CombinedThemePreviews
@Composable
private fun LogoutSectionOfflineAndTransfersPreview() {
    AndroidThemeForPreviews {
        LogoutSection(offlineFilesExist = true, transfersExist = true, onLogoutClick = {})
    }
}
