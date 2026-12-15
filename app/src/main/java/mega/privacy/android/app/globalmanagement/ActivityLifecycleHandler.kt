package mega.privacy.android.app.globalmanagement

import android.app.Activity
import android.app.Application
import android.os.Bundle
import dagger.Lazy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import mega.privacy.android.app.presentation.extensions.getState
import mega.privacy.android.app.utils.AlertsAndWarnings.showOverDiskQuotaPaywallWarning
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.worker.StartSyncWorkerUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.worker.StopSyncWorkerUseCase
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Activity lifecycle handler
 */
@Singleton
class ActivityLifecycleHandler @Inject constructor(
    private val monitorStorageStateEventUseCase: MonitorStorageStateEventUseCase,
    // Lazy so the sync dependency graph is built off the main thread, not in Application.onCreate
    private val startSyncWorkerUseCase: Lazy<StartSyncWorkerUseCase>,
    private val stopSyncWorkerUseCase: Lazy<StopSyncWorkerUseCase>,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : Application.ActivityLifecycleCallbacks {
    // The current App Activity
    private var currentActivity: Activity? = null

    private val _isActivityResumed = MutableStateFlow(false)

    /**
     * True while an activity of the app is resumed. While it is true, [getCurrentActivity] is
     * not null.
     */
    val isActivityResumed: StateFlow<Boolean> = _isActivityResumed.asStateFlow()

    private val _isAppInForeground = MutableStateFlow(false)

    /**
     * True while at least one activity of the app is started.
     */
    val isAppInForeground: StateFlow<Boolean> = _isAppInForeground.asStateFlow()

    // Attributes to detect if app changes between background and foreground
    // Keep the count of number of Activities in the started state
    private var activityReferences = 0

    // Flag to indicate if the current Activity is going through configuration change like orientation switch
    private var isActivityChangingConfigurations = false

    private val syncWorkerLifecycleMutex = Mutex()

    // applicationScope runs on Dispatchers.Default, so two launches can reach the mutex in either
    // order. The lifecycle callbacks are main-thread, so the last intent written here is the
    // correct end state whichever coroutine wins.
    @Volatile
    private var shouldSyncWorkerRun = false

    /**
     * On activity created
     *
     * @param activity
     * @param savedInstanceState
     */
    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}

    /**
     * On activity started
     *
     * @param activity
     */
    override fun onActivityStarted(activity: Activity) {
        Timber.d("onActivityStarted: %s", activity.javaClass.simpleName)
        if (activityReferences == 0) {
            Timber.i("Stopping SyncWorker")
            updateSyncWorker(shouldStart = false)
        }

        _isAppInForeground.value = true
        if (++activityReferences == 1 && !isActivityChangingConfigurations) {
            Timber.i("App enters foreground")
            if (monitorStorageStateEventUseCase.getState() == StorageState.PayWall) {
                showOverDiskQuotaPaywallWarning(activity, false)
            }
        }
    }

    /**
     * On activity resumed
     *
     * @param activity
     */
    override fun onActivityResumed(activity: Activity) {
        Timber.d("onActivityResumed: %s", activity.javaClass.simpleName)
        currentActivity = activity
        _isActivityResumed.value = true
    }

    /**
     * On activity paused
     *
     * @param activity
     */
    override fun onActivityPaused(activity: Activity) {
        Timber.d("onActivityPaused: %s", activity.javaClass.simpleName)
        currentActivity = null
        _isActivityResumed.value = false
    }

    /**
     * On activity stopped
     *
     * @param activity
     */
    override fun onActivityStopped(activity: Activity) {
        Timber.d("onActivityStopped: %s", activity.javaClass.simpleName)
        isActivityChangingConfigurations = activity.isChangingConfigurations
        if (--activityReferences == 0 && !isActivityChangingConfigurations) {
            Timber.i("App enters background")
        }

        if (activityReferences == 0) {
            _isAppInForeground.value = false
            Timber.i("Starting SyncWorker")
            updateSyncWorker(shouldStart = true)
        }
    }

    /**
     * On activity save instance state
     *
     * @param activity
     * @param outState
     */
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

    /**
     * On activity destroyed
     *
     * @param activity
     */
    override fun onActivityDestroyed(activity: Activity) {}

    /**
     * Get current activity
     *
     * @return current visible activity
     */
    fun getCurrentActivity(): Activity? = currentActivity

    private fun updateSyncWorker(shouldStart: Boolean) {
        shouldSyncWorkerRun = shouldStart
        applicationScope.launch {
            syncWorkerLifecycleMutex.withLock {
                if (shouldSyncWorkerRun) {
                    startSyncWorkerUseCase.get()()
                } else {
                    stopSyncWorkerUseCase.get()()
                }
            }
        }
    }

    /**
     * Is activity visible
     */
    @Deprecated(
        message = "This method is deprecated because it seems to don't work properly and there's a better way to check if the app is active or not",
        replaceWith = ReplaceWith("ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)")
    )
    val isActivityVisible: Boolean
        get() = currentActivity != null
}
