package mega.privacy.android.feature.chat.meeting.guest.model

import androidx.compose.runtime.Stable
import de.palm.composestateevents.StateEventWithContent

/**
 * State of the join meeting as guest screen. The microphone, the camera and the speaker are in the
 * state of the meeting onboarding.
 */
@Stable
sealed interface JoinMeetingAsGuestUiState {

    /**
     * The user can type a name and join the meeting.
     */
    data object Ready : JoinMeetingAsGuestUiState

    /**
     * The meeting link check runs after the user tapped the join button.
     */
    data object CheckingLink : JoinMeetingAsGuestUiState

    /**
     * The meeting link check is complete. The user cannot join again, because the screen opens
     * the in-call screen or the meeting has ended dialog.
     *
     * @property linkStatusEvent Triggered with the status of the meeting.
     */
    data class LinkChecked(
        val linkStatusEvent: StateEventWithContent<MeetingLinkStatus>,
    ) : JoinMeetingAsGuestUiState
}

/**
 * Status of the meeting that a meeting link opens.
 */
enum class MeetingLinkStatus {

    /**
     * The meeting has a call that the guest can join.
     */
    Open,

    /**
     * The meeting has no call, so the guest cannot join it.
     */
    Ended,
}
