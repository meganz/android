package mega.privacy.android.domain.entity.chat

/**
 * The kind of audio that a voice clip plays as. The platform chooses the output device from it.
 */
enum class VoiceClipAudioUsage {
    /**
     * Media audio. It plays on the speaker, or on a connected headset.
     */
    Media,

    /**
     * Voice communication audio. Outside a call, it plays on the earpiece, or on a connected
     * headset. During a call, it plays on the device that plays the call audio.
     */
    VoiceCommunication,
}
