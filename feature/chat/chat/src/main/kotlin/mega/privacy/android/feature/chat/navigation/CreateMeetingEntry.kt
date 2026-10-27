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
import mega.privacy.android.feature.chat.meeting.create.CreateMeetingViewModel
import mega.privacy.android.feature.chat.meeting.create.view.CreateMeetingScreen
import mega.privacy.android.feature.chat.meeting.onboarding.MeetingOnboardingViewModel
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingUiState
import mega.privacy.android.navigation.destination.CallStartSettings

/**
 * Create meeting entry rendering the Compose create meeting screen.
 *
 * Hosted by the app module's gated `CreateMeetingNavKey` destination. The meeting is not created
 * here: the in-call screen creates it and starts the call with the name and the settings that
 * [onStartMeeting] receives.
 *
 * @param onBack Called when the user leaves the screen without starting the meeting.
 * @param onStartMeeting Called once with the meeting name and the call settings, after the
 * onboarding has released the camera and the call audio. The caller must open the in-call screen
 * and remove this entry.
 */
@SuppressLint("ComposeViewModelInjection")
@Composable
fun CreateMeetingEntry(
    onBack: () -> Unit,
    onStartMeeting: (meetingName: String, callStartSettings: CallStartSettings) -> Unit,
) {
    val viewModel = hiltViewModel<CreateMeetingViewModel>()
    val onboardingViewModel =
        hiltViewModel<MeetingOnboardingViewModel, MeetingOnboardingViewModel.Factory>(
            creationCallback = { factory -> factory.create(isGuest = false) }
        )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val onboardingUiState by onboardingViewModel.uiState.collectAsStateWithLifecycle()
    val localVideoFrames = remember(onboardingViewModel) {
        onboardingViewModel.getLocalVideoFrames()
    }
    var meetingName by rememberSaveable { mutableStateOf("") }
    var startedMeetingName by rememberSaveable { mutableStateOf("") }

    (onboardingUiState as? MeetingOnboardingUiState.Data)?.let { data ->
        EventEffect(
            event = data.enterCallEvent,
            onConsumed = onboardingViewModel::onEnterCallEventConsumed,
        ) { callStartSettings ->
            onStartMeeting(startedMeetingName, callStartSettings)
        }
    }

    CreateMeetingScreen(
        uiState = uiState,
        onboardingUiState = onboardingUiState,
        localVideoFrames = localVideoFrames,
        meetingName = meetingName,
        onMeetingNameChange = { meetingName = it },
        onBack = onBack,
        onStartMeetingClick = { name ->
            startedMeetingName = name
            onboardingViewModel.onEnterCall()
        },
        onMicChange = onboardingViewModel::onMicChanged,
        onCameraChange = onboardingViewModel::onCameraChanged,
        onSpeakerChange = onboardingViewModel::onSpeakerChanged,
        onPermissionsEducationShown = onboardingViewModel::onPermissionsEducationShown,
        onAudioOutputChangedEventConsumed = onboardingViewModel::onAudioOutputChangedEventConsumed,
    )
}
