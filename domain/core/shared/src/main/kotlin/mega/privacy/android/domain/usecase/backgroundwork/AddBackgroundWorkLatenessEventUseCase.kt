package mega.privacy.android.domain.usecase.backgroundwork

import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLateness
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLatenessEvent
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLatenessSkipReason
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunConditions
import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import mega.privacy.android.domain.repository.EnvironmentRepository
import javax.inject.Inject
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/**
 * Stores the lateness of a background work run for analytics. Runs that are late by 3 hours or
 * more are always stored and other runs are sampled, so that the reported distribution has a
 * denominator without an event for every on-time run.
 */
class AddBackgroundWorkLatenessEventUseCase internal constructor(
    private val backgroundWorkRunTimingRepository: BackgroundWorkRunTimingRepository,
    private val environmentRepository: EnvironmentRepository,
    private val random: Random,
) {

    @Inject
    constructor(
        backgroundWorkRunTimingRepository: BackgroundWorkRunTimingRepository,
        environmentRepository: EnvironmentRepository,
    ) : this(backgroundWorkRunTimingRepository, environmentRepository, Random.Default)

    /**
     * Invoke
     *
     * @param isCounted True when the run counted towards the background restriction prompt.
     */
    suspend operator fun invoke(
        kind: BackgroundWorkKind,
        lateness: BackgroundWorkLateness,
        conditions: BackgroundWorkRunConditions,
        isCounted: Boolean,
    ) {
        val runLateness = lateness.lateness
        val isAlwaysStored = runLateness != null && runLateness >= ALWAYS_STORED_LATENESS
        if (!isAlwaysStored && random.nextDouble() >= SAMPLE_RATE) return
        val skipReasons = lateness.skipReasons
        backgroundWorkRunTimingRepository.addPendingLatenessEvent(
            BackgroundWorkLatenessEvent(
                kind = kind,
                lateness = runLateness,
                isCounted = isCounted,
                longLateCount = backgroundWorkRunTimingRepository.getLongLateCount(
                    environmentRepository.now
                ),
                conditions = conditions,
                isReboot = BackgroundWorkLatenessSkipReason.Reboot in skipReasons,
                isAppUpdate = BackgroundWorkLatenessSkipReason.AppUpdate in skipReasons,
                isRetry = BackgroundWorkLatenessSkipReason.Retry in skipReasons,
                isPreviousRunUnfinished = lateness.isPreviousRunUnfinished,
            )
        )
    }

    private companion object {
        val ALWAYS_STORED_LATENESS: Duration = 3.hours
        const val SAMPLE_RATE = 0.1
    }
}
