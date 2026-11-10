package mega.privacy.android.feature.chat.meeting.join.model

import androidx.compose.runtime.Stable
import de.palm.composestateevents.StateEvent

/**
 * State of the join meeting screen. The meeting onboarding view model controls the microphone,
 * the camera and the speaker.
 */
@Stable
sealed interface JoinMeetingUiState {

    /**
     * The user can tap the join button.
     *
     * @property joinFailedEvent Triggered when the last join attempt failed, so that the screen
     * tells the user to try again.
     */
    data class Ready(
        val joinFailedEvent: StateEvent,
    ) : JoinMeetingUiState

    /**
     * The view model checks the meeting link and joins the chat of the meeting.
     */
    data object Joining : JoinMeetingUiState

    /**
     * The user is a participant of the chat of the meeting. The destination must end the
     * onboarding and open the in-call screen, which answers the call.
     */
    data object Joined : JoinMeetingUiState

    /**
     * The meeting ended before the user joined it.
     */
    data object MeetingEnded : JoinMeetingUiState
}
