package mega.privacy.android.feature.chat.navigation

import android.annotation.SuppressLint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.PendingAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.VoiceClipMessage
import mega.privacy.android.domain.entity.chat.messages.normal.TextLinkMessage
import mega.privacy.android.feature.chat.room.attachment.NodeAttachmentPreviewViewModel
import mega.privacy.android.feature.chat.room.attachment.PendingAttachmentUploadViewModel
import mega.privacy.android.feature.chat.room.model.ChatLinkPreview
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import mega.privacy.android.feature.chat.room.view.list.ChatMessageRowSource
import mega.privacy.android.feature.chat.room.voiceclip.model.ChatVoiceClipUiState
import mega.privacy.android.feature.chat.room.voiceclip.model.VoiceClipUiState

/**
 * The [ChatMessageRowSource] of [ChatRoomEntry].
 *
 * The data of one message comes from a view model for that message. The view model is kept in
 * the view model store of the chat room destination by the id of the message, so that the data
 * does not load again when the row scrolls out of the list and back.
 *
 * The data of the voice clips comes from the view model of the chat room, because only one voice
 * clip can play at a time.
 *
 * @param voiceClips The state of the voice clips of the chat room.
 */
@Stable
internal class ChatRoomMessageRowSource(
    private val voiceClips: State<ChatVoiceClipUiState>,
) : ChatMessageRowSource {

    @Composable
    override fun links(content: String): ImmutableList<String> = persistentListOf()

    @Composable
    override fun linkPreviews(message: TextLinkMessage): ImmutableList<ChatLinkPreview> =
        persistentListOf()

    @SuppressLint("ComposeViewModelInjection")
    @Composable
    override fun previewPath(message: NodeAttachmentMessage): String? {
        val viewModel = hiltViewModel<
                NodeAttachmentPreviewViewModel,
                NodeAttachmentPreviewViewModel.Factory,
                >(key = "node_attachment_preview_${message.msgId}") { factory ->
            factory.create(message.fileNode)
        }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        return uiState.previewPath
    }

    @SuppressLint("ComposeViewModelInjection")
    @Composable
    override fun uploadProgress(message: PendingAttachmentMessage): Float? {
        val viewModel = hiltViewModel<
                PendingAttachmentUploadViewModel,
                PendingAttachmentUploadViewModel.Factory,
                >(key = "pending_attachment_upload_${message.msgId}") { factory ->
            factory.create(message.msgId)
        }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        return uiState.progress
    }

    @Composable
    override fun voiceClip(message: VoiceClipMessage): VoiceClipUiState? =
        voiceClips.value.voiceClips[message.msgId]

    @Composable
    override fun userName(userHandle: Long): String? = null

    @Composable
    override fun senderAvatar(userHandle: Long): ChatSenderAvatar? = null
}
