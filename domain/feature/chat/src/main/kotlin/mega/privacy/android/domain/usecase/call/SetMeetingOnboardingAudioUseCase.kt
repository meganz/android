package mega.privacy.android.domain.usecase.call

import mega.privacy.android.domain.repository.CallRepository
import javax.inject.Inject

/**
 * Sets whether a pre-call meeting screen is visible and needs a call audio session.
 *
 * The create, join and guest join meeting screens show a speaker toggle before a call exists.
 * The call audio owner keeps a session open while the value is true, and continues the same
 * session into the call when the call starts.
 */
class SetMeetingOnboardingAudioUseCase @Inject constructor(
    private val callRepository: CallRepository,
) {

    /**
     * Sets the value. The value must be set to false when the screen closes, otherwise the session
     * stays open with no call.
     *
     * @param isNeeded True while the pre-call meeting screen is visible.
     */
    operator fun invoke(isNeeded: Boolean) = callRepository.setMeetingOnboardingAudio(isNeeded)
}
