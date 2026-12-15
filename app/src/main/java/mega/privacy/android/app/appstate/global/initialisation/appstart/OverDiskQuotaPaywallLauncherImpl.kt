package mega.privacy.android.app.appstate.global.initialisation.appstart

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import mega.privacy.android.app.globalmanagement.ActivityLifecycleHandler
import mega.privacy.android.app.utils.AlertsAndWarnings
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.qualifier.MainImmediateDispatcher
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import javax.inject.Inject

/**
 * Opens the paywall with [AlertsAndWarnings] when an activity of the app is resumed.
 *
 * The launcher runs on the main thread, because the activity lifecycle callbacks update
 * [ActivityLifecycleHandler.isActivityResumed] and the current activity on the main
 * thread. So, the current activity cannot change between the read of `isActivityResumed`
 * and the call to [ActivityLifecycleHandler.getCurrentActivity].
 *
 * When the app goes to the background, the launcher stops waiting, because
 * [ActivityLifecycleHandler] opens the paywall when the app comes to the foreground again. If both
 * opened it, the paywall would open two times.
 */
class OverDiskQuotaPaywallLauncherImpl @Inject constructor(
    private val activityLifecycleHandler: ActivityLifecycleHandler,
    private val monitorStorageStateEventUseCase: MonitorStorageStateEventUseCase,
    @MainImmediateDispatcher private val mainImmediateDispatcher: CoroutineDispatcher,
) : OverDiskQuotaPaywallLauncher {

    override suspend fun launch(): Unit = withContext(mainImmediateDispatcher) {
        if (!activityLifecycleHandler.isAppInForeground.value) return@withContext
        val isResumed = combine(
            activityLifecycleHandler.isAppInForeground,
            activityLifecycleHandler.isActivityResumed,
        ) { isInForeground, isResumed -> isInForeground to isResumed }
            .first { (isInForeground, isResumed) -> !isInForeground || isResumed }
            .second
        if (!isResumed) return@withContext
        // The storage state can change while the launcher waits for a resumed activity.
        if (monitorStorageStateEventUseCase().value.storageState != StorageState.PayWall) {
            return@withContext
        }
        val activity = activityLifecycleHandler.getCurrentActivity() ?: return@withContext
        AlertsAndWarnings.showOverDiskQuotaPaywallWarning(activity, false)
    }
}
