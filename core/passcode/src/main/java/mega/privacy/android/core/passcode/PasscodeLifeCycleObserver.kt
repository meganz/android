package mega.privacy.android.core.passcode

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.passcode.SetAppPausedTimeUseCase
import mega.privacy.android.domain.usecase.passcode.UpdatePasscodeStateUseCase
import timber.log.Timber
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Passcode life cycle observer
 *
 * @property setAppPausedTimeUseCase
 * @property updatePasscodeStateUseCase
 */
@Singleton
class PasscodeLifeCycleObserver @Inject constructor(
    private val setAppPausedTimeUseCase: dagger.Lazy<SetAppPausedTimeUseCase>,
    private val updatePasscodeStateUseCase: dagger.Lazy<UpdatePasscodeStateUseCase>,
    @ApplicationScope private val scope: dagger.Lazy<CoroutineScope>,
) : PasscodeProcessLifeCycleObserver {

    private val isFirstStart = AtomicBoolean(true)

    override fun onStart(data: PasscodeProcessLifeCycleEventData) {
        // Read `isFirstStart` before `launch` so that each `onStart` call keeps its own
        // `isColdStart` value, even if the coroutines run in a different order.
        val isColdStart = isFirstStart.getAndSet(false)
        scope.get().launch {
            Timber.d("App started, cold start: $isColdStart")
            updatePasscodeStateUseCase.get()(
                currentTime = System.currentTimeMillis(),
                isColdStart = isColdStart,
            )
        }
    }

    override fun onStop(data: PasscodeProcessLifeCycleEventData) {
        scope.get().launch {
            Timber.d("App paused")
            setAppPausedTimeUseCase.get()(
                currentTime = System.currentTimeMillis(),
                isConfigurationChanged = data.isConfigurationChanged
            )
        }
    }
}
