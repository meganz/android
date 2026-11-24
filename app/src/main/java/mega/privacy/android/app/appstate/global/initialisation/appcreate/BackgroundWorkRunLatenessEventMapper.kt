package mega.privacy.android.app.appstate.global.initialisation.appcreate

import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLatenessEvent
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkNetworkConstraint
import mega.privacy.android.domain.entity.environment.AppStandbyBucket
import mega.privacy.android.domain.entity.environment.ProcessExitReason
import mega.privacy.mobile.analytics.event.BackgroundWorkRunLateness.LastExit
import mega.privacy.mobile.analytics.event.BackgroundWorkRunLateness.LatenessBucket
import mega.privacy.mobile.analytics.event.BackgroundWorkRunLateness.NetworkConstraint
import mega.privacy.mobile.analytics.event.BackgroundWorkRunLateness.StandbyBucket
import mega.privacy.mobile.analytics.event.BackgroundWorkRunLateness.WorkKind
import mega.privacy.mobile.analytics.event.BackgroundWorkRunLatenessEvent
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/**
 * Maps a stored [BackgroundWorkLatenessEvent] to its analytics event. Each bucket includes its
 * lower bound and excludes its upper bound.
 */
internal class BackgroundWorkRunLatenessEventMapper @Inject constructor() {

    operator fun invoke(event: BackgroundWorkLatenessEvent): BackgroundWorkRunLatenessEvent {
        val conditions = event.conditions
        val state = conditions.executionState
        return BackgroundWorkRunLatenessEvent(
            kind = event.kind.toWorkKind(),
            latenessBucket = event.lateness?.toLatenessBucket(),
            counted = event.isCounted,
            longLateCount = event.longLateCount,
            isIgnoringBatteryOptimizations = state.isIgnoringBatteryOptimizations,
            standbyBucket = state.standbyBucket.toStandbyBucket(),
            isBackgroundRestricted = state.isBackgroundRestricted,
            powerSave = state.isPowerSaveMode,
            deviceIdle = state.isDeviceIdleMode,
            charging = conditions.isCharging,
            reboot = event.isReboot,
            update = event.isAppUpdate,
            retry = event.isRetry,
            lastExit = conditions.lastExit.toLastExit(),
            prevUnfinished = event.isPreviousRunUnfinished,
            coldStart = conditions.isColdStart,
            sdk = conditions.sdk,
            networkConstraint = conditions.networkConstraint.toNetworkConstraint(),
        )
    }

    private fun BackgroundWorkKind.toWorkKind() = when (this) {
        BackgroundWorkKind.CameraUploads -> WorkKind.CameraUploads
        BackgroundWorkKind.Sync -> WorkKind.Sync
    }

    private fun Duration.toLatenessBucket() = when {
        isNegative() -> LatenessBucket.Negative
        this < 15.minutes -> LatenessBucket.UpTo15Minutes
        this < 1.hours -> LatenessBucket.From15To60Minutes
        this < 3.hours -> LatenessBucket.From1To3Hours
        this < 6.hours -> LatenessBucket.From3To6Hours
        this < 12.hours -> LatenessBucket.From6To12Hours
        this < 24.hours -> LatenessBucket.From12To24Hours
        else -> LatenessBucket.Over24Hours
    }

    private fun AppStandbyBucket.toStandbyBucket() = when (this) {
        AppStandbyBucket.Exempted -> StandbyBucket.Exempted
        AppStandbyBucket.Active -> StandbyBucket.Active
        AppStandbyBucket.WorkingSet -> StandbyBucket.WorkingSet
        AppStandbyBucket.Frequent -> StandbyBucket.Frequent
        AppStandbyBucket.Rare -> StandbyBucket.Rare
        AppStandbyBucket.Restricted -> StandbyBucket.Restricted
        AppStandbyBucket.Unknown -> StandbyBucket.Unknown
    }

    private fun ProcessExitReason.toLastExit() = when (this) {
        ProcessExitReason.UserForceStop -> LastExit.UserForceStop
        ProcessExitReason.Other -> LastExit.Other
        ProcessExitReason.Unknown -> LastExit.Unknown
    }

    private fun BackgroundWorkNetworkConstraint.toNetworkConstraint() = when (this) {
        BackgroundWorkNetworkConstraint.Unmetered -> NetworkConstraint.Unmetered
        BackgroundWorkNetworkConstraint.Connected -> NetworkConstraint.Connected
        BackgroundWorkNetworkConstraint.None -> NetworkConstraint.None
    }
}
