package mega.privacy.android.domain.usecase.slideshow

import mega.privacy.android.domain.repository.NetworkRepository
import mega.privacy.android.domain.repository.SettingsRepository
import javax.inject.Inject

/**
 * Checks whether the slideshow must limit how far ahead it loads videos.
 *
 * The limit applies when the connection is metered and the user does not allow mobile data for
 * high resolution media. A connection whose metered state is unknown counts as not metered.
 */
class IsSlideshowVideoPreloadLimitedUseCase @Inject constructor(
    private val networkRepository: NetworkRepository,
    private val settingsRepository: SettingsRepository,
) {

    /**
     * @return true when the slideshow must limit how far ahead it loads videos
     */
    suspend operator fun invoke(): Boolean =
        networkRepository.isMeteredConnection() == true &&
                !settingsRepository.isMobileDataAllowed()
}
