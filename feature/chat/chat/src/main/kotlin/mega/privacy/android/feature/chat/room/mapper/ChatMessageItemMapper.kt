package mega.privacy.android.feature.chat.room.mapper

import mega.privacy.android.domain.entity.chat.messages.ContactAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.PendingAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.TypedMessage
import mega.privacy.android.domain.entity.chat.messages.VoiceClipMessage
import mega.privacy.android.domain.entity.chat.messages.invalid.FormatInvalidMessage
import mega.privacy.android.domain.entity.chat.messages.invalid.SignatureInvalidMessage
import mega.privacy.android.domain.entity.chat.messages.management.AlterParticipantsMessage
import mega.privacy.android.domain.entity.chat.messages.management.CallMessage
import mega.privacy.android.domain.entity.chat.messages.management.ChatLinkCreatedMessage
import mega.privacy.android.domain.entity.chat.messages.management.ChatLinkRemovedMessage
import mega.privacy.android.domain.entity.chat.messages.management.PermissionChangeMessage
import mega.privacy.android.domain.entity.chat.messages.management.PrivateModeSetMessage
import mega.privacy.android.domain.entity.chat.messages.management.RetentionTimeUpdatedMessage
import mega.privacy.android.domain.entity.chat.messages.management.ScheduledMeetingUpdatedMessage
import mega.privacy.android.domain.entity.chat.messages.management.TitleChangeMessage
import mega.privacy.android.domain.entity.chat.messages.management.TruncateHistoryMessage
import mega.privacy.android.domain.entity.chat.messages.meta.GiphyMessage
import mega.privacy.android.domain.entity.chat.messages.meta.InvalidMetaMessage
import mega.privacy.android.domain.entity.chat.messages.meta.LocationMessage
import mega.privacy.android.domain.entity.chat.messages.meta.RichPreviewMessage
import mega.privacy.android.domain.entity.chat.messages.normal.TextLinkMessage
import mega.privacy.android.domain.entity.chat.messages.normal.TextMessage
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.InvalidMessageReason
import javax.inject.Inject

/**
 * Maps a [TypedMessage] to the [ChatMessageItem] of its row in the message list.
 *
 * Each message type is listed explicitly, so that a type the app does not know is shown as an
 * [InvalidMessageReason.Unrecognised] message and not with the layout of its parent type.
 */
class ChatMessageItemMapper @Inject constructor(
    private val uiReactionMapper: UiReactionMapper,
) {

    /**
     * Maps [message] to its row.
     */
    operator fun invoke(message: TypedMessage): ChatMessageItem {
        val reactions = uiReactionMapper(message.reactions)
        return when (message) {
            is TextMessage -> ChatMessageItem.UserMessageItem(
                message = message,
                reactions = reactions,
                showsForwardIcon = false,
            )

            is TextLinkMessage,
            is RichPreviewMessage,
            is GiphyMessage,
            is LocationMessage,
            is ContactAttachmentMessage,
                -> ChatMessageItem.UserMessageItem(
                message = message,
                reactions = reactions,
                showsForwardIcon = true,
            )

            is NodeAttachmentMessage -> ChatMessageItem.UserMessageItem(
                message = message,
                reactions = reactions,
                showsForwardIcon = message.exists,
            )

            is VoiceClipMessage -> ChatMessageItem.UserMessageItem(
                message = message,
                reactions = reactions,
                showsForwardIcon = message.exists,
            )

            is PendingAttachmentMessage -> ChatMessageItem.UserMessageItem(
                message = message,
                reactions = reactions,
                showsForwardIcon = false,
            )

            is AlterParticipantsMessage,
            is PermissionChangeMessage,
            is TitleChangeMessage,
            is TruncateHistoryMessage,
            is ChatLinkCreatedMessage,
            is ChatLinkRemovedMessage,
            is ScheduledMeetingUpdatedMessage,
            is PrivateModeSetMessage,
            is RetentionTimeUpdatedMessage,
            is CallMessage,
                -> ChatMessageItem.ManagementMessageItem(
                message = message,
                reactions = reactions,
            )

            else -> ChatMessageItem.InvalidMessageItem(
                message = message,
                reactions = reactions,
                reason = invalidReason(message),
            )
        }
    }

    private fun invalidReason(message: TypedMessage) = when (message) {
        is SignatureInvalidMessage -> InvalidMessageReason.SignatureInvalid
        is FormatInvalidMessage -> InvalidMessageReason.FormatInvalid
        is InvalidMetaMessage -> InvalidMessageReason.MetaInvalid
        else -> InvalidMessageReason.Unrecognised
    }
}
