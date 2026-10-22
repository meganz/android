package mega.privacy.android.feature.chat.meeting.onboarding.model

import androidx.compose.runtime.Stable
import de.palm.composestateevents.StateEventWithContent
import mega.privacy.android.navigation.destination.CallStartSettings

/**
 * State of the meeting onboarding, which the user sees before starting or joining a call.
 */
@Stable
sealed interface MeetingOnboardingUiState {

    /**
     * The avatar and the permission education state are not loaded yet.
     */
    data object Loading : MeetingOnboardingUiState

    /**
     * @property isMicEnabled True if the call starts with the microphone on.
     * @property isCameraEnabled True if the camera is open, so that the screen shows the local video
     * preview instead of [avatar].
     * @property audioOutput The device that plays the call audio now.
     * @property avatar The avatar that the screen shows while the camera is off.
     * @property isPermissionsEducationRequired True if the screen must explain why it needs the
     * microphone and camera permissions before it requests them.
     * @property enterCallEvent Triggered when the onboarding has released the camera and the call
     * audio, so that the destination can open the in-call screen with these settings.
     * @property audioOutputChangedEvent Triggered with the new [audioOutput] when the call audio
     * moves to another device without a tap on the speaker button, for example when the user
     * connects or disconnects a headset.
     */
    data class Data(
        val isMicEnabled: Boolean,
        val isCameraEnabled: Boolean,
        val audioOutput: MeetingAudioOutput,
        val avatar: MeetingOnboardingAvatar,
        val isPermissionsEducationRequired: Boolean,
        val enterCallEvent: StateEventWithContent<CallStartSettings>,
        val audioOutputChangedEvent: StateEventWithContent<MeetingAudioOutput>,
    ) : MeetingOnboardingUiState
}
