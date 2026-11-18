package mega.privacy.android.domain.usecase.account

import mega.privacy.android.domain.repository.AccountRepository
import javax.inject.Inject

/**
 * Saves that the user has logged in, so that the app does not show the first launch flow again.
 */
class SetUserHasLoggedInUseCase @Inject constructor(
    private val accountRepository: AccountRepository,
) {
    /**
     * Invoke
     */
    suspend operator fun invoke() = accountRepository.setUserHasLoggedIn()
}
