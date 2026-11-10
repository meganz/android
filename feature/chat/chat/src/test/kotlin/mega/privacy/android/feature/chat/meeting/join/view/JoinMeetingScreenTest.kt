package mega.privacy.android.feature.chat.meeting.join.view

import android.Manifest
import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.palm.composestateevents.consumed
import kotlinx.coroutines.flow.emptyFlow
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.feature.chat.meeting.join.model.JoinMeetingUiState
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingAudioOutput
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingAvatar
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingUiState
import mega.privacy.android.feature.chat.meeting.onboarding.view.MEETING_ONBOARDING_PRIMARY_BUTTON_TAG
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.Shadows.shadowOf
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
class JoinMeetingScreenTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `test that the meeting name and the link are shown`() {
        setContent()

        composeRule.onNodeWithText(MEETING_NAME).assertIsDisplayed()
        composeRule.onNodeWithText(MEETING_LINK).assertIsDisplayed()
    }

    @Test
    fun `test that the join button shows the join meeting text`() {
        setContent()

        composeRule.onNodeWithText(fromId(sharedR.string.join_meeting)).assertIsDisplayed()
    }

    @Test
    fun `test that onJoinClick is invoked when the user taps the join button`() {
        grantMicrophonePermission()
        val onJoinClick = mock<() -> Unit>()
        setContent(onJoinClick = onJoinClick)

        composeRule.onNodeWithTag(MEETING_ONBOARDING_PRIMARY_BUTTON_TAG).performClick()

        verify(onJoinClick).invoke()
    }

    @Test
    fun `test that the join button is enabled when the state is Ready`() {
        setContent(uiState = JoinMeetingUiState.Ready(joinFailedEvent = consumed))

        composeRule.onNodeWithTag(MEETING_ONBOARDING_PRIMARY_BUTTON_TAG).assertIsEnabled()
    }

    @Test
    fun `test that the join button is disabled when the state is Joining`() {
        setContent(uiState = JoinMeetingUiState.Joining)

        composeRule.onNodeWithTag(MEETING_ONBOARDING_PRIMARY_BUTTON_TAG).assertIsNotEnabled()
    }

    @Test
    fun `test that the join button is disabled when the state is Joined`() {
        setContent(uiState = JoinMeetingUiState.Joined)

        composeRule.onNodeWithTag(MEETING_ONBOARDING_PRIMARY_BUTTON_TAG).assertIsNotEnabled()
    }

    @Test
    fun `test that onBack is invoked when the user taps the back button`() {
        val onBack = mock<() -> Unit>()
        setContent(onBack = onBack)

        composeRule.onNodeWithContentDescription("Navigation Icon").performClick()

        verify(onBack).invoke()
    }

    private fun grantMicrophonePermission() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
    }

    private fun setContent(
        uiState: JoinMeetingUiState = JoinMeetingUiState.Ready(joinFailedEvent = consumed),
        onBack: () -> Unit = {},
        onJoinClick: () -> Unit = {},
    ) {
        composeRule.setContent {
            AndroidThemeForPreviews {
                JoinMeetingScreen(
                    uiState = uiState,
                    onboardingUiState = MeetingOnboardingUiState.Data(
                        isMicEnabled = false,
                        isCameraEnabled = false,
                        audioOutput = MeetingAudioOutput.Speaker,
                        avatar = MeetingOnboardingAvatar.User(
                            imageFile = null,
                            name = "Jane Doe",
                            color = null,
                        ),
                        isPermissionsEducationRequired = false,
                        enterCallEvent = consumed(),
                        audioOutputChangedEvent = consumed(),
                    ),
                    localVideoFrames = emptyFlow(),
                    meetingName = MEETING_NAME,
                    meetingLink = MEETING_LINK,
                    onBack = onBack,
                    onJoinClick = onJoinClick,
                    onMicChange = {},
                    onCameraChange = {},
                    onSpeakerChange = {},
                    onPermissionsEducationShown = {},
                    onAudioOutputChangedEventConsumed = {},
                    onJoinFailedEventConsumed = {},
                )
            }
        }
    }

    private companion object {
        const val MEETING_NAME = "Team sync"
        const val MEETING_LINK = "https://mega.nz/chat/abcdefgh#ijklmnop"
    }
}
