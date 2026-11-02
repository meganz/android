package mega.privacy.mobile.home.presentation.pinned

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Tells the user a pinned item was deleted or is no longer shared with them, and offers to
 * unpin it. Shown from the Home widget and from the Pinned items page.
 */
@Composable
internal fun UnavailablePinnedItemDialog(
    onUnpin: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BasicDialog(
        modifier = modifier.testTag(UNAVAILABLE_PINNED_ITEM_DIALOG_TEST_TAG),
        title = stringResource(sharedR.string.home_pinned_unavailable_dialog_title),
        description = stringResource(sharedR.string.home_pinned_unavailable_dialog_message),
        positiveButtonText = stringResource(sharedR.string.home_pinned_unpin_button),
        negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
        onPositiveButtonClicked = onUnpin,
        onNegativeButtonClicked = onDismiss,
        onDismiss = onDismiss,
    )
}

internal const val UNAVAILABLE_PINNED_ITEM_DIALOG_TEST_TAG = "pinned_items:unavailable_dialog"

@CombinedThemePreviews
@Composable
private fun UnavailablePinnedItemDialogPreview() {
    AndroidThemeForPreviews {
        UnavailablePinnedItemDialog(onUnpin = {}, onDismiss = {})
    }
}
