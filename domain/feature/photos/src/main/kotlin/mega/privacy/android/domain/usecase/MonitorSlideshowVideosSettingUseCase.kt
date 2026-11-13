package mega.privacy.android.domain.usecase

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.repository.SlideshowRepository
import javax.inject.Inject

/**
 * Monitor whether the slideshow includes videos
 */
class MonitorSlideshowVideosSettingUseCase @Inject constructor(
    private val slideshowRepository: SlideshowRepository,
) {
    /**
     * @return flow of the latest videos setting, null when the user never set it
     */
    operator fun invoke(): Flow<Boolean?> = slideshowRepository.monitorVideosSetting()
}
