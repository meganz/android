package mega.privacy.android.feature.chat.meeting.recording.model

/**
 * Notice that tells the other participants of a call that a participant started or stopped
 * recording the call.
 *
 * @property participantName Full name of the participant who started or stopped the recording.
 */
sealed interface CallRecordingNotice {
    val participantName: String

    /**
     * The participant started recording the call.
     */
    data class Started(override val participantName: String) : CallRecordingNotice

    /**
     * The participant stopped recording the call.
     */
    data class Stopped(override val participantName: String) : CallRecordingNotice
}
