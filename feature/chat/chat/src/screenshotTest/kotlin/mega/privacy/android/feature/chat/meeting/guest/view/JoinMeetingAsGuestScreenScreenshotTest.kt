package mega.privacy.android.feature.chat.meeting.guest.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import de.palm.composestateevents.consumed
import kotlinx.coroutines.flow.emptyFlow
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.chat.meeting.guest.model.JoinMeetingAsGuestUiState
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingAudioOutput
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingAvatar
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingUiState

/**
 * Screenshot tests for [JoinMeetingAsGuestScreen]: empty name fields with the placeholders and a
 * disabled join button, both names typed with an enabled join button, and the link check that
 * disables the join button.
 *
 * The microphone, camera and speaker states are covered by the screenshot tests of the meeting
 * onboarding content.
 */
class JoinMeetingAsGuestScreenScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun JoinMeetingAsGuestScreenEmptyNames() {
        Screen(uiState = JoinMeetingAsGuestUiState.Ready, firstName = "", lastName = "")
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun JoinMeetingAsGuestScreenTypedNames() {
        Screen(uiState = JoinMeetingAsGuestUiState.Ready, firstName = "Jane", lastName = "Doe")
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun JoinMeetingAsGuestScreenCheckingLink() {
        Screen(
            uiState = JoinMeetingAsGuestUiState.CheckingLink,
            firstName = "Jane",
            lastName = "Doe",
        )
    }

    @Composable
    private fun Screen(
        uiState: JoinMeetingAsGuestUiState,
        firstName: String,
        lastName: String,
    ) {
        AndroidThemeForPreviews {
            JoinMeetingAsGuestScreen(
                uiState = uiState,
                onboardingUiState = MeetingOnboardingUiState.Data(
                    isMicEnabled = true,
                    isCameraEnabled = false,
                    audioOutput = MeetingAudioOutput.Speaker,
                    avatar = MeetingOnboardingAvatar.Guest,
                    isPermissionsEducationRequired = false,
                    enterCallEvent = consumed(),
                    audioOutputChangedEvent = consumed(),
                ),
                localVideoFrames = emptyFlow(),
                meetingName = "Team sync",
                meetingLink = "https://mega.app/chat/abcdefgh#0123456789abcdef",
                firstName = firstName,
                lastName = lastName,
                onFirstNameChange = {},
                onLastNameChange = {},
                onClose = {},
                onJoinClick = {},
                onMicChange = {},
                onCameraChange = {},
                onSpeakerChange = {},
                onPermissionsEducationShown = {},
                onAudioOutputChangedEventConsumed = {},
            )
        }
    }
}
