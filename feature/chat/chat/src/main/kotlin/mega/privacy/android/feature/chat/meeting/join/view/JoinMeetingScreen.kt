package mega.privacy.android.feature.chat.meeting.join.view

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import de.palm.composestateevents.EventEffect
import de.palm.composestateevents.consumed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.MegaScaffold
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.extensions.showAutoDurationSnackbar
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.chat.ChatVideoUpdate
import mega.privacy.android.feature.chat.meeting.join.model.JoinMeetingUiState
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingAudioOutput
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingAvatar
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingUiState
import mega.privacy.android.feature.chat.meeting.onboarding.view.MeetingOnboardingContent
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Screen where a user who is logged in sets the microphone, the camera and the speaker, and joins
 * a meeting from a meeting link. The top app bar shows the meeting name and the link.
 *
 * @param uiState The state from the join meeting view model.
 * @param onboardingUiState The state from the meeting onboarding view model.
 * @param localVideoFrames The frames of the local camera preview.
 * @param meetingName The name of the meeting.
 * @param meetingLink The meeting link.
 * @param onBack Called when the user taps the back button.
 * @param onJoinClick Called when the user taps the join button.
 * @param onMicChange Called with the new microphone state.
 * @param onCameraChange Called with the new camera state.
 * @param onSpeakerChange Called with true to route the call audio to the speaker.
 * @param onPermissionsEducationShown Called when the user closes the permission education.
 * @param onAudioOutputChangedEventConsumed Called when the screen has shown the snackbar of
 * [MeetingOnboardingUiState.Data.audioOutputChangedEvent].
 * @param onJoinFailedEventConsumed Called when the screen has shown the snackbar of
 * [JoinMeetingUiState.Ready.joinFailedEvent].
 * @param modifier [Modifier] for the screen.
 */
@Composable
internal fun JoinMeetingScreen(
    uiState: JoinMeetingUiState,
    onboardingUiState: MeetingOnboardingUiState,
    localVideoFrames: Flow<ChatVideoUpdate>,
    meetingName: String,
    meetingLink: String,
    onBack: () -> Unit,
    onJoinClick: () -> Unit,
    onMicChange: (Boolean) -> Unit,
    onCameraChange: (Boolean) -> Unit,
    onSpeakerChange: (Boolean) -> Unit,
    onPermissionsEducationShown: () -> Unit,
    onAudioOutputChangedEventConsumed: () -> Unit,
    onJoinFailedEventConsumed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = LocalSnackBarHostState.current
    val joinFailedMessage = stringResource(sharedR.string.general_text_error)

    (uiState as? JoinMeetingUiState.Ready)?.let { ready ->
        EventEffect(
            event = ready.joinFailedEvent,
            onConsumed = onJoinFailedEventConsumed,
        ) {
            snackbarHostState?.showAutoDurationSnackbar(joinFailedMessage)
        }
    }

    MegaScaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag(JOIN_MEETING_SCREEN_TAG),
        topBar = {
            MegaTopAppBar(
                title = meetingName,
                subtitle = meetingLink,
                navigationType = AppBarNavigationType.Back(onBack),
            )
        },
    ) { paddingValues ->
        MeetingOnboardingContent(
            uiState = onboardingUiState,
            localVideoFrames = localVideoFrames,
            primaryActionText = stringResource(sharedR.string.join_meeting),
            onPrimaryActionClick = onJoinClick,
            onMicChange = onMicChange,
            onCameraChange = onCameraChange,
            onSpeakerChange = onSpeakerChange,
            onPermissionsEducationShown = onPermissionsEducationShown,
            onAudioOutputChangedEventConsumed = onAudioOutputChangedEventConsumed,
            modifier = Modifier.padding(paddingValues),
            isPrimaryActionEnabled = uiState is JoinMeetingUiState.Ready,
        )
    }
}

internal const val JOIN_MEETING_SCREEN_TAG = "join_meeting:screen"

@CombinedThemePreviews
@Composable
private fun JoinMeetingScreenPreview() {
    AndroidThemeForPreviews {
        JoinMeetingScreen(
            uiState = JoinMeetingUiState.Ready(joinFailedEvent = consumed),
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
