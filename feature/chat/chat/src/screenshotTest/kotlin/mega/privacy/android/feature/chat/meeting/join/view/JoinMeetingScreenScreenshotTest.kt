package mega.privacy.android.feature.chat.meeting.join.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import de.palm.composestateevents.consumed
import kotlinx.coroutines.flow.emptyFlow
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.chat.meeting.join.model.JoinMeetingUiState
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingAudioOutput
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingAvatar
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingUiState

/**
 * Screenshot tests for [JoinMeetingScreen]: the meeting name and the link in the top app bar with
 * the join button enabled, and the join button disabled while the user joins.
 *
 * The microphone, camera and speaker states are covered by the screenshot tests of the meeting
 * onboarding content. The snackbar of a failed join is shown by an effect, so a golden cannot
 * capture it.
 */
class JoinMeetingScreenScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun JoinMeetingScreenReady() {
        Screen(uiState = JoinMeetingUiState.Ready(joinFailedEvent = consumed))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun JoinMeetingScreenJoining() {
        Screen(uiState = JoinMeetingUiState.Joining)
    }

    @Composable
    private fun Screen(uiState: JoinMeetingUiState) {
        AndroidThemeForPreviews {
            JoinMeetingScreen(
                uiState = uiState,
                onboardingUiState = MeetingOnboardingUiState.Data(
                    isMicEnabled = true,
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
                meetingName = "Team sync",
                meetingLink = "https://mega.nz/chat/abcdefgh#ijklmnop",
                onBack = {},
                onJoinClick = {},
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
