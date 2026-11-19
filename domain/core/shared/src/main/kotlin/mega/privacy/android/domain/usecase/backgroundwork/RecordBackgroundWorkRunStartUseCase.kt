package mega.privacy.android.domain.usecase.backgroundwork

import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLateness
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLatenessSkipReason
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunStart
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunTiming
import mega.privacy.android.domain.entity.environment.ProcessExitReason
import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import mega.privacy.android.domain.repository.EnvironmentRepository
import javax.inject.Inject
import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

/**
 * Records the start of a background work run and returns how late it started against its due time.
 * The use case logs nothing, so that each worker writes its own log line.
 */
class RecordBackgroundWorkRunStartUseCase @Inject constructor(
    private val backgroundWorkRunTimingRepository: BackgroundWorkRunTimingRepository,
    private val environmentRepository: EnvironmentRepository,
) {

    /**
     * Invoke
     *
     * @param kind The kind of background work that starts.
     * @param isPeriodic True for a run of a periodic request, false for a one-time request.
     * @param runAttemptCount The WorkManager run attempt count, more than 0 for a retry.
     */
    suspend operator fun invoke(
        kind: BackgroundWorkKind,
        isPeriodic: Boolean,
        runAttemptCount: Int,
    ): BackgroundWorkLateness {
        val start = BackgroundWorkRunStart(
            startedAt = environmentRepository.now,
            startedElapsedRealtime = environmentRepository.getElapsedRealtime(),
            bootCount = environmentRepository.getBootCount(),
            appVersionCode = environmentRepository.getAppVersionCode(),
        )
        val previous = backgroundWorkRunTimingRepository.recordRunStart(kind, start)
            ?: return BackgroundWorkLateness(
                dueAt = null,
                lateness = null,
                reference = null,
                isPreviousRunUnfinished = false,
                skipReasons = setOf(BackgroundWorkLatenessSkipReason.NoRecord),
            )
        val previousRun = previous.latestRun()
        val isReboot = isReboot(previous, previousRun, start)
        val dueAt = when {
            previous.isNewRequest() ->
                previous.lastScheduledAt?.plus(previous.firstRunDelay.inWholeMilliseconds)

            isPeriodic -> previousRun?.let { it.at + previous.interval.inWholeMilliseconds }
            // The worker can start before the schedule write of its one-time request lands.
            else -> null
        }
        val lateness = dueAt?.let { getLateness(it, previousRun, start, isReboot) }
        val skipReasons = buildSet {
            if (!previous.isScheduled || dueAt == null) {
                add(BackgroundWorkLatenessSkipReason.NotScheduled)
            }
            if (isReboot) add(BackgroundWorkLatenessSkipReason.Reboot)
            val previousVersionCode = previous.appVersionCode
            if (previousVersionCode != null && previousVersionCode != start.appVersionCode) {
                add(BackgroundWorkLatenessSkipReason.AppUpdate)
            }
            if (isFirstRunOfProcess(previous, isReboot) &&
                environmentRepository.getLastProcessExitReason() == ProcessExitReason.UserForceStop
            ) {
                add(BackgroundWorkLatenessSkipReason.ForceStop)
            }
            if (runAttemptCount > 0) add(BackgroundWorkLatenessSkipReason.Retry)
            if (lateness?.isNegative() == true) add(BackgroundWorkLatenessSkipReason.Early)
        }
        return BackgroundWorkLateness(
            dueAt = dueAt,
            lateness = lateness,
            reference = previousRun?.at,
            isPreviousRunUnfinished = previous.isPreviousRunUnfinished(),
            skipReasons = skipReasons,
        )
    }

    /**
     * The worker schedules the next periodic request before its run end is written, so a request
     * is new when no run started after it was scheduled.
     */
    private fun BackgroundWorkRunTiming.isNewRequest(): Boolean {
        val startedAt = lastStartedAt ?: return true
        return lastScheduledAt != null && lastScheduledAt > startedAt
    }

    /**
     * Elapsed realtime since the previous run does not change when the user changes the wall
     * clock, so it is used whenever the device did not restart. Without a previous run only the
     * wall clock is available.
     */
    private fun getLateness(
        dueAt: Long,
        previousRun: RunTime?,
        start: BackgroundWorkRunStart,
        isReboot: Boolean,
    ): Duration? {
        val previousElapsed = previousRun?.elapsedRealtime
            ?: return (start.startedAt - dueAt).milliseconds
        if (isReboot) return null
        val elapsedSincePreviousRun = (start.startedElapsedRealtime - previousElapsed).milliseconds
        return elapsedSincePreviousRun - (dueAt - previousRun.at).milliseconds
    }

    private fun BackgroundWorkRunTiming.isPreviousRunUnfinished(): Boolean {
        val startedAt = lastStartedAt ?: return false
        return lastFinishedAt == null || lastFinishedAt < startedAt
    }

    private fun BackgroundWorkRunTiming.latestRun(): RunTime? = when {
        lastStartedAt == null -> lastFinishedAt?.let { RunTime(it, lastFinishedElapsedRealtime) }
        isPreviousRunUnfinished() -> RunTime(lastStartedAt, lastStartedElapsedRealtime)
        else -> lastFinishedAt?.let { RunTime(it, lastFinishedElapsedRealtime) }
    }

    /**
     * Without both boot counts, elapsed realtime that went back or that disagrees with the wall
     * clock shows a reboot, because elapsed realtime restarts at 0 on boot.
     */
    private fun isReboot(
        previous: BackgroundWorkRunTiming,
        previousRun: RunTime?,
        start: BackgroundWorkRunStart,
    ): Boolean {
        if (previous.bootCount != null && start.bootCount != null) {
            return previous.bootCount != start.bootCount
        }
        val previousElapsed = previousRun?.elapsedRealtime ?: return false
        if (start.startedElapsedRealtime < previousElapsed) return true
        val wallDelta = start.startedAt - previousRun.at
        val elapsedDelta = start.startedElapsedRealtime - previousElapsed
        return abs(wallDelta - elapsedDelta).milliseconds > CLOCK_DIFFERENCE_TOLERANCE
    }

    /**
     * The newest process exit reason has no time, so it only explains the first run of a process.
     */
    private fun isFirstRunOfProcess(previous: BackgroundWorkRunTiming, isReboot: Boolean): Boolean {
        val previousStartElapsed = previous.lastStartedElapsedRealtime ?: return true
        return isReboot ||
                environmentRepository.getProcessStartElapsedRealtime() > previousStartElapsed
    }

    private data class RunTime(val at: Long, val elapsedRealtime: Long?)

    private companion object {
        /**
         * The largest difference between the wall clock and elapsed realtime that is not a reboot.
         */
        val CLOCK_DIFFERENCE_TOLERANCE: Duration = 5.minutes
    }
}
