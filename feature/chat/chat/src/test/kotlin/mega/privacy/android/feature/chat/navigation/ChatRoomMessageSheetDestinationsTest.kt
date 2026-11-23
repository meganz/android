package mega.privacy.android.feature.chat.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.feature.chat.components.emoji.TEST_TAG_CHAT_EMOJI_PICKER
import mega.privacy.android.feature.chat.components.reaction.TEST_TAG_ADD_MORE_REACTIONS
import mega.privacy.android.feature.chat.components.reaction.TEST_TAG_THUMBS_UP_REACTION
import mega.privacy.android.feature.chat.room.actions.model.MessageAction
import mega.privacy.android.feature.chat.room.view.CHAT_ROOM_MESSAGE_NOT_SENT_HEADER_TAG
import mega.privacy.android.feature.chat.room.view.CHAT_ROOM_MESSAGE_OPTIONS_OFFLINE_SWITCH_TAG
import mega.privacy.android.feature.chat.room.view.CHAT_ROOM_MESSAGE_OPTIONS_SHEET_TAG
import mega.privacy.android.feature.chat.room.view.messageSheetActionTag
import mega.privacy.android.feature.chat.room.view.previewChatMessageActionTexts
import mega.privacy.android.feature.chat.room.view.previewChatRoomMessageSheetTexts
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.mobile.analytics.event.ChatConversationSelectActionMenuItemEvent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class ChatRoomMessageSheetDestinationsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val analyticsRule = AnalyticsTestRule()

    private val navigationHandler = mock<NavigationHandler>()
    private val texts = previewChatRoomMessageSheetTexts()
    private val actionTexts = previewChatMessageActionTexts()

    private val underTest: (NavKey) -> NavEntry<NavKey> = entryProvider {
        chatRoomMessageSheetDestinations(
            navigationHandler = navigationHandler,
            texts = { texts },
            actionTexts = { actionTexts },
        )
    }

    @Test
    fun `test that the options sheet shows only the actions of the key`() {
        setContent(optionsKey(actions = listOf(MessageAction.Copy, MessageAction.Delete)))

        composeTestRule.onNodeWithTag(CHAT_ROOM_MESSAGE_OPTIONS_SHEET_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(messageSheetActionTag(MessageAction.Copy))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(messageSheetActionTag(MessageAction.Delete))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(messageSheetActionTag(MessageAction.Forward))
            .assertDoesNotExist()
    }

    @Test
    fun `test that the options sheet returns the action result when an action is clicked`() {
        setContent(optionsKey(actions = listOf(MessageAction.Copy, MessageAction.Select)))

        composeTestRule.onNodeWithTag(messageSheetActionTag(MessageAction.Select)).performClick()

        verify(navigationHandler).returnResult(
            ChatRoomMessageSheetResult.KEY,
            ChatRoomMessageSheetResult.ActionSelected(
                chatId = CHAT_ID,
                messageId = MESSAGE_ID,
                action = MessageAction.Select,
            ),
        )
        assertThat(analyticsRule.events).contains(ChatConversationSelectActionMenuItemEvent)
    }

    @Test
    fun `test that the options sheet returns the reaction result when a quick reaction is clicked`() {
        setContent(optionsKey(actions = listOf(MessageAction.Copy)))

        composeTestRule.onNodeWithTag(TEST_TAG_THUMBS_UP_REACTION).performClick()

        verify(navigationHandler).returnResult(
            ChatRoomMessageSheetResult.KEY,
            ChatRoomMessageSheetResult.ReactionSelected(
                chatId = CHAT_ID,
                messageId = MESSAGE_ID,
                reaction = "👍",
            ),
        )
    }

    @Test
    fun `test that the options sheet opens the emoji picker in its place when more reactions is clicked`() {
        setContent(optionsKey(actions = listOf(MessageAction.Copy)))

        composeTestRule.onNodeWithTag(TEST_TAG_ADD_MORE_REACTIONS).performClick()

        inOrder(navigationHandler) {
            verify(navigationHandler).back()
            verify(navigationHandler).navigate(
                ChatRoomEmojiPickerSheetNavKey(chatId = CHAT_ID, messageId = MESSAGE_ID),
                null,
            )
        }
        verify(navigationHandler, never()).returnResult(any(), any<ChatRoomMessageSheetResult>())
    }

    @Test
    fun `test that the options sheet scrolls to the last action when the screen is short`() {
        setContent(
            key = optionsKey(actions = MessageAction.entries),
            modifier = Modifier.height(SHORT_SCREEN_HEIGHT.dp),
        )

        composeTestRule.onNodeWithTag(messageSheetActionTag(MessageAction.Delete))
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `test that the not sent sheet scrolls to the last action when the screen is short`() {
        setContent(
            key = notSentKey(actions = listOf(MessageAction.Retry, MessageAction.Delete)),
            modifier = Modifier.height(VERY_SHORT_SCREEN_HEIGHT.dp),
        )

        composeTestRule.onNodeWithTag(messageSheetActionTag(MessageAction.Delete))
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `test that the options sheet switch is on when the file is available offline`() {
        setContent(
            optionsKey(actions = listOf(MessageAction.AvailableOffline), isAvailableOffline = true)
        )

        composeTestRule.onNodeWithTag(CHAT_ROOM_MESSAGE_OPTIONS_OFFLINE_SWITCH_TAG).assertIsOn()
    }

    @Test
    fun `test that the options sheet switch returns the available offline action when it is clicked`() {
        setContent(
            optionsKey(actions = listOf(MessageAction.AvailableOffline), isAvailableOffline = false)
        )

        composeTestRule.onNodeWithTag(CHAT_ROOM_MESSAGE_OPTIONS_OFFLINE_SWITCH_TAG)
            .assertIsOff()
            .performClick()

        verify(navigationHandler).returnResult(
            ChatRoomMessageSheetResult.KEY,
            ChatRoomMessageSheetResult.ActionSelected(
                chatId = CHAT_ID,
                messageId = MESSAGE_ID,
                action = MessageAction.AvailableOffline,
            ),
        )
    }

    @Test
    fun `test that the emoji picker sheet shows the emoji picker`() {
        setContent(ChatRoomEmojiPickerSheetNavKey(chatId = CHAT_ID, messageId = MESSAGE_ID))

        composeTestRule.onNodeWithTag(TEST_TAG_CHAT_EMOJI_PICKER).assertExists()
    }

    @Test
    fun `test that the not sent sheet shows the not sent title when the message was rejected`() {
        setContent(notSentKey(actions = listOf(MessageAction.Retry, MessageAction.Delete)))

        composeTestRule.onNodeWithTag(CHAT_ROOM_MESSAGE_NOT_SENT_HEADER_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText(texts.notSentTitle).assertIsDisplayed()
        composeTestRule.onNodeWithText(texts.transfersPausedTitle).assertDoesNotExist()
    }

    @Test
    fun `test that the not sent sheet shows the transfers paused title when the transfers can resume`() {
        setContent(notSentKey(actions = listOf(MessageAction.ResumeTransfers, MessageAction.Delete)))

        composeTestRule.onNodeWithText(texts.transfersPausedTitle).assertIsDisplayed()
        composeTestRule.onNodeWithText(texts.notSentTitle).assertDoesNotExist()
    }

    @Test
    fun `test that the not sent sheet returns the action result when retry is clicked`() {
        setContent(notSentKey(actions = listOf(MessageAction.Retry, MessageAction.Delete)))

        composeTestRule.onNodeWithText(actionTexts.retry).performClick()

        verify(navigationHandler).returnResult(
            ChatRoomMessageSheetResult.KEY,
            ChatRoomMessageSheetResult.ActionSelected(
                chatId = CHAT_ID,
                messageId = MESSAGE_ID,
                action = MessageAction.Retry,
            ),
        )
    }

    private fun optionsKey(
        actions: List<MessageAction>,
        isAvailableOffline: Boolean = false,
    ) = ChatRoomMessageOptionsSheetNavKey(
        chatId = CHAT_ID,
        messageId = MESSAGE_ID,
        actions = actions,
        isAvailableOffline = isAvailableOffline,
    )

    private fun notSentKey(actions: List<MessageAction>) = ChatRoomMessageNotSentSheetNavKey(
        chatId = CHAT_ID,
        messageId = MESSAGE_ID,
        actions = actions,
    )

    private fun setContent(key: NavKey, modifier: Modifier = Modifier) {
        val entry = underTest(key)
        composeTestRule.setContent { Box(modifier = modifier) { entry.Content() } }
    }

    private companion object {
        const val CHAT_ID = 123L
        const val MESSAGE_ID = 456L
        const val SHORT_SCREEN_HEIGHT = 200
        const val VERY_SHORT_SCREEN_HEIGHT = 100
    }
}
