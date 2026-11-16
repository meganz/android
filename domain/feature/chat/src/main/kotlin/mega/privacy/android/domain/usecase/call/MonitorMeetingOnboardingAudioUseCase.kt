package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.repository.CallRepository
import javax.inject.Inject

/**
 * Monitors whether a pre-call meeting screen is visible and needs a call audio session.
 *
 * See [SetMeetingOnboardingAudioUseCase].
 */
class MonitorMeetingOnboardingAudioUseCase @Inject constructor(
    private val callRepository: CallRepository,
) {

    /**
     * Returns a flow that emits the current value first, and then each change.
     */
    operator fun invoke(): Flow<Boolean> = callRepository.monitorMeetingOnboardingAudio()
}
