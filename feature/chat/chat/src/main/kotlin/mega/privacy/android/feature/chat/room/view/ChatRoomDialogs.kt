package mega.privacy.android.feature.chat.room.view

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.dialogs.BasicDialog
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
 */
@Immutable
data class ChatRoomDialogTexts(
    val endCallForAllTitle: String,
    val endCallForAllMessage: String,
    val noContactsTitle: String,
    val noContactsMessage: String,
    val allContactsAddedTitle: String,
    val allContactsAddedMessage: String,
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

internal fun previewChatRoomDialogTexts() = ChatRoomDialogTexts(
    endCallForAllTitle = "End call for all?",
    endCallForAllMessage = "This will end the call for all participants.",
    noContactsTitle = "No contacts",
    noContactsMessage = "You have no contacts to add to this chat. If you want to add " +
            "participants, first invite them to your contact list.",
    allContactsAddedTitle = "All contacts added",
    allContactsAddedMessage = "You’ve already added all your contacts to this chat. If you " +
            "want to add more participants, first invite them to your contact list.",
)

internal const val END_CALL_FOR_ALL_DIALOG_TAG = "chat_room_dialogs:end_call_for_all"
internal const val INVITE_CONTACTS_DIALOG_TAG = "chat_room_dialogs:invite_contacts"
