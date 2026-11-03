package mega.privacy.android.feature.chat.room.view.row

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.ChatRoomPermission
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.management.AlterParticipantsMessage
import mega.privacy.android.domain.entity.chat.messages.management.ChatLinkCreatedMessage
import mega.privacy.android.domain.entity.chat.messages.management.ChatLinkRemovedMessage
import mega.privacy.android.domain.entity.chat.messages.management.ManagementMessage
import mega.privacy.android.domain.entity.chat.messages.management.PermissionChangeMessage
import mega.privacy.android.domain.entity.chat.messages.management.TitleChangeMessage
import mega.privacy.android.domain.entity.chat.messages.management.TruncateHistoryMessage
import mega.privacy.android.feature.chat.components.message.management.ChatManagementMessage
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Shows a message that the chat creates for an event as a centred text, for example a
 * participant change, a permission change, a title change, a cleared history or a chat link
 * change.
 *
 * The row has no avatar and cannot be selected. The text does not react to a tap or a long
 * press, but the user can still use the reactions of the message. The row shows nothing for a
 * message type that it does not support.
 *
 * @param item The message of the row.
 * @param ownerName The full name of the user who did the action, that is the sender of the
 * message. Null if the name is not known.
 * @param targetName The full name of the user that a participant change or a permission change
 * applies to. Null if the name is not known or the message has no such user.
 * @param selfJoinedTemplate Text for a participant who joined the group chat without an
 * invitation, with a `%1$s` placeholder for the name of the participant.
 * @param isSelectMode True if the chat room is in select mode.
 * @param callbacks The actions of the row.
 * @param modifier [Modifier]
 */
@Composable
fun ManagementMessageRow(
    item: ChatMessageItem.ManagementMessageItem,
    ownerName: String?,
    targetName: String?,
    selfJoinedTemplate: String,
    isSelectMode: Boolean,
    callbacks: ChatMessageRowCallbacks,
    modifier: Modifier = Modifier,
) {
    val unknownName = stringResource(sharedR.string.chat_last_message_sender_unknown)
    val owner = ownerName ?: unknownName
    val target = targetName ?: unknownName
    val text = when (val message = item.message) {
        is AlterParticipantsMessage -> alterParticipantsText(
            message = message,
            owner = owner,
            target = target,
            selfJoinedTemplate = selfJoinedTemplate,
        )

        is PermissionChangeMessage -> permissionChangeTemplate(message.privilege)?.let {
            ManagementMessageText(template = stringResource(it), arguments = listOf(target, owner))
        }

        is TitleChangeMessage -> ManagementMessageText(
            template = stringResource(sharedR.string.non_format_change_title_messages),
            arguments = listOf(owner, message.content),
        )

        else -> ownerActionTemplate(message)?.let {
            ManagementMessageText(template = stringResource(it), arguments = listOf(owner))
        }
    } ?: return
    ManagementMessageRowFrame(
        item = item,
        template = text.template,
        arguments = text.arguments,
        isSelectMode = isSelectMode,
        callbacks = callbacks,
        modifier = modifier,
    )
}

/**
 * The layout of every management message row: the centred text, with the reactions of the
 * message below it.
 *
 * @param template The text of the message, with placeholders for [arguments]. See
 * [ChatManagementMessage].
 * @param arguments The values of the placeholders of [template], which the row emphasises.
 * @param icon The icon before the text. Null if the message has no icon.
 */
@Composable
internal fun ManagementMessageRowFrame(
    item: ChatMessageItem.ManagementMessageItem,
    template: String,
    arguments: List<String>,
    isSelectMode: Boolean,
    callbacks: ChatMessageRowCallbacks,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    ChatMessageRow(
        item = item,
        isSelectMode = isSelectMode,
        isSelected = false,
        senderAvatar = null,
        callbacks = callbacks,
        modifier = modifier,
    ) {
        ChatManagementMessage(template = template, arguments = arguments, icon = icon)
    }
}

private data class ManagementMessageText(
    val template: String,
    val arguments: List<String>,
)

@Composable
private fun alterParticipantsText(
    message: AlterParticipantsMessage,
    owner: String,
    target: String,
    selfJoinedTemplate: String,
): ManagementMessageText {
    val isOwnAction = message.userHandle == message.handleOfAction
    val isRemoved = message.privilege == ChatRoomPermission.Removed
    return when {
        isOwnAction && isRemoved -> ManagementMessageText(
            template = stringResource(sharedR.string.non_format_message_participant_left_group_chat),
            arguments = listOf(owner),
        )

        isOwnAction -> ManagementMessageText(
            template = selfJoinedTemplate,
            arguments = listOf(owner),
        )

        isRemoved -> ManagementMessageText(
            template = stringResource(sharedR.string.non_format_message_remove_participant),
            arguments = listOf(target, owner),
        )

        else -> ManagementMessageText(
            template = stringResource(sharedR.string.non_format_message_add_participant),
            arguments = listOf(target, owner),
        )
    }
}

@StringRes
private fun permissionChangeTemplate(privilege: ChatRoomPermission): Int? = when (privilege) {
    ChatRoomPermission.Moderator ->
        sharedR.string.chat_chats_list_last_message_permissions_changed_to_host

    ChatRoomPermission.Standard ->
        sharedR.string.chat_chats_list_last_message_permissions_changed_to_standard

    ChatRoomPermission.ReadOnly ->
        sharedR.string.chat_chats_list_last_message_permissions_changed_to_read_only

    else -> null
}

@StringRes
private fun ownerActionTemplate(message: ManagementMessage): Int? = when (message) {
    is TruncateHistoryMessage -> sharedR.string.history_cleared_by
    is ChatLinkCreatedMessage -> sharedR.string.message_created_chat_link
    is ChatLinkRemovedMessage -> sharedR.string.message_deleted_chat_link
    else -> null
}

@CombinedThemePreviews
@Composable
private fun ManagementMessageRowPreview() {
    AndroidThemeForPreviews {
        ManagementMessageRow(
            item = ChatMessageItem.ManagementMessageItem(
                message = AlterParticipantsMessage(
                    chatId = 1L,
                    msgId = 2L,
                    time = 0L,
                    isDeletable = false,
                    isEditable = false,
                    isMine = false,
                    userHandle = 3L,
                    reactions = emptyList(),
                    status = ChatMessageStatus.SEEN,
                    content = null,
                    privilege = ChatRoomPermission.Standard,
                    handleOfAction = 4L,
                ),
                reactions = persistentListOf(),
            ),
            ownerName = "Ann",
            targetName = "Bob",
            selfJoinedTemplate = "%1\$s joined the group chat",
            isSelectMode = false,
            callbacks = ChatMessageRowCallbacks(
                onLongClick = {},
                onSelectionChanged = { _, _ -> },
                onForwardClick = {},
                onNotSentClick = {},
                onReactionClick = { _, _ -> },
                onReactionLongClick = { _, _ -> },
                onMoreReactionsClick = {},
            ),
        )
    }
}
