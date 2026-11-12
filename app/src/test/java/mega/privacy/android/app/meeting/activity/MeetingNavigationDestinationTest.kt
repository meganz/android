package mega.privacy.android.app.meeting.activity

import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dagger.Lazy
import dagger.hilt.internal.GeneratedComponent
import dagger.hilt.internal.GeneratedComponentManager
import mega.privacy.android.app.components.ChatManagement
import mega.privacy.android.app.globalmanagement.MegaChatRequestHandler
import mega.privacy.android.app.meeting.CallServiceStarter
import mega.privacy.android.app.meeting.CallServiceStarterEntryPoint
import mega.privacy.android.app.meeting.gateway.RTCAudioManagerGateway
import mega.privacy.android.app.presentation.meeting.WaitingRoomActivity
import mega.privacy.android.domain.usecase.call.SetChatVideoInDeviceUseCase
import mega.privacy.android.navigation.destination.LegacyMeetingNavKey
import mega.privacy.android.navigation.destination.LegacyWaitingRoomNavKey
import mega.privacy.android.navigation.destination.MeetingNavKeyInfo
import mega.privacy.android.navigation.destination.WaitingRoomNavKeyInfo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = MeetingNavigationDestinationTest.TestApplication::class)
class MeetingNavigationDestinationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val removeDestination = mock<() -> Unit>()
    private val chatManagement = mock<ChatManagement>()
    private val megaChatRequestHandler = mock<MegaChatRequestHandler>()

    private val underTest: (NavKey) -> NavEntry<NavKey> = entryProvider {
        legacyMeetingScreen(
            removeDestination = removeDestination,
            megaChatRequestHandler = Lazy { megaChatRequestHandler },
            chatManagement = Lazy { chatManagement },
            setChatVideoInDeviceUseCase = Lazy { mock<SetChatVideoInDeviceUseCase>() },
            rtcAudioManagerGateway = Lazy { mock<RTCAudioManagerGateway>() },
        )
        legacyWaitingRoomScreen(
            removeDestination = removeDestination,
            chatRequestHandler = Lazy { megaChatRequestHandler },
            chatManagement = Lazy { chatManagement },
        )
    }

    @Test
    fun `test that legacyMeetingScreen opens the incoming call with the microphone off when the key is RingingCallWithMicrophoneOff`() {
        setContent(LegacyMeetingNavKey(CHAT_ID, MeetingNavKeyInfo.RingingCallWithMicrophoneOff))

        val intent = nextStartedActivity()
        assertThat(intent.component?.className).isEqualTo(MeetingActivity::class.java.name)
        assertThat(intent.action).isEqualTo(MeetingActivity.MEETING_ACTION_RINGING)
        assertThat(intent.getLongExtra(MeetingActivity.MEETING_CHAT_ID, -1L)).isEqualTo(CHAT_ID)
        assertThat(intent.hasExtra(MeetingActivity.MEETING_AUDIO_ENABLE)).isTrue()
        assertThat(intent.getBooleanExtra(MeetingActivity.MEETING_AUDIO_ENABLE, true)).isFalse()
        assertThat(intent.hasExtra(MeetingActivity.MEETING_VIDEO_ENABLE)).isFalse()
        assertThat(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK).isNotEqualTo(0)
    }

    @Test
    fun `test that legacyMeetingScreen does not start the call service when the key is RingingCallWithMicrophoneOff`() {
        setContent(LegacyMeetingNavKey(CHAT_ID, MeetingNavKeyInfo.RingingCallWithMicrophoneOff))

        verifyNoInteractions(callServiceStarter)
    }

    @Test
    fun `test that legacyMeetingScreen removes itself when the key is RingingCallWithMicrophoneOff`() {
        setContent(LegacyMeetingNavKey(CHAT_ID, MeetingNavKeyInfo.RingingCallWithMicrophoneOff))

        verify(removeDestination).invoke()
    }

    @Test
    fun `test that legacyWaitingRoomScreen opens the waiting room of the chat without a link when the key is OpenFromChat`() {
        setContent(LegacyWaitingRoomNavKey(CHAT_ID, WaitingRoomNavKeyInfo.OpenFromChat))

        val intent = nextStartedActivity()
        assertThat(intent.component?.className).isEqualTo(WaitingRoomActivity::class.java.name)
        assertThat(intent.getLongExtra(WaitingRoomActivity.EXTRA_CHAT_ID, -1L)).isEqualTo(CHAT_ID)
        assertThat(intent.hasExtra(WaitingRoomActivity.EXTRA_CHAT_LINK)).isFalse()
    }

    @Test
    fun `test that legacyWaitingRoomScreen does not prepare a meeting link when the key is OpenFromChat`() {
        setContent(LegacyWaitingRoomNavKey(CHAT_ID, WaitingRoomNavKeyInfo.OpenFromChat))

        verifyNoInteractions(chatManagement, megaChatRequestHandler)
    }

    @Test
    fun `test that legacyWaitingRoomScreen removes itself when the key is OpenFromChat`() {
        setContent(LegacyWaitingRoomNavKey(CHAT_ID, WaitingRoomNavKeyInfo.OpenFromChat))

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

    /**
     * Gives the meeting entry a [CallServiceStarter] without the Hilt graph of the app, because
     * the unit tests of the app do not generate Hilt test components.
     */
    @Suppress("DEPRECATION")
    class TestApplication : Application(), GeneratedComponentManager<Any> {
        private val component = object : GeneratedComponent, CallServiceStarterEntryPoint {
            override fun callServiceStarter() = callServiceStarter
        }

        override fun generatedComponent(): Any = component
    }

    private companion object {
        const val CHAT_ID = 20L
        val callServiceStarter = mock<CallServiceStarter>()
    }
}
