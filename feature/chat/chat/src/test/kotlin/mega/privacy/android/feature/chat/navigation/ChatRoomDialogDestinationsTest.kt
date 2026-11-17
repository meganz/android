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
import mega.privacy.android.feature.chat.room.view.DELETE_MESSAGES_DIALOG_TAG
import mega.privacy.android.feature.chat.room.view.END_CALL_FOR_ALL_DIALOG_TAG
import mega.privacy.android.feature.chat.room.view.FOREIGN_STORAGE_OVER_QUOTA_DIALOG_TAG
import mega.privacy.android.feature.chat.room.view.INVITE_CONTACTS_DIALOG_TAG
import mega.privacy.android.feature.chat.room.view.JOIN_ANSWER_CALL_DIALOG_TAG
import mega.privacy.android.feature.chat.room.view.PARTICIPATING_IN_A_CALL_DIALOG_TAG
import mega.privacy.android.feature.chat.room.view.previewChatRoomDialogTexts
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.InviteContactNavKey
import mega.privacy.android.navigation.destination.LegacyMeetingNavKey
import mega.privacy.android.navigation.destination.MeetingNavKeyInfo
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

    @Test
    fun `test that the join answer call dialog returns the hold and answer result when hold and answer is clicked`() {
        setContent(
            ChatRoomJoinAnswerCallDialogNavKey(
                chatId = CHAT_ID,
                isGroup = false,
                canHoldOtherCall = true,
            )
        )

        composeTestRule.onNodeWithTag(JOIN_ANSWER_CALL_DIALOG_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText(texts.answerCallTitle).assertIsDisplayed()
        composeTestRule.onNodeWithText(texts.holdAndAnswerAction).performClick()

        verify(navigationHandler).returnResult(
            ChatRoomDialogResult.KEY,
            ChatRoomDialogResult.HoldAndAnswerCall(CHAT_ID),
        )
    }

    @Test
    fun `test that the join answer call dialog returns the end and answer result when end and join is clicked`() {
        setContent(
            ChatRoomJoinAnswerCallDialogNavKey(
                chatId = CHAT_ID,
                isGroup = true,
                canHoldOtherCall = true,
            )
        )

        composeTestRule.onNodeWithText(texts.joinCallTitle).assertIsDisplayed()
        composeTestRule.onNodeWithText(texts.endAndJoinAction).performClick()

        verify(navigationHandler).returnResult(
            ChatRoomDialogResult.KEY,
            ChatRoomDialogResult.EndAndAnswerCall(CHAT_ID),
        )
    }

    @Test
    fun `test that the join answer call dialog offers only end and answer when the other call cannot be held`() {
        setContent(
            ChatRoomJoinAnswerCallDialogNavKey(
                chatId = CHAT_ID,
                isGroup = false,
                canHoldOtherCall = false,
            )
        )

        composeTestRule.onNodeWithText(
            context.getString(sharedR.string.can_only_join_one_call_error_message)
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText(texts.holdAndAnswerAction).assertDoesNotExist()
        composeTestRule.onNodeWithText(texts.endAndAnswerAction).assertIsDisplayed()
    }

    @Test
    fun `test that the join answer call dialog closes without a result when it is cancelled`() {
        setContent(
            ChatRoomJoinAnswerCallDialogNavKey(
                chatId = CHAT_ID,
                isGroup = true,
                canHoldOtherCall = true,
            )
        )

        clickCancel()

        verify(navigationHandler).back()
        verify(navigationHandler, never()).returnResult(any(), any<ChatRoomDialogResult>())
    }

    @Test
    fun `test that the participating in a call dialog returns to the other call when it is confirmed`() {
        setContent(ChatRoomParticipatingInACallDialogNavKey(callChatId = OTHER_CHAT_ID))

        composeTestRule.onNodeWithTag(PARTICIPATING_IN_A_CALL_DIALOG_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText(texts.participatingInACall).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(sharedR.string.general_ok))
            .performClick()

        inOrder(navigationHandler) {
            verify(navigationHandler).back()
            verify(navigationHandler).navigate(
                LegacyMeetingNavKey(
                    chatId = OTHER_CHAT_ID,
                    meetingInfo = MeetingNavKeyInfo.ReturnToInProgressCall(isGuest = false),
                )
            )
        }
    }

    @Test
    fun `test that the delete messages dialog returns the delete messages result when it is confirmed`() {
        val messageIds = listOf(1L, 2L)
        setContent(ChatRoomDeleteMessagesDialogNavKey(chatId = CHAT_ID, messageIds = messageIds))

        composeTestRule.onNodeWithTag(DELETE_MESSAGES_DIALOG_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText(texts.deleteMessagesTitle).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(sharedR.string.general_remove))
            .performClick()

        verify(navigationHandler).returnResult(
            ChatRoomDialogResult.KEY,
            ChatRoomDialogResult.DeleteMessages(chatId = CHAT_ID, messageIds = messageIds),
        )
    }

    @Test
    fun `test that the delete messages dialog shows the singular title when there is one message`() {
        setContent(ChatRoomDeleteMessagesDialogNavKey(chatId = CHAT_ID, messageIds = listOf(1L)))

        composeTestRule.onNodeWithText(texts.deleteMessageTitle).assertIsDisplayed()
    }

    @Test
    fun `test that the delete messages dialog closes without a result when it is cancelled`() {
        setContent(ChatRoomDeleteMessagesDialogNavKey(chatId = CHAT_ID, messageIds = listOf(1L)))

        clickCancel()

        verify(navigationHandler).back()
        verify(navigationHandler, never()).returnResult(any(), any<ChatRoomDialogResult>())
    }

    @Test
    fun `test that the foreign storage over quota dialog closes when it is confirmed`() {
        setContent(ChatRoomForeignStorageOverQuotaDialogNavKey)

        composeTestRule.onNodeWithTag(FOREIGN_STORAGE_OVER_QUOTA_DIALOG_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText(
            context.getString(sharedR.string.incoming_share_storage_quota_warning_message)
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(sharedR.string.general_ok))
            .performClick()

        verify(navigationHandler).back()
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
        const val OTHER_CHAT_ID = 456L
    }
}
