package mega.privacy.android.domain.usecase.mediaplayer.videoplayer

import mega.privacy.android.domain.repository.MediaPlayerRepository
import javax.inject.Inject

/**
 * Use case for setting the value of VideoShuffleEnabled
 */
class SetVideoShuffleEnabledUseCase @Inject constructor(
    private val mediaPlayerRepository: MediaPlayerRepository,
) {
    /**
     * Invoke
     *
     * @param value true is shuffled, otherwise is false.
     */
    suspend operator fun invoke(value: Boolean) =
        mediaPlayerRepository.setVideoShuffleEnabled(value)
}
