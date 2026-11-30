package mega.privacy.android.feature.chat.list.view

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.android.core.ui.components.contact.state.ContactItemStatus
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.chat.list.model.ChatRoomUiItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatRoomItemViewTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun setupComposeContent(item: ChatRoomUiItem) {
        composeRule.setContent {
            AndroidThemeForPreviews {
                ChatRoomItemView(item = item, onItemClick = {})
            }
        }
    }

    @Test
    fun `test that the last message skeleton is shown instead of the last message when the last message is loading`() {
        setupComposeContent(chatRow(isLastMessageLoading = true))

        composeRule.onNodeWithTag(CHAT_ROOM_ITEM_MESSAGE_SKELETON_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag(CHAT_ROOM_ITEM_MESSAGE_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the timestamp is shown when the last message is loading`() {
        setupComposeContent(chatRow(isLastMessageLoading = true))

        composeRule.onNodeWithTag(CHAT_ROOM_ITEM_TIMESTAMP_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("Today 14:25")
    }

    @Test
    fun `test that the last message is shown when the last message is not loading`() {
        setupComposeContent(chatRow(isLastMessageLoading = false))

        composeRule.onNodeWithTag(CHAT_ROOM_ITEM_MESSAGE_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("Anna: Seeya all soon!")
        composeRule.onNodeWithTag(CHAT_ROOM_ITEM_MESSAGE_SKELETON_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the private icon is shown when the chat room is private`() {
        setupComposeContent(chatRow(isPrivate = true))

        composeRule.onNodeWithTag(CHAT_ROOM_ITEM_PRIVATE_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the private icon is not shown when the chat room is not private`() {
        setupComposeContent(chatRow(isPrivate = false))

        composeRule.onNodeWithTag(CHAT_ROOM_ITEM_PRIVATE_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    private fun chatRow(
        isLastMessageLoading: Boolean = false,
        isPrivate: Boolean = false,
    ) = ChatRoomUiItem(
        chatId = 1L,
        title = "Recipe test #14",
        lastMessage = "Anna: Seeya all soon!",
        lastTimestampFormatted = "Today 14:25",
        header = null,
        pendingMeeting = null,
        showRecurringIcon = false,
        unreadCount = 0,
        isMuted = false,
        highlight = false,
        isNoteToSelf = false,
        isPrivate = isPrivate,
        avatar = ChatRoomUiItem.ChatRoomUiAvatar.Group,
        status = ContactItemStatus.Unknown,
        hasOngoingCall = false,
        isLastMessageLoading = isLastMessageLoading,
    )
}
