package mega.privacy.android.shared.nodes.dialog.batchrename

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.test.weblate.WeblateSnackbarScreenshot
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Renders the batch rename result snackbars, so that Weblate has a screenshot for each message.
 * The snackbar shows after the batch rename dialog closes.
 */
class BatchRenameWeblateScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun BatchRenameSuccessSnackbar() {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(
                snackbarText = pluralStringResource(
                    sharedR.plurals.batch_rename_success_message,
                    12,
                    12,
                ),
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun BatchRenamePartialFailureSnackbar() {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(
                snackbarText = stringResource(
                    sharedR.string.batch_rename_partial_failure_message,
                    pluralStringResource(sharedR.plurals.batch_rename_success_message, 10, 10),
                    pluralStringResource(sharedR.plurals.batch_rename_failed_count, 2, 2),
                ),
            )
        }
    }
}
