package mega.privacy.android.feature.chat.room.view

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.components.dialogs.BasicDialogButton
import mega.android.core.ui.components.dialogs.VERTICAL
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The texts of the chat room dialogs that the caller supplies.
 *
 * @property endCallForAllTitle Title of the dialog that confirms to end the call for all.
 * @property endCallForAllMessage Message of the dialog that confirms to end the call for all.
 * @property noContactsTitle Title of the dialog that shows when the user has no contacts to add
 * to the chat room.
 * @property noContactsMessage Message of the dialog that shows when the user has no contacts to
 * add to the chat room.
 * @property allContactsAddedTitle Title of the dialog that shows when all the contacts of the
 * user are already in the chat room.
 * @property allContactsAddedMessage Message of the dialog that shows when all the contacts of the
 * user are already in the chat room.
 * @property participatingInACall Message of the dialog that shows when the user starts a call
 * while the user is in another call.
 * @property joinCallTitle Title of the dialog that joins the call of a group while the user is in
 * another call.
 * @property answerCallTitle Title of the dialog that answers the call of a 1:1 chat room while the
 * user is in another call.
 * @property joinAnotherCallMessage Message of the dialog that joins or answers a call while the
 * user is in another call.
 * @property holdAndJoinAction Label of the button that puts the other call on hold and joins.
 * @property holdAndAnswerAction Label of the button that puts the other call on hold and answers.
 * @property endAndJoinAction Label of the button that ends the other call and joins.
 * @property endAndAnswerAction Label of the button that ends the other call and answers.
 * @property deleteMessageTitle Title of the dialog that confirms to remove one message.
 * @property deleteMessagesTitle Title of the dialog that confirms to remove several messages.
 */
@Immutable
data class ChatRoomDialogTexts(
    val endCallForAllTitle: String,
    val endCallForAllMessage: String,
    val noContactsTitle: String,
    val noContactsMessage: String,
    val allContactsAddedTitle: String,
    val allContactsAddedMessage: String,
    val participatingInACall: String,
    val joinCallTitle: String,
    val answerCallTitle: String,
    val joinAnotherCallMessage: String,
    val holdAndJoinAction: String,
    val holdAndAnswerAction: String,
    val endAndJoinAction: String,
    val endAndAnswerAction: String,
    val deleteMessageTitle: String,
    val deleteMessagesTitle: String,
)

/**
 * Asks the user to confirm that the call of the chat room ends for all the participants.
 */
@Composable
internal fun EndCallForAllDialog(
    texts: ChatRoomDialogTexts,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    BasicDialog(
        modifier = Modifier.testTag(END_CALL_FOR_ALL_DIALOG_TAG),
        title = texts.endCallForAllTitle,
        description = texts.endCallForAllMessage,
        positiveButtonText = stringResource(sharedR.string.general_yes),
        onPositiveButtonClicked = onConfirm,
        negativeButtonText = stringResource(sharedR.string.general_no),
        onNegativeButtonClicked = onDismiss,
        onDismiss = onDismiss,
    )
}

/**
 * Tells the user that no contact can be added to the chat room, and offers to invite new
 * contacts.
 *
 * @param allContactsAdded True when all the contacts of the user are already in the chat room,
 * false when the user has no contacts.
 */
@Composable
internal fun InviteContactsDialog(
    allContactsAdded: Boolean,
    texts: ChatRoomDialogTexts,
    onInvite: () -> Unit,
    onDismiss: () -> Unit,
) {
    BasicDialog(
        modifier = Modifier.testTag(INVITE_CONTACTS_DIALOG_TAG),
        title = if (allContactsAdded) texts.allContactsAddedTitle else texts.noContactsTitle,
        description = if (allContactsAdded) {
            texts.allContactsAddedMessage
        } else {
            texts.noContactsMessage
        },
        positiveButtonText = stringResource(sharedR.string.contact_invite),
        onPositiveButtonClicked = onInvite,
        negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
        onNegativeButtonClicked = onDismiss,
        onDismiss = onDismiss,
    )
}

/**
 * Asks the user how to leave the call that the user is in, so that the user can join or answer
 * the call of the chat room. The user can put the other call on hold only when there is one other
 * call, because the user can have only one call on hold.
 *
 * @param isGroup True when the chat room is a group, which joins the call instead of answering it.
 * @param canHoldOtherCall True when the user can put the other call on hold.
 */
@Composable
internal fun JoinAnswerCallDialog(
    isGroup: Boolean,
    canHoldOtherCall: Boolean,
    texts: ChatRoomDialogTexts,
    onHoldAndAnswer: () -> Unit,
    onEndAndAnswer: () -> Unit,
    onDismiss: () -> Unit,
) {
    val endAndAnswerButton = BasicDialogButton(
        text = if (isGroup) texts.endAndJoinAction else texts.endAndAnswerAction,
        onClick = onEndAndAnswer,
    )
    val cancelButton = BasicDialogButton(
        text = stringResource(sharedR.string.general_dialog_cancel_button),
        onClick = onDismiss,
    )
    BasicDialog(
        modifier = Modifier.testTag(JOIN_ANSWER_CALL_DIALOG_TAG),
        title = if (isGroup) texts.joinCallTitle else texts.answerCallTitle,
        description = if (canHoldOtherCall) {
            texts.joinAnotherCallMessage
        } else {
            stringResource(sharedR.string.can_only_join_one_call_error_message)
        },
        buttons = if (canHoldOtherCall) {
            persistentListOf(
                BasicDialogButton(
                    text = if (isGroup) texts.holdAndJoinAction else texts.holdAndAnswerAction,
                    onClick = onHoldAndAnswer,
                ),
                endAndAnswerButton,
                cancelButton,
            )
        } else {
            persistentListOf(endAndAnswerButton, cancelButton)
        },
        onDismissRequest = onDismiss,
        buttonDirection = VERTICAL,
    )
}

/**
 * Tells the user that a call cannot start while the user is in another call.
 *
 * @param onConfirm Returns to the call that the user is in.
 */
@Composable
internal fun ParticipatingInACallDialog(
    texts: ChatRoomDialogTexts,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    BasicDialog(
        modifier = Modifier.testTag(PARTICIPATING_IN_A_CALL_DIALOG_TAG),
        description = texts.participatingInACall,
        positiveButtonText = stringResource(sharedR.string.general_ok),
        onPositiveButtonClicked = onConfirm,
        onDismiss = onDismiss,
    )
}

/**
 * Asks the user to confirm that the selected messages are removed from the chat room.
 *
 * @param messagesCount Number of messages to remove. The title is singular for one message.
 */
@Composable
internal fun DeleteMessagesDialog(
    messagesCount: Int,
    texts: ChatRoomDialogTexts,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    BasicDialog(
        modifier = Modifier.testTag(DELETE_MESSAGES_DIALOG_TAG),
        title = if (messagesCount == 1) texts.deleteMessageTitle else texts.deleteMessagesTitle,
        positiveButtonText = stringResource(sharedR.string.general_remove),
        onPositiveButtonClicked = onConfirm,
        negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
        onNegativeButtonClicked = onDismiss,
        onDismiss = onDismiss,
    )
}

/**
 * Tells the user that the files cannot be added to the cloud drive, because the storage of the
 * owner of the shared folder is full.
 */
@Composable
internal fun ForeignStorageOverQuotaDialog(onDismiss: () -> Unit) {
    BasicDialog(
        modifier = Modifier.testTag(FOREIGN_STORAGE_OVER_QUOTA_DIALOG_TAG),
        description = stringResource(sharedR.string.incoming_share_storage_quota_warning_message),
        positiveButtonText = stringResource(sharedR.string.general_ok),
        onPositiveButtonClicked = onDismiss,
        onDismiss = onDismiss,
    )
}

@CombinedThemePreviews
@Composable
private fun EndCallForAllDialogPreview() {
    AndroidThemeForPreviews {
        EndCallForAllDialog(
            texts = previewChatRoomDialogTexts(),
            onConfirm = {},
            onDismiss = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun InviteContactsDialogPreview() {
    AndroidThemeForPreviews {
        InviteContactsDialog(
            allContactsAdded = false,
            texts = previewChatRoomDialogTexts(),
            onInvite = {},
            onDismiss = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun JoinAnswerCallDialogPreview() {
    AndroidThemeForPreviews {
        JoinAnswerCallDialog(
            isGroup = false,
            canHoldOtherCall = true,
            texts = previewChatRoomDialogTexts(),
            onHoldAndAnswer = {},
            onEndAndAnswer = {},
            onDismiss = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun ParticipatingInACallDialogPreview() {
    AndroidThemeForPreviews {
        ParticipatingInACallDialog(
            texts = previewChatRoomDialogTexts(),
            onConfirm = {},
            onDismiss = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun DeleteMessagesDialogPreview() {
    AndroidThemeForPreviews {
        DeleteMessagesDialog(
            messagesCount = 2,
            texts = previewChatRoomDialogTexts(),
            onConfirm = {},
            onDismiss = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun ForeignStorageOverQuotaDialogPreview() {
    AndroidThemeForPreviews {
        ForeignStorageOverQuotaDialog(onDismiss = {})
    }
}

internal fun previewChatRoomDialogTexts() = ChatRoomDialogTexts(
    endCallForAllTitle = "End call for all?",
    endCallForAllMessage = "This will end the call for all participants.",
    noContactsTitle = "No contacts",
    noContactsMessage = "You have no contacts to add to this chat. If you want to add " +
            "participants, first invite them to your contact list.",
    allContactsAddedTitle = "All contacts added",
    allContactsAddedMessage = "You’ve already added all your contacts to this chat. If you " +
            "want to add more participants, first invite them to your contact list.",
    participatingInACall = "Another call in progress. Please end your current call before " +
            "making another.",
    joinCallTitle = "Join call",
    answerCallTitle = "Answer call",
    joinAnotherCallMessage = "To join this call you have to end or hold the current call.",
    holdAndJoinAction = "Hold and join",
    holdAndAnswerAction = "Hold and answer",
    endAndJoinAction = "End and join",
    endAndAnswerAction = "End and answer",
    deleteMessageTitle = "Remove message?",
    deleteMessagesTitle = "Remove messages?",
)

internal const val END_CALL_FOR_ALL_DIALOG_TAG = "chat_room_dialogs:end_call_for_all"
internal const val INVITE_CONTACTS_DIALOG_TAG = "chat_room_dialogs:invite_contacts"
internal const val JOIN_ANSWER_CALL_DIALOG_TAG = "chat_room_dialogs:join_answer_call"
internal const val PARTICIPATING_IN_A_CALL_DIALOG_TAG = "chat_room_dialogs:participating_in_a_call"
internal const val DELETE_MESSAGES_DIALOG_TAG = "chat_room_dialogs:delete_messages"
internal const val FOREIGN_STORAGE_OVER_QUOTA_DIALOG_TAG =
    "chat_room_dialogs:foreign_storage_over_quota"
