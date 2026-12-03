package mega.privacy.android.domain.entity.call

/**
 * A call audio session that the call state needs.
 *
 * One session continues from the meeting onboarding screen into the call, and while any call
 * remains, so that the device that the user selects stays selected.
 *
 * @property defaultDevice The built-in device that the session uses when the user has not
 * selected a device and no headset is connected. It is [AudioDevice.SpeakerPhone] or
 * [AudioDevice.Earpiece].
 * @property isDefaultReevaluated True after [defaultDevice] was evaluated again when the call that
 * started the session reached [ChatCallStatus.InProgress] for the first time. A call that is
 * answered with video can have no local video until that point. [defaultDevice] does not change
 * after this value is true, or in a session that the meeting onboarding screen started.
 * @property isStartedByCall True if a call started the session, false if the meeting onboarding
 * screen started it.
 */
data class CallAudioSession(
    val defaultDevice: AudioDevice,
    val isDefaultReevaluated: Boolean,
    val isStartedByCall: Boolean,
)
