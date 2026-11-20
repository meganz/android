package mega.privacy.android.domain.usecase.multiaccount

import mega.privacy.android.domain.repository.MultiAccountRepository
import javax.inject.Inject

/**
 * Registers the account that is signed in now, with its current session and the current time as
 * its last login.
 */
class RegisterCurrentAccountUseCase @Inject constructor(
    private val multiAccountRepository: MultiAccountRepository,
) {

    /**
     * Invoke.
     */
    suspend operator fun invoke() = multiAccountRepository.registerCurrentAccount()
}
