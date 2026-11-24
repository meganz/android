package mega.privacy.android.app.appstate.global.initialisation.appcreate

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.retry
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.domain.usecase.backgroundwork.MonitorPendingBackgroundWorkLatenessEventsUseCase
import mega.privacy.android.domain.usecase.backgroundwork.TakePendingBackgroundWorkLatenessEventsUseCase
import mega.privacy.android.navigation.contract.initialisation.AsyncAppCreateInitialiser
import timber.log.Timber
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * Reports the lateness events that the background workers stored. The workers can run in a
 * process that ends before it reports anything, so the events are reported when the app process
 * starts and each time new events are stored.
 */
internal class BackgroundWorkLatenessAnalyticsInitialiser @Inject constructor(
    private val monitorPendingBackgroundWorkLatenessEventsUseCase: MonitorPendingBackgroundWorkLatenessEventsUseCase,
    private val takePendingBackgroundWorkLatenessEventsUseCase: TakePendingBackgroundWorkLatenessEventsUseCase,
    private val backgroundWorkRunLatenessEventMapper: BackgroundWorkRunLatenessEventMapper,
) : AsyncAppCreateInitialiser {
    override val name = "BackgroundWorkLatenessAnalyticsInitialiser"

    override suspend operator fun invoke() {
        monitorPendingBackgroundWorkLatenessEventsUseCase()
            .filter { it.isNotEmpty() }
            .retry {
                Timber.e(it, "Background work lateness events not monitored")
                delay(1.seconds)
                true
            }
            .collect { trackPendingEvents() }
    }

    /**
     * Taken events are no longer stored, so each one is tracked on its own and a failure does not
     * drop the events after it. A failure is not rethrown, so that the collector continues.
     */
    private suspend fun trackPendingEvents() {
        val events = runCatching { takePendingBackgroundWorkLatenessEventsUseCase() }
            .onFailure {
                if (it is CancellationException) throw it
                Timber.e(it, "Background work lateness events not taken")
            }
            .getOrNull()
            .orEmpty()
        events.forEach { event ->
            runCatching { Analytics.tracker.trackEvent(backgroundWorkRunLatenessEventMapper(event)) }
                .onFailure { Timber.e(it, "Background work lateness event not tracked") }
        }
    }
}
