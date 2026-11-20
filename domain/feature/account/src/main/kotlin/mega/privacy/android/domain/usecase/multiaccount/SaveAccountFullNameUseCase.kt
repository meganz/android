package mega.privacy.android.domain.usecase.multiaccount

import mega.privacy.android.domain.entity.user.UserId
import mega.privacy.android.domain.repository.MultiAccountRepository
import javax.inject.Inject

/**
 * Record the full name of a registered account. Call it where the name of the account is
 * known for certain, for example when the name of the signed-in account is fetched or changes.
 */
class SaveAccountFullNameUseCase @Inject constructor(
    private val multiAccountRepository: MultiAccountRepository,
) {

    /**
     * Invoke.
     *
     * @param userId User handle of the account.
     * @param fullName The full name of the account.
     */
    suspend operator fun invoke(userId: UserId, fullName: String) =
        multiAccountRepository.saveAccountFullName(userId, fullName)
}
