package mega.privacy.android.feature.chat.room.view

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import mega.android.core.ui.components.divider.SubtleDivider
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.list.FlexibleLineListItem
import mega.android.core.ui.components.list.HeaderTextStyle
import mega.android.core.ui.components.list.SecondaryHeaderListItem
import mega.android.core.ui.components.profile.SmallProfilePicture
import mega.android.core.ui.components.toggle.Toggle
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.feature.chat.components.emoji.ChatEmojiPicker
import mega.privacy.android.feature.chat.components.reaction.AddReactionsSheetItem
import mega.privacy.android.feature.chat.components.reaction.model.UIReaction
import mega.privacy.android.feature.chat.room.actions.model.MessageAction
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import mega.privacy.android.feature.chat.room.participants.model.ChatRoomParticipant
import java.io.File

/**
 * The texts of the message sheets that the caller supplies.
 *
 * @property notSentTitle Title of the sheet of a message that was not sent.
 * @property transfersPausedTitle Title of the sheet of an attachment that waits, because the
 * transfers are paused.
 * @property reactionUserIsMe Message that tells the user that the current user was selected in
 * the reactions information sheet.
 * @property myReactionUserName Name of the current user in the reactions information sheet. It
 * receives the full name of the current user.
 */
@Immutable
data class ChatRoomMessageSheetTexts(
    val notSentTitle: String,
    val transfersPausedTitle: String,
    val reactionUserIsMe: String,
    val myReactionUserName: (String) -> String,
)

/**
 * The content of the sheet that a long press on a message opens. It shows the quick reactions
 * and the [actions] that apply to the message, with a divider between the action groups.
 *
 * @param actions The actions that apply to the message, in the order of [MessageAction].
 * @param isAvailableOffline True if the file of the message is available offline. It sets the
 * switch of [MessageAction.AvailableOffline].
 * @param actionTexts Texts of the message actions that the caller supplies.
 * @param onReactionClick Called with the emoji of the quick reaction that the user selected.
 * @param onMoreReactionsClick Called when the user wants to select another emoji.
 * @param onActionClick Called with the action that the user selected.
 */
@Composable
internal fun ChatRoomMessageOptionsSheet(
    actions: ImmutableList<MessageAction>,
    isAvailableOffline: Boolean,
    actionTexts: ChatMessageActionTexts,
    onReactionClick: (String) -> Unit,
    onMoreReactionsClick: () -> Unit,
    onActionClick: (MessageAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            // The sheet has no height limit, so a long list of actions must scroll on a short
            // screen, for example in landscape.
            .verticalScroll(rememberScrollState())
            .testTag(CHAT_ROOM_MESSAGE_OPTIONS_SHEET_TAG)
    ) {
        AddReactionsSheetItem(
            onReactionClicked = onReactionClick,
            onMoreReactionsClicked = onMoreReactionsClick,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        MessageActionItems(
            actions = actions,
            isAvailableOffline = isAvailableOffline,
            actionTexts = actionTexts,
            onActionClick = onActionClick,
            hasDividerBeforeFirstGroup = true,
        )
    }
}

/**
 * The content of the sheet of a message that was not sent. It offers to send the message again
 * or to delete it.
 *
 * @param actions The actions that apply to the message, in the order of [MessageAction].
 * @param texts Texts of the sheet that the caller supplies.
 * @param actionTexts Texts of the message actions that the caller supplies.
 * @param onActionClick Called with the action that the user selected.
 */
@Composable
internal fun ChatRoomMessageNotSentSheet(
    actions: ImmutableList<MessageAction>,
    texts: ChatRoomMessageSheetTexts,
    actionTexts: ChatMessageActionTexts,
    onActionClick: (MessageAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .testTag(CHAT_ROOM_MESSAGE_NOT_SENT_SHEET_TAG)
    ) {
        SecondaryHeaderListItem(
            modifier = Modifier.testTag(CHAT_ROOM_MESSAGE_NOT_SENT_HEADER_TAG),
            // An attachment that waits for the paused transfers is not sent, but it is not
            // rejected either, so the title tells the user why it waits.
            text = if (MessageAction.ResumeTransfers in actions) {
                texts.transfersPausedTitle
            } else {
                texts.notSentTitle
            },
            headerTextStyle = HeaderTextStyle.Medium,
            enableClick = false,
        )
        MessageActionItems(
            actions = actions,
            isAvailableOffline = false,
            actionTexts = actionTexts,
            onActionClick = onActionClick,
            hasDividerBeforeFirstGroup = false,
        )
    }
}

/**
 * The content of the sheet that adds any emoji as a reaction.
 *
 * @param onEmojiPicked Called with the emoji that the user selected.
 */
@Composable
internal fun ChatRoomEmojiPickerSheet(
    onEmojiPicked: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    ChatEmojiPicker(
        onEmojiPicked = onEmojiPicked,
        modifier = modifier.fillMaxHeight(EMOJI_PICKER_HEIGHT_FRACTION),
    )
}

/**
 * Adds the avatars to the users of the reactions information sheet and gives the current user
 * the name from [ChatRoomMessageSheetTexts.myReactionUserName].
 *
 * @param reactions The reactions of the message, with the full names of the users.
 * @param myUserHandle Handle of the current user, or null if it is not known.
 * @param participants The loaded names and avatars of the users of the chat room.
 * @param texts Texts of the sheets that the caller supplies.
 * @param onUserShown Called with the handle of a user when the avatar of the user shows, so
 * that the name and the avatar of the user load.
 */
internal fun reactionsWithUserDetails(
    reactions: List<UIReaction>,
    myUserHandle: Long?,
    participants: Map<Long, ChatRoomParticipant>,
    texts: ChatRoomMessageSheetTexts,
    onUserShown: (Long) -> Unit,
): ImmutableList<UIReaction> = reactions.map { reaction ->
    reaction.copy(
        userList = reaction.userList.map { user ->
            val participant = participants[user.userHandle]
            // The full name is empty when it is not known. Then the name of the participant is
            // used, because it falls back to the email.
            val name = user.name.ifEmpty { participant?.name.orEmpty() }
            user.copy(
                name = if (user.userHandle == myUserHandle && name.isNotEmpty()) {
                    texts.myReactionUserName(name)
                } else {
                    name
                },
                avatarContent = { userHandle, modifier ->
                    ReactionUserAvatar(
                        avatar = participant?.avatar,
                        onShown = { onUserShown(userHandle) },
                        modifier = modifier,
                    )
                },
            )
        }
    )
}.toImmutableList()

@Composable
private fun ReactionUserAvatar(
    avatar: ChatSenderAvatar?,
    onShown: () -> Unit,
    modifier: Modifier,
) {
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(Unit) { currentOnShown() }
    // The name of the user shows next to the avatar, so the avatar has no content description.
    SmallProfilePicture(
        imageFile = avatar?.imageFilePath?.let(::File),
        name = avatar?.name,
        contentDescription = null,
        avatarColor = avatar?.color?.let(::Color) ?: Color.Unspecified,
        modifier = modifier.testTag(CHAT_ROOM_REACTION_USER_AVATAR_TAG),
    )
}

@Composable
private fun MessageActionItems(
    actions: ImmutableList<MessageAction>,
    isAvailableOffline: Boolean,
    actionTexts: ChatMessageActionTexts,
    onActionClick: (MessageAction) -> Unit,
    hasDividerBeforeFirstGroup: Boolean,
) {
    actions.forEachIndexed { index, action ->
        val isFirstOfGroup = index == 0 || actions[index - 1].group != action.group
        if (isFirstOfGroup && (index > 0 || hasDividerBeforeFirstGroup)) {
            SubtleDivider(modifier = Modifier.padding(horizontal = 16.dp))
        }
        MessageActionItem(
            action = action,
            isAvailableOffline = isAvailableOffline,
            actionTexts = actionTexts,
            onClick = { onActionClick(action) },
        )
    }
}

@Composable
private fun MessageActionItem(
    action: MessageAction,
    isAvailableOffline: Boolean,
    actionTexts: ChatMessageActionTexts,
    onClick: () -> Unit,
) {
    val isDestructive = action == MessageAction.Delete
    FlexibleLineListItem(
        modifier = Modifier.testTag(messageSheetActionTag(action)),
        title = action.label(actionTexts),
        titleMaxLines = 1,
        titleTextColor = if (isDestructive) TextColor.Error else TextColor.Primary,
        leadingElement = {
            MegaIcon(
                painter = rememberVectorPainter(action.icon),
                tint = if (isDestructive) IconColor.Brand else IconColor.Secondary,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
        },
        trailingElement = if (action == MessageAction.AvailableOffline) {
            {
                Toggle(
                    modifier = Modifier.testTag(CHAT_ROOM_MESSAGE_OPTIONS_OFFLINE_SWITCH_TAG),
                    isChecked = isAvailableOffline,
                    onCheckedChange = { onClick() },
                )
            }
        } else {
            null
        },
        onClickListener = onClick,
    )
}

@CombinedThemePreviews
@Composable
private fun ChatRoomMessageOptionsSheetPreview() {
    AndroidThemeForPreviews {
        ChatRoomMessageOptionsSheet(
            actions = persistentListOf(
                MessageAction.OpenWith,
                MessageAction.Forward,
                MessageAction.Share,
                MessageAction.Select,
                MessageAction.Import,
                MessageAction.SaveToDevice,
                MessageAction.AvailableOffline,
                MessageAction.Delete,
            ),
            isAvailableOffline = true,
            actionTexts = previewChatMessageActionTexts(),
            onReactionClick = {},
            onMoreReactionsClick = {},
            onActionClick = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun ChatRoomMessageNotSentSheetPreview() {
    AndroidThemeForPreviews {
        ChatRoomMessageNotSentSheet(
            actions = persistentListOf(MessageAction.Retry, MessageAction.Delete),
            texts = previewChatRoomMessageSheetTexts(),
            actionTexts = previewChatMessageActionTexts(),
            onActionClick = {},
        )
    }
}

internal fun previewChatRoomMessageSheetTexts() = ChatRoomMessageSheetTexts(
    notSentTitle = "Message not sent",
    transfersPausedTitle = "Transfers paused",
    reactionUserIsMe = "No options available, you have selected yourself",
    myReactionUserName = { "$it (Me)" },
)

/**
 * Test tag of an action in a message sheet.
 */
internal fun messageSheetActionTag(action: MessageAction) =
    "chat_room_message_sheet:action_${action.name}"

private const val EMOJI_PICKER_HEIGHT_FRACTION = 0.7f

internal const val CHAT_ROOM_MESSAGE_OPTIONS_SHEET_TAG = "chat_room_message_sheet:options"
internal const val CHAT_ROOM_MESSAGE_OPTIONS_OFFLINE_SWITCH_TAG =
    "chat_room_message_sheet:options_offline_switch"
internal const val CHAT_ROOM_MESSAGE_NOT_SENT_SHEET_TAG = "chat_room_message_sheet:not_sent"
internal const val CHAT_ROOM_MESSAGE_NOT_SENT_HEADER_TAG = "chat_room_message_sheet:not_sent_header"
internal const val CHAT_ROOM_REACTION_USER_AVATAR_TAG =
    "chat_room_message_sheet:reaction_user_avatar"
