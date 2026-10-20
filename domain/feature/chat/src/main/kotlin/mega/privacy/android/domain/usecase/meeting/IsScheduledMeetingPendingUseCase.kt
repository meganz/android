package mega.privacy.android.domain.usecase.meeting

import mega.privacy.android.domain.entity.chat.ChatScheduledMeeting
import mega.privacy.android.domain.usecase.environment.GetCurrentTimeInMillisUseCase
import javax.inject.Inject

/**
 * Checks if a scheduled meeting has not ended yet.
 */
class IsScheduledMeetingPendingUseCase @Inject constructor(
    private val getCurrentTimeInMillisUseCase: GetCurrentTimeInMillisUseCase,
) {

    /**
     * @param meeting The scheduled meeting to check.
     * @return True when the recurrence of the meeting, or the meeting itself when it does not
     * recur, ends after now or has no end date. False otherwise.
     */
    operator fun invoke(meeting: ChatScheduledMeeting): Boolean {
        val nowInSeconds = getCurrentTimeInMillisUseCase() / 1000
        val endInSeconds = meeting.rules?.let { rules ->
            // An until value of 0 means that the meeting recurs forever.
            rules.until.takeIf { it != 0L } ?: return true
        } ?: meeting.endDateTime ?: return true
        return nowInSeconds <= endInSeconds
    }
}
