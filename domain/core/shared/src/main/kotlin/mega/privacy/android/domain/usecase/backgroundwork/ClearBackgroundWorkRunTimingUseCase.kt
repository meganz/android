package mega.privacy.android.domain.usecase.backgroundwork

import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import javax.inject.Inject

/**
 * Removes the recorded run timing of one kind of background work.
 */
class ClearBackgroundWorkRunTimingUseCase @Inject constructor(
    private val backgroundWorkRunTimingRepository: BackgroundWorkRunTimingRepository,
) {

    /**
     * Invoke
     *
     * @param kind The kind of background work to clear.
     */
    suspend operator fun invoke(kind: BackgroundWorkKind) =
        backgroundWorkRunTimingRepository.clearRunTiming(kind)
}
