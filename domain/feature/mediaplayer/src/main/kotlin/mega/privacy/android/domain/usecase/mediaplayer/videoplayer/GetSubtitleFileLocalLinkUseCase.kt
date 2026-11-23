package mega.privacy.android.domain.usecase.mediaplayer.videoplayer

import mega.privacy.android.domain.repository.MediaPlayerRepository
import javax.inject.Inject

/**
 * Use case that creates the local HTTP server link for one subtitle file.
 *
 * Call this use case only for the subtitle file that the player loads. Each
 * call authorises that file on the local HTTP server, so calling it for every
 * listed subtitle file makes all of them available through the server.
 */
class GetSubtitleFileLocalLinkUseCase @Inject constructor(
    private val mediaPlayerRepository: MediaPlayerRepository,
) {
    /**
     * Invoke
     *
     * @param handle subtitle file handle
     * @return the local link, or null when it is not available
     */
    suspend operator fun invoke(handle: Long): String? =
        mediaPlayerRepository.getSubtitleFileLocalLink(handle)
}
