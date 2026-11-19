package mega.privacy.android.domain.usecase.backgroundwork

import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import javax.inject.Inject

/**
 * Removes all stored run timing data: the record of each kind of background work, the long-late
 * count and the time the prompt was dismissed.
 */
class ClearAllBackgroundWorkRunTimingUseCase @Inject constructor(
    private val backgroundWorkRunTimingRepository: BackgroundWorkRunTimingRepository,
) {

    /**
     * Invoke
     */
    suspend operator fun invoke() = backgroundWorkRunTimingRepository.clearAll()
}
