package mega.privacy.android.domain.usecase.backgroundwork

import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import mega.privacy.android.domain.repository.EnvironmentRepository
import javax.inject.Inject

/**
 * Records that the user dismissed the background restriction prompt now, so that it snoozes.
 */
class SetBackgroundRestrictionPromptDismissedUseCase @Inject constructor(
    private val backgroundWorkRunTimingRepository: BackgroundWorkRunTimingRepository,
    private val environmentRepository: EnvironmentRepository,
) {

    /**
     * Invoke
     */
    suspend operator fun invoke() =
        backgroundWorkRunTimingRepository.setPromptDismissedAt(environmentRepository.now)
}
