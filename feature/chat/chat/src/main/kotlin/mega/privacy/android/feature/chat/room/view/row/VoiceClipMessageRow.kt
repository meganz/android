package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import mega.privacy.android.domain.entity.chat.messages.VoiceClipMessage
import mega.privacy.android.feature.chat.components.message.voiceclip.VoiceClipMessageView
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import mega.privacy.android.feature.chat.room.voiceclip.model.VoiceClipUiState

/**
 * Shows a voice clip message with a play button, the play progress and the duration.
 *
 * When the row is shown and each time [message] changes, the row calls [onShown], so that the
 * voice clip loads. While the voice clip loads, the message shows the load progress and does
 * not react. When the voice clip is not available, a tap on the play button calls
 * [onUnavailableClick].
 *
 * A tap on the message outside the play button and the waveform does nothing.
 *
 * @param item The message of the row.
 * @param message The message of [item], with the voice clip.
 * @param voiceClip The state of the voice clip, or null when it has not started to load.
 * @param isSelectMode True if the chat room is in select mode.
 * @param isSelected True if the user selected the message.
 * @param senderAvatar The avatar to draw next to the message.
 * @param callbacks The actions of the row.
 * @param onShown Invoked to load the voice clip.
 * @param onPlayOrPauseClick Invoked when the user taps the play or pause button of a voice clip
 * that is available.
 * @param onSeek Invoked with the new play progress from 0 to 1 when the user moves the position.
 * @param onUnavailableClick Invoked when the user taps the play button of a voice clip that is not
 * available, to tell the user that the voice clip cannot play.
 * @param modifier [Modifier]
 * @param avatarAlignment Vertical alignment of [senderAvatar] next to the message.
 */
@Composable
fun VoiceClipMessageRow(
    item: ChatMessageItem.UserMessageItem,
    message: VoiceClipMessage,
    voiceClip: VoiceClipUiState?,
    isSelectMode: Boolean,
    isSelected: Boolean,
    senderAvatar: ChatSenderAvatar?,
    callbacks: ChatMessageRowCallbacks,
    onShown: () -> Unit,
    onPlayOrPauseClick: () -> Unit,
    onSeek: (Float) -> Unit,
    onUnavailableClick: () -> Unit,
    modifier: Modifier = Modifier,
    avatarAlignment: Alignment.Vertical = Alignment.Bottom,
) {
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(message) { currentOnShown() }

    val exists = message.exists && voiceClip !is VoiceClipUiState.Unavailable
    val loaded = (voiceClip as? VoiceClipUiState.Loaded).takeIf { exists }
    val loadProgress = when {
        !exists -> null
        voiceClip is VoiceClipUiState.Loading -> voiceClip.progress
        voiceClip == null -> 0f
        else -> null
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
        VoiceClipMessageView(
            isMine = item.isShownAsMine,
            timestamp = loaded?.timestamp,
            isPlaying = loaded?.isPlaying == true,
            playProgress = loaded?.playProgress,
            loadProgress = loadProgress,
            exists = exists,
            interactionEnabled = interactionEnabled,
            onPlayClicked = if (exists) onPlayOrPauseClick else onUnavailableClick,
            onSeek = onSeek,
            modifier = Modifier.messageClickable {},
        )
    }
}
