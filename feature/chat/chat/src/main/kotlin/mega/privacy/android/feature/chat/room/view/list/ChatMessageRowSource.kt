package mega.privacy.android.feature.chat.room.view.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.navigation3.runtime.NavKey
import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.PendingAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.VoiceClipMessage
import mega.privacy.android.domain.entity.chat.messages.normal.TextLinkMessage
import mega.privacy.android.feature.chat.room.model.ChatLinkPreview
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import mega.privacy.android.feature.chat.room.voiceclip.model.VoiceClipUiState

/**
 * Gives the message rows the data that loads for one message or one user, for example the
 * preview of a file or the avatar of a sender.
 *
 * Each function is composable, so that the caller can host a view model for each message and the
 * row recomposes when the data loads. The message list does not load this data.
 */
@Stable
interface ChatMessageRowSource {

    /**
     * The links in the text of a message. Only these parts of the text react to a tap.
     *
     * @param content The text of the message.
     */
    @Composable
    fun links(content: String): ImmutableList<String>

    /**
     * The loaded content of the MEGA links of a text link message, in the order to show.
     */
    @Composable
    fun linkPreviews(message: TextLinkMessage): ImmutableList<ChatLinkPreview>

    /**
     * Path of the local preview image of the file of a message, or null when there is none.
     */
    @Composable
    fun previewPath(message: NodeAttachmentMessage): String?

    /**
     * Progress of the upload of a pending attachment from 0 to 1, or null when the upload has
     * not started.
     */
    @Composable
    fun uploadProgress(message: PendingAttachmentMessage): Float?

    /**
     * The state of a voice clip, or null when it has not started to load.
     */
    @Composable
    fun voiceClip(message: VoiceClipMessage): VoiceClipUiState?

    /**
     * The full name of a user, or null when the name is not known.
     *
     * @param userHandle Handle of the user.
     */
    @Composable
    fun userName(userHandle: Long): String?

    /**
     * The avatar of a user who sent a message, or null to leave the avatar place empty.
     *
     * @param userHandle Handle of the user.
     */
    @Composable
    fun senderAvatar(userHandle: Long): ChatSenderAvatar?
}

/**
 * The actions of the message rows that are specific to one type of message.
 *
 * @property onFileClick Invoked when the user taps the file of a message, to open the file.
 * @property onGiphyClick Invoked with the URL and the title of a giphy that the user tapped.
 * @property onNavigate Invoked with the destination of a link that the user tapped.
 * @property onContactLinkClick Invoked when the user taps a contact link whose content has
 * loaded.
 * @property onVoiceClipShown Invoked when a voice clip row is shown, to load the voice clip.
 * @property onVoiceClipPlayOrPauseClick Invoked when the user taps the play or pause button of a
 * voice clip that is available.
 * @property onVoiceClipSeek Invoked with the new play progress from 0 to 1 when the user moves the
 * position of a voice clip.
 */
@Immutable
data class ChatMessageRowActions(
    val onFileClick: (NodeAttachmentMessage) -> Unit,
    val onGiphyClick: (imageUrl: String, title: String?) -> Unit,
    val onNavigate: (NavKey) -> Unit,
    val onContactLinkClick: (ChatLinkPreview.Contact) -> Unit,
    val onVoiceClipShown: (VoiceClipMessage) -> Unit,
    val onVoiceClipPlayOrPauseClick: (VoiceClipMessage) -> Unit,
    val onVoiceClipSeek: (VoiceClipMessage, Float) -> Unit,
)
