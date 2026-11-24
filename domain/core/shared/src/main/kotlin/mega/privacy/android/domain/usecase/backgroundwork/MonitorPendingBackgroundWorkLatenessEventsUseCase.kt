package mega.privacy.android.domain.usecase.backgroundwork

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLatenessEvent
import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import javax.inject.Inject

/**
 * Monitors the background work lateness events that are stored and not yet reported.
 */
class MonitorPendingBackgroundWorkLatenessEventsUseCase @Inject constructor(
    private val backgroundWorkRunTimingRepository: BackgroundWorkRunTimingRepository,
) {

    /**
     * Invoke
     */
    operator fun invoke(): Flow<List<BackgroundWorkLatenessEvent>> =
        backgroundWorkRunTimingRepository.monitorPendingLatenessEvents()
}
