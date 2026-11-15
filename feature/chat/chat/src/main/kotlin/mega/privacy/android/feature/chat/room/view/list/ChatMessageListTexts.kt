package mega.privacy.android.feature.chat.room.view.list

import androidx.compose.runtime.Immutable

/**
 * The texts of the chat room message list that the caller supplies.
 *
 * @property voiceClipUnavailable Text of the snackbar when a voice clip cannot play.
 */
@Immutable
data class ChatMessageListTexts(
    val voiceClipUnavailable: String,
)
