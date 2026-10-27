package mega.privacy.android.feature.chat.meeting.create.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import de.palm.composestateevents.consumed
import kotlinx.coroutines.flow.emptyFlow
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.chat.meeting.create.model.CreateMeetingUiState
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingAudioOutput
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingAvatar
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingUiState

/**
 * Screenshot tests for [CreateMeetingScreen]: the default meeting name as the placeholder, a typed
 * meeting name, and a blank field without a default name, where the start button is disabled.
 *
 * The microphone, camera and speaker states are covered by the screenshot tests of the meeting
 * onboarding content.
 */
class CreateMeetingScreenScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CreateMeetingScreenDefaultName() {
        Screen(uiState = CreateMeetingUiState.Data(myFullName = FULL_NAME), meetingName = "")
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CreateMeetingScreenTypedName() {
        Screen(
            uiState = CreateMeetingUiState.Data(myFullName = FULL_NAME),
            meetingName = "Team sync",
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CreateMeetingScreenNoDefaultName() {
        Screen(uiState = CreateMeetingUiState.Data(myFullName = null), meetingName = "")
    }

    @Composable
    private fun Screen(uiState: CreateMeetingUiState, meetingName: String) {
        AndroidThemeForPreviews {
            CreateMeetingScreen(
                uiState = uiState,
                onboardingUiState = MeetingOnboardingUiState.Data(
                    isMicEnabled = true,
                    isCameraEnabled = false,
                    audioOutput = MeetingAudioOutput.Speaker,
                    avatar = MeetingOnboardingAvatar.User(
                        imageFile = null,
                        name = FULL_NAME,
                        color = null,
                    ),
                    isPermissionsEducationRequired = false,
                    enterCallEvent = consumed(),
                    audioOutputChangedEvent = consumed(),
                ),
                localVideoFrames = emptyFlow(),
                meetingName = meetingName,
                onMeetingNameChange = {},
                onBack = {},
                onStartMeetingClick = {},
                onMicChange = {},
                onCameraChange = {},
                onSpeakerChange = {},
                onPermissionsEducationShown = {},
                onAudioOutputChangedEventConsumed = {},
            )
        }
    }

    private companion object {
        const val FULL_NAME = "Jane Doe"
    }
}
