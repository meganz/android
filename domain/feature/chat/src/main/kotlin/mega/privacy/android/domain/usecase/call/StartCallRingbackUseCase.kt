package mega.privacy.android.domain.usecase.call

import mega.privacy.android.domain.entity.call.CallTone
import mega.privacy.android.domain.repository.CallSoundRepository
import javax.inject.Inject

/**
 * Starts the ringback tone that the caller hears while the other side of the call rings.
 */
class StartCallRingbackUseCase @Inject constructor(
    private val callSoundRepository: CallSoundRepository,
) {

    /**
     * Starts the ringback tone. The tone plays until [StopCallRingbackUseCase] is invoked. Does
     * nothing if the ringback tone is already started.
     */
    operator fun invoke() = callSoundRepository.startTone(CallTone.Ringback)
}
