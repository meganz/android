package mega.privacy.android.data.repository.chat

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import mega.privacy.android.data.gateway.chat.VoiceClipPlayerGateway
import mega.privacy.android.domain.entity.chat.VoiceClipAudioUsage
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.VoiceClipPlayerRepository
import java.io.File
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * [VoiceClipPlayerRepository] implementation that uses [VoiceClipPlayerGateway].
 *
 * The player prepares the file on [ioDispatcher], because the preparation reads the file.
 */
internal class VoiceClipPlayerRepositoryImpl @Inject constructor(
    private val voiceClipPlayerGateway: VoiceClipPlayerGateway,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : VoiceClipPlayerRepository {

    override fun playVoiceClip(
        file: File,
        startPosition: Duration,
        usage: VoiceClipAudioUsage,
    ): Flow<Duration> = voiceClipPlayerGateway.play(
        path = file.absolutePath,
        startPositionMs = startPosition.inWholeMilliseconds.toInt(),
        usage = usage,
    ).map { it.milliseconds }.flowOn(ioDispatcher)
}
