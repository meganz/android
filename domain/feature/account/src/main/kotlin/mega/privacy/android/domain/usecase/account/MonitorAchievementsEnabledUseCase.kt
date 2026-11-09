package mega.privacy.android.domain.usecase.account

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import mega.privacy.android.domain.repository.AccountRepository
import javax.inject.Inject

/**
 * Monitors whether achievements are enabled for the open account.
 *
 * The value is read again each time the misc state changes, because the SDK sets it when it reads
 * the account's misc flags. Before the misc flags are loaded, the value can be false although
 * achievements are enabled for the account.
 */
class MonitorAchievementsEnabledUseCase @Inject constructor(
    private val accountRepository: AccountRepository,
) {
    /**
     * Invoke
     *
     * @return a flow that emits true when achievements are enabled for the open account
     */
    operator fun invoke(): Flow<Boolean> =
        accountRepository.monitorMiscState()
            .map { accountRepository.isAchievementsEnabled() }
            .distinctUntilChanged()
}
