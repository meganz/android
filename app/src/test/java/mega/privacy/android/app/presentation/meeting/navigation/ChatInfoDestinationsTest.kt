package mega.privacy.android.app.presentation.meeting.navigation

import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.main.megachat.GroupChatInfoActivity
import mega.privacy.android.app.presentation.meeting.ChatInfoActivity
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.navigation.contract.transparent.TransparentMetadata
import mega.privacy.android.navigation.destination.ChatInfoNavKey
import mega.privacy.android.navigation.destination.ChatNavKey
import mega.privacy.android.navigation.destination.GroupChatInfoNavKey
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class ChatInfoDestinationsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val removeDestination = mock<() -> Unit>()

    private val underTest: (NavKey) -> NavEntry<NavKey> = entryProvider {
        groupChatInfoDestination(removeDestination = removeDestination)
        chatInfoDestination(removeDestination = removeDestination)
    }

    @Test
    fun `test that groupChatInfoDestination is transparent when registered`() {
        assertThat(underTest(GroupChatInfoNavKey(CHAT_ID)).metadata)
            .containsKey(TransparentMetadata.KEY)
    }

    @Test
    fun `test that groupChatInfoDestination opens the group chat info of the chat`() {
        setContent(GroupChatInfoNavKey(CHAT_ID))

        val intent = nextStartedActivity()
        assertThat(intent.component?.className).isEqualTo(GroupChatInfoActivity::class.java.name)
        assertThat(intent.getLongExtra(Constants.HANDLE, -1L)).isEqualTo(CHAT_ID)
    }

    @Test
    fun `test that groupChatInfoDestination removes itself after it opens the activity`() {
        setContent(GroupChatInfoNavKey(CHAT_ID))

        verify(removeDestination).invoke()
    }

    @Test
    fun `test that chatInfoDestination is transparent when registered`() {
        assertThat(underTest(ChatInfoNavKey(CHAT_ID)).metadata)
            .containsKey(TransparentMetadata.KEY)
    }

    @Test
    fun `test that chatInfoDestination opens the chat info without a scheduled meeting when the key has none`() {
        setContent(ChatInfoNavKey(CHAT_ID))

        val intent = nextStartedActivity()
        assertThat(intent.component?.className).isEqualTo(ChatInfoActivity::class.java.name)
        assertThat(intent.getLongExtra(ChatNavKey.LEGACY_CHAT_ID, -1L)).isEqualTo(CHAT_ID)
        assertThat(intent.hasExtra(Constants.SCHEDULED_MEETING_ID)).isFalse()
    }

    @Test
    fun `test that chatInfoDestination opens the chat info of the scheduled meeting when the key has one`() {
        setContent(ChatInfoNavKey(CHAT_ID, scheduledMeetingId = SCHEDULED_MEETING_ID))

        val intent = nextStartedActivity()
        assertThat(intent.getLongExtra(ChatNavKey.LEGACY_CHAT_ID, -1L)).isEqualTo(CHAT_ID)
        assertThat(intent.getLongExtra(Constants.SCHEDULED_MEETING_ID, -1L))
            .isEqualTo(SCHEDULED_MEETING_ID)
    }

    @Test
    fun `test that chatInfoDestination removes itself after it opens the activity`() {
        setContent(ChatInfoNavKey(CHAT_ID))

        verify(removeDestination).invoke()
    }

    private fun setContent(key: NavKey) {
        val entry = underTest(key)
        composeTestRule.setContent { entry.Content() }
        composeTestRule.waitForIdle()
    }

    private fun nextStartedActivity(): Intent = requireNotNull(
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
    )

    private companion object {
        const val CHAT_ID = 20L
        const val SCHEDULED_MEETING_ID = 30L
    }
}
