package mega.privacy.android.feature.chat.components.message.richlink

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.preview.BooleanProvider
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.feature.chat.components.ChatBubble
import mega.privacy.android.feature.chat.components.message.text.MessageText
import mega.privacy.android.icon.pack.R as iconPackR

/**
 * Chat message that contains a link with a preview.
 *
 * The bubble shows the [title] and the message text, and below them a [RichLinkContentView]
 * with the preview of the link. A tap on a link in the message text opens that link (see
 * [MessageText]). A tap on the preview card is not handled here, because the message container
 * also uses taps to select messages. The caller adds the tap to [modifier].
 *
 * @param isMine True when the message was sent by the current user.
 * @param title Title of the linked page.
 * @param contentTitle Title of the linked content in the preview card.
 * @param contentDescription Description of the linked content in the preview card.
 * @param content Raw message text that contains the link and the format tags.
 * @param links Links found in [content], for example URLs, emails or phone numbers.
 * @param editedIndicator Label that shows the message was edited, for example "(edited)", or
 * null if the message was not edited.
 * @param host Host of the link, for example "mega.io".
 * @param image Coil model of the content image, or null to show no image.
 * @param icon Coil model of the site icon, or null to show no icon.
 * @param modifier [Modifier]
 * @param interactionEnabled True to enable the tap on links and the long click.
 * @param onLinkClicked Invoked with the tapped link in the message text. Returns the link to
 * open, or null to not open a link.
 * @param onLongClick Invoked on a long click on the message text.
 */
@Composable
fun ChatRichLinkMessage(
    isMine: Boolean,
    title: String,
    contentTitle: String,
    contentDescription: String,
    content: String,
    links: List<String>,
    editedIndicator: String?,
    host: String,
    image: Any?,
    icon: Any?,
    modifier: Modifier = Modifier,
    interactionEnabled: Boolean = true,
    onLinkClicked: (String) -> String? = { it },
    onLongClick: () -> Unit = {},
) {
    ChatBubble(
        isMine = isMine,
        modifier = modifier,
        subContent = {
            RichLinkContentView(
                contentTitle = contentTitle,
                contentDescription = contentDescription,
                host = host,
                image = image,
                icon = icon,
            )
        },
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MegaText(
                text = title,
                textColor = if (isMine) TextColor.Inverse else TextColor.Primary,
                style = AppTheme.typography.titleSmall,
            )
            MessageText(
                message = content,
                editedIndicator = editedIndicator,
                links = links,
                interactionEnabled = interactionEnabled,
                onLinkClicked = onLinkClicked,
                onLongClick = onLongClick,
                style = AppTheme.typography.bodySmall,
            )
        }
    }
}

@CombinedThemePreviews
@Composable
private fun ChatRichLinkMessagePreview(
    @PreviewParameter(BooleanProvider::class) isMine: Boolean,
) {
    AndroidThemeForPreviews {
        ChatRichLinkMessage(
            isMine = isMine,
            title = "MEGA",
            contentTitle = "MEGA: Protect your Online Privacy",
            contentDescription = "MEGA provides free cloud storage with convenient and powerful always-on privacy.",
            content = "https://mega.io",
            links = listOf("https://mega.io"),
            editedIndicator = null,
            host = "mega.io",
            image = iconPackR.drawable.ic_mega_medium_regular_solid,
            icon = iconPackR.drawable.ic_mega_medium_regular_outline,
        )
    }
}
