package mega.privacy.android.domain.repository

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.entity.chat.VoiceClipAudioUsage
import java.io.File
import kotlin.time.Duration

/**
 * Plays voice clip files.
 */
interface VoiceClipPlayerRepository {

    /**
     * Plays [file] while the flow is collected.
     *
     * The playback starts when the collection starts and stops when the collection is cancelled,
     * so a caller pauses a voice clip by cancelling the collection and resumes it with a new
     * collection from the last position. Each collection has its own player, which is released
     * when the collection stops.
     *
     * @param file The voice clip file to play.
     * @param startPosition The position to start the playback from.
     * @param usage The kind of audio that the voice clip plays as. The platform chooses the output
     * device from it when the playback starts.
     * @return The play position while the voice clip plays, at intervals of approximately 50 ms.
     * The flow completes when the voice clip plays to the end, and fails when the player cannot
     * play [file].
     */
    fun playVoiceClip(
        file: File,
        startPosition: Duration,
        usage: VoiceClipAudioUsage,
    ): Flow<Duration>
}
