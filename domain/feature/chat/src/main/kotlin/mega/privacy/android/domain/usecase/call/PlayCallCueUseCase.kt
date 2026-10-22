package mega.privacy.android.domain.usecase.call

import mega.privacy.android.domain.entity.call.CallCue
import mega.privacy.android.domain.repository.CallSoundRepository
import javax.inject.Inject

/**
 * Plays a short sound that tells the user about an event in a call.
 */
class PlayCallCueUseCase @Inject constructor(
    private val callSoundRepository: CallSoundRepository,
) {

    /**
     * Plays [cue] one time. A cue that is still playing stops.
     *
     * @param cue The cue to play.
     */
    operator fun invoke(cue: CallCue) = callSoundRepository.playCue(cue)
}
