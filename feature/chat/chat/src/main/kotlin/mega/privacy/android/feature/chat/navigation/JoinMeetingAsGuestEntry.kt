package mega.privacy.android.feature.chat.navigation

import android.annotation.SuppressLint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.palm.composestateevents.EventEffect
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.feature.chat.meeting.guest.JoinMeetingAsGuestViewModel
import mega.privacy.android.feature.chat.meeting.guest.model.JoinMeetingAsGuestUiState
import mega.privacy.android.feature.chat.meeting.guest.model.MeetingLinkStatus
import mega.privacy.android.feature.chat.meeting.guest.view.JoinMeetingAsGuestScreen
import mega.privacy.android.feature.chat.meeting.onboarding.MeetingOnboardingViewModel
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingUiState
import mega.privacy.android.navigation.destination.CallStartSettings
import mega.privacy.mobile.analytics.event.ScheduledMeetingJoinGuestButtonEvent

/**
 * Join meeting as guest entry rendering the Compose join meeting as guest screen.
 *
 * Hosted by the app module's gated `JoinMeetingAsGuestNavKey` destination. The guest account is
 * not created here: the in-call screen creates it with the name that [onJoinMeeting] receives and
 * then joins the call.
 *
 * @param meetingName The name of the meeting.
 * @param meetingLink The meeting link that the user opened.
 * @param onClose Called when the user leaves the screen without joining the meeting.
 * @param onMeetingEnded Called when the user taps the join button and the meeting has ended. The
 * caller must show the meeting has ended dialog and remove this entry.
 * @param onJoinMeeting Called once with the guest name and the call settings, after the onboarding
 * has released the camera and the call audio. The caller must open the in-call screen and remove
 * this entry.
 */
@SuppressLint("ComposeViewModelInjection")
@Composable
fun JoinMeetingAsGuestEntry(
    meetingName: String,
    meetingLink: String,
    onClose: () -> Unit,
    onMeetingEnded: () -> Unit,
    onJoinMeeting: (
        firstName: String,
        lastName: String,
        callStartSettings: CallStartSettings,
    ) -> Unit,
) {
    val viewModel =
        hiltViewModel<JoinMeetingAsGuestViewModel, JoinMeetingAsGuestViewModel.Factory>(
            creationCallback = { factory -> factory.create(meetingLink) }
        )
    val onboardingViewModel =
        hiltViewModel<MeetingOnboardingViewModel, MeetingOnboardingViewModel.Factory>(
            creationCallback = { factory -> factory.create(isGuest = true) }
        )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val onboardingUiState by onboardingViewModel.uiState.collectAsStateWithLifecycle()
    val localVideoFrames = remember(onboardingViewModel) {
        onboardingViewModel.getLocalVideoFrames()
    }
    var firstName by rememberSaveable { mutableStateOf("") }
    var lastName by rememberSaveable { mutableStateOf("") }

    (uiState as? JoinMeetingAsGuestUiState.LinkChecked)?.let { linkChecked ->
        EventEffect(
            event = linkChecked.linkStatusEvent,
            onConsumed = viewModel::onLinkStatusEventConsumed,
        ) { status ->
            when (status) {
                MeetingLinkStatus.Open -> onboardingViewModel.onEnterCall()
                MeetingLinkStatus.Ended -> onMeetingEnded()
            }
        }
    }

    (onboardingUiState as? MeetingOnboardingUiState.Data)?.let { data ->
        EventEffect(
            event = data.enterCallEvent,
            onConsumed = onboardingViewModel::onEnterCallEventConsumed,
        ) { callStartSettings ->
            onJoinMeeting(firstName, lastName, callStartSettings)
        }
    }

    JoinMeetingAsGuestScreen(
        uiState = uiState,
        onboardingUiState = onboardingUiState,
        localVideoFrames = localVideoFrames,
        meetingName = meetingName,
        meetingLink = meetingLink,
        firstName = firstName,
        lastName = lastName,
        onFirstNameChange = { firstName = it },
        onLastNameChange = { lastName = it },
        onClose = onClose,
        onJoinClick = {
            Analytics.tracker.trackEvent(ScheduledMeetingJoinGuestButtonEvent)
            viewModel.onJoin()
        },
        onMicChange = onboardingViewModel::onMicChanged,
        onCameraChange = onboardingViewModel::onCameraChanged,
        onSpeakerChange = onboardingViewModel::onSpeakerChanged,
        onPermissionsEducationShown = onboardingViewModel::onPermissionsEducationShown,
        onAudioOutputChangedEventConsumed = onboardingViewModel::onAudioOutputChangedEventConsumed,
    )
}
