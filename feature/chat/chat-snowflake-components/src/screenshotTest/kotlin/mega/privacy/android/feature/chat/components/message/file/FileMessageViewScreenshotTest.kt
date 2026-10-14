package mega.privacy.android.feature.chat.components.message.file

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.icon.pack.R as iconPackR

/**
 * Screenshot tests for [FileMessageView] and its parts, covering own and other messages, files
 * without a preview, image and video previews, and load progress.
 *
 * While a preview loads or when it fails, the message shows the no-preview content. The file
 * goldens already cover that content, and the unit tests check that the message uses it in those
 * states, so no golden is recorded for them.
 *
 * Coil does not load images in preview rendering, so a preview handler supplies the result of
 * each preview request. A loaded preview looks the same for own and other messages, so only one
 * image golden is recorded.
 */
@OptIn(ExperimentalCoilApi::class)
class FileMessageViewScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FileMessageViewFileMine() {
        FileMessage(isMine = true)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FileMessageViewFileOther() {
        FileMessage(isMine = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FileMessageViewFileLongName() {
        FileMessage(
            isMine = false,
            fileName = "This is a very very very long file name that does not fit.pdf",
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FileMessageViewFileUploadingWithPausedWarning() {
        FileMessage(
            isMine = true,
            loadProgress = 0.6f,
            fileSize = "Uploading",
            pausedTransfersWarning = "Transfers paused. Tap to resume.",
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FileMessageViewImage() {
        FileMessage(isMine = true, previewHandler = successHandler)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FileMessageViewImageUploading() {
        FileMessage(isMine = true, loadProgress = 0.4f, previewHandler = successHandler)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FileMessageViewVideoWithDuration() {
        FileMessage(
            isMine = false,
            fileName = "Holiday.mp4",
            duration = "01:34",
            previewHandler = successHandler,
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PlayPreviewOverlayDefault() {
        AndroidThemeForPreviews {
            PlayPreviewOverlay(
                duration = "1:02:05",
                modifier = Modifier.size(212.dp),
            )
        }
    }

    @Composable
    private fun FileMessage(
        isMine: Boolean,
        fileName: String = "Hello.pdf",
        fileSize: String = "30 MB",
        duration: String? = null,
        loadProgress: Float? = null,
        pausedTransfersWarning: String? = null,
        previewHandler: AsyncImagePreviewHandler? = null,
    ) {
        AndroidThemeForPreviews {
            CompositionLocalProvider(
                LocalAsyncImagePreviewHandler provides (previewHandler ?: AsyncImagePreviewHandler.Default),
            ) {
                Box(modifier = Modifier.padding(12.dp)) {
                    FileMessageView(
                        isMine = isMine,
                        fileTypeResId = iconPackR.drawable.ic_pdf_medium_solid,
                        preview = PREVIEW_MODEL.takeIf { previewHandler != null },
                        duration = duration,
                        loadProgress = loadProgress,
                        fileName = fileName,
                        fileSize = fileSize,
                        pausedTransfersWarning = pausedTransfersWarning,
                    )
                }
            }
        }
    }

    private val successHandler = AsyncImagePreviewHandler { gradientBitmap().asImage() }

    private fun gradientBitmap(): Bitmap =
        Bitmap.createBitmap(600, 400, Bitmap.Config.ARGB_8888).apply {
            Canvas(this).drawPaint(
                Paint().apply {
                    shader = LinearGradient(
                        0f,
                        0f,
                        600f,
                        400f,
                        0xFF2BA6DE.toInt(),
                        0xFFF2C94C.toInt(),
                        Shader.TileMode.CLAMP,
                    )
                },
            )
        }

    private companion object {
        const val PREVIEW_MODEL = "file:///preview.jpg"
    }
}
