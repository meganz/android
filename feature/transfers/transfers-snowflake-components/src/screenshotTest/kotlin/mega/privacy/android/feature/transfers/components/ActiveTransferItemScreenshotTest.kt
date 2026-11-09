package mega.privacy.android.feature.transfers.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.icon.pack.R as IconPackR

/**
 * Screenshot tests for [ActiveTransferItem] and [CameraUploadsActiveTransferItem] at font scale 2,
 * the largest system font size, on a 411 dp wide phone. At this scale the file name and the
 * subtitle together are taller than 68 dp, which is the minimum height of each item.
 */
class ActiveTransferItemScreenshotTest {

    @PreviewTest
    @Preview(showBackground = true, fontScale = 2f, device = "spec:width=411dp,height=914dp")
    @Composable
    fun ActiveTransferItemMaximumFontScale() {
        AndroidThemeForPreviews {
            ActiveTransferItem(
                tag = 1,
                isDownload = true,
                fileTypeResId = IconPackR.drawable.ic_pdf_medium_solid,
                previewUri = null,
                fileName = FILE_NAME,
                progressPercentageString = PROGRESS_PERCENTAGE,
                progressSizeString = PROGRESS_SIZE,
                progress = 0.6f,
                speed = SPEED,
                isPaused = false,
                hasIssues = false,
                areTransfersPaused = false,
                enableSwipeToDismiss = true,
                onPlayPauseClicked = {},
                onSetToCancel = {},
            )
        }
    }

    @PreviewTest
    @Preview(showBackground = true, fontScale = 2f, device = "spec:width=411dp,height=914dp")
    @Composable
    fun CameraUploadsActiveTransferItemMaximumFontScale() {
        AndroidThemeForPreviews {
            CameraUploadsActiveTransferItem(
                tag = 1,
                fileTypeResId = IconPackR.drawable.ic_video_medium_solid,
                previewUri = null,
                fileName = FILE_NAME,
                progressPercentageString = PROGRESS_PERCENTAGE,
                progressSizeString = PROGRESS_SIZE,
                progress = 0.6f,
                speed = SPEED,
            )
        }
    }
}

private const val FILE_NAME = "Holiday photos.pdf"
private const val PROGRESS_PERCENTAGE = "60%"
private const val PROGRESS_SIZE = "6 MB of 10 MB"
private const val SPEED = "4.2 MB/s"
