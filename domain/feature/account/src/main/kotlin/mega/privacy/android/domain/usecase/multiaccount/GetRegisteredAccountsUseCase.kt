package mega.privacy.android.domain.usecase.multiaccount

import mega.privacy.android.domain.entity.account.RegisteredAccount
import mega.privacy.android.domain.repository.MultiAccountRepository
import javax.inject.Inject

/**
 * Get every account registered on this device.
 */
class GetRegisteredAccountsUseCase @Inject constructor(
    private val multiAccountRepository: MultiAccountRepository,
) {

    /**
     * Invoke.
     */
    suspend operator fun invoke(): List<RegisteredAccount> =
        multiAccountRepository.getRegisteredAccounts()
}
