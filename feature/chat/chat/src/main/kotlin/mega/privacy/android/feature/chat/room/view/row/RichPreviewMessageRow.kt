package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.extensions.showAutoDurationSnackbar
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.RichPreview
import mega.privacy.android.domain.entity.chat.messages.meta.ChatRichPreviewInfo
import mega.privacy.android.domain.entity.chat.messages.meta.RichPreviewMessage
import mega.privacy.android.feature.chat.components.ChatBubble
import mega.privacy.android.feature.chat.components.message.richlink.ChatRichLinkMessage
import mega.privacy.android.feature.chat.components.message.text.MessageText
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import timber.log.Timber
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Shows a text message that has a rich preview of a website link: the text, and below it a card
 * with the title, the description, the image and the domain of the website.
 *
 * A tap on the message opens the link of the preview, but only when it is an http or https link
 * (see [richPreviewLinkOrNull]). A tap on a link in the text opens that link as a URI. If no app
 * can open a link, the row shows a snackbar. A message without a loaded preview shows only the
 * text.
 *
 * @param item The message of the row.
 * @param message The rich preview message of [item].
 * @param links The links in the text of [message]. Only these parts of the text react to a tap.
 * @param isSelectMode True if the chat room is in select mode.
 * @param isSelected True if the user selected the message.
 * @param senderAvatar The avatar to draw next to the message, or null to leave the avatar place
 * empty.
 * @param callbacks The actions of the row.
 * @param modifier [Modifier]
 * @param avatarAlignment Vertical alignment of [senderAvatar] next to the message.
 */
@Composable
fun RichPreviewMessageRow(
    item: ChatMessageItem.UserMessageItem,
    message: RichPreviewMessage,
    links: ImmutableList<String>,
    isSelectMode: Boolean,
    isSelected: Boolean,
    senderAvatar: ChatSenderAvatar?,
    callbacks: ChatMessageRowCallbacks,
    modifier: Modifier = Modifier,
    avatarAlignment: Alignment.Vertical = Alignment.Bottom,
) {
    ChatMessageRow(
        item = item,
        isSelectMode = isSelectMode,
        isSelected = isSelected,
        senderAvatar = senderAvatar,
        callbacks = callbacks,
        modifier = modifier,
        avatarAlignment = avatarAlignment,
    ) {
        val preview = message.chatRichPreviewInfo
        if (preview == null) {
            ChatBubble(isMine = message.isMine, modifier = Modifier.messageClickable {}) {
                MessageText(
                    message = message.content,
                    isEdited = message.isEdited,
                    links = links,
                    interactionEnabled = interactionEnabled && !message.isNotSent(),
                    onLinkClicked = { it },
                    onLongClick = { onMessageLongClick() },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        } else {
            RichPreviewContent(message = message, preview = preview, links = links)
        }
    }
}

@Composable
private fun ChatMessageRowContentScope.RichPreviewContent(
    message: RichPreviewMessage,
    preview: ChatRichPreviewInfo,
    links: ImmutableList<String>,
) {
    val uriHandler = LocalUriHandler.current
    val snackbarHostState = LocalSnackBarHostState.current
    val failureMessage =
        stringResource(sharedR.string.chat_click_link_in_message_intent_not_available)
    val coroutineScope = rememberCoroutineScope()
    val image = remember(preview.image) { decodeBase64Image(preview.image) }
    val icon = remember(preview.icon) { decodeBase64Image(preview.icon) }

    ChatRichLinkMessage(
        isMine = message.isMine,
        title = preview.title,
        contentTitle = preview.title,
        contentDescription = preview.description,
        content = message.content,
        links = links,
        isEdited = message.isEdited,
        host = preview.domainName,
        image = image,
        icon = icon,
        modifier = Modifier.messageClickable {
            richPreviewLinkOrNull(preview.url)?.let { link ->
                runCatching { uriHandler.openUri(link) }.onFailure {
                    coroutineScope.launch {
                        snackbarHostState?.showAutoDurationSnackbar(failureMessage)
                    }
                }
            }
        },
        interactionEnabled = interactionEnabled && !message.isNotSent(),
        onLinkClicked = { it },
        onLongClick = { onMessageLongClick() },
    )
}

/**
 * Returns the link of a rich preview card only when it uses the http or https scheme.
 *
 * The sender's client writes the preview link, and the card shows only the domain, so the user
 * cannot see the scheme before a tap. A link with another scheme must not open, because it can
 * start a phone call, open a store page or start another app. The scheme check ignores case, and
 * the returned link has a lower case scheme, so that a browser can open it.
 *
 * @param url The link of the rich preview.
 * @return The link to open, or null if the link must not open.
 */
internal fun richPreviewLinkOrNull(url: String?): String? {
    val scheme = url?.let { URI_SCHEME_REGEX.find(it)?.groupValues?.get(1) }
    val lowerCaseScheme = scheme?.lowercase()
    if (url == null || lowerCaseScheme !in HTTP_SCHEMES) {
        Timber.w("Rejected a rich preview link that does not use http or https")
        return null
    }
    return lowerCaseScheme + url.substring(scheme.orEmpty().length)
}

@CombinedThemePreviews
@Composable
private fun RichPreviewMessageRowPreview() {
    AndroidThemeForPreviews {
        val message = RichPreviewMessage(
            chatId = 1L,
            msgId = 2L,
            time = 0L,
            isDeletable = true,
            isEditable = false,
            isMine = false,
            userHandle = 3L,
            reactions = emptyList(),
            status = ChatMessageStatus.SEEN,
            content = "See https://mega.io",
            rowId = 4L,
            chatRichPreviewInfo = RichPreview(
                title = "MEGA",
                description = "MEGA provides free cloud storage.",
                image = null,
                imageFormat = null,
                icon = null,
                iconFormat = null,
                url = "https://mega.io",
                domainName = "mega.io",
            ),
            isEdited = false,
        )
        RichPreviewMessageRow(
            item = ChatMessageItem.UserMessageItem(
                message = message,
                reactions = persistentListOf(),
                showsForwardIcon = true,
            ),
            message = message,
            links = persistentListOf("https://mega.io"),
            isSelectMode = false,
            isSelected = false,
            senderAvatar = ChatSenderAvatar(name = "Ann", imageFilePath = null, color = null),
            callbacks = ChatMessageRowCallbacks(
                onLongClick = {},
                onSelectionChanged = { _, _ -> },
                onForwardClick = {},
                onNotSentClick = {},
                onReactionClick = { _, _ -> },
                onReactionLongClick = { _, _ -> },
                onMoreReactionsClick = {},
            ),
        )
    }
}

private val URI_SCHEME_REGEX = Regex("^([A-Za-z][A-Za-z0-9+.-]*):")
private val HTTP_SCHEMES = setOf("http", "https")
