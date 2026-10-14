package mega.privacy.android.feature.chat.components.message.file

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.preview.BooleanProvider
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.icon.pack.R as iconPackR

/**
 * Chat message for a file attachment, with or without a preview.
 *
 * When [preview] loads, the message shows the image, limited to 212 dp on each side. When
 * [duration] is not null, a play overlay with the duration covers the image. While [preview]
 * loads, when it fails, or when it is null, the message shows the file type icon, the name and
 * the size.
 *
 * @param isMine True when the message was sent by the current user.
 * @param fileTypeResId Drawable resource of the file type icon, or null to show no icon.
 * @param preview Coil model of the preview image, for example a file Uri, or null when there is
 * no preview.
 * @param duration Formatted duration when the file can be played, or null otherwise.
 * @param modifier [Modifier]
 * @param loadProgress Load progress from 0 to 1, or null when the file is loaded.
 * @param fileName Name of the file.
 * @param fileSize Formatted size of the file. It can also be a status text, for example while
 * the file uploads.
 * @param pausedTransfersWarning Warning text to show below the message when transfers are paused,
 * or null to show no warning.
 * @param previewContentDescription Content description of the preview image, or null to not
 * announce it.
 * @param playContentDescription Content description of the play icon, or null to not announce it.
 */
@Composable
fun FileMessageView(
    isMine: Boolean,
    @DrawableRes fileTypeResId: Int?,
    preview: Any?,
    duration: String?,
    modifier: Modifier = Modifier,
    loadProgress: Float? = null,
    fileName: String = "",
    fileSize: String = "",
    pausedTransfersWarning: String? = null,
    previewContentDescription: String? = null,
    playContentDescription: String? = null,
) {
    val noPreviewContent: @Composable () -> Unit = {
        FileNoPreviewMessageView(
            isMine = isMine,
            fileTypeResId = fileTypeResId,
            fileName = fileName,
            fileSize = fileSize,
        )
    }

    Column {
        FileContainerMessageView(
            modifier = modifier,
            loadProgress = loadProgress,
        ) {
            if (preview != null) {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .crossfade(true)
                        .data(preview)
                        .build(),
                    contentDescription = previewContentDescription,
                    contentScale = ContentScale.Inside,
                    loading = { noPreviewContent() },
                    error = { noPreviewContent() },
                    success = {
                        val intrinsicSize = it.painter.intrinsicSize
                        val previewModifier = Modifier
                            .sizeIn(
                                maxWidth = MAX_PREVIEW_SIZE.coerceAtMostPixels(intrinsicSize.width),
                                maxHeight = MAX_PREVIEW_SIZE.coerceAtMostPixels(intrinsicSize.height),
                            )
                            .aspectRatio(intrinsicSize.aspectRatio())
                        Image(
                            painter = it.painter,
                            contentDescription = previewContentDescription,
                            contentScale = ContentScale.Inside,
                            modifier = previewModifier.testTag(FILE_MESSAGE_VIEW_PREVIEW_IMAGE_TAG),
                        )
                        duration?.let { duration ->
                            PlayPreviewOverlay(
                                duration = duration,
                                playContentDescription = playContentDescription,
                                modifier = previewModifier,
                            )
                        }
                    },
                )
            } else {
                noPreviewContent()
            }
        }

        pausedTransfersWarning?.let {
            MegaText(
                text = it,
                style = AppTheme.typography.bodySmall,
                textColor = TextColor.Primary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .testTag(FILE_MESSAGE_VIEW_PAUSED_TRANSFERS_WARNING_TAG),
            )
        }
    }
}

@Composable
private fun Dp.coerceAtMostPixels(pixels: Float): Dp {
    val density = LocalDensity.current
    return if (pixels.isFinite()) {
        coerceAtMost(with(density) { pixels.toDp() })
    } else {
        this
    }
}

/**
 * Width to height ratio of the size, or 1 when the ratio is not a usable number.
 */
internal fun Size.aspectRatio(): Float =
    (width / height).takeIf { it.isFinite() && it > 0f } ?: 1f

@CombinedThemePreviews
@Composable
private fun FileMessageViewPreview(
    @PreviewParameter(BooleanProvider::class) isMine: Boolean,
) {
    AndroidThemeForPreviews {
        FileMessageView(
            isMine = isMine,
            fileTypeResId = iconPackR.drawable.ic_pdf_medium_solid,
            preview = null,
            duration = null,
            loadProgress = 0.6f.takeIf { isMine },
            fileName = "Hello.pdf",
            fileSize = "30 MB",
            pausedTransfersWarning = "Transfers paused. Tap to resume.".takeIf { isMine },
        )
    }
}

private val MAX_PREVIEW_SIZE = 212.dp

/**
 * Test tag for the preview image of a file message.
 */
const val FILE_MESSAGE_VIEW_PREVIEW_IMAGE_TAG = "chat_file_preview_message_view:image"

/**
 * Test tag for the paused transfers warning below a file message.
 */
const val FILE_MESSAGE_VIEW_PAUSED_TRANSFERS_WARNING_TAG =
    "chat_file_message_view:paused_transfers_warning"
