package mega.privacy.android.feature.chat.room.model

import androidx.compose.runtime.Immutable

/**
 * The avatar of the user who sent a message, as a message row draws it.
 *
 * @property name Name of the sender. The avatar shows its first letter when there is no picture,
 * and screen readers read it.
 * @property imageFilePath Path of the local file with the picture of the sender, or null if the
 * sender has no picture.
 * @property color Colour of the avatar of the sender as an ARGB value, or null to use the default
 * colour.
 */
@Immutable
data class ChatSenderAvatar(
    val name: String?,
    val imageFilePath: String?,
    val color: Int?,
)
