package mega.privacy.android.data.repository.monitoring

import com.google.firebase.perf.FirebasePerformance
import com.google.firebase.perf.metrics.Trace
import com.google.firebase.perf.trace
import dagger.Lazy
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import mega.privacy.android.domain.qualifier.MainDispatcher
import mega.privacy.android.domain.repository.monitoring.PerformanceReporterRepository
import java.util.Hashtable
import javax.inject.Inject

/**
 * Report performance to FirebasePerformance
 */
internal class PerformanceReporterRepositoryImpl @Inject constructor(
    private val firebasePerformance: Lazy<FirebasePerformance>,
    @MainDispatcher private val mainDispatcher: CoroutineDispatcher,
) : PerformanceReporterRepository {

    /*
     * thread safe trace container
     */

    private val traces = Hashtable<String, Trace>()

    override suspend fun <T> trace(traceName: String, block: suspend () -> T): T {
        stopTrace(traceName)
        return getFirebasePerformance().newTrace(traceName).run {
            traces[traceName] = this
            trace { block() }
        }
    }

    override suspend fun startTrace(traceName: String) {
        stopTrace(traceName)
        traces[traceName] = getFirebasePerformance().newTrace(traceName).apply { start() }
    }

    override fun putMetric(traceName: String, metricName: String, value: Long) {
        traces[traceName]?.putMetric(metricName, value)
    }

    override fun putAttribute(traceName: String, attribute: String, value: String) {
        traces[traceName]?.putAttribute(attribute, value)
    }

    override fun stopTrace(traceName: String) {
        traces[traceName]?.stop()
    }

    override fun stopTraces(traceNames: List<String>) {
        traceNames.forEach { name -> traces[name]?.stop() }
    }

    override suspend fun setEnabled(enabled: Boolean) {
        getFirebasePerformance().isPerformanceCollectionEnabled = enabled
    }

    /**
     * The first [FirebasePerformance.getInstance] call can create FirebasePerfEarly, which adds a
     * lifecycle observer to ProcessLifecycleOwner. LifecycleRegistry.addObserver throws an
     * [IllegalStateException] if it is not called on the main thread, so the instance must be
     * fetched on [mainDispatcher].
     */
    private suspend fun getFirebasePerformance(): FirebasePerformance =
        withContext(mainDispatcher) { firebasePerformance.get() }
}
