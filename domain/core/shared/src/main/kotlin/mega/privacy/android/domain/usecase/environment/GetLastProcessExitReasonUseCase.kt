package mega.privacy.android.domain.usecase.environment

import mega.privacy.android.domain.entity.environment.ProcessExitReason
import mega.privacy.android.domain.repository.EnvironmentRepository
import javax.inject.Inject

/**
 * Use case to get the reason why the previous app process ended
 */
class GetLastProcessExitReasonUseCase @Inject constructor(
    private val environmentRepository: EnvironmentRepository,
) {
    /**
     * Invoke
     *
     * @return the [ProcessExitReason] of the most recent process exit
     */
    suspend operator fun invoke(): ProcessExitReason =
        environmentRepository.getLastProcessExitReason()
}
