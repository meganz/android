package mega.privacy.android.domain.usecase.passcode

import kotlinx.coroutines.flow.map
import mega.privacy.android.domain.repository.security.PasscodeRepository
import javax.inject.Inject

/**
 * Monitor the passcode lock state after the lock state of this process is evaluated
 *
 * Use this use case to decide whether the app content can show. On a cold start,
 * [MonitorPasscodeLockStateUseCase] can emit false before the app locks.
 */
class MonitorEvaluatedPasscodeLockStateUseCase @Inject constructor(
    private val passcodeRepository: PasscodeRepository,
) {

    /**
     * Invoke
     *
     * @return flow of locked state. The flow emits nothing until the lock state is evaluated.
     */
    operator fun invoke() = passcodeRepository.monitorEvaluatedLockState()
        .map { it == true }
}
