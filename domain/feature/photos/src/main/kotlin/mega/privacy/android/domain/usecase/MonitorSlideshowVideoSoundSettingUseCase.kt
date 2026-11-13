package mega.privacy.android.domain.usecase

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.repository.SlideshowRepository
import javax.inject.Inject

/**
 * Monitor whether slideshow videos play with sound
 */
class MonitorSlideshowVideoSoundSettingUseCase @Inject constructor(
    private val slideshowRepository: SlideshowRepository,
) {
    /**
     * @return flow of the latest video sound setting, null when the user never set it
     */
    operator fun invoke(): Flow<Boolean?> = slideshowRepository.monitorVideoSoundSetting()
}
