package mega.privacy.android.app.appstate.global.initialisation.appstart

import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import mega.privacy.android.navigation.contract.initialisation.initialisers.AppStartInitialiserAction
import timber.log.Timber
import javax.inject.Inject

/**
 * Opens the over disk quota paywall when the storage state changes to [StorageState.PayWall].
 *
 * The paywall must open from [MonitorStorageStateEventUseCase], because the paywall screen uses the
 * same use case to close itself. Both then read the same ordered sequence of storage states, so
 * the screen cannot read a state that is older than the [StorageState.PayWall] state that opened
 * it.
 *
 * A new storage state cancels a launch that waits for a resumed activity, so the paywall does not
 * open for an account that left [StorageState.PayWall].
 */
class OverDiskQuotaPaywallInitialiser @Inject constructor(
    monitorStorageStateEventUseCase: MonitorStorageStateEventUseCase,
    overDiskQuotaPaywallLauncher: OverDiskQuotaPaywallLauncher,
) : AppStartInitialiserAction(action = {
    monitorStorageStateEventUseCase()
        .map { it.storageState }
        .distinctUntilChanged()
        .catch { Timber.e(it, "Error monitoring the storage state for the paywall") }
        .collectLatest { if (it == StorageState.PayWall) overDiskQuotaPaywallLauncher.launch() }
})
