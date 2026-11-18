package mega.privacy.android.app.presentation.chat.list.view

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.app.presentation.chat.list.model.ChatsTabState
import mega.privacy.android.app.presentation.meeting.model.NoteToSelfChatUIState
import mega.privacy.android.app.presentation.meeting.model.ScheduledMeetingManagementUiState
import mega.privacy.android.domain.entity.chat.ChatRoomItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatTabsViewTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val danielWithoutEmail = ChatRoomItem.IndividualChatRoomItem(
        chatId = 1L,
        title = "Daniel",
        description = "Daniel",
    )
    private val danielWithEmail = danielWithoutEmail.copy(
        description = "Daniel do@mega.co.nz Daniel Oh",
    )
    private val alice = ChatRoomItem.IndividualChatRoomItem(
        chatId = 2L,
        title = "Alice",
        description = "Alice alice@example.com Alice Smith",
    )

    @Test
    fun `test that the search finds a chat by a peer email`() {
        setContent(
            ChatsTabState(
                chats = listOf(danielWithEmail, alice),
                searchQuery = "do@",
                areChatsLoading = false,
            )
        )

        composeTestRule.onNodeWithText("Daniel").assertExists()
        composeTestRule.onNodeWithText("Alice").assertDoesNotExist()
    }

    @Test
    fun `test that the search results update when the peer emails load after the query`() {
        val state = mutableStateOf(
            ChatsTabState(
                chats = listOf(danielWithoutEmail, alice),
                searchQuery = "do@",
                areChatsLoading = false,
            )
        )
        composeTestRule.setContent {
            val current by state
            ChatTabsView(
                isNewSingleActivity = false,
                state = current,
                managementState = ScheduledMeetingManagementUiState(),
                noteToSelfChatState = NoteToSelfChatUIState(),
            )
        }
        composeTestRule.onNodeWithText("Daniel").assertDoesNotExist()

        state.value = state.value.copy(chats = listOf(danielWithEmail, alice))

        composeTestRule.onNodeWithText("Daniel").assertExists()
        composeTestRule.onNodeWithText("Alice").assertDoesNotExist()
    }

    private fun setContent(state: ChatsTabState) {
        composeTestRule.setContent {
            ChatTabsView(
                isNewSingleActivity = false,
                state = state,
                managementState = ScheduledMeetingManagementUiState(),
                noteToSelfChatState = NoteToSelfChatUIState(),
            )
        }
    }
}
