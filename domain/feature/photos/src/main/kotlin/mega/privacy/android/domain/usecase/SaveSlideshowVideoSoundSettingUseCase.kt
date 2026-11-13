package mega.privacy.android.domain.usecase

import mega.privacy.android.domain.repository.SlideshowRepository
import javax.inject.Inject

/**
 * Save whether slideshow videos play with sound
 */
class SaveSlideshowVideoSoundSettingUseCase @Inject constructor(
    private val slideshowRepository: SlideshowRepository,
) {
    /**
     * @param isEnabled true to play slideshow videos with sound
     */
    suspend operator fun invoke(isEnabled: Boolean) =
        slideshowRepository.saveVideoSoundSetting(isEnabled)
}
