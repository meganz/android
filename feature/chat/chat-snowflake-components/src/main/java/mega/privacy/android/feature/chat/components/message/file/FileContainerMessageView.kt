package mega.privacy.android.feature.chat.components.message.file

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.indicators.ProgressBarIndicator
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.tokens.theme.DSTokens

/**
 * Rounded container for the content of a file message.
 *
 * While [loadProgress] is less than 1, a translucent overlay and a linear progress bar cover the
 * content.
 *
 * @param loadProgress Load progress from 0 to 1, or null when the file is loaded.
 * @param modifier [Modifier]
 * @param content Content of the container: a [FileNoPreviewMessageView] or the file preview.
 */
@Composable
internal fun FileContainerMessageView(
    loadProgress: Float?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.clip(RoundedCornerShape(12.dp))) {
        Box(
            modifier = Modifier
                .background(DSTokens.colors.background.surface2)
                .testTag(FILE_MESSAGE_VIEW_ROOT_TAG),
        ) {
            content()
        }

        if ((loadProgress ?: 1f) < 1f) {
            Box(modifier = Modifier.matchParentSize()) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(DSTokens.colors.background.pageBackground.copy(alpha = 0.5f))
                        .testTag(FILE_MESSAGE_VIEW_OVERLAY_TAG),
                )
                ProgressBarIndicator(
                    progressPercentage = (loadProgress ?: 0f) * 100f,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .testTag(FILE_MESSAGE_VIEW_PROGRESS_TAG),
                )
            }
        }
    }
}

/**
 * Checks how the overlay fits content of different intrinsic sizes.
 */
@CombinedThemePreviews
@Composable
private fun FileContainerMessageViewPreview(
    @PreviewParameter(PreviewContainerProvider::class) params: PreviewContainerParams,
) {
    AndroidThemeForPreviews {
        val painter = rememberVectorPainter(image = diamondImage(params.width, params.height))
        FileContainerMessageView(
            modifier = Modifier.padding(12.dp),
            loadProgress = params.progress,
        ) {
            Image(
                painter = painter,
                contentDescription = null,
                contentScale = ContentScale.Inside,
            )
        }
    }
}

private class PreviewContainerProvider : PreviewParameterProvider<PreviewContainerParams> {
    override val values = listOf(1f, 0.6f).flatMap {
        listOf(
            PreviewContainerParams(60.dp, 50.dp, it),
            PreviewContainerParams(212.dp, 212.dp, it),
            PreviewContainerParams(212.dp, 412.dp, it),
        )
    }.asSequence()
}

private data class PreviewContainerParams(val width: Dp, val height: Dp, val progress: Float)

private fun diamondImage(width: Dp, height: Dp) = ImageVector.Builder(
    defaultWidth = width,
    defaultHeight = height,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    addPath(
        pathData = listOf(
            PathNode.MoveTo(0f, 12f),
            PathNode.LineTo(12f, 0f),
            PathNode.LineTo(24f, 12f),
            PathNode.LineTo(12f, 24f),
            PathNode.Close,
        ),
        fill = SolidColor(Color.Red),
    )
}.build()

/**
 * Test tag for the content box of a file message.
 */
const val FILE_MESSAGE_VIEW_ROOT_TAG = "chat_file_message_view:root_view"

/**
 * Test tag for the load overlay of a file message.
 */
const val FILE_MESSAGE_VIEW_OVERLAY_TAG = "chat_file_preview_message_view:overlay"

/**
 * Test tag for the load progress bar of a file message.
 */
const val FILE_MESSAGE_VIEW_PROGRESS_TAG = "chat_file_preview_message_view:progress"
