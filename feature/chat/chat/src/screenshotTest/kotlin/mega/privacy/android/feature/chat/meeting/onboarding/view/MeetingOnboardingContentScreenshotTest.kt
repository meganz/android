package mega.privacy.android.feature.chat.meeting.onboarding.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import de.palm.composestateevents.consumed
import kotlinx.coroutines.flow.emptyFlow
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingAudioOutput
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingAvatar
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingUiState

/**
 * Screenshot tests for [MeetingOnboardingContent], covering the loading state, the user and guest
 * avatars, and each state of the microphone, camera and speaker buttons.
 *
 * The local video preview is a TextureView, which the preview renderer does not draw, so no golden
 * covers the camera preview. The permission education is a dialog window, which the renderer does
 * not capture either.
 */
class MeetingOnboardingContentScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MeetingOnboardingContentLoading() {
        Content(uiState = MeetingOnboardingUiState.Loading)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MeetingOnboardingContentAllOff() {
        Content(
            uiState = data(
                isMicEnabled = false,
                audioOutput = MeetingAudioOutput.Earpiece,
            )
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MeetingOnboardingContentMicAndSpeakerOn() {
        Content(
            uiState = data(
                isMicEnabled = true,
                audioOutput = MeetingAudioOutput.Speaker,
            )
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MeetingOnboardingContentHeadphones() {
        Content(
            uiState = data(
                isMicEnabled = true,
                audioOutput = MeetingAudioOutput.Headphones,
            )
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MeetingOnboardingContentAudioUnavailable() {
        Content(
            uiState = data(
                isMicEnabled = false,
                audioOutput = MeetingAudioOutput.Unavailable,
            )
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MeetingOnboardingContentGuest() {
        Content(
            uiState = data(
                isMicEnabled = false,
                audioOutput = MeetingAudioOutput.Speaker,
                avatar = MeetingOnboardingAvatar.Guest,
            ),
            isPrimaryActionEnabled = false,
        )
    }

    @Composable
    private fun Content(
        uiState: MeetingOnboardingUiState,
        isPrimaryActionEnabled: Boolean = true,
    ) {
        AndroidThemeForPreviews {
            MeetingOnboardingContent(
                uiState = uiState,
                localVideoFrames = emptyFlow(),
                primaryActionText = "Start meeting",
                onPrimaryActionClick = {},
                onMicChange = {},
                onCameraChange = {},
                onSpeakerChange = {},
                onPermissionsEducationShown = {},
                onAudioOutputChangedEventConsumed = {},
                isPrimaryActionEnabled = isPrimaryActionEnabled,
            )
        }
    }

    private fun data(
        isMicEnabled: Boolean,
        audioOutput: MeetingAudioOutput,
        avatar: MeetingOnboardingAvatar = MeetingOnboardingAvatar.User(
            imageFile = null,
            name = "Jane Doe",
            color = 0xFF00897B.toInt(),
        ),
    ) = MeetingOnboardingUiState.Data(
        isMicEnabled = isMicEnabled,
        isCameraEnabled = false,
        audioOutput = audioOutput,
        avatar = avatar,
        isPermissionsEducationRequired = false,
        enterCallEvent = consumed(),
        audioOutputChangedEvent = consumed(),
    )
}
