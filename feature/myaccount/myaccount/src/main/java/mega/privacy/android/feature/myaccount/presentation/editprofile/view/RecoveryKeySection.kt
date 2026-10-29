package mega.privacy.android.feature.myaccount.presentation.editprofile.view

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.button.TextOnlyButtonM3
import mega.android.core.ui.components.divider.SubtleDivider
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Section of the edit profile screen to back up the recovery key, with a divider below it.
 *
 * @param onBackUpRecoveryKeyClick
 * @param modifier
 */
@Composable
internal fun RecoveryKeySection(
    onBackUpRecoveryKeyClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(start = 11.dp, end = 16.dp)) {
            Image(
                painter = painterResource(iconPackR.drawable.ic_text_medium_solid),
                contentDescription = null,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .size(48.dp),
            )
            Column(modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 13.dp)) {
                MegaText(
                    text = stringResource(sharedR.string.edit_profile_recovery_key_title),
                    textColor = TextColor.Primary,
                    style = AppTheme.typography.bodyLarge,
                )
                MegaText(
                    text = stringResource(sharedR.string.edit_profile_recovery_key_description),
                    textColor = TextColor.Secondary,
                    style = AppTheme.typography.bodyMedium,
                )
                TextOnlyButtonM3(
                    modifier = Modifier
                        .offset(x = -TEXT_BUTTON_HORIZONTAL_PADDING)
                        .testTag(RECOVERY_KEY_SECTION_BACK_UP_TAG),
                    text = stringResource(sharedR.string.edit_profile_back_up_recovery_key_button),
                    onClick = onBackUpRecoveryKeyClick,
                )
            }
        }
        SubtleDivider()
    }
}

/**
 * Horizontal content padding of [TextOnlyButtonM3]. The button moves left by this value, so that
 * its text starts at the same position as the title.
 */
private val TEXT_BUTTON_HORIZONTAL_PADDING = 12.dp

internal const val RECOVERY_KEY_SECTION_BACK_UP_TAG = "recovery_key_section:button_back_up"

@CombinedThemePreviews
@Composable
private fun RecoveryKeySectionPreview() {
    AndroidThemeForPreviews {
        RecoveryKeySection(onBackUpRecoveryKeyClick = {})
    }
}
