package mega.privacy.android.domain.usecase.passcode

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import mega.privacy.android.domain.entity.passcode.PasscodeTimeout
import mega.privacy.android.domain.repository.security.PasscodeRepository
import javax.inject.Inject

/**
 * Update passcode state use case
 *
 * @property passcodeRepository
 */
class UpdatePasscodeStateUseCase @Inject constructor(
    private val passcodeRepository: PasscodeRepository,
) {
    /**
     * Invoke
     *
     * @param currentTime
     * @param isColdStart true for the first start of the process. The configuration change status
     * is valid only within one process, so a cold start ignores it. On a cold start, a null last
     * paused time also locks, because the process ended in the foreground.
     *
     * The lock state is recorded as evaluated also when the update fails, so that a collector of
     * the evaluated lock state does not wait forever.
     */
    suspend operator fun invoke(currentTime: Long, isColdStart: Boolean) {
        try {
            updateLockState(currentTime, isColdStart)
        } finally {
            passcodeRepository.setLockStateEvaluated()
        }
    }

    private suspend fun updateLockState(currentTime: Long, isColdStart: Boolean) {
        if (passcodeRepository.monitorIsPasscodeEnabled().firstOrNull() != true) return
        val isConfigurationChanged = passcodeRepository.monitorConfigurationChangedStatus().first()

        when (val timeOut = passcodeRepository.monitorPasscodeTimeOut().firstOrNull()) {
            PasscodeTimeout.Immediate -> {
                if (isColdStart || !isConfigurationChanged) passcodeRepository.setLocked(true)
            }

            is PasscodeTimeout.TimeSpan -> {
                checkTimeSpan(currentTime, timeOut.milliseconds, isColdStart)
            }

            null -> return
        }

        passcodeRepository.setLastPausedTime(null)
    }

    private suspend fun checkTimeSpan(
        currentTime: Long,
        timeOutMilliseconds: Long,
        isColdStart: Boolean,
    ) {
        if (shouldLock(
                passcodeRepository.getLastPausedTime(),
                currentTime,
                timeOutMilliseconds,
                isColdStart,
            )
        ) passcodeRepository.setLocked(
            true
        )
    }

    /**
     * Returns true if the passcode must lock. On a warm start, a null [lastPaused] can mean that
     * `onStop` has not stored the paused time yet, so the function does not lock. On a cold start,
     * a null [lastPaused] means that the process ended in the foreground, so the function locks.
     */
    private fun shouldLock(
        lastPaused: Long?,
        currentTime: Long,
        timeOutMilliseconds: Long,
        isColdStart: Boolean,
    ) = if (lastPaused == null) {
        isColdStart
    } else {
        currentTime - lastPaused >= timeOutMilliseconds
    }
}
