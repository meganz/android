package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavKey
import kotlinx.collections.immutable.ImmutableList
import mega.android.core.ui.components.divider.StrongDivider
import mega.privacy.android.domain.entity.RegexPatternType
import mega.privacy.android.domain.entity.chat.LinkDetail
import mega.privacy.android.domain.entity.chat.messages.normal.TextLinkMessage
import mega.privacy.android.feature.chat.navigation.ACTION_OPEN_CHAT_LINK
import mega.privacy.android.feature.chat.room.model.ChatLinkPreview
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import mega.privacy.android.navigation.destination.ChatNavKey
import mega.privacy.android.navigation.destination.FileLinkNavKey
import mega.privacy.android.navigation.destination.FolderLinkNavKey

/**
 * Shows a text message that contains MEGA links, with a card below the text for each link whose
 * content has loaded.
 *
 * A tap on a card or on a link in the text opens the link in the app:
 * - If the content of the link has loaded, the row uses it. A folder link, a file link and an
 * available chat link go to [onNavigate]. A contact link goes to [onContactLinkClick].
 * - Else, a folder link or a file link goes to [onNavigate] with the destination of its type, so
 * that the user can open the link before its content loads.
 * - Else, the link opens as a URI, so that the deep-link handler of the app gets it.
 *
 * The row does not load the content of the links. The caller gives the loaded content in
 * [previews].
 *
 * @param item The message of the row.
 * @param message The text link message of [item].
 * @param links The links in the text of [message]. Only these parts of the text react to a tap.
 * @param previews The loaded content of the MEGA links of [message], in the order to show.
 * @param isSelectMode True if the chat room is in select mode.
 * @param isSelected True if the user selected the message.
 * @param senderAvatar The avatar to draw next to the message, or null to leave the avatar place
 * empty.
 * @param callbacks The actions of the row.
 * @param onNavigate Invoked with the destination of a link that the user tapped.
 * @param onContactLinkClick Invoked when the user taps a contact link whose content has loaded.
 * @param modifier [Modifier]
 * @param avatarAlignment Vertical alignment of [senderAvatar] next to the message.
 */
@Composable
fun TextLinkMessageRow(
    item: ChatMessageItem.UserMessageItem,
    message: TextLinkMessage,
    links: ImmutableList<String>,
    previews: ImmutableList<ChatLinkPreview>,
    isSelectMode: Boolean,
    isSelected: Boolean,
    senderAvatar: ChatSenderAvatar?,
    callbacks: ChatMessageRowCallbacks,
    onNavigate: (NavKey) -> Unit,
    onContactLinkClick: (ChatLinkPreview.Contact) -> Unit,
    modifier: Modifier = Modifier,
    avatarAlignment: Alignment.Vertical = Alignment.Bottom,
) {
    val openPreview: (ChatLinkPreview) -> Unit = { preview ->
        when (preview) {
            is ChatLinkPreview.Contact -> onContactLinkClick(preview)
            else -> previewNavKey(preview)?.let(onNavigate)
        }
    }
    ChatMessageRow(
        item = item,
        isSelectMode = isSelectMode,
        isSelected = isSelected,
        senderAvatar = senderAvatar,
        callbacks = callbacks,
        modifier = modifier,
        avatarAlignment = avatarAlignment,
    ) {
        MessageTextBubble(
            isMine = message.isMine,
            isNotSent = message.isNotSent(),
            text = message.content,
            isEdited = message.isEdited,
            links = links,
            onLinkClick = { link ->
                val preview = previews.firstOrNull { it.link.contains(link) }
                val navKey = message.links.firstOrNull { it.link.contains(link) }
                    ?.let(::linkDetailNavKey)
                when {
                    preview != null -> {
                        openPreview(preview)
                        null
                    }

                    navKey != null -> {
                        onNavigate(navKey)
                        null
                    }

                    else -> link
                }
            },
            subContent = if (previews.isEmpty()) {
                null
            } else {
                {
                    Column {
                        previews.forEachIndexed { index, preview ->
                            key(preview.link) {
                                ChatLinkPreviewCard(
                                    preview = preview,
                                    modifier = Modifier.messageClickable { openPreview(preview) },
                                )
                            }
                            if (index != previews.lastIndex) {
                                StrongDivider()
                            }
                        }
                    }
                }
            },
        )
    }
}

/**
 * The destination of a link whose content has loaded, or null if the link has no destination.
 * A chat link that is not available has no destination, because the chat cannot open.
 */
internal fun previewNavKey(preview: ChatLinkPreview): NavKey? = when (preview) {
    is ChatLinkPreview.Folder -> FolderLinkNavKey(preview.link)
    is ChatLinkPreview.File -> FileLinkNavKey(preview.link)
    is ChatLinkPreview.Chat -> if (preview.isAvailable) {
        ChatNavKey(chatId = preview.chatId, action = ACTION_OPEN_CHAT_LINK, link = preview.link)
    } else {
        null
    }

    is ChatLinkPreview.Contact -> null
}

/**
 * The destination of a link that the app can open before its content loads, or null if the type
 * of the link needs its content.
 */
internal fun linkDetailNavKey(linkDetail: LinkDetail): NavKey? = when (linkDetail.type) {
    RegexPatternType.FILE_LINK -> FileLinkNavKey(linkDetail.link)
    RegexPatternType.FOLDER_LINK -> FolderLinkNavKey(linkDetail.link)
    else -> null
}
