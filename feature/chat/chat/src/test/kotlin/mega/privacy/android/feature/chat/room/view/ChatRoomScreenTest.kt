package mega.privacy.android.feature.chat.room.view

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onChild
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.menu.TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.ChatRoomPermission
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.entity.contacts.UserChatStatus
import mega.privacy.android.feature.chat.room.info.model.ChatRoomInfoUiState
import mega.privacy.android.feature.chat.room.info.model.ChatRoomMenuOption
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
class ChatRoomScreenTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onBack = mock<() -> Unit>()
    private val onMenuOptionClick = mock<(ChatRoomMenuOption) -> Unit>()
    private val onCallAction = mock<(ChatRoomCallAction) -> Unit>()
    private val callTexts = previewChatRoomCallTexts()

    @Test
    fun `test that the app bar shows the title and the presence when the chat room is a 1on1 chat`() {
        setScreen(previewChatRoomInfoUiState(userChatStatus = UserChatStatus.Away))

        composeRule.onNodeWithText("Alice Smith").assertIsDisplayed()
        composeRule.onNodeWithText(string(sharedR.string.away_status)).assertIsDisplayed()
        composeRule.onNodeWithTag(CHAT_ROOM_STATUS_ICON_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(CHAT_ROOM_PRIVATE_ICON_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(CHAT_ROOM_MUTED_ICON_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the app bar shows the participants when the chat room is a group`() {
        setScreen(previewChatRoomInfoUiState(isGroup = true, isNotificationMuted = false))

        composeRule.onNodeWithText("5 participants").assertIsDisplayed()
        composeRule.onNodeWithTag(CHAT_ROOM_STATUS_ICON_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(CHAT_ROOM_MUTED_ICON_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the app bar shows the custom subtitle with the user when the group has a custom title`() {
        setScreen(
            previewChatRoomInfoUiState(isGroup = true)
                .copy(customSubtitleList = persistentListOf("Bob", "Carol"))
        )

        composeRule.onNodeWithText("Bob, Carol, Me").assertIsDisplayed()
    }

    @Test
    fun `test that the app bar shows the archived subtitle when the chat room is archived`() {
        val state = previewChatRoomInfoUiState()
        setScreen(state.copy(chatRoom = state.chatRoom.copy(isArchived = true)))

        composeRule.onNodeWithText("Archived").assertIsDisplayed()
    }

    @Test
    fun `test that the app bar shows the note to self title without icons when the chat room is the note to self chat`() {
        val state = previewChatRoomInfoUiState()
        setScreen(state.copy(chatRoom = state.chatRoom.copy(isNoteToSelf = true)))

        composeRule.onNodeWithText(string(sharedR.string.chat_note_to_self_chat_title))
            .assertIsDisplayed()
        composeRule.onNodeWithTag(CHAT_ROOM_PRIVATE_ICON_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the app bar shows the reconnecting subtitle when the chat room is not connected and Offline Mode is off`() {
        setScreen(previewChatRoomInfoUiState().copy(isConnected = false))

        composeRule.onNodeWithText(string(sharedR.string.invalid_connection_state))
            .assertIsDisplayed()
        composeRule.onNodeWithTag(CHAT_ROOM_NO_CONNECTION_PROMPT_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the app bar does not show the reconnecting subtitle when the chat room is in offline mode`() {
        setScreen(previewChatRoomInfoUiState(isOfflineMode = true))

        composeRule.onNodeWithText(string(sharedR.string.invalid_connection_state))
            .assertDoesNotExist()
    }

    @Test
    fun `test that the no connection prompt is shown when the chat room is in offline mode`() {
        setScreen(previewChatRoomInfoUiState(isOfflineMode = true))

        composeRule.onNodeWithTag(CHAT_ROOM_NO_CONNECTION_PROMPT_TAG).assertIsDisplayed()
        composeRule.onNodeWithText(string(sharedR.string.sync_no_network_state)).assertIsDisplayed()
    }

    @Test
    fun `test that the top call button is hidden when the chat room is in offline mode`() {
        setScreen(
            previewChatRoomInfoUiState(isGroup = true, isOfflineMode = true)
                .copy(isScheduledMeetingPending = true)
        )

        composeRule.onNodeWithTag(CHAT_ROOM_TOP_CALL_BUTTON_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the call actions are enabled when the chat room is online`() {
        setScreen(previewChatRoomInfoUiState())

        composeRule.onNodeWithTag(CHAT_ROOM_AUDIO_CALL_ACTION_TAG).onChild().assertIsEnabled()
        composeRule.onNodeWithTag(CHAT_ROOM_VIDEO_CALL_ACTION_TAG).onChild().assertIsEnabled()
    }

    @Test
    fun `test that the menu actions are listed but disabled when the chat room is in offline mode`() {
        setScreen(previewChatRoomInfoUiState(isOfflineMode = true))

        composeRule.onNodeWithTag(CHAT_ROOM_AUDIO_CALL_ACTION_TAG).onChild().assertIsNotEnabled()
        composeRule.onNodeWithTag(CHAT_ROOM_VIDEO_CALL_ACTION_TAG).onChild().assertIsNotEnabled()
        composeRule.onNodeWithTag(TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE).onChild().assertIsNotEnabled()
    }

    @Test
    fun `test that the audio call action is disabled when the option is not enabled`() {
        setScreen(
            previewChatRoomInfoUiState().copy(
                menuOptions = persistentListOf(ChatRoomMenuOption.AudioCall(enabled = false))
            )
        )

        composeRule.onNodeWithTag(CHAT_ROOM_AUDIO_CALL_ACTION_TAG).onChild().assertIsNotEnabled()
    }

    @Test
    fun `test that onMenuOptionClick is called with the audio call when the audio call action is clicked`() {
        setScreen(previewChatRoomInfoUiState())

        composeRule.onNodeWithTag(CHAT_ROOM_AUDIO_CALL_ACTION_TAG).performClick()

        verify(onMenuOptionClick).invoke(ChatRoomMenuOption.AudioCall(enabled = true))
        verify(onMenuOptionClick, never()).invoke(ChatRoomMenuOption.Info)
    }

    @Test
    fun `test that onMenuOptionClick is called with the video call when the video call action is clicked`() {
        setScreen(previewChatRoomInfoUiState())

        composeRule.onNodeWithTag(CHAT_ROOM_VIDEO_CALL_ACTION_TAG).performClick()

        verify(onMenuOptionClick).invoke(ChatRoomMenuOption.VideoCall(enabled = true))
    }

    @Test
    fun `test that onMenuOptionClick is called with the option when an overflow option is clicked`() {
        setScreen(previewChatRoomInfoUiState())

        composeRule.onNodeWithTag(TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE).performClick()
        composeRule.onNodeWithTag(CHAT_ROOM_ARCHIVE_ACTION_TAG).performClick()

        verify(onMenuOptionClick).invoke(ChatRoomMenuOption.Archive)
    }

    @Test
    fun `test that the overflow menu shows the caller label when the option has an app module text`() {
        setScreen(
            previewChatRoomInfoUiState(isGroup = true).copy(
                menuOptions = persistentListOf(
                    ChatRoomMenuOption.AddParticipants,
                    ChatRoomMenuOption.EndCallForAll,
                )
            )
        )

        composeRule.onNodeWithTag(TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE).performClick()

        composeRule.onNodeWithText("Add participants").assertIsDisplayed()
        composeRule.onNodeWithText("End call for all").assertIsDisplayed()
    }

    @Test
    fun `test that onMenuOptionClick is called with info when the title is clicked`() {
        setScreen(previewChatRoomInfoUiState())

        composeRule.onNodeWithText("Alice Smith").performClick()

        verify(onMenuOptionClick).invoke(ChatRoomMenuOption.Info)
    }

    @Test
    fun `test that onMenuOptionClick is not called when the title is clicked while the chat room is not connected`() {
        setScreen(previewChatRoomInfoUiState(isOfflineMode = true))

        composeRule.onNodeWithText("Alice Smith").performClick()

        verifyNoInteractions(onMenuOptionClick)
    }

    @Test
    fun `test that onMenuOptionClick is not called when the title is clicked in a read only 1on1 chat`() {
        val state = previewChatRoomInfoUiState()
        setScreen(
            state.copy(chatRoom = state.chatRoom.copy(ownPrivilege = ChatRoomPermission.ReadOnly))
        )

        composeRule.onNodeWithText("Alice Smith").performClick()

        verify(onMenuOptionClick, never()).invoke(ChatRoomMenuOption.Info)
    }

    @Test
    fun `test that onBack is called when the back button is clicked`() {
        setScreen(previewChatRoomInfoUiState())

        composeRule.onNodeWithContentDescription("Navigation Icon")
            .performClick()

        verify(onBack).invoke()
        verifyNoInteractions(onMenuOptionClick)
    }

    @Test
    fun `test that onBack is called when the back button is clicked while the chat room is loading`() {
        setScreen(ChatRoomInfoUiState.Loading)

        composeRule.onNodeWithContentDescription("Navigation Icon")
            .performClick()

        verify(onBack).invoke()
    }

    @Test
    fun `test that the banner and the call buttons are not shown when the chat room has no call`() {
        setScreen(previewChatRoomInfoUiState())

        composeRule.onNodeWithTag(CHAT_ROOM_RETURN_TO_CALL_BANNER_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(CHAT_ROOM_TOP_CALL_BUTTON_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(CHAT_ROOM_BOTTOM_CALL_ON_HOLD_BUTTON_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(CHAT_ROOM_BOTTOM_JOIN_CALL_BUTTON_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(CHAT_ROOM_BOTTOM_ANSWER_CALL_BUTTON_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the banner returns to the call when the user is in the call of the chat room`() {
        setScreen(previewChatRoomInfoUiState().copy(callInThisChat = call(THIS_CHAT_ID, InProgress)))

        composeRule.onNodeWithText(callTexts.returnToCall).assertIsDisplayed().performClick()

        verify(onCallAction).invoke(ChatRoomCallAction.ReturnToCall(THIS_CHAT_ID))
    }

    @Test
    fun `test that the banner answers the call when the 1on1 chat room has a call that the user is not in`() {
        setScreen(
            previewChatRoomInfoUiState(isNotificationMuted = true)
                .copy(callInThisChat = call(THIS_CHAT_ID, UserNoPresent))
        )

        composeRule.onNodeWithText(callTexts.joinCall).assertIsDisplayed().performClick()

        verify(onCallAction).invoke(ChatRoomCallAction.AnswerCall)
    }

    @Test
    fun `test that the banner shows return to call when the 1on1 chat room has a ringing call`() {
        setScreen(
            previewChatRoomInfoUiState(isNotificationMuted = true)
                .copy(callInThisChat = call(THIS_CHAT_ID, UserNoPresent).copy(isRinging = true))
        )

        composeRule.onNodeWithText(callTexts.returnToCall).assertIsDisplayed()
    }

    @Test
    fun `test that the banner shows join group call when the group has a call that the user is not in`() {
        setScreen(
            previewChatRoomInfoUiState(isGroup = true)
                .copy(callInThisChat = call(THIS_CHAT_ID, UserNoPresent))
        )

        composeRule.onNodeWithText(callTexts.joinGroupCall).assertIsDisplayed()
    }

    @Test
    fun `test that the banner shows join meeting when the meeting has a call that the user is not in`() {
        val state = previewChatRoomInfoUiState(isGroup = true)
        setScreen(
            state.copy(
                chatRoom = state.chatRoom.copy(isMeeting = true),
                callInThisChat = call(THIS_CHAT_ID, UserNoPresent),
            )
        )

        composeRule.onNodeWithText(callTexts.joinMeeting).assertIsDisplayed()
    }

    @Test
    fun `test that the banner returns to the call of another chat room when the user is in it`() {
        setScreen(
            previewChatRoomInfoUiState().copy(
                callsInOtherChats = persistentListOf(call(OTHER_CHAT_ID, InProgress)),
            )
        )

        composeRule.onNodeWithText(callTexts.returnToCall).assertIsDisplayed().performClick()

        verify(onCallAction).invoke(ChatRoomCallAction.ReturnToCall(OTHER_CHAT_ID))
    }

    @Test
    fun `test that the banner returns to the call of this chat room when the call of another chat room is on hold`() {
        setScreen(
            previewChatRoomInfoUiState().copy(
                callInThisChat = call(THIS_CHAT_ID, InProgress),
                callsInOtherChats = persistentListOf(
                    call(OTHER_CHAT_ID, InProgress).copy(isOnHold = true)
                ),
            )
        )

        composeRule.onNodeWithText(callTexts.returnToCall).performClick()

        verify(onCallAction).invoke(ChatRoomCallAction.ReturnToCall(THIS_CHAT_ID))
    }

    @Test
    fun `test that the banner is not shown when the chat room is not connected`() {
        setScreen(
            previewChatRoomInfoUiState(isOfflineMode = true)
                .copy(callInThisChat = call(THIS_CHAT_ID, InProgress))
        )

        composeRule.onNodeWithTag(CHAT_ROOM_RETURN_TO_CALL_BANNER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the banner is not shown when the user is in the 1on1 call from another client`() {
        setScreen(
            previewChatRoomInfoUiState().copy(
                callInThisChat = call(THIS_CHAT_ID, UserNoPresent),
                isParticipatingWithAnotherClient = true,
            )
        )

        composeRule.onNodeWithTag(CHAT_ROOM_RETURN_TO_CALL_BANNER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the banner is not shown when the 1on1 call is being ended`() {
        setScreen(
            previewChatRoomInfoUiState().copy(
                callInThisChat = call(THIS_CHAT_ID, InProgress),
                isOneToOneCallBeingEnded = true,
            )
        )

        composeRule.onNodeWithTag(CHAT_ROOM_RETURN_TO_CALL_BANNER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the banner is not shown when the scheduled meeting is pending and the user is not in the call`() {
        setScreen(
            previewChatRoomInfoUiState(isGroup = true).copy(
                callInThisChat = call(THIS_CHAT_ID, UserNoPresent),
                isScheduledMeetingPending = true,
            )
        )

        composeRule.onNodeWithTag(CHAT_ROOM_RETURN_TO_CALL_BANNER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the top call button starts the meeting when the scheduled meeting has no call`() {
        setScreen(previewChatRoomInfoUiState(isGroup = true).copy(isScheduledMeetingPending = true))

        composeRule.onNodeWithText(string(sharedR.string.btn_start_meeting))
            .assertIsDisplayed()
            .performClick()

        verify(onCallAction).invoke(ChatRoomCallAction.StartOrJoinMeeting)
    }

    @Test
    fun `test that the top call button joins the meeting when the scheduled meeting has a call that the user is not in`() {
        setScreen(
            previewChatRoomInfoUiState(isGroup = true).copy(
                isScheduledMeetingPending = true,
                callInThisChat = call(THIS_CHAT_ID, UserNoPresent),
            )
        )

        composeRule.onNodeWithText(string(sharedR.string.chat_meeting_actions_join))
            .assertIsDisplayed()
            .performClick()

        verify(onCallAction).invoke(ChatRoomCallAction.StartOrJoinMeeting)
    }

    @Test
    fun `test that the top call button is not shown when the user is in the call of the scheduled meeting`() {
        setScreen(
            previewChatRoomInfoUiState(isGroup = true).copy(
                isScheduledMeetingPending = true,
                callInThisChat = call(THIS_CHAT_ID, InProgress),
            )
        )

        composeRule.onNodeWithTag(CHAT_ROOM_TOP_CALL_BUTTON_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the top call button is not shown when the read only user cannot start the meeting`() {
        val state = previewChatRoomInfoUiState(isGroup = true)
        setScreen(
            state.copy(
                chatRoom = state.chatRoom.copy(ownPrivilege = ChatRoomPermission.ReadOnly),
                isScheduledMeetingPending = true,
            )
        )

        composeRule.onNodeWithTag(CHAT_ROOM_TOP_CALL_BUTTON_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the top call button is not shown when the chat room is archived`() {
        val state = previewChatRoomInfoUiState(isGroup = true)
        setScreen(
            state.copy(
                chatRoom = state.chatRoom.copy(isArchived = true),
                isScheduledMeetingPending = true,
            )
        )

        composeRule.onNodeWithTag(CHAT_ROOM_TOP_CALL_BUTTON_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the bottom call button returns to the call when the call of the chat room is on hold`() {
        setScreen(
            previewChatRoomInfoUiState().copy(
                callInThisChat = call(THIS_CHAT_ID, InProgress).copy(isOnHold = true),
                callsInOtherChats = persistentListOf(call(OTHER_CHAT_ID, InProgress)),
            )
        )

        composeRule.onNodeWithTag(CHAT_ROOM_BOTTOM_CALL_ON_HOLD_BUTTON_TAG).assertIsDisplayed()
        composeRule.onNodeWithText(callTexts.callOnHold).performClick()

        verify(onCallAction).invoke(ChatRoomCallAction.ReturnToCall(THIS_CHAT_ID))
    }

    @Test
    fun `test that the bottom call button answers the call when the 1on1 chat room has a call and the user is in another call`() {
        setScreen(
            previewChatRoomInfoUiState().copy(
                callInThisChat = call(THIS_CHAT_ID, UserNoPresent),
                callsInOtherChats = persistentListOf(call(OTHER_CHAT_ID, InProgress)),
            )
        )

        composeRule.onNodeWithTag(CHAT_ROOM_BOTTOM_ANSWER_CALL_BUTTON_TAG).assertIsDisplayed()
        composeRule.onNodeWithText(callTexts.answerCallAction).performClick()

        verify(onCallAction).invoke(ChatRoomCallAction.JoinCallFromOtherCall)
    }

    @Test
    fun `test that the bottom call button joins the call when the group has a call and the user is in another call`() {
        setScreen(
            previewChatRoomInfoUiState(isGroup = true).copy(
                callInThisChat = call(THIS_CHAT_ID, UserNoPresent),
                callsInOtherChats = persistentListOf(call(OTHER_CHAT_ID, InProgress)),
            )
        )

        composeRule.onNodeWithTag(CHAT_ROOM_BOTTOM_JOIN_CALL_BUTTON_TAG).assertIsDisplayed()
        composeRule.onNodeWithText(callTexts.joinCallAction).performClick()

        verify(onCallAction).invoke(ChatRoomCallAction.JoinCallFromOtherCall)
    }

    @Test
    fun `test that the bottom call button is not shown when the user is in no other call`() {
        setScreen(
            previewChatRoomInfoUiState().copy(callInThisChat = call(THIS_CHAT_ID, UserNoPresent))
        )

        composeRule.onNodeWithTag(CHAT_ROOM_BOTTOM_ANSWER_CALL_BUTTON_TAG).assertDoesNotExist()
    }

    private fun call(chatId: Long, status: ChatCallStatus) = ChatCall(
        chatId = chatId,
        callId = chatId + 100,
        status = status,
    )

    @Test
    fun `test that the content is padded below the top call button when the button is shown`() {
        setScreen(
            uiState = previewChatRoomInfoUiState(isGroup = true)
                .copy(isScheduledMeetingPending = true),
            content = paddedContent,
        )

        val buttonBounds = composeRule.onNodeWithTag(CHAT_ROOM_TOP_CALL_BUTTON_TAG)
            .getUnclippedBoundsInRoot()
        val contentBounds = composeRule.onNodeWithTag(CONTENT_TAG).getUnclippedBoundsInRoot()
        assertThat(contentBounds.top).isAtLeast(buttonBounds.bottom)
    }

    @Test
    fun `test that the content is padded above the bottom call button when the button is shown`() {
        setScreen(
            uiState = previewChatRoomInfoUiState().copy(
                callInThisChat = call(THIS_CHAT_ID, InProgress).copy(isOnHold = true),
                callsInOtherChats = persistentListOf(call(OTHER_CHAT_ID, InProgress)),
            ),
            content = paddedContent,
        )

        val buttonBounds = composeRule.onNodeWithTag(CHAT_ROOM_BOTTOM_CALL_ON_HOLD_BUTTON_TAG)
            .getUnclippedBoundsInRoot()
        val contentBounds = composeRule.onNodeWithTag(CONTENT_TAG).getUnclippedBoundsInRoot()
        assertThat(contentBounds.bottom).isAtMost(buttonBounds.top)
    }

    @Test
    fun `test that the content padding returns to the scaffold padding when the call button is hidden`() {
        val state = previewChatRoomInfoUiState(isGroup = true)
        var uiState by mutableStateOf<ChatRoomInfoUiState>(
            state.copy(isScheduledMeetingPending = true)
        )
        var contentTopPadding = 0.dp
        composeRule.setContent {
            AndroidThemeForPreviews {
                ChatRoomScreen(
                    uiState = uiState,
                    appBarTexts = previewChatRoomAppBarTexts(),
                    callTexts = callTexts,
                    onBack = onBack,
                    onMenuOptionClick = onMenuOptionClick,
                    onCallAction = onCallAction,
                    content = { contentTopPadding = it.calculateTopPadding() },
                )
            }
        }
        composeRule.waitForIdle()
        val paddingWithButton = contentTopPadding

        uiState = state
        composeRule.waitForIdle()

        assertThat(contentTopPadding).isLessThan(paddingWithButton)
    }

    private val paddedContent: @Composable (PaddingValues) -> Unit = { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag(CONTENT_TAG)
        )
    }

    @Test
    fun `test that onSelectClick is called when the Select option is clicked`() {
        val onSelectClick = mock<() -> Unit>()
        setScreen(previewChatRoomInfoUiState(), onSelectClick = onSelectClick)

        composeRule.onNodeWithTag(TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE).performClick()
        composeRule.onNodeWithTag(CHAT_ROOM_SELECT_ACTION_TAG).performClick()

        verify(onSelectClick).invoke()
        verifyNoInteractions(onMenuOptionClick)
    }

    @Test
    fun `test that the menu has no Select option when onSelectClick is null`() {
        setScreen(previewChatRoomInfoUiState())

        composeRule.onNodeWithTag(TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE).performClick()

        composeRule.onNodeWithTag(CHAT_ROOM_SELECT_ACTION_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the selection app bar replaces the app bar when selectionTopBar is set`() {
        setScreen(
            previewChatRoomInfoUiState(),
            selectionTopBar = {
                Box(modifier = Modifier.testTag(SELECTION_TOP_BAR_TAG))
            },
        )

        composeRule.onNodeWithTag(SELECTION_TOP_BAR_TAG).assertExists()
        composeRule.onNodeWithTag(CHAT_ROOM_APP_BAR_TAG).assertDoesNotExist()
    }

    private fun setScreen(
        uiState: ChatRoomInfoUiState,
        content: @Composable (PaddingValues) -> Unit = {},
        onSelectClick: (() -> Unit)? = null,
        selectionTopBar: (@Composable () -> Unit)? = null,
    ) {
        composeRule.setContent {
            AndroidThemeForPreviews {
                ChatRoomScreen(
                    uiState = uiState,
                    appBarTexts = previewChatRoomAppBarTexts(),
                    callTexts = callTexts,
                    onBack = onBack,
                    onMenuOptionClick = onMenuOptionClick,
                    onCallAction = onCallAction,
                    onSelectClick = onSelectClick,
                    selectionTopBar = selectionTopBar,
                    content = content,
                )
            }
        }
    }

    private fun string(id: Int) = composeRule.activity.getString(id)

    private companion object {
        const val THIS_CHAT_ID = 1L
        const val OTHER_CHAT_ID = 2L
        const val CONTENT_TAG = "chat_room_screen_test:content"
        const val SELECTION_TOP_BAR_TAG = "chat_room_screen_test:selection_top_bar"
        val InProgress = ChatCallStatus.InProgress
        val UserNoPresent = ChatCallStatus.UserNoPresent
    }
}
