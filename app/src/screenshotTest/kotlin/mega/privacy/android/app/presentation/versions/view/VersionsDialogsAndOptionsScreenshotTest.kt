package mega.privacy.android.app.presentation.versions.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemeScreenshotPreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.app.presentation.versions.model.VersionOptionsVisibility

/**
 * Component-level baselines for the dialogs and the options bottom sheet of the file versions
 * screen. The sheet is rendered without the modal container, because a modal sheet animates in
 * and a preview captures its first frame.
 */
class VersionsDialogsAndOptionsScreenshotTest {

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun DeleteOneVersionDialog() {
        AndroidThemeForPreviews {
            DeleteVersionsDialog(count = 1, onConfirmClicked = {}, onDismissRequest = {})
        }
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun DeleteMultipleVersionsDialog() {
        AndroidThemeForPreviews {
            DeleteVersionsDialog(count = 3, onConfirmClicked = {}, onDismissRequest = {})
        }
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun RevertPermissionDialog() {
        AndroidThemeForPreviews {
            RevertVersionPermissionDialog(onConfirmClicked = {}, onDismissRequest = {})
        }
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun DeleteHistoryDialog() {
        AndroidThemeForPreviews {
            DeleteVersionHistoryDialog(onConfirmClicked = {}, onDismissRequest = {})
        }
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun OptionsSheetAllOptions() {
        AndroidThemeForPreviews {
            VersionOptionsSheetContent(
                item = previewVersionItem(isCurrentVersion = false),
                visibility = VersionOptionsVisibility(
                    showDownload = true,
                    showRevert = true,
                    showDelete = true,
                ),
                onDownloadClicked = {},
                onRevertClicked = {},
                onDeleteClicked = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun OptionsSheetDownloadOnly() {
        AndroidThemeForPreviews {
            VersionOptionsSheetContent(
                item = previewVersionItem(isCurrentVersion = true),
                visibility = VersionOptionsVisibility(
                    showDownload = true,
                    showRevert = false,
                    showDelete = false,
                ),
                onDownloadClicked = {},
                onRevertClicked = {},
                onDeleteClicked = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun OptionsSheetDownloadAndDelete() {
        AndroidThemeForPreviews {
            VersionOptionsSheetContent(
                item = previewVersionItem(isCurrentVersion = true),
                visibility = VersionOptionsVisibility(
                    showDownload = true,
                    showRevert = false,
                    showDelete = true,
                ),
                onDownloadClicked = {},
                onRevertClicked = {},
                onDeleteClicked = {},
            )
        }
    }
}

