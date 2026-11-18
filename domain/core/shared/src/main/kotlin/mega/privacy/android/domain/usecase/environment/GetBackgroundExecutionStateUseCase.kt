package mega.privacy.android.domain.usecase.environment

import mega.privacy.android.domain.entity.environment.BackgroundExecutionState
import mega.privacy.android.domain.repository.EnvironmentRepository
import javax.inject.Inject

/**
 * Use case to get the system state that decides whether background work can run on time
 */
class GetBackgroundExecutionStateUseCase @Inject constructor(
    private val environmentRepository: EnvironmentRepository,
) {
    /**
     * Invoke
     *
     * @return the current [BackgroundExecutionState]
     */
    suspend operator fun invoke(): BackgroundExecutionState =
        environmentRepository.getBackgroundExecutionState()
}
