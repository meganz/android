package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.preview.BooleanProvider
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Shows the header at the start of the chat history, above the oldest message. A chat tells the
 * user that the messages are encrypted. A note to self chat tells the user what the chat is for.
 *
 * @param isNoteToSelf True if the chat is the note to self chat of the user.
 * @param title Title of the chat, or null to show no title. The row ignores it in a note to self
 * chat.
 * @param subtitle Text below [title], for example the date and time of a scheduled meeting, or
 * null to show no subtitle.
 * @param infoText Paragraph below the title of a chat.
 * @param confidentialityTitle Title of the paragraph about confidentiality.
 * @param confidentialityText Paragraph about confidentiality.
 * @param authenticityTitle Title of the paragraph about authenticity.
 * @param authenticityText Paragraph about authenticity.
 * @param modifier [Modifier]
 */
@Composable
fun FirstMessageHeaderRow(
    isNoteToSelf: Boolean,
    title: String?,
    subtitle: String?,
    infoText: String,
    confidentialityTitle: String,
    confidentialityText: String,
    authenticityTitle: String,
    authenticityText: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .padding(start = 72.dp, top = 40.dp, end = 24.dp)
            .testTag(FIRST_MESSAGE_HEADER_ROW_TAG),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        if (isNoteToSelf) {
            Column {
                SubtitleWithIcon(
                    subtitle = stringResource(sharedR.string.chat_note_to_self_chat_first_message_header),
                    icon = IconPack.Medium.Thin.Outline.FileText,
                )
                Paragraph(
                    text = stringResource(sharedR.string.chat_note_to_self_chat_first_message_header_paragraph),
                )
            }
        } else {
            title?.let {
                Column {
                    MegaText(
                        text = it,
                        textColor = TextColor.Primary,
                        style = AppTheme.typography.titleMedium,
                        modifier = Modifier.testTag(FIRST_MESSAGE_HEADER_ROW_TITLE_TAG),
                    )
                    subtitle?.let { subtitle ->
                        MegaText(
                            text = subtitle,
                            textColor = TextColor.Secondary,
                            style = AppTheme.typography.bodyMedium,
                            modifier = Modifier.testTag(FIRST_MESSAGE_HEADER_ROW_SUBTITLE_TAG),
                        )
                    }
                }
            }
            Paragraph(text = infoText)
            Column {
                SubtitleWithIcon(
                    subtitle = confidentialityTitle,
                    icon = IconPack.Medium.Thin.Outline.Lock,
                )
                Paragraph(text = confidentialityText)
            }
            Column {
                SubtitleWithIcon(
                    subtitle = authenticityTitle,
                    icon = IconPack.Medium.Thin.Outline.CheckCircle,
                )
                Paragraph(text = authenticityText)
            }
        }
    }
}

@Composable
private fun SubtitleWithIcon(
    subtitle: String,
    icon: ImageVector,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        MegaIcon(
            painter = rememberVectorPainter(icon),
            tint = IconColor.Primary,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
        MegaText(
            text = subtitle,
            textColor = TextColor.Primary,
            style = AppTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun Paragraph(text: String) {
    MegaText(
        text = text,
        textColor = TextColor.Secondary,
        style = AppTheme.typography.titleSmall,
    )
}

@CombinedThemePreviews
@Composable
private fun FirstMessageHeaderRowPreview(
    @PreviewParameter(BooleanProvider::class) isNoteToSelf: Boolean,
) {
    AndroidThemeForPreviews {
        FirstMessageHeaderRow(
            isNoteToSelf = isNoteToSelf,
            title = "Book club",
            subtitle = null,
            infoText = "MEGA protects your communications with our zero-knowledge encryption system providing essential safety assurances:",
            confidentialityTitle = "Confidentiality",
            confidentialityText = "Only the author and intended recipients are able to decipher and read the content.",
            authenticityTitle = "Authenticity",
            authenticityText = "The system ensures that the data received is from the sender displayed, and its content has not been manipulated during transit.",
        )
    }
}

/**
 * Test tag for the header at the start of the chat history.
 */
const val FIRST_MESSAGE_HEADER_ROW_TAG = "first_message_header_row"

/**
 * Test tag for the chat title in the header at the start of the chat history.
 */
const val FIRST_MESSAGE_HEADER_ROW_TITLE_TAG = "first_message_header_row:title"

/**
 * Test tag for the subtitle in the header at the start of the chat history.
 */
const val FIRST_MESSAGE_HEADER_ROW_SUBTITLE_TAG = "first_message_header_row:subtitle"
