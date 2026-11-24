package mega.privacy.android.feature.chat.room.view

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.chat.components.reaction.ReactionsInfoView
import mega.privacy.android.feature.chat.components.reaction.model.UIReaction
import mega.privacy.android.feature.chat.components.reaction.model.UIReactionUser
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import mega.privacy.android.feature.chat.room.participants.model.ChatRoomParticipant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatRoomMessageSheetsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val texts = previewChatRoomMessageSheetTexts()

    @Test
    fun `test that reactionsWithUserDetails gives the current user the name of the current user`() {
        val actual = reactionsWithUserDetails(
            reactions = listOf(reaction(user(MY_HANDLE, "Me Myself"), user(OTHER_HANDLE, "Other"))),
            myUserHandle = MY_HANDLE,
            participants = emptyMap(),
            texts = texts,
            onUserShown = {},
        )

        assertThat(actual.single().userList.map { it.name })
            .containsExactly(texts.myReactionUserName("Me Myself"), "Other").inOrder()
    }

    @Test
    fun `test that reactionsWithUserDetails uses the participant name when the full name is empty`() {
        val actual = reactionsWithUserDetails(
            reactions = listOf(reaction(user(OTHER_HANDLE, ""))),
            myUserHandle = MY_HANDLE,
            participants = mapOf(OTHER_HANDLE to participant("other@mega.nz")),
            texts = texts,
            onUserShown = {},
        )

        assertThat(actual.single().userList.single().name).isEqualTo("other@mega.nz")
    }

    @Test
    fun `test that reactionsWithUserDetails leaves the name empty when no name is known`() {
        val actual = reactionsWithUserDetails(
            reactions = listOf(reaction(user(MY_HANDLE, ""))),
            myUserHandle = MY_HANDLE,
            participants = emptyMap(),
            texts = texts,
            onUserShown = {},
        )

        assertThat(actual.single().userList.single().name).isEmpty()
    }

    @Test
    fun `test that reactionsWithUserDetails shows an avatar for each user and loads each user`() {
        val shownUsers = mutableListOf<Long>()
        val reactions = reactionsWithUserDetails(
            reactions = listOf(reaction(user(MY_HANDLE, "Me Myself"), user(OTHER_HANDLE, "Other"))),
            myUserHandle = MY_HANDLE,
            participants = mapOf(OTHER_HANDLE to participant("Other")),
            texts = texts,
            onUserShown = { shownUsers.add(it) },
        )

        composeTestRule.setContent {
            ReactionsInfoView(
                currentReaction = REACTION,
                reactionList = reactions,
                onUserClick = {},
            )
        }

        composeTestRule.onAllNodesWithTag(CHAT_ROOM_REACTION_USER_AVATAR_TAG, useUnmergedTree = true)
            .assertCountEquals(2)
        composeTestRule.onNodeWithText("Other").assertExists()
        composeTestRule.runOnIdle {
            assertThat(shownUsers).containsExactly(MY_HANDLE, OTHER_HANDLE)
        }
    }

    private fun reaction(vararg users: UIReactionUser) = UIReaction(
        reaction = REACTION,
        count = users.size,
        hasMe = true,
        userList = users.toList(),
    )

    private fun user(handle: Long, name: String) = UIReactionUser(userHandle = handle, name = name)

    private fun participant(name: String) = ChatRoomParticipant(
        name = name,
        avatar = ChatSenderAvatar(name = name, imageFilePath = null, color = null),
    )

    private companion object {
        const val MY_HANDLE = 1L
        const val OTHER_HANDLE = 2L
        const val REACTION = "👍"
    }
}
