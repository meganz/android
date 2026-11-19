package mega.privacy.android.feature.zipbrowser.presentation.extractall.view

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.test.weblate.WeblateSnackbarScreenshot
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.feature.zipbrowser.model.ZipExtractAllInfo
import mega.privacy.android.feature.zipbrowser.presentation.extractall.ZipExtractAllMessages
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllDestination
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllFailureReason
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllOutcome
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllRequest
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllResult
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllStopReason
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The failures dialog builds its text from the destination, the failure reason and the number of
 * failed names, so each of these selects a different golden.
 *
 * The sheet is rendered through [ZipExtractAllSheetContent], because a modal bottom sheet draws in
 * its own window. The snackbar goldens show the messages that [ZipExtractAllHost] shows in a
 * snackbar, which a static preview cannot animate in.
 */
class ZipExtractAllViewsScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipExtractAllSheetDefault() {
        AndroidThemeForPreviews {
            ZipExtractAllSheetContent(
                info = ZipExtractAllInfo(
                    archiveName = ARCHIVE_NAME,
                    fileCount = 24,
                    totalBytes = 13_000_000L,
                ),
                onExtractToDevice = {},
                onExtractToCloudDrive = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipExtractAllFailuresDamagedOnDevice() {
        FailuresDialog(
            destination = DEVICE,
            failedNames = listOf("clip.mov"),
            reason = ZipExtractAllFailureReason.Damaged,
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipExtractAllFailuresPasswordInCloudDrive() {
        FailuresDialog(
            destination = CLOUD_DRIVE,
            failedNames = listOf("contract.pdf", "budget.xlsx"),
            reason = ZipExtractAllFailureReason.PasswordProtected,
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipExtractAllFailuresUnsafe() {
        FailuresDialog(
            destination = DEVICE,
            failedNames = listOf("evil.sh", "passwd", "hosts", "profile"),
            reason = ZipExtractAllFailureReason.Unsafe,
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipExtractAllFailuresNotSaved() {
        FailuresDialog(
            destination = DEVICE,
            failedNames = listOf("photo.jpg"),
            reason = ZipExtractAllFailureReason.NotSaved,
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipExtractAllFailuresMixed() {
        FailuresDialog(
            destination = CLOUD_DRIVE,
            failedNames = listOf("a.mov", "b.pdf", "c.txt"),
            reason = ZipExtractAllFailureReason.Mixed,
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipExtractAllStoppedNoSpaceSnackbar() {
        StoppedSnackbar(ZipExtractAllStopReason.NotEnoughSpace)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipExtractAllStoppedUploadSnackbar() {
        StoppedSnackbar(ZipExtractAllStopReason.UploadNotStarted)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipExtractAllStoppedUnreadableSnackbar() {
        StoppedSnackbar(ZipExtractAllStopReason.Unreadable)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipExtractAllViewFilesUnavailableSnackbar() {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(
                snackbarText = stringResource(
                    sharedR.string.zip_browser_extract_all_view_files_unavailable
                ),
            )
        }
    }

    @Composable
    private fun FailuresDialog(
        destination: ZipExtractAllDestination,
        failedNames: List<String>,
        reason: ZipExtractAllFailureReason,
    ) {
        val outcome = ZipExtractAllOutcome.Finished(
            totalCount = 12,
            succeededCount = 12 - failedNames.size,
            failedNames = failedNames,
            failureReason = reason,
        )
        AndroidThemeForPreviews {
            ZipExtractAllFailuresDialog(
                result = ZipExtractAllResult(
                    request = ZipExtractAllRequest(
                        archivePath = "/storage/emulated/0/Download/$ARCHIVE_NAME",
                        archiveName = ARCHIVE_NAME,
                        destination = destination,
                    ),
                    outcome = outcome,
                ),
                outcome = outcome,
                onViewFiles = {},
                onDismiss = {},
            )
        }
    }

    @Composable
    private fun StoppedSnackbar(reason: ZipExtractAllStopReason) {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(
                snackbarText = ZipExtractAllMessages.stoppedText(LocalResources.current, reason),
            )
        }
    }

    private companion object {
        const val ARCHIVE_NAME = "Summer Trip.zip"
        val DEVICE = ZipExtractAllDestination.Device("content://tree/primary%3ADownload")
        val CLOUD_DRIVE = ZipExtractAllDestination.CloudDrive(NodeId(1L))
    }
}
