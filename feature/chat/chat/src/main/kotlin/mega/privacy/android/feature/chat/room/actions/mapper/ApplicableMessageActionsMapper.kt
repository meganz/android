package mega.privacy.android.feature.chat.room.actions.mapper

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.ContactAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.PendingAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.TypedMessage
import mega.privacy.android.domain.entity.chat.messages.VoiceClipMessage
import mega.privacy.android.domain.entity.chat.messages.invalid.InvalidMessage
import mega.privacy.android.domain.entity.chat.messages.management.ManagementMessage
import mega.privacy.android.domain.entity.chat.messages.meta.InvalidMetaMessage
import mega.privacy.android.domain.entity.chat.messages.meta.LocationMessage
import mega.privacy.android.domain.entity.chat.messages.meta.RichPreviewMessage
import mega.privacy.android.domain.entity.chat.messages.normal.NormalMessage
import mega.privacy.android.feature.chat.room.actions.model.MessageAction
import javax.inject.Inject

/**
 * Maps the messages that the user selected to the [MessageAction]s that apply to all of them.
 */
class ApplicableMessageActionsMapper @Inject constructor() {

    /**
     * @param messages The messages that the user selected.
     * @param areTransfersPaused True if the transfers are paused.
     * @return The actions that apply to [messages], in the order of [MessageAction].
     */
    operator fun invoke(
        messages: Collection<TypedMessage>,
        areTransfersPaused: Boolean,
    ): ImmutableList<MessageAction> {
        if (messages.isEmpty()) return persistentListOf()
        val hasSendError = messages.any { it.isSendError() }
        return MessageAction.entries.filter { action ->
            (!hasSendError || action.appliesToSendError) &&
                    action.appliesTo(messages, areTransfersPaused)
        }.toImmutableList()
    }

    /**
     * Only these actions show for a message that could not be sent, because the other actions
     * need a message that is in the chat.
     */
    private val MessageAction.appliesToSendError: Boolean
        get() = this == MessageAction.Retry
                || this == MessageAction.ResumeTransfers
                || this == MessageAction.Delete

    private fun MessageAction.appliesTo(
        messages: Collection<TypedMessage>,
        areTransfersPaused: Boolean,
    ): Boolean = when (this) {
        MessageAction.OpenWith, MessageAction.AvailableOffline ->
            messages.size == 1 && messages.all { it.isExistingFile() }

        MessageAction.ContactInfo ->
            messages.size == 1 && messages.all { it is ContactAttachmentMessage && it.isContact }

        MessageAction.SendMessage ->
            messages.all { it is ContactAttachmentMessage && it.isContact }

        MessageAction.Invite ->
            messages.all { it is ContactAttachmentMessage && !it.isMe && !it.isContact }

        MessageAction.Edit -> messages.size == 1 && messages.all {
            it.isEditable && it.isMine && it !is LocationMessage
        }

        MessageAction.EditLocation ->
            messages.size == 1 && messages.all { it.isEditable && it is LocationMessage }

        MessageAction.Copy ->
            messages.all { it is NormalMessage || it is RichPreviewMessage || it is LocationMessage }

        MessageAction.Forward -> messages.none {
            it.isManagementOrInvalid() || it is PendingAttachmentMessage
                    || (it is NodeAttachmentMessage && !it.exists)
                    || (it is VoiceClipMessage && !it.exists)
        }

        MessageAction.Share, MessageAction.Import, MessageAction.SaveToDevice ->
            messages.all { it.isExistingFile() }

        MessageAction.Select -> messages.size == 1 && messages.none { it.isManagementOrInvalid() }

        MessageAction.Retry -> messages.all {
            it.status == ChatMessageStatus.SENDING_MANUAL
                    || it.status == ChatMessageStatus.SERVER_REJECTED
        }

        MessageAction.ResumeTransfers -> areTransfersPaused &&
                messages.all { it is PendingAttachmentMessage && it.isNotSent() }

        MessageAction.Delete -> messages.all { it.isDeletable && it.isMine }
    }

    private fun TypedMessage.isExistingFile() = this is NodeAttachmentMessage && exists

    /**
     * True for a message that the chat created or that the app cannot show. The user
     * cannot select or forward it.
     */
    private fun TypedMessage.isManagementOrInvalid() =
        this is ManagementMessage || this is InvalidMessage || this is InvalidMetaMessage
}
