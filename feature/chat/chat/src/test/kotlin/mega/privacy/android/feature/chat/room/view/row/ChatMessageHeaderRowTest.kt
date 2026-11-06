package mega.privacy.android.feature.chat.room.view.row

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.fromPluralId
import mega.privacy.android.feature.chat.components.CHAT_UNREAD_MESSAGE_VIEW_TAG
import mega.privacy.android.feature.chat.components.DATE_HEADER_TAG
import mega.privacy.android.feature.chat.components.TIME_HEADER_TIME_TAG
import mega.privacy.android.feature.chat.components.TIME_HEADER_USER_NAME_TAG
import mega.privacy.android.feature.chat.room.model.ChatListItem
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class ChatMessageHeaderRowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun setRow(item: ChatListItem.MessageHeaderItem, senderName: String? = SENDER_NAME) {
        composeRule.setContent {
            ChatMessageHeaderRow(
                item = item,
                unreadCount = UNREAD_COUNT,
                senderName = senderName,
                zoneId = ZoneOffset.UTC,
                today = today,
            )
        }
    }

    @Test
    fun `test that the unread header is shown when the item shows the unread header`() {
        setRow(headerItem(showsUnreadHeader = true))

        composeRule.onNodeWithTag(CHAT_UNREAD_MESSAGE_VIEW_TAG, useUnmergedTree = true)
            .assertTextEquals(
                fromPluralId(sharedR.plurals.number_unread_messages, UNREAD_COUNT)
            )
    }

    @Test
    fun `test that the unread header is not shown when the item does not show the unread header`() {
        setRow(headerItem(showsUnreadHeader = false))

        composeRule.onNodeWithTag(CHAT_UNREAD_MESSAGE_VIEW_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the date header shows the today text when the item shows the date of today`() {
        setRow(headerItem(showsDate = true))

        composeRule.onNodeWithTag(DATE_HEADER_TAG, useUnmergedTree = true)
            .assertTextEquals(fromId(sharedR.string.label_today))
    }

    @Test
    fun `test that the date header is not shown when the item does not show the date`() {
        setRow(headerItem(showsDate = false))

        composeRule.onNodeWithTag(DATE_HEADER_TAG, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `test that the time header is shown`() {
        setRow(headerItem())

        composeRule.onNodeWithTag(TIME_HEADER_TIME_TAG, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `test that the time header shows the sender name when the message is from another user`() {
        setRow(headerItem(isShownAsMine = false))

        composeRule.onNodeWithTag(TIME_HEADER_USER_NAME_TAG, useUnmergedTree = true)
            .assertTextEquals(SENDER_NAME)
    }

    @Test
    fun `test that the time header does not show the sender name when the message is mine`() {
        setRow(headerItem(isShownAsMine = true))

        composeRule.onNodeWithTag(TIME_HEADER_USER_NAME_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the time header does not show the sender name when the item has no sender`() {
        setRow(headerItem(senderHandle = null))

        composeRule.onNodeWithTag(TIME_HEADER_USER_NAME_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the time header does not show the sender name when the sender name is null`() {
        setRow(headerItem(), senderName = null)

        composeRule.onNodeWithTag(TIME_HEADER_USER_NAME_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    private fun headerItem(
        senderHandle: Long? = 2L,
        isShownAsMine: Boolean = false,
        showsDate: Boolean = false,
        showsUnreadHeader: Boolean = false,
    ) = ChatListItem.MessageHeaderItem(
        messageId = 1L,
        timeSent = today.atTime(10, 15).toEpochSecond(ZoneOffset.UTC),
        senderHandle = senderHandle,
        isShownAsMine = isShownAsMine,
        showsDate = showsDate,
        showsUnreadHeader = showsUnreadHeader,
    )

    private val today = LocalDate.of(2026, 10, 27)

    private companion object {
        const val UNREAD_COUNT = 5
        const val SENDER_NAME = "Ann"
    }
}
