package mega.privacy.android.domain.usecase.multiaccount

import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.user.UserId
import mega.privacy.android.domain.repository.MultiAccountRepository
import javax.inject.Inject

/**
 * Record the account type seen for a registered account while it is signed in, so that the free
 * account limit can be evaluated for accounts that are not active.
 */
class SaveAccountTypeUseCase @Inject constructor(
    private val multiAccountRepository: MultiAccountRepository,
) {

    /**
     * Invoke.
     *
     * @param userId User handle of the account.
     * @param accountType Account type seen.
     */
    suspend operator fun invoke(userId: UserId, accountType: AccountType) =
        multiAccountRepository.saveAccountType(userId, accountType)
}
