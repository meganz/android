package mega.privacy.android.feature.mediaplayer.data.gateway

/**
 * Stops the audio player sounding while something else takes over the speaker, and puts it back
 * afterwards.
 *
 * The audio player runs in a service of its own, which the feature module cannot reach, so the
 * commands go through an implementation in the app module.
 *
 * The remembering is the service side: it records that an external command paused it, and a later
 * [resume] starts only playback that was paused this way. A player the user had already paused
 * stays paused, which is why this must not be replaced by a plain pause-then-play pair.
 */
interface AudioPlayerInterruptionGateway {

    /** Pauses the audio player, if it is playing, and records that this command did it. */
    fun pause()

    /** Starts the audio player again, but only if [pause] is what stopped it. */
    fun resume()
}
