package mega.privacy.android.feature.chat.room.view

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onChild
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.menu.TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.ChatRoomPermission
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
    fun `test that the app bar shows the reconnecting subtitle when the chat room is not connected`() {
        setScreen(previewChatRoomInfoUiState(isOfflineMode = true))

        composeRule.onNodeWithText(string(sharedR.string.invalid_connection_state))
            .assertIsDisplayed()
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

    private fun setScreen(uiState: ChatRoomInfoUiState) {
        composeRule.setContent {
            AndroidThemeForPreviews {
                ChatRoomScreen(
                    uiState = uiState,
                    appBarTexts = previewChatRoomAppBarTexts(),
                    onBack = onBack,
                    onMenuOptionClick = onMenuOptionClick,
                )
            }
        }
    }

    private fun string(id: Int) = composeRule.activity.getString(id)
}
