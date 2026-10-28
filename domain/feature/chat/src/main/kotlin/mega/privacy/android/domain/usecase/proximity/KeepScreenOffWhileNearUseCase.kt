package mega.privacy.android.domain.usecase.proximity

import mega.privacy.android.domain.repository.ProximityRepository
import javax.inject.Inject

/**
 * Turns off the screen while the user holds the phone to the ear.
 */
class KeepScreenOffWhileNearUseCase @Inject constructor(
    private val proximityRepository: ProximityRepository,
) {

    /**
     * Lets the platform turn off the screen while an object is near it, until the calling coroutine
     * is cancelled. The function does not return normally. To stop, cancel the coroutine, for
     * example when the screen that needs the behaviour stops.
     */
    suspend operator fun invoke() = proximityRepository.keepScreenOffWhileNear()
}
