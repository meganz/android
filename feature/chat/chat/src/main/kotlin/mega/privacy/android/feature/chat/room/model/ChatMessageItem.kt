package mega.privacy.android.feature.chat.room.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.domain.entity.chat.messages.TypedMessage
import mega.privacy.android.domain.entity.chat.messages.UserMessage
import mega.privacy.android.domain.entity.chat.messages.management.ManagementMessage
import mega.privacy.android.feature.chat.components.reaction.model.UIReaction

/**
 * One message row of the chat room message list.
 *
 * Each subtype is one row layout. The row content comes from the type of [message].
 */
@Immutable
sealed interface ChatMessageItem : ChatListItem {

    /**
     * The message of the row.
     */
    val message: TypedMessage

    /**
     * The reactions to show below the message.
     */
    val reactions: ImmutableList<UIReaction>

    /**
     * True if the row is aligned as a message that the current user sent.
     */
    val isShownAsMine: Boolean

    /**
     * True if the row shows the forward button next to the message.
     */
    val showsForwardIcon: Boolean

    /**
     * True if the user can select the row in select mode.
     */
    val isSelectable: Boolean

    /**
     * True if the row has a place for the avatar of the sender. The message list decides which
     * row of a block of messages from the same sender draws the avatar.
     */
    val showsSenderAvatar: Boolean

    /**
     * Id of the message.
     */
    val id: Long
        get() = message.msgId

    /**
     * Time when the message was sent, in seconds.
     */
    val timeSent: Long
        get() = message.time

    /**
     * Handle of the user who sent the message.
     */
    val senderHandle: Long
        get() = message.userHandle

    /**
     * A message that a participant wrote or attached: text, link, rich preview, giphy, location,
     * contact, file, voice clip or a pending attachment.
     *
     * @property message The message of the row.
     * @property reactions The reactions to show below the message.
     * @property showsForwardIcon True if the row shows the forward button next to the message.
     */
    data class UserMessageItem(
        override val message: UserMessage,
        override val reactions: ImmutableList<UIReaction>,
        override val showsForwardIcon: Boolean,
    ) : ChatMessageItem {
        override val isShownAsMine: Boolean
            get() = message.isMine
        override val isSelectable: Boolean
            get() = true
        override val showsSenderAvatar: Boolean
            get() = !message.isMine
    }

    /**
     * A message that the app cannot show, which the row replaces with an error text.
     *
     * @property message The message of the row.
     * @property reactions The reactions to show below the message.
     * @property reason Why the message cannot be shown.
     */
    data class InvalidMessageItem(
        override val message: TypedMessage,
        override val reactions: ImmutableList<UIReaction>,
        val reason: InvalidMessageReason,
    ) : ChatMessageItem {
        override val isShownAsMine: Boolean
            get() = message.isMine
        override val showsForwardIcon: Boolean
            get() = false
        override val isSelectable: Boolean
            get() = true
        override val showsSenderAvatar: Boolean
            get() = !message.isMine
    }

    /**
     * A message that the chat creates for an event, for example a call, a title change or a
     * participant change. The row is centred and has no avatar, so it is never shown as mine.
     *
     * @property message The message of the row.
     * @property reactions The reactions to show below the message.
     */
    data class ManagementMessageItem(
        override val message: ManagementMessage,
        override val reactions: ImmutableList<UIReaction>,
    ) : ChatMessageItem {
        override val isShownAsMine: Boolean
            get() = false
        override val showsForwardIcon: Boolean
            get() = false
        override val isSelectable: Boolean
            get() = false
        override val showsSenderAvatar: Boolean
            get() = false
    }
}

/**
 * Why an [ChatMessageItem.InvalidMessageItem] cannot be shown.
 */
enum class InvalidMessageReason {

    /**
     * The signature of the message is not valid.
     */
    SignatureInvalid,

    /**
     * The format of the message is not valid.
     */
    FormatInvalid,

    /**
     * The meta data of the message is not valid.
     */
    MetaInvalid,

    /**
     * The app does not know the type of the message.
     */
    Unrecognised,
}
