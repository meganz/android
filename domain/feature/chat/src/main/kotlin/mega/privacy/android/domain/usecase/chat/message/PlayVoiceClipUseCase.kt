package mega.privacy.android.domain.usecase.chat.message

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.entity.chat.VoiceClipAudioUsage
import mega.privacy.android.domain.repository.VoiceClipPlayerRepository
import java.io.File
import javax.inject.Inject
import kotlin.time.Duration

/**
 * Plays a voice clip file while the returned flow is collected.
 */
class PlayVoiceClipUseCase @Inject constructor(
    private val voiceClipPlayerRepository: VoiceClipPlayerRepository,
) {

    /**
     * Invoke
     *
     * @param file The voice clip file to play.
     * @param startPosition The position to start the playback from.
     * @param usage The kind of audio that the voice clip plays as. To change it, cancel the
     * collection and play again from the last position.
     * @return The play position while the voice clip plays. The flow completes when the voice
     * clip plays to the end. Cancel the collection to pause the voice clip.
     */
    operator fun invoke(
        file: File,
        startPosition: Duration,
        usage: VoiceClipAudioUsage,
    ): Flow<Duration> = voiceClipPlayerRepository.playVoiceClip(
        file = file,
        startPosition = startPosition,
        usage = usage,
    )
}
