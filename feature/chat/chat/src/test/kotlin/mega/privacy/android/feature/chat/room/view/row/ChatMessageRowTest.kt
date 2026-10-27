package mega.privacy.android.feature.chat.room.view.row

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.management.TitleChangeMessage
import mega.privacy.android.domain.entity.chat.messages.normal.TextMessage
import mega.privacy.android.feature.chat.components.CHAT_MESSAGE_CONTAINER_CHECKBOX_TAG
import mega.privacy.android.feature.chat.components.CHAT_MESSAGE_CONTAINER_FORWARD_TAG
import mega.privacy.android.feature.chat.components.CHAT_MESSAGE_CONTAINER_SEND_ERROR_TAG
import mega.privacy.android.feature.chat.components.reaction.TEST_TAG_CHAT_MESSAGE_ADD_REACTION_CHIP
import mega.privacy.android.feature.chat.components.reaction.TEST_TAG_CHAT_MESSAGE_REACTION_CHIP
import mega.privacy.android.feature.chat.components.reaction.model.UIReaction
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

@RunWith(AndroidJUnit4::class)
class ChatMessageRowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onLongClick = mock<(ChatMessageItem) -> Unit>()
    private val onSelectionChanged = mock<(ChatMessageItem, Boolean) -> Unit>()
    private val onForwardClick = mock<(ChatMessageItem) -> Unit>()
    private val onNotSentClick = mock<(ChatMessageItem) -> Unit>()
    private val onReactionClick = mock<(ChatMessageItem, String) -> Unit>()
    private val onReactionLongClick = mock<(ChatMessageItem, String) -> Unit>()
    private val onMoreReactionsClick = mock<(ChatMessageItem) -> Unit>()
    private val onBodyClick = mock<() -> Unit>()

    private fun setRow(
        item: ChatMessageItem,
        isSelectMode: Boolean = false,
        isSelected: Boolean = false,
        senderAvatar: ChatSenderAvatar? = null,
        canLongClick: Boolean = true,
    ) {
        composeRule.setContent {
            ChatMessageRow(
                item = item,
                isSelectMode = isSelectMode,
                isSelected = isSelected,
                senderAvatar = senderAvatar,
                callbacks = ChatMessageRowCallbacks(
                    onLongClick = onLongClick.takeIf { canLongClick },
                    onSelectionChanged = onSelectionChanged,
                    onForwardClick = onForwardClick,
                    onNotSentClick = onNotSentClick,
                    onReactionClick = onReactionClick,
                    onReactionLongClick = onReactionLongClick,
                    onMoreReactionsClick = onMoreReactionsClick,
                ),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .testTag(BODY_TAG)
                        .messageClickable { onBodyClick() },
                )
            }
        }
    }

    @Test
    fun `test that the body tap invokes the body click when the message was sent`() {
        setRow(userItem())

        composeRule.onNodeWithTag(BODY_TAG, useUnmergedTree = true).performClick()

        verify(onBodyClick).invoke()
        verifyNoInteractions(onNotSentClick)
    }

    @Test
    fun `test that the body long press invokes onLongClick with the item`() {
        val item = userItem()
        setRow(item)

        composeRule.onNodeWithTag(BODY_TAG, useUnmergedTree = true).performTouchInput { longClick() }

        verify(onLongClick).invoke(item)
    }

    @Test
    fun `test that the body tap invokes onNotSentClick when the message has a send error`() {
        val item = userItem(isMine = true, status = ChatMessageStatus.SERVER_REJECTED)
        setRow(item)

        composeRule.onNodeWithTag(BODY_TAG, useUnmergedTree = true).performClick()

        verify(onNotSentClick).invoke(item)
        verifyNoInteractions(onBodyClick)
    }

    @Test
    fun `test that the body long press invokes onNotSentClick when the message has a send error`() {
        val item = userItem(isMine = true, status = ChatMessageStatus.SENDING_MANUAL)
        setRow(item)

        composeRule.onNodeWithTag(BODY_TAG, useUnmergedTree = true).performTouchInput { longClick() }

        verify(onNotSentClick).invoke(item)
        verifyNoInteractions(onLongClick)
    }

    @Test
    fun `test that the send error text is shown when the message has a send error`() {
        setRow(userItem(isMine = true, status = ChatMessageStatus.SERVER_REJECTED))

        composeRule.onNodeWithTag(CHAT_MESSAGE_CONTAINER_SEND_ERROR_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the forward button invokes onForwardClick with the item`() {
        val item = userItem()
        setRow(item)

        composeRule.onNodeWithTag(CHAT_MESSAGE_CONTAINER_FORWARD_TAG).performClick()

        verify(onForwardClick).invoke(item)
    }

    @Test
    fun `test that the forward button is not shown when the item does not show the forward icon`() {
        setRow(userItem(showsForwardIcon = false))

        composeRule.onNodeWithTag(CHAT_MESSAGE_CONTAINER_FORWARD_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that a row tap in select mode invokes onSelectionChanged instead of the body click`() {
        val item = userItem()
        setRow(item, isSelectMode = true, isSelected = false)

        composeRule.onNodeWithTag(BODY_TAG, useUnmergedTree = true).performClick()

        verify(onSelectionChanged).invoke(item, true)
        verifyNoInteractions(onBodyClick)
    }

    @Test
    fun `test that the body long press does nothing in select mode`() {
        setRow(userItem(), isSelectMode = true)

        composeRule.onNodeWithTag(BODY_TAG, useUnmergedTree = true).performTouchInput { longClick() }

        verifyNoInteractions(onLongClick)
    }

    @Test
    fun `test that a row that is not selectable does not show the checkbox in select mode`() {
        setRow(managementItem(), isSelectMode = true)

        composeRule.onNodeWithTag(CHAT_MESSAGE_CONTAINER_CHECKBOX_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that a row that is not selectable keeps the body click in select mode`() {
        setRow(managementItem(), isSelectMode = true)

        composeRule.onNodeWithTag(BODY_TAG, useUnmergedTree = true).performClick()

        verify(onBodyClick).invoke()
        verify(onSelectionChanged, never()).invoke(any(), any())
    }

    @Test
    fun `test that the avatar is drawn when the row has a sender avatar`() {
        setRow(userItem(isMine = false), senderAvatar = senderAvatar)

        composeRule.onNodeWithTag(CHAT_MESSAGE_ROW_AVATAR_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the avatar is not drawn when the message is mine`() {
        setRow(userItem(isMine = true), senderAvatar = senderAvatar)

        composeRule.onNodeWithTag(CHAT_MESSAGE_ROW_AVATAR_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the avatar is not drawn when the row has no sender avatar`() {
        setRow(userItem(isMine = false), senderAvatar = null)

        composeRule.onNodeWithTag(CHAT_MESSAGE_ROW_AVATAR_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that a reaction tap invokes onReactionClick with the item and the emoji`() {
        val item = userItem(reactions = listOf(reaction))
        setRow(item)

        composeRule.onNodeWithTag(TEST_TAG_CHAT_MESSAGE_REACTION_CHIP, useUnmergedTree = true)
            .performClick()

        verify(onReactionClick).invoke(item, reaction.reaction)
    }

    @Test
    fun `test that a reaction long press invokes onReactionLongClick with the item and the emoji`() {
        val item = userItem(reactions = listOf(reaction))
        setRow(item)

        composeRule.onNodeWithTag(TEST_TAG_CHAT_MESSAGE_REACTION_CHIP, useUnmergedTree = true)
            .performTouchInput { longClick() }

        verify(onReactionLongClick).invoke(item, reaction.reaction)
    }

    @Test
    fun `test that the add reaction chip invokes onMoreReactionsClick with the item`() {
        val item = userItem(reactions = listOf(reaction))
        setRow(item)

        composeRule.onNodeWithTag(TEST_TAG_CHAT_MESSAGE_ADD_REACTION_CHIP, useUnmergedTree = true)
            .performClick()

        verify(onMoreReactionsClick).invoke(item)
    }

    private fun userItem(
        isMine: Boolean = false,
        status: ChatMessageStatus = ChatMessageStatus.SEEN,
        showsForwardIcon: Boolean = true,
        reactions: List<UIReaction> = emptyList(),
    ) = ChatMessageItem.UserMessageItem(
        message = TextMessage(
            chatId = 1L,
            msgId = 2L,
            time = 0L,
            isMine = isMine,
            isDeletable = true,
            isEditable = true,
            userHandle = 3L,
            reactions = emptyList(),
            status = status,
            content = "Hello",
            rowId = 4L,
            isEdited = false,
            hasOtherLink = false,
        ),
        reactions = reactions.toImmutableList(),
        showsForwardIcon = showsForwardIcon,
    )

    private fun managementItem() = ChatMessageItem.ManagementMessageItem(
        message = TitleChangeMessage(
            chatId = 1L,
            msgId = 2L,
            time = 0L,
            isDeletable = false,
            isEditable = false,
            isMine = false,
            userHandle = 3L,
            reactions = emptyList(),
            status = ChatMessageStatus.SEEN,
            content = "Title",
        ),
        reactions = persistentListOf(),
    )

    private val senderAvatar = ChatSenderAvatar(name = "Ann", imageFilePath = null, color = null)

    private val reaction = UIReaction(reaction = "👍", count = 1, hasMe = false)

    private companion object {
        const val BODY_TAG = "chat_message_row_test:body"
    }
}
