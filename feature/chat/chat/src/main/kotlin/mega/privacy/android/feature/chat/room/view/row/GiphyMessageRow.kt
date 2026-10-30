package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.Giphy
import mega.privacy.android.domain.entity.chat.messages.meta.ChatGifInfo
import mega.privacy.android.domain.entity.chat.messages.meta.GiphyMessage
import mega.privacy.android.feature.chat.components.message.giphy.GiphyMessagePlaceHolder
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar

/**
 * Shows a giphy message.
 *
 * A giphy whose webp file is smaller than 4 MB plays when the row shows. A larger giphy shows a
 * GIF icon, and the first tap plays it, so that the app does not download large files without a
 * user action. When the giphy plays, a tap opens it full screen with [onGiphyClick]. If the giphy
 * fails to load, the row shows the GIF icon again, and a tap tries again.
 *
 * The row loads only sources on the MEGA Giphy endpoint, because the sender's client writes the
 * source. A message with another source shows the GIF icon and does not react to a tap.
 *
 * @param item The message of the row.
 * @param message The giphy message of [item].
 * @param isSelectMode True if the chat room is in select mode.
 * @param isSelected True if the user selected the message.
 * @param senderAvatar The avatar to draw next to the message, or null to leave the avatar place
 * empty.
 * @param callbacks The actions of the row.
 * @param onGiphyClick Invoked with the URL of the giphy on the MEGA Giphy endpoint and the title
 * of the giphy, to show the giphy full screen.
 * @param modifier [Modifier]
 * @param avatarAlignment Vertical alignment of [senderAvatar] next to the message.
 */
@Composable
fun GiphyMessageRow(
    item: ChatMessageItem.UserMessageItem,
    message: GiphyMessage,
    isSelectMode: Boolean,
    isSelected: Boolean,
    senderAvatar: ChatSenderAvatar?,
    callbacks: ChatMessageRowCallbacks,
    onGiphyClick: (imageUrl: String, title: String?) -> Unit,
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
        message.chatGifInfo?.let { gif ->
            GiphyMessageContent(gif = gif, onGiphyClick = onGiphyClick)
        }
    }
}

@Composable
private fun ChatMessageRowContentScope.GiphyMessageContent(
    gif: ChatGifInfo,
    onGiphyClick: (imageUrl: String, title: String?) -> Unit,
) {
    val (width, height) = remember(gif.width, gif.height) {
        calculateGiphyDisplaySize(width = gif.width, height = gif.height)
    }
    val url = remember(gif.webpSrc) { giphyUrlOrNull(gif.webpSrc) }
    var autoPlay by rememberSaveable(url) { mutableStateOf(gif.webpSize < MAX_AUTO_PLAY_SIZE_BYTES) }
    var isLoaded by remember(url) { mutableStateOf(false) }
    val isPlaying = url != null && autoPlay

    Box(
        modifier = Modifier
            .size(width = width.dp, height = height.dp)
            .clip(RoundedCornerShape(12.dp))
            .messageClickable {
                when {
                    url == null -> Unit
                    !autoPlay -> autoPlay = true
                    else -> onGiphyClick(url, gif.title)
                }
            }
            .testTag(GIPHY_MESSAGE_ROW_TAG),
    ) {
        // The placeholder is below the image, so that the image covers it from its first frame.
        if (!isPlaying || !isLoaded) {
            GiphyMessagePlaceHolder(
                width = width.dp,
                height = height.dp,
                isLoading = isPlaying,
            )
        }
        if (isPlaying) {
            AsyncImage(
                model = url,
                contentDescription = gif.title,
                contentScale = ContentScale.Crop,
                onState = { state ->
                    isLoaded = state is AsyncImagePainter.State.Success
                    if (state is AsyncImagePainter.State.Error) autoPlay = false
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(GIPHY_MESSAGE_ROW_IMAGE_TAG),
            )
        }
    }
}

@CombinedThemePreviews
@Composable
private fun GiphyMessageRowPreview() {
    AndroidThemeForPreviews {
        val message = GiphyMessage(
            chatId = 1L,
            msgId = 2L,
            time = 0L,
            isDeletable = true,
            isEditable = false,
            isMine = false,
            userHandle = 3L,
            reactions = emptyList(),
            status = ChatMessageStatus.SEEN,
            content = null,
            rowId = 4L,
            chatGifInfo = Giphy(
                mp4Src = null,
                webpSrc = "giphy://media/abc/200.webp",
                title = "Cat",
                mp4Size = 0,
                webpSize = 5 * 1024 * 1024,
                width = 200,
                height = 150,
            ),
        )
        GiphyMessageRow(
            item = ChatMessageItem.UserMessageItem(
                message = message,
                reactions = persistentListOf(),
                showsForwardIcon = true,
            ),
            message = message,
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
            onGiphyClick = { _, _ -> },
        )
    }
}

private const val MAX_AUTO_PLAY_SIZE_BYTES = 4 * 1024 * 1024

/**
 * Test tag for the giphy of a giphy message row.
 */
const val GIPHY_MESSAGE_ROW_TAG = "giphy_message_row:giphy"

/**
 * Test tag for the image of a giphy message row while the giphy plays.
 */
const val GIPHY_MESSAGE_ROW_IMAGE_TAG = "giphy_message_row:image"
