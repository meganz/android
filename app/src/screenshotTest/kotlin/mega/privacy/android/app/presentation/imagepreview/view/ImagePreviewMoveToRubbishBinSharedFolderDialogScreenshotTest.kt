package mega.privacy.android.app.presentation.imagepreview.view

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.preview.CombinedThemeScreenshotPreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.app.R
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Weblate reference for the shared-folder confirmation that the media preview shows before it
 * moves a file to the Rubbish bin (AND-25891). The production dialog is added in AND-26284; this
 * test renders the same `BasicDialog` with the same strings, so that translators see the text in
 * context before the dialog exists.
 */
class ImagePreviewMoveToRubbishBinSharedFolderDialogScreenshotTest {

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun MoveToRubbishBinSharedFolderDialog() {
        AndroidThemeForPreviews {
            BasicDialog(
                title = stringResource(R.string.context_move_to_trash),
                description = stringResource(
                    sharedR.string.media_preview_move_to_rubbish_bin_shared_folder_message
                ),
                positiveButtonText = stringResource(R.string.general_move),
                onPositiveButtonClicked = {},
                negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
                onNegativeButtonClicked = {},
                onDismiss = {},
            )
        }
    }
}
