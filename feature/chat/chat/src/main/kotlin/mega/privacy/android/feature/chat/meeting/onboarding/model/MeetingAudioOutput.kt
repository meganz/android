package mega.privacy.android.feature.chat.meeting.onboarding.model

/**
 * The device that plays the call audio, as the speaker button shows it.
 */
enum class MeetingAudioOutput {
    /**
     * The loudspeaker plays the call audio.
     */
    Speaker,

    /**
     * The earpiece plays the call audio, because the user turned the speaker off.
     */
    Earpiece,

    /**
     * A wired headset or a Bluetooth device plays the call audio.
     */
    Headphones,

    /**
     * No call audio session is active, so the user cannot change the device.
     */
    Unavailable,
}
