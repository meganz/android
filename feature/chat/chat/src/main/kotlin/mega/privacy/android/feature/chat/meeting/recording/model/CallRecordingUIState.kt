package mega.privacy.android.feature.chat.meeting.recording.model

import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.privacy.android.domain.entity.call.CallRecordingConsentStatus

/**
 * Call recording ui state
 *
 * @property isSessionOnRecording
 * @property recordingNoticeEvent Notice to show when a participant starts or stops recording.
 * @property callRecordingConsentStatus
 * @property isParticipatingInCall
 */
data class CallRecordingUIState(
    val isSessionOnRecording: Boolean = false,
    val recordingNoticeEvent: StateEventWithContent<CallRecordingNotice> = consumed(),
    val callRecordingConsentStatus: CallRecordingConsentStatus = CallRecordingConsentStatus.None,
    val isParticipatingInCall: Boolean = false,
) {
    val isRecordingConsentAccepted: Boolean? = when (callRecordingConsentStatus) {
        is CallRecordingConsentStatus.Denied -> false
        is CallRecordingConsentStatus.Granted -> true
        CallRecordingConsentStatus.None -> null
        is CallRecordingConsentStatus.Pending -> null
        is CallRecordingConsentStatus.Requested -> null
    }

    /**
     * Requires recording consent
     */
    val requiresRecordingConsent =
        isSessionOnRecording && isRecordingConsentAccepted == null && isParticipatingInCall
}