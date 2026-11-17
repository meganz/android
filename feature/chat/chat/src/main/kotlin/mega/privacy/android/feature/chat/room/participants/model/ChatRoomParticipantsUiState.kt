package mega.privacy.android.feature.chat.room.participants.model

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.ImmutableMap
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar

/**
 * State of the names and the avatars of the users that the messages of a chat room show.
 *
 * @property participants The loaded data of each user, by user handle. A user that is not in the
 * map has not loaded yet.
 */
@Stable
data class ChatRoomParticipantsUiState(
    val participants: ImmutableMap<Long, ChatRoomParticipant>,
)

/**
 * The name and the avatar of one user of a chat room.
 *
 * @property name The full name of the user, or the email if the full name is not known, or null
 * if neither is known.
 * @property avatar The avatar of the user.
 */
@Immutable
data class ChatRoomParticipant(
    val name: String?,
    val avatar: ChatSenderAvatar,
)
