package mega.privacy.android.feature.chat.navigation

import android.annotation.SuppressLint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.palm.composestateevents.EventEffect
import mega.privacy.android.feature.chat.meeting.join.JoinMeetingViewModel
import mega.privacy.android.feature.chat.meeting.join.model.JoinMeetingUiState
import mega.privacy.android.feature.chat.meeting.join.view.JoinMeetingScreen
import mega.privacy.android.feature.chat.meeting.onboarding.MeetingOnboardingViewModel
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingUiState
import mega.privacy.android.navigation.destination.CallStartSettings

/**
 * Join meeting entry rendering the Compose join meeting screen for a user who is logged in.
 *
 * Hosted by the app module's gated join meeting destination. When the user taps the join button,
 * the entry joins the chat of the meeting, then ends the onboarding. The in-call screen answers
 * the call with the settings that [onJoined] receives.
 *
 * @param chatId The chat of the meeting.
 * @param meetingName The name of the meeting.
 * @param meetingLink The meeting link.
 * @param publicChatHandle The public handle of the chat. Not null when the user was a participant
 * before, so that the user can rejoin the chat after a removal.
 * @param onBack Called when the user leaves the screen without joining the meeting.
 * @param onJoined Called once with the call settings, after the user joined the chat and the
 * onboarding released the camera and the call audio. The caller must open the in-call screen and
 * remove this entry.
 * @param onMeetingEnded Called when the meeting ended before the user joined it. The caller must
 * tell the user and remove this entry.
 */
@SuppressLint("ComposeViewModelInjection")
@Composable
fun JoinMeetingEntry(
    chatId: Long,
    meetingName: String,
    meetingLink: String,
    publicChatHandle: Long?,
    onBack: () -> Unit,
    onJoined: (callStartSettings: CallStartSettings) -> Unit,
    onMeetingEnded: () -> Unit,
) {
    val viewModel = hiltViewModel<JoinMeetingViewModel, JoinMeetingViewModel.Factory>(
        creationCallback = { factory ->
            factory.create(
                JoinMeetingViewModel.Args(
                    chatId = chatId,
                    link = meetingLink,
                    publicChatHandle = publicChatHandle,
                )
            )
        }
    )
    val onboardingViewModel =
        hiltViewModel<MeetingOnboardingViewModel, MeetingOnboardingViewModel.Factory>(
            creationCallback = { factory -> factory.create(isGuest = false) }
        )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val onboardingUiState by onboardingViewModel.uiState.collectAsStateWithLifecycle()
    val localVideoFrames = remember(onboardingViewModel) {
        onboardingViewModel.getLocalVideoFrames()
    }

    LaunchedEffect(uiState) {
        when (uiState) {
            JoinMeetingUiState.Joined -> onboardingViewModel.onEnterCall()
            JoinMeetingUiState.MeetingEnded -> onMeetingEnded()
            else -> Unit
        }
    }

    (onboardingUiState as? MeetingOnboardingUiState.Data)?.let { data ->
        EventEffect(
            event = data.enterCallEvent,
            onConsumed = onboardingViewModel::onEnterCallEventConsumed,
        ) { callStartSettings ->
            onJoined(callStartSettings)
        }
    }

    JoinMeetingScreen(
        uiState = uiState,
        onboardingUiState = onboardingUiState,
        localVideoFrames = localVideoFrames,
        meetingName = meetingName,
        meetingLink = meetingLink,
        onBack = onBack,
        onJoinClick = viewModel::onJoin,
        onMicChange = onboardingViewModel::onMicChanged,
        onCameraChange = onboardingViewModel::onCameraChanged,
        onSpeakerChange = onboardingViewModel::onSpeakerChanged,
        onPermissionsEducationShown = onboardingViewModel::onPermissionsEducationShown,
        onAudioOutputChangedEventConsumed = onboardingViewModel::onAudioOutputChangedEventConsumed,
        onJoinFailedEventConsumed = viewModel::onJoinFailedEventConsumed,
    )
}
