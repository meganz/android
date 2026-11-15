package mega.privacy.android.feature.chat.room.view.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.collections.immutable.persistentListOf
import mega.privacy.android.core.ui.test.fromPluralId
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.ContactAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.VoiceClipMessage
import mega.privacy.android.domain.entity.chat.messages.invalid.SignatureInvalidMessage
import mega.privacy.android.domain.entity.chat.messages.management.CallStartedMessage
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.chat.ChatDefaultFile
import mega.privacy.android.feature.chat.components.message.file.FILE_MESSAGE_VIEW_ROOT_TAG
import mega.privacy.android.feature.chat.room.model.ChatListItem
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.InvalidMessageReason
import mega.privacy.android.feature.chat.room.view.row.CHAT_MESSAGE_ROW_AVATAR_TAG
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import kotlin.time.Duration.Companion.seconds

@RunWith(AndroidJUnit4::class)
class ChatListItemRowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val texts = previewChatMessageListTexts()
    private val onFileClick = mock<(NodeAttachmentMessage) -> Unit>()
    private val onVoiceClipShown = mock<(VoiceClipMessage) -> Unit>()

    private fun setRow(
        item: ChatListItem,
        drawsSenderAvatar: Boolean = false,
        unreadCount: Int = 0,
    ) {
        composeRule.setContent {
            ChatListItemRow(
                item = item,
                drawsSenderAvatar = drawsSenderAvatar,
                unreadCount = unreadCount,
                chat = previewChatMessageListChat(),
                texts = texts,
                isSelectMode = false,
                isSelected = false,
                source = PreviewChatMessageRowSource,
                callbacks = previewChatMessageRowCallbacks(),
                actions = previewChatMessageRowActions().copy(
                    onFileClick = onFileClick,
                    onVoiceClipShown = onVoiceClipShown,
                ),
            )
        }
    }

    @Test
    fun `test that a text message shows the text row`() {
        setRow(previewTextItem(previewTextMessage(msgId = 1L, content = "Hello Ann")))

        composeRule.onNodeWithText("Hello Ann").assertIsDisplayed()
    }

    @Test
    fun `test that a contact attachment message shows the unrecognised message text`() {
        setRow(
            ChatMessageItem.UserMessageItem(
                message = contactAttachmentMessage(),
                reactions = persistentListOf(),
                showsForwardIcon = true,
            )
        )

        composeRule.onNodeWithText(
            composeRule.activity.getString(sharedR.string.error_message_unrecognizable)
        ).assertIsDisplayed()
    }

    @Test
    fun `test that an invalid message shows the text of its reason`() {
        setRow(
            ChatMessageItem.InvalidMessageItem(
                message = SignatureInvalidMessage(
                    chatId = 1L,
                    msgId = 1L,
                    time = 0L,
                    isDeletable = false,
                    isEditable = false,
                    isMine = false,
                    userHandle = 2L,
                    reactions = emptyList(),
                    status = ChatMessageStatus.SEEN,
                    content = null,
                ),
                reactions = persistentListOf(),
                reason = InvalidMessageReason.SignatureInvalid,
            )
        )

        composeRule.onNodeWithText(sharedR.string.error_message_invalid_signature)
            .assertIsDisplayed()
    }

    @Test
    fun `test that a call message shows the call row`() {
        setRow(
            ChatMessageItem.ManagementMessageItem(
                message = CallStartedMessage(
                    chatId = 1L,
                    msgId = 1L,
                    time = 0L,
                    isDeletable = false,
                    isEditable = false,
                    isMine = false,
                    userHandle = 2L,
                    reactions = emptyList(),
                    status = ChatMessageStatus.SEEN,
                    content = null,
                ),
                reactions = persistentListOf(),
            )
        )

        composeRule.onNodeWithText(sharedR.string.call_started_messages).assertIsDisplayed()
    }

    @Test
    fun `test that a message header shows the unread messages text with the unread count`() {
        setRow(
            item = ChatListItem.MessageHeaderItem(
                messageId = 1L,
                timeSent = 0L,
                senderHandle = 2L,
                isShownAsMine = false,
                showsDate = false,
                showsUnreadHeader = true,
            ),
            unreadCount = 3,
        )

        composeRule.onNodeWithText(fromPluralId(sharedR.plurals.number_unread_messages, 3, 3))
            .assertIsDisplayed()
    }

    @Test
    fun `test that the first message header shows the first message header row`() {
        setRow(ChatListItem.FirstMessageHeaderItem)

        composeRule.onNodeWithText(
            sharedR.string.chat_chatroom_first_message_header_mega_info_text
        ).assertIsDisplayed()
    }

    @Test
    fun `test that a tap on a node attachment invokes onFileClick with the message`() {
        val message = nodeAttachmentMessage()
        setRow(
            ChatMessageItem.UserMessageItem(
                message = message,
                reactions = persistentListOf(),
                showsForwardIcon = true,
            )
        )

        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_ROOT_TAG, useUnmergedTree = true)
            .performClick()

        verify(onFileClick).invoke(message)
    }

    @Test
    fun `test that a voice clip row invokes onVoiceClipShown with the message`() {
        val message = voiceClipMessage()
        setRow(
            ChatMessageItem.UserMessageItem(
                message = message,
                reactions = persistentListOf(),
                showsForwardIcon = true,
            )
        )
        composeRule.waitForIdle()

        verify(onVoiceClipShown).invoke(message)
    }

    @Test
    fun `test that the row draws the sender avatar when drawsSenderAvatar is true`() {
        setRow(
            item = previewTextItem(previewTextMessage(msgId = 1L, isMine = false)),
            drawsSenderAvatar = true,
        )

        composeRule.onNodeWithTag(CHAT_MESSAGE_ROW_AVATAR_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the row does not draw the sender avatar when drawsSenderAvatar is false`() {
        setRow(
            item = previewTextItem(previewTextMessage(msgId = 1L, isMine = false)),
            drawsSenderAvatar = false,
        )

        composeRule.onNodeWithTag(CHAT_MESSAGE_ROW_AVATAR_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    private fun contactAttachmentMessage() = ContactAttachmentMessage(
        chatId = 1L,
        msgId = 1L,
        time = 0L,
        isDeletable = true,
        isEditable = false,
        isMine = false,
        userHandle = 2L,
        reactions = emptyList(),
        status = ChatMessageStatus.SEEN,
        content = null,
        rowId = 1L,
        contactEmail = "bob@mega.co.nz",
        contactUserName = "Bob",
        contactHandle = 3L,
        isMe = false,
        isContact = true,
        isVerified = false,
    )

    private fun nodeAttachmentMessage(): NodeAttachmentMessage {
        val file = mock<ChatDefaultFile> {
            on { id } doReturn NodeId(1L)
            on { name } doReturn "file.pdf"
            on { size } doReturn 30L
            on { type } doReturn PdfFileTypeInfo
        }
        return NodeAttachmentMessage(
            chatId = 1L,
            msgId = 1L,
            time = 0L,
            isDeletable = true,
            isEditable = false,
            isMine = false,
            userHandle = 2L,
            reactions = emptyList(),
            status = ChatMessageStatus.SEEN,
            content = null,
            exists = true,
            rowId = 1L,
            fileNode = file,
        )
    }

    private fun voiceClipMessage() = VoiceClipMessage(
        chatId = 1L,
        msgId = 1L,
        time = 0L,
        isDeletable = true,
        isEditable = false,
        isMine = false,
        userHandle = 2L,
        reactions = emptyList(),
        status = ChatMessageStatus.SEEN,
        content = null,
        exists = true,
        rowId = 1L,
        fileNode = mock<ChatDefaultFile>(),
        name = "voice_clip.m4a",
        size = 8L,
        duration = 30.seconds,
    )
}
