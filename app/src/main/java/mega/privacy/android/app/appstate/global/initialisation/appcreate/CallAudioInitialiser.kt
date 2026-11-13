package mega.privacy.android.app.appstate.global.initialisation.appcreate

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import mega.privacy.android.app.meeting.gateway.RTCAudioManagerGateway
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.call.MonitorCallAudioUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.navigation.contract.initialisation.CriticalAsyncAppCreateInitialiser
import timber.log.Timber
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * Starts the call audio owner for the life of the process when [ApiFeatures.CallAudioOwner] is on.
 *
 * Critical: the body only launches the owner, so that the owner starts as early as the call
 * observers that it replaces. The dependencies are lazy for the same reason as in
 * [CallObserverInitialiser].
 *
 * The flag is read once, so that the owner and the legacy call audio manager do not change roles
 * during a call. The flag read can wait for the account flags, so it runs in the launched job and
 * does not delay the start of the app. Until the read completes, the legacy manager owns the call
 * audio. When the flag is on, the legacy manager hands the call audio over before the owner
 * starts, because two owners end each other's session.
 *
 * A failed owner is logged and starts again after [RESTART_DELAY], so that the call audio does not
 * stop for the life of the process.
 */
internal class CallAudioInitialiser @Inject constructor(
    private val getFeatureFlagValueUseCase: dagger.Lazy<GetFeatureFlagValueUseCase>,
    private val monitorCallAudioUseCase: dagger.Lazy<MonitorCallAudioUseCase>,
    private val rtcAudioManagerGateway: dagger.Lazy<RTCAudioManagerGateway>,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : CriticalAsyncAppCreateInitialiser {
    override val name = "CallAudioInitialiser"

    override suspend operator fun invoke() {
        applicationScope.launch {
            if (!isOwnerEnabled()) return@launch
            rtcAudioManagerGateway.get().handOverToCallAudioOwner()
            restartOnFailure { monitorCallAudioUseCase.get().invoke() }
        }
    }

    private suspend fun isOwnerEnabled(): Boolean = try {
        getFeatureFlagValueUseCase.get().invoke(ApiFeatures.CallAudioOwner)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "Failed to read the call audio owner flag")
        false
    }

    private suspend fun restartOnFailure(block: suspend () -> Unit) {
        while (true) {
            try {
                block()
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "The call audio owner failed and starts again")
            }
            delay(RESTART_DELAY)
        }
    }

    companion object {
        /**
         * Time before a failed owner starts again. The delay prevents a loop that fails
         * continuously when the cause of the failure stays, and it is short compared to the
         * ringing time of an outgoing call, so that the call audio of a call soon after the
         * failure is still routed.
         */
        val RESTART_DELAY = 5.seconds
    }
}
