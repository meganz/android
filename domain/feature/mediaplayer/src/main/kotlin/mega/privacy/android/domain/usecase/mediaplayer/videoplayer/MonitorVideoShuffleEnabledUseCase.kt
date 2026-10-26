package mega.privacy.android.domain.usecase.mediaplayer.videoplayer

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import mega.privacy.android.domain.repository.MediaPlayerRepository
import javax.inject.Inject

/**
 * Use case for monitoring the value of VideoShuffleEnabled
 */
class MonitorVideoShuffleEnabledUseCase @Inject constructor(
    private val mediaPlayerRepository: MediaPlayerRepository,
) {
    /**
     * Invoke
     *
     * @return Flow of Boolean, false while the user has never set the value.
     */
    operator fun invoke(): Flow<Boolean> = mediaPlayerRepository.monitorVideoShuffleEnabled()
        .map { it ?: false }
}
