package mega.privacy.android.domain.usecase.backgroundwork

import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLatenessEvent
import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import javax.inject.Inject

/**
 * Returns the stored background work lateness events and removes them, so that each event is
 * reported once.
 */
class TakePendingBackgroundWorkLatenessEventsUseCase @Inject constructor(
    private val backgroundWorkRunTimingRepository: BackgroundWorkRunTimingRepository,
) {

    /**
     * Invoke
     */
    suspend operator fun invoke(): List<BackgroundWorkLatenessEvent> =
        backgroundWorkRunTimingRepository.takePendingLatenessEvents()
}
