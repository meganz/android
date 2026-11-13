package mega.privacy.android.domain.usecase

import mega.privacy.android.domain.repository.SlideshowRepository
import javax.inject.Inject

/**
 * Save whether the slideshow includes videos
 */
class SaveSlideshowVideosSettingUseCase @Inject constructor(
    private val slideshowRepository: SlideshowRepository,
) {
    /**
     * @param isEnabled true to include videos in the slideshow
     */
    suspend operator fun invoke(isEnabled: Boolean) =
        slideshowRepository.saveVideosSetting(isEnabled)
}
