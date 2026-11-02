package mega.privacy.android.data.facade.chat

import android.media.AudioAttributes
import android.media.MediaPlayer
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import mega.privacy.android.data.gateway.chat.VoiceClipPlayerGateway
import mega.privacy.android.domain.entity.chat.VoiceClipAudioUsage
import java.io.IOException

/**
 * [VoiceClipPlayerGateway] implementation that uses [MediaPlayer].
 *
 * @property createMediaPlayer Creates the player of one playback.
 * @property createAudioAttributes Creates the [AudioAttributes] of a playback from an
 * [AudioAttributes] usage, for example [AudioAttributes.USAGE_MEDIA].
 */
internal class VoiceClipPlayerFacade(
    private val createMediaPlayer: () -> MediaPlayer,
    private val createAudioAttributes: (usage: Int) -> AudioAttributes,
) : VoiceClipPlayerGateway {

    override fun play(
        path: String,
        startPositionMs: Int,
        usage: VoiceClipAudioUsage,
    ): Flow<Int> = callbackFlow {
        val player = createMediaPlayer()
        // The position polling runs on another thread than the release, and a released player
        // throws when it is read. The lock makes the release and the reads exclusive.
        val lock = Any()
        var isReleased = false
        player.setOnCompletionListener { close() }
        player.setOnErrorListener { _, what, extra ->
            close(IOException("The voice clip cannot play: what=$what, extra=$extra"))
            true
        }
        try {
            player.setAudioAttributes(createAudioAttributes(usage.toAudioAttributesUsage()))
            player.setDataSource(path)
            player.prepare()
            player.seekTo(startPositionMs)
            player.start()
        } catch (e: Exception) {
            player.release()
            throw e
        }
        launch {
            while (!isClosedForSend) {
                val position = synchronized(lock) {
                    if (isReleased) null else player.currentPosition
                } ?: break
                trySend(position)
                delay(POSITION_INTERVAL_MS)
            }
        }
        awaitClose {
            synchronized(lock) {
                isReleased = true
                player.release()
            }
        }
    }

    private fun VoiceClipAudioUsage.toAudioAttributesUsage(): Int = when (this) {
        VoiceClipAudioUsage.Media -> AudioAttributes.USAGE_MEDIA
        VoiceClipAudioUsage.VoiceCommunication -> AudioAttributes.USAGE_VOICE_COMMUNICATION
    }
}

private const val POSITION_INTERVAL_MS = 50L
