package mega.privacy.android.feature.chat.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.DialogProperties
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.DialogSceneStrategy
import kotlinx.serialization.Serializable
import mega.privacy.android.domain.entity.chat.ChatPushNotificationMuteOption
import mega.privacy.android.feature.chat.list.view.ChatDoNotDisturbDialog
import mega.privacy.android.feature.chat.managehistory.view.ClearChatHistoryDialog
import mega.privacy.android.feature.chat.room.view.ChatRoomDialogTexts
import mega.privacy.android.feature.chat.room.view.DeleteMessagesDialog
import mega.privacy.android.feature.chat.room.view.EndCallForAllDialog
import mega.privacy.android.feature.chat.room.view.ForeignStorageOverQuotaDialog
import mega.privacy.android.feature.chat.room.view.InviteContactsDialog
import mega.privacy.android.feature.chat.room.view.JoinAnswerCallDialog
import mega.privacy.android.feature.chat.room.view.ParticipatingInACallDialog
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.InviteContactNavKey
import mega.privacy.android.navigation.destination.LegacyMeetingNavKey
import mega.privacy.android.navigation.destination.MeetingNavKeyInfo

/**
 * Dialog that confirms to delete all the messages of a chat room.
 *
 * @property chatId Id of the chat room.
 * @property isMeeting True when the chat room is a meeting, which changes the wording.
 */
@Serializable
data class ChatRoomClearHistoryDialogNavKey(
    val chatId: Long,
    val isMeeting: Boolean,
) : NavKey

/**
 * Dialog that lets the user select how long the notifications of a chat room stay muted.
 *
 * @property chatId Id of the chat room.
 * @property options Mute periods to offer, in the order that the dialog shows them.
 */
@Serializable
data class ChatRoomMuteDialogNavKey(
    val chatId: Long,
    val options: List<ChatPushNotificationMuteOption>,
) : NavKey

/**
 * Dialog that confirms to end the call of a chat room for all the participants.
 *
 * @property chatId Id of the chat room.
 */
@Serializable
data class ChatRoomEndCallForAllDialogNavKey(val chatId: Long) : NavKey

/**
 * Dialog that shows when the user cannot add a contact to a chat room, and offers to invite new
 * contacts.
 *
 * @property allContactsAdded True when all the contacts of the user are already in the chat room,
 * false when the user has no contacts.
 */
@Serializable
data class ChatRoomInviteContactsDialogNavKey(val allContactsAdded: Boolean) : NavKey

/**
 * Dialog that asks the user how to leave the call that the user is in, so that the user can join
 * or answer the call of a chat room.
 *
 * @property chatId Id of the chat room.
 * @property isGroup True when the chat room is a group.
 * @property canHoldOtherCall True when the user can put the other call on hold.
 */
@Serializable
data class ChatRoomJoinAnswerCallDialogNavKey(
    val chatId: Long,
    val isGroup: Boolean,
    val canHoldOtherCall: Boolean,
) : NavKey

/**
 * Dialog that shows when the user starts a call while the user is in another call.
 *
 * @property callChatId Id of the chat room of the call that the user is in.
 */
@Serializable
data class ChatRoomParticipatingInACallDialogNavKey(val callChatId: Long) : NavKey

/**
 * Dialog that confirms to remove messages from a chat room.
 *
 * @property chatId Id of the chat room.
 * @property messageIds Ids of the messages to remove.
 */
@Serializable
data class ChatRoomDeleteMessagesDialogNavKey(
    val chatId: Long,
    val messageIds: List<Long>,
) : NavKey

/**
 * Dialog that shows when files cannot be added to the cloud drive, because the storage of the
 * owner of the shared folder is full.
 */
@Serializable
data object ChatRoomForeignStorageOverQuotaDialogNavKey : NavKey

/**
 * The action that the user confirms in a chat room dialog. The dialog returns it under [KEY],
 * and the chat room with the same [chatId] runs it.
 */
sealed interface ChatRoomDialogResult {

    /**
     * Id of the chat room that runs the action.
     */
    val chatId: Long

    /**
     * Delete all the messages of the chat room.
     */
    data class ClearHistory(override val chatId: Long) : ChatRoomDialogResult

    /**
     * Mute the notifications of the chat room.
     *
     * @property option How long the notifications stay muted.
     */
    data class Mute(
        override val chatId: Long,
        val option: ChatPushNotificationMuteOption,
    ) : ChatRoomDialogResult

    /**
     * End the call of the chat room for all the participants.
     */
    data class EndCallForAll(override val chatId: Long) : ChatRoomDialogResult

    /**
     * Put the other call on hold, then join or answer the call of the chat room.
     */
    data class HoldAndAnswerCall(override val chatId: Long) : ChatRoomDialogResult

    /**
     * End the other call, then join or answer the call of the chat room.
     */
    data class EndAndAnswerCall(override val chatId: Long) : ChatRoomDialogResult

    /**
     * Remove the messages from the chat room.
     *
     * @property messageIds Ids of the messages to remove.
     */
    data class DeleteMessages(
        override val chatId: Long,
        val messageIds: List<Long>,
    ) : ChatRoomDialogResult

    companion object {
        /**
         * The key that the chat room dialogs return their result under.
         */
        const val KEY = "ChatRoomDialogResult"
    }
}

/**
 * Registers the dialogs of the chat room.
 *
 * @param navigationHandler Closes the dialogs, returns their results and opens the destinations
 * that they lead to.
 * @param texts Texts of the dialogs that the caller supplies.
 */
fun EntryProviderScope<NavKey>.chatRoomDialogDestinations(
    navigationHandler: NavigationHandler,
    texts: @Composable () -> ChatRoomDialogTexts,
) {
    entry<ChatRoomClearHistoryDialogNavKey>(
        metadata = dialogMetadata("Clear chat history dialog")
    ) { key ->
        ClearChatHistoryDialog(
            isMeeting = key.isMeeting,
            onConfirm = {
                navigationHandler.returnResult(
                    ChatRoomDialogResult.KEY,
                    ChatRoomDialogResult.ClearHistory(key.chatId),
                )
            },
            onDismiss = navigationHandler::back,
        )
    }

    entry<ChatRoomMuteDialogNavKey>(
        metadata = dialogMetadata("Mute chat notifications dialog")
    ) { key ->
        // The dialog also dismisses itself after the user selects an option. The result already
        // closes the dialog, so a second close must not remove the chat room below it.
        var isOptionSelected by remember { mutableStateOf(false) }
        ChatDoNotDisturbDialog(
            options = key.options,
            onOptionSelected = { option ->
                isOptionSelected = true
                navigationHandler.returnResult(
                    ChatRoomDialogResult.KEY,
                    ChatRoomDialogResult.Mute(chatId = key.chatId, option = option),
                )
            },
            onDismiss = { if (!isOptionSelected) navigationHandler.back() },
        )
    }

    entry<ChatRoomEndCallForAllDialogNavKey>(
        metadata = dialogMetadata("End call for all dialog")
    ) { key ->
        EndCallForAllDialog(
            texts = texts(),
            onConfirm = {
                navigationHandler.returnResult(
                    ChatRoomDialogResult.KEY,
                    ChatRoomDialogResult.EndCallForAll(key.chatId),
                )
            },
            onDismiss = navigationHandler::back,
        )
    }

    entry<ChatRoomInviteContactsDialogNavKey>(
        metadata = dialogMetadata("Invite contacts dialog")
    ) { key ->
        InviteContactsDialog(
            allContactsAdded = key.allContactsAdded,
            texts = texts(),
            onInvite = {
                navigationHandler.back()
                navigationHandler.navigate(InviteContactNavKey())
            },
            onDismiss = navigationHandler::back,
        )
    }

    entry<ChatRoomJoinAnswerCallDialogNavKey>(
        metadata = dialogMetadata("Join or answer call dialog")
    ) { key ->
        JoinAnswerCallDialog(
            isGroup = key.isGroup,
            canHoldOtherCall = key.canHoldOtherCall,
            texts = texts(),
            onHoldAndAnswer = {
                navigationHandler.returnResult(
                    ChatRoomDialogResult.KEY,
                    ChatRoomDialogResult.HoldAndAnswerCall(key.chatId),
                )
            },
            onEndAndAnswer = {
                navigationHandler.returnResult(
                    ChatRoomDialogResult.KEY,
                    ChatRoomDialogResult.EndAndAnswerCall(key.chatId),
                )
            },
            onDismiss = navigationHandler::back,
        )
    }

    entry<ChatRoomParticipatingInACallDialogNavKey>(
        metadata = dialogMetadata("Participating in a call dialog")
    ) { key ->
        ParticipatingInACallDialog(
            texts = texts(),
            onConfirm = {
                navigationHandler.back()
                navigationHandler.navigate(
                    LegacyMeetingNavKey(
                        chatId = key.callChatId,
                        meetingInfo = MeetingNavKeyInfo.ReturnToInProgressCall(isGuest = false),
                    )
                )
            },
            onDismiss = navigationHandler::back,
        )
    }

    entry<ChatRoomDeleteMessagesDialogNavKey>(
        metadata = dialogMetadata("Remove messages dialog")
    ) { key ->
        DeleteMessagesDialog(
            messagesCount = key.messageIds.size,
            texts = texts(),
            onConfirm = {
                navigationHandler.returnResult(
                    ChatRoomDialogResult.KEY,
                    ChatRoomDialogResult.DeleteMessages(
                        chatId = key.chatId,
                        messageIds = key.messageIds,
                    ),
                )
            },
            onDismiss = navigationHandler::back,
        )
    }

    entry<ChatRoomForeignStorageOverQuotaDialogNavKey>(
        metadata = dialogMetadata("Storage quota of the shared folder owner dialog")
    ) {
        ForeignStorageOverQuotaDialog(onDismiss = navigationHandler::back)
    }
}

private fun dialogMetadata(windowTitle: String) =
    DialogSceneStrategy.dialog(DialogProperties(windowTitle = windowTitle))
