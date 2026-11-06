package mega.privacy.android.app.sslverification.initialiser

import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import mega.privacy.android.app.sslverification.SSLErrorDialog
import mega.privacy.android.domain.usecase.network.MonitorSecureConnectionUnavailableUseCase
import mega.privacy.android.navigation.contract.initialisation.initialisers.AppStartInitialiserAction
import mega.privacy.android.navigation.contract.queue.dialog.AppDialogEvent
import mega.privacy.android.navigation.contract.queue.dialog.AppDialogsEventQueue
import timber.log.Timber
import javax.inject.Inject

class SSLErrorMonitorInitialiser @Inject constructor(
    private val monitorSecureConnectionUnavailableUseCase: MonitorSecureConnectionUnavailableUseCase,
    private val appDialogEventQueue: AppDialogsEventQueue,
) : AppStartInitialiserAction(
    action = {
        monitorSecureConnectionUnavailableUseCase()
            .filter { it }
            .catch { Timber.e(it) }
            .collectLatest { appDialogEventQueue.emit(AppDialogEvent(SSLErrorDialog)) }
    }
)
