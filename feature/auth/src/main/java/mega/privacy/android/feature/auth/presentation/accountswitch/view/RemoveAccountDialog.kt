package mega.privacy.android.feature.auth.presentation.accountswitch.view

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.dialogs.DialogButton
import mega.android.core.ui.components.surface.CardSurface
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Dialog that asks the user to confirm the removal of an account from this device.
 *
 * It has the layout of the Core-UI basic dialog. It is a separate composable because the design
 * requires the remove button in the error text color and the description in the regular font
 * weight, and the basic dialog supports neither.
 *
 * @param onRemoveClicked Called when the remove button is clicked.
 * @param onDismiss Called when the cancel button is clicked or the dialog is dismissed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoveAccountDialog(
    onRemoveClicked: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BasicAlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier.testTag(RemoveAccountDialogTestTags.DIALOG),
    ) {
        CardSurface(
            surfaceColor = SurfaceColor.Surface1,
            shape = RoundedCornerShape(28.dp),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                MegaText(
                    text = stringResource(sharedR.string.remove_account_dialog_title),
                    textColor = TextColor.Primary,
                    style = AppTheme.typography.headlineSmall,
                )
                MegaText(
                    text = stringResource(sharedR.string.remove_account_dialog_description),
                    textColor = TextColor.Secondary,
                    style = AppTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Normal),
                )
                Row(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .align(Alignment.End),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button, onClick = onRemoveClicked)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag(RemoveAccountDialogTestTags.REMOVE_BUTTON),
                    ) {
                        MegaText(
                            text = stringResource(sharedR.string.general_remove),
                            textColor = TextColor.Error,
                            style = AppTheme.typography.labelLarge,
                        )
                    }
                    DialogButton(
                        modifier = Modifier.testTag(RemoveAccountDialogTestTags.CANCEL_BUTTON),
                        buttonText = stringResource(sharedR.string.general_dialog_cancel_button),
                        onButtonClicked = onDismiss,
                    )
                }
            }
        }
    }
}

/**
 * Test tags of [RemoveAccountDialog].
 */
object RemoveAccountDialogTestTags {
    const val DIALOG = "remove_account_dialog"
    const val REMOVE_BUTTON = "$DIALOG:remove_button"
    const val CANCEL_BUTTON = "$DIALOG:cancel_button"
}

@CombinedThemePreviews
@Composable
private fun RemoveAccountDialogPreview() {
    AndroidThemeForPreviews {
        RemoveAccountDialog(
            onRemoveClicked = {},
            onDismiss = {},
        )
    }
}
