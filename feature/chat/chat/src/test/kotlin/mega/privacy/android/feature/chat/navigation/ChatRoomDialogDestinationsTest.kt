package mega.privacy.android.feature.chat.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import mega.privacy.android.domain.entity.chat.ChatPushNotificationMuteOption
import mega.privacy.android.feature.chat.managehistory.view.CLEAR_CHAT_HISTORY_DIALOG_TAG
import mega.privacy.android.feature.chat.room.view.END_CALL_FOR_ALL_DIALOG_TAG
import mega.privacy.android.feature.chat.room.view.INVITE_CONTACTS_DIALOG_TAG
import mega.privacy.android.feature.chat.room.view.previewChatRoomDialogTexts
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.InviteContactNavKey
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Test
import org.junit.Rule
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class ChatRoomDialogDestinationsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val navigationHandler = mock<NavigationHandler>()
    private val texts = previewChatRoomDialogTexts()

    private val underTest: (NavKey) -> NavEntry<NavKey> = entryProvider {
        chatRoomDialogDestinations(navigationHandler = navigationHandler, texts = { texts })
    }

    @Test
    fun `test that the clear history dialog returns the clear history result when it is confirmed`() {
        setContent(ChatRoomClearHistoryDialogNavKey(chatId = CHAT_ID, isMeeting = false))

        composeTestRule.onNodeWithTag(CLEAR_CHAT_HISTORY_DIALOG_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(sharedR.string.general_clear))
            .performClick()

        verify(navigationHandler).returnResult(
            ChatRoomDialogResult.KEY,
            ChatRoomDialogResult.ClearHistory(CHAT_ID),
        )
    }

    @Test
    fun `test that the clear history dialog closes without a result when it is cancelled`() {
        setContent(ChatRoomClearHistoryDialogNavKey(chatId = CHAT_ID, isMeeting = true))

        clickCancel()

        verify(navigationHandler).back()
        verify(navigationHandler, never()).returnResult(any(), any<ChatRoomDialogResult>())
    }

    @Test
    fun `test that the mute dialog returns the mute result with the selected option`() {
        setContent(
            ChatRoomMuteDialogNavKey(
                chatId = CHAT_ID,
                options = listOf(
                    ChatPushNotificationMuteOption.Mute30Minutes,
                    ChatPushNotificationMuteOption.MuteUntilTurnBackOn,
                ),
            )
        )

        composeTestRule.onNodeWithText(
            context.getString(sharedR.string.contact_info_mute_option_until_turned_back_on)
        ).performClick()

        verify(navigationHandler).returnResult(
            ChatRoomDialogResult.KEY,
            ChatRoomDialogResult.Mute(
                chatId = CHAT_ID,
                option = ChatPushNotificationMuteOption.MuteUntilTurnBackOn,
            ),
        )
        verify(navigationHandler, never()).back()
    }

    @Test
    fun `test that the mute dialog closes without a result when it is cancelled`() {
        setContent(
            ChatRoomMuteDialogNavKey(
                chatId = CHAT_ID,
                options = listOf(ChatPushNotificationMuteOption.Mute30Minutes),
            )
        )

        clickCancel()

        verify(navigationHandler).back()
        verify(navigationHandler, never()).returnResult(any(), any<ChatRoomDialogResult>())
    }

    @Test
    fun `test that the end call for all dialog returns the end call for all result when it is confirmed`() {
        setContent(ChatRoomEndCallForAllDialogNavKey(chatId = CHAT_ID))

        composeTestRule.onNodeWithTag(END_CALL_FOR_ALL_DIALOG_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText(texts.endCallForAllTitle).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(sharedR.string.general_yes))
            .performClick()

        verify(navigationHandler).returnResult(
            ChatRoomDialogResult.KEY,
            ChatRoomDialogResult.EndCallForAll(CHAT_ID),
        )
    }

    @Test
    fun `test that the end call for all dialog closes without a result when it is cancelled`() {
        setContent(ChatRoomEndCallForAllDialogNavKey(chatId = CHAT_ID))

        composeTestRule.onNodeWithText(context.getString(sharedR.string.general_no))
            .performClick()

        verify(navigationHandler).back()
        verify(navigationHandler, never()).returnResult(any(), any<ChatRoomDialogResult>())
    }

    @Test
    fun `test that the invite contacts dialog shows the no contacts texts when the user has no contacts`() {
        setContent(ChatRoomInviteContactsDialogNavKey(allContactsAdded = false))

        composeTestRule.onNodeWithTag(INVITE_CONTACTS_DIALOG_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText(texts.noContactsTitle).assertIsDisplayed()
        composeTestRule.onNodeWithText(texts.allContactsAddedTitle).assertDoesNotExist()
    }

    @Test
    fun `test that the invite contacts dialog shows the all contacts added texts when all contacts are in the chat room`() {
        setContent(ChatRoomInviteContactsDialogNavKey(allContactsAdded = true))

        composeTestRule.onNodeWithText(texts.allContactsAddedTitle).assertIsDisplayed()
        composeTestRule.onNodeWithText(texts.noContactsTitle).assertDoesNotExist()
    }

    @Test
    fun `test that the invite contacts dialog closes and opens the invite contact screen when invite is clicked`() {
        setContent(ChatRoomInviteContactsDialogNavKey(allContactsAdded = false))

        composeTestRule.onNodeWithText(context.getString(sharedR.string.contact_invite))
            .performClick()

        inOrder(navigationHandler) {
            verify(navigationHandler).back()
            verify(navigationHandler).navigate(InviteContactNavKey())
        }
    }

    @Test
    fun `test that the invite contacts dialog closes when it is cancelled`() {
        setContent(ChatRoomInviteContactsDialogNavKey(allContactsAdded = true))

        clickCancel()

        verify(navigationHandler).back()
        verify(navigationHandler, never()).navigate(any<NavKey>(), any())
    }

    private fun clickCancel() {
        composeTestRule.onNodeWithText(
            context.getString(sharedR.string.general_dialog_cancel_button)
        ).performClick()
    }

    private fun setContent(key: NavKey) {
        val entry = underTest(key)
        composeTestRule.setContent { entry.Content() }
    }

    private companion object {
        const val CHAT_ID = 123L
    }
}
