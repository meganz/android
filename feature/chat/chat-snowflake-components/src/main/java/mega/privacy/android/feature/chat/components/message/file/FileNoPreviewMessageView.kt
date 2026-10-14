package mega.privacy.android.feature.chat.components.message.file

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.icon.pack.R as iconPackR

/**
 * Content of a file message when the file has no preview: a file type icon, the file name and the
 * file size.
 *
 * Own messages use the primary brand colour and other messages use a surface colour.
 *
 * @param isMine True when the message was sent by the current user.
 * @param fileTypeResId Drawable resource of the file type icon, or null to show no icon.
 * @param modifier [Modifier]
 * @param fileName Name of the file.
 * @param fileSize Formatted size of the file. It can also be a status text, for example while
 * the file uploads.
 */
@Composable
internal fun FileNoPreviewMessageView(
    isMine: Boolean,
    @DrawableRes fileTypeResId: Int?,
    modifier: Modifier = Modifier,
    fileName: String = "",
    fileSize: String = "",
) {
    Row(
        modifier = modifier
            .background(
                color = if (isMine) DSTokens.colors.button.primary else DSTokens.colors.background.surface2,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FileIcon(fileTypeResId = fileTypeResId, isMine = isMine)
        Column {
            MegaText(
                text = fileName,
                style = AppTheme.typography.bodyLarge,
                textColor = if (isMine) TextColor.Inverse else TextColor.Primary,
                overflow = TextOverflow.MiddleEllipsis,
                maxLines = 1,
                modifier = Modifier
                    .widthIn(max = 184.dp)
                    .testTag(FILE_MESSAGE_VIEW_FILE_NAME_TAG),
            )
            MegaText(
                text = fileSize,
                style = AppTheme.typography.bodySmall,
                textColor = if (isMine) TextColor.Inverse else TextColor.Primary,
                modifier = Modifier.testTag(FILE_MESSAGE_VIEW_FILE_SIZE_TAG),
            )
        }
    }
}

@Composable
private fun FileIcon(
    @DrawableRes fileTypeResId: Int?,
    isMine: Boolean,
) = Box(
    modifier = Modifier.size(48.dp),
    contentAlignment = Alignment.Center,
) {
    fileTypeResId?.let {
        MegaIcon(
            painter = painterResource(id = it),
            tint = if (isMine) IconColor.Inverse else IconColor.Primary,
            modifier = Modifier.testTag(FILE_MESSAGE_VIEW_FILE_TYPE_ICON_TAG),
        )
    }
}

@CombinedThemePreviews
@Composable
private fun FileNoPreviewMessageViewPreview(
    @PreviewParameter(NoPreviewPreviewProvider::class) params: NoPreviewPreviewParams,
) {
    AndroidThemeForPreviews {
        FileContainerMessageView(
            modifier = Modifier.padding(12.dp),
            loadProgress = params.loadProgress,
        ) {
            FileNoPreviewMessageView(
                isMine = params.isMine,
                fileTypeResId = iconPackR.drawable.ic_pdf_medium_solid,
                fileName = params.fileName,
                fileSize = "30 MB",
            )
        }
    }
}

private data class NoPreviewPreviewParams(
    val isMine: Boolean,
    val loadProgress: Float?,
    val fileName: String,
)

private class NoPreviewPreviewProvider : PreviewParameterProvider<NoPreviewPreviewParams> {
    override val values = listOf(true, false).flatMap { isMine ->
        listOf(
            NoPreviewPreviewParams(
                isMine = isMine,
                loadProgress = null,
                fileName = "This is a very very very long file name.pdf",
            ),
            NoPreviewPreviewParams(
                isMine = isMine,
                loadProgress = null,
                fileName = "hello.pdf",
            ),
            NoPreviewPreviewParams(
                isMine = isMine,
                loadProgress = 0.6f,
                fileName = "long long long file name.pdf",
            ),
        )
    }.asSequence()
}

/**
 * Test tag for the file name of a file message.
 */
const val FILE_MESSAGE_VIEW_FILE_NAME_TAG = "chat_file_message_view:file_name_text"

/**
 * Test tag for the file size of a file message.
 */
const val FILE_MESSAGE_VIEW_FILE_SIZE_TAG = "chat_file_message_view:file_size_text"

/**
 * Test tag for the file type icon of a file message.
 */
const val FILE_MESSAGE_VIEW_FILE_TYPE_ICON_TAG = "chat_file_message_view:file_type_icon"
