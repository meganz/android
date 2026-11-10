package mega.privacy.android.feature.chat.sharedfiles.view

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.test.weblate.WeblateSnackbarScreenshot
import mega.privacy.android.shared.resources.R as sharedR
import java.time.ZoneOffset

/**
 * Weblate reference renders for the snackbars of the chat shared files screen.
 *
 * A snackbar animates in from the snackbar host, so it is not visible in a static render of the
 * screen. [WeblateSnackbarScreenshot] shows the snackbar over the screen content, so that
 * translators see each message where it appears.
 */
class WeblateSharedFilesSnackbarsScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MessagesForwardedSnackbar() {
        SharedFilesWithSnackbar(
            pluralStringResource(sharedR.plurals.messages_forwarded_success_plural, 2),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MessagesNotForwardedSnackbar() {
        SharedFilesWithSnackbar(
            pluralStringResource(sharedR.plurals.messages_forwarded_partial_error, 2, 2),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ForwardedFilesNotAvailableSnackbar() {
        SharedFilesWithSnackbar(
            pluralStringResource(sharedR.plurals.messages_forwarded_error_not_available, 2),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ImportFailedSnackbar() {
        SharedFilesWithSnackbar(stringResource(sharedR.string.import_success_error))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FileAlreadyOfflineSnackbar() {
        SharedFilesWithSnackbar(stringResource(sharedR.string.file_already_exists))
    }

    @Composable
    private fun SharedFilesWithSnackbar(snackbarText: String) {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(snackbarText = snackbarText) {
                SharedFilesContent(
                    uiState = SharedFilesPreviewData.data(),
                    selectedIds = emptySet(),
                    onSelectionChange = {},
                    onBackClick = {},
                    onLoadMore = {},
                    onFileClick = {},
                    onMoreClick = {},
                    onSelectionAction = {},
                    zoneId = ZoneOffset.UTC,
                )
            }
        }
    }
}
