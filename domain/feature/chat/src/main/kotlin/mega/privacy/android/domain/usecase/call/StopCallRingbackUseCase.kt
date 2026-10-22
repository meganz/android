package mega.privacy.android.domain.usecase.call

import mega.privacy.android.domain.entity.call.CallTone
import mega.privacy.android.domain.repository.CallSoundRepository
import javax.inject.Inject

/**
 * Stops the ringback tone, for example when the other side answers or the call ends.
 */
class StopCallRingbackUseCase @Inject constructor(
    private val callSoundRepository: CallSoundRepository,
) {

    /**
     * Stops the ringback tone. Does nothing if the ringback tone is not started. Other tones are
     * not affected.
     */
    operator fun invoke() = callSoundRepository.stopTone(CallTone.Ringback)
}
