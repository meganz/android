package mega.privacy.android.feature.chat.room.view.row

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.collections.immutable.persistentListOf
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.domain.entity.ChatRoomPermission
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.management.AlterParticipantsMessage
import mega.privacy.android.domain.entity.chat.messages.management.CallStartedMessage
import mega.privacy.android.domain.entity.chat.messages.management.ChatLinkCreatedMessage
import mega.privacy.android.domain.entity.chat.messages.management.ChatLinkRemovedMessage
import mega.privacy.android.domain.entity.chat.messages.management.ManagementMessage
import mega.privacy.android.domain.entity.chat.messages.management.PermissionChangeMessage
import mega.privacy.android.domain.entity.chat.messages.management.TitleChangeMessage
import mega.privacy.android.domain.entity.chat.messages.management.TruncateHistoryMessage
import mega.privacy.android.feature.chat.components.message.management.CHAT_MANAGEMENT_MESSAGE_TAG
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
class ManagementMessageRowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onLongClick = mock<(ChatMessageItem) -> Unit>()

    private fun setRow(
        message: ManagementMessage,
        ownerName: String? = OWNER,
        targetName: String? = TARGET,
    ) {
        composeRule.setContent {
            ManagementMessageRow(
                item = ChatMessageItem.ManagementMessageItem(
                    message = message,
                    reactions = persistentListOf(),
                ),
                ownerName = ownerName,
                targetName = targetName,
                selfJoinedTemplate = SELF_JOINED_TEMPLATE,
                isSelectMode = false,
                callbacks = ChatMessageRowCallbacks(
                    onLongClick = onLongClick,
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

    @Test
    fun `test that the row shows the added participant and who added them when another user adds a participant`() {
        setRow(alterParticipantsMessage(privilege = ChatRoomPermission.Standard, handleOfAction = 2L))

        composeRule.onNodeWithText(sharedR.string.non_format_message_add_participant, TARGET, OWNER)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the self joined text when a participant joins by themselves`() {
        setRow(alterParticipantsMessage(privilege = ChatRoomPermission.Standard, handleOfAction = 1L))

        composeRule.onNodeWithText("$OWNER joined the group chat").assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the removed participant and who removed them when another user removes a participant`() {
        setRow(alterParticipantsMessage(privilege = ChatRoomPermission.Removed, handleOfAction = 2L))

        composeRule.onNodeWithText(
            sharedR.string.non_format_message_remove_participant,
            TARGET,
            OWNER,
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the left text when a participant leaves by themselves`() {
        setRow(alterParticipantsMessage(privilege = ChatRoomPermission.Removed, handleOfAction = 1L))

        composeRule.onNodeWithText(
            sharedR.string.non_format_message_participant_left_group_chat,
            OWNER,
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the host text when the permission changes to moderator`() {
        setRow(permissionChangeMessage(ChatRoomPermission.Moderator))

        composeRule.onNodeWithText(
            sharedR.string.chat_chats_list_last_message_permissions_changed_to_host,
            TARGET,
            OWNER,
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the standard text when the permission changes to standard`() {
        setRow(permissionChangeMessage(ChatRoomPermission.Standard))

        composeRule.onNodeWithText(
            sharedR.string.chat_chats_list_last_message_permissions_changed_to_standard,
            TARGET,
            OWNER,
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the read only text when the permission changes to read only`() {
        setRow(permissionChangeMessage(ChatRoomPermission.ReadOnly))

        composeRule.onNodeWithText(
            sharedR.string.chat_chats_list_last_message_permissions_changed_to_read_only,
            TARGET,
            OWNER,
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the row shows nothing when the permission changes to a permission without text`() {
        setRow(permissionChangeMessage(ChatRoomPermission.Unknown))

        composeRule.onNodeWithTag(CHAT_MANAGEMENT_MESSAGE_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the row shows the owner and the new title when the title changes`() {
        setRow(
            TitleChangeMessage(
                chatId = 1L,
                msgId = 2L,
                time = 0L,
                isDeletable = false,
                isEditable = false,
                isMine = false,
                userHandle = 1L,
                reactions = emptyList(),
                status = ChatMessageStatus.SEEN,
                content = "New title",
            )
        )

        composeRule.onNodeWithText(
            sharedR.string.non_format_change_title_messages,
            OWNER,
            "New title",
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the history cleared text when the history is truncated`() {
        setRow(
            TruncateHistoryMessage(
                chatId = 1L,
                msgId = 2L,
                time = 0L,
                isDeletable = false,
                isEditable = false,
                isMine = false,
                userHandle = 1L,
                reactions = emptyList(),
                status = ChatMessageStatus.SEEN,
                content = null,
            )
        )

        composeRule.onNodeWithText(sharedR.string.history_cleared_by, OWNER).assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the link created text when a chat link is created`() {
        setRow(
            ChatLinkCreatedMessage(
                chatId = 1L,
                msgId = 2L,
                time = 0L,
                isDeletable = false,
                isEditable = false,
                isMine = false,
                userHandle = 1L,
                reactions = emptyList(),
                status = ChatMessageStatus.SEEN,
                content = null,
            )
        )

        composeRule.onNodeWithText(sharedR.string.message_created_chat_link, OWNER)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the link removed text when a chat link is removed`() {
        setRow(
            ChatLinkRemovedMessage(
                chatId = 1L,
                msgId = 2L,
                time = 0L,
                isDeletable = false,
                isEditable = false,
                isMine = false,
                userHandle = 1L,
                reactions = emptyList(),
                status = ChatMessageStatus.SEEN,
                content = null,
            )
        )

        composeRule.onNodeWithText(sharedR.string.message_deleted_chat_link, OWNER)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the unknown name when the names are not known`() {
        setRow(
            message = alterParticipantsMessage(
                privilege = ChatRoomPermission.Standard,
                handleOfAction = 2L,
            ),
            ownerName = null,
            targetName = null,
        )
        val unknownName = composeRule.activity.getString(
            sharedR.string.chat_last_message_sender_unknown
        )

        composeRule.onNodeWithText(
            sharedR.string.non_format_message_add_participant,
            unknownName,
            unknownName,
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the row shows nothing when the message type is not supported`() {
        setRow(
            CallStartedMessage(
                chatId = 1L,
                msgId = 2L,
                time = 0L,
                isDeletable = false,
                isEditable = false,
                isMine = false,
                userHandle = 1L,
                reactions = emptyList(),
                status = ChatMessageStatus.SEEN,
                content = null,
            )
        )

        composeRule.onNodeWithTag(CHAT_MANAGEMENT_MESSAGE_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that a long press on the text does not invoke onLongClick`() {
        setRow(alterParticipantsMessage(privilege = ChatRoomPermission.Standard, handleOfAction = 2L))

        composeRule.onNodeWithTag(CHAT_MANAGEMENT_MESSAGE_TAG).performTouchInput { longClick() }

        verify(onLongClick, never()).invoke(any())
    }

    private fun alterParticipantsMessage(privilege: ChatRoomPermission, handleOfAction: Long) =
        AlterParticipantsMessage(
            chatId = 1L,
            msgId = 2L,
            time = 0L,
            isDeletable = false,
            isEditable = false,
            isMine = false,
            userHandle = 1L,
            reactions = emptyList(),
            status = ChatMessageStatus.SEEN,
            content = null,
            privilege = privilege,
            handleOfAction = handleOfAction,
        )

    private fun permissionChangeMessage(privilege: ChatRoomPermission) = PermissionChangeMessage(
        chatId = 1L,
        msgId = 2L,
        time = 0L,
        isDeletable = false,
        isEditable = false,
        isMine = false,
        userHandle = 1L,
        reactions = emptyList(),
        status = ChatMessageStatus.SEEN,
        content = null,
        privilege = privilege,
        handleOfAction = 2L,
    )

    private companion object {
        const val OWNER = "Ann"
        const val TARGET = "Bob"
        const val SELF_JOINED_TEMPLATE = "%1\$s joined the group chat"
    }
}
