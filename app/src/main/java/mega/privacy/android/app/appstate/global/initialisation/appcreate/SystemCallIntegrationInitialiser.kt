package mega.privacy.android.app.appstate.global.initialisation.appcreate

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.call.HandleSystemCallActionsUseCase
import mega.privacy.android.domain.usecase.call.HoldChatCallsDuringCellularCallUseCase
import mega.privacy.android.domain.usecase.call.SyncSystemCallRegistrationUseCase
import mega.privacy.android.navigation.contract.initialisation.CriticalAsyncAppCreateInitialiser
import timber.log.Timber
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * Starts the collections that keep the system call integration in sync with the chat calls, for
 * the life of the process.
 *
 * Critical: the body only launches the collections, and the collections must start before a
 * call push message can change the incoming call state, because those updates are not replayed.
 * The use cases are lazy for the same reason as in [CallObserverInitialiser].
 *
 * The collections are the children of one job on the application scope, because they must
 * outlive [invoke]: the later initialisation phases wait for the critical initialisers. A failed
 * collection is logged and starts again after [RESTART_DELAY], so that the integration does not
 * stop for the life of the process.
 *
 * When the integration is disabled, the collections only observe the call updates and register
 * no call, because the registration checks the integration for each new call. The calls that are
 * not registered are put on hold during a cellular call by
 * [HoldChatCallsDuringCellularCallUseCase], because the system does not do it for them.
 */
internal class SystemCallIntegrationInitialiser @Inject constructor(
    private val handleSystemCallActionsUseCase: dagger.Lazy<HandleSystemCallActionsUseCase>,
    private val syncSystemCallRegistrationUseCase: dagger.Lazy<SyncSystemCallRegistrationUseCase>,
    private val holdChatCallsDuringCellularCallUseCase:
        dagger.Lazy<HoldChatCallsDuringCellularCallUseCase>,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : CriticalAsyncAppCreateInitialiser {
    override val name = "SystemCallIntegrationInitialiser"

    override suspend operator fun invoke() {
        // UNDISPATCHED subscribes to the system call actions before the registration starts,
        // because the system can send an action as soon as a call is registered and an action
        // without a subscriber is lost.
        applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            launch(start = CoroutineStart.UNDISPATCHED) {
                restartOnFailure("system call actions") {
                    handleSystemCallActionsUseCase.get().invoke()
                }
            }
            launch {
                restartOnFailure("system call registration") {
                    syncSystemCallRegistrationUseCase.get().invoke()
                }
            }
            launch {
                restartOnFailure("cellular call state") {
                    holdChatCallsDuringCellularCallUseCase.get().invoke()
                }
            }
        }
    }

    private suspend fun restartOnFailure(description: String, block: suspend () -> Unit) {
        while (true) {
            try {
                block()
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "The collection of the $description failed and starts again")
            }
            delay(RESTART_DELAY)
        }
    }

    companion object {
        /**
         * Time before a failed collection starts again. The delay prevents a loop that fails
         * continuously when the cause of the failure stays, and it is short compared to the
         * ringing time of an incoming call, so that a call soon after the failure is still
         * registered.
         */
        val RESTART_DELAY = 5.seconds
    }
}
