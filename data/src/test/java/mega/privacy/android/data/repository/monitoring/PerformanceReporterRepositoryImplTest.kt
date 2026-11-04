package mega.privacy.android.data.repository.monitoring

import com.google.common.truth.Truth.assertThat
import com.google.firebase.perf.FirebasePerformance
import com.google.firebase.perf.metrics.Trace
import dagger.Lazy
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.concurrent.Executors

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PerformanceReporterRepositoryImplTest {

    private lateinit var underTest: PerformanceReporterRepositoryImpl

    private val firebasePerformance = mock<FirebasePerformance>()
    private val trace = mock<Trace>()
    private val mainDispatcher: ExecutorCoroutineDispatcher =
        Executors.newSingleThreadExecutor { Thread(it, MAIN_THREAD_NAME) }.asCoroutineDispatcher()
    private var firebasePerformanceThreadName: String? = null

    @BeforeEach
    fun setUp() {
        reset(firebasePerformance, trace)
        firebasePerformanceThreadName = null
        whenever(firebasePerformance.newTrace(TRACE_NAME)).thenReturn(trace)
        underTest = PerformanceReporterRepositoryImpl(
            firebasePerformance = Lazy {
                firebasePerformanceThreadName = Thread.currentThread().name
                firebasePerformance
            },
            mainDispatcher = mainDispatcher,
        )
    }

    @AfterAll
    fun tearDown() {
        mainDispatcher.close()
    }

    @Test
    fun `test that setEnabled gets FirebasePerformance on the main dispatcher`() = runTest {
        underTest.setEnabled(true)

        assertThat(firebasePerformanceThreadName).isEqualTo(MAIN_THREAD_NAME)
    }

    @Test
    fun `test that setEnabled updates the performance collection flag`() = runTest {
        underTest.setEnabled(false)

        verify(firebasePerformance).isPerformanceCollectionEnabled = false
    }

    @Test
    fun `test that startTrace gets FirebasePerformance on the main dispatcher`() = runTest {
        underTest.startTrace(TRACE_NAME)

        assertThat(firebasePerformanceThreadName).isEqualTo(MAIN_THREAD_NAME)
    }

    @Test
    fun `test that stopTrace stops the trace that startTrace started`() = runTest {
        underTest.startTrace(TRACE_NAME)
        underTest.stopTrace(TRACE_NAME)

        verify(trace).start()
        verify(trace).stop()
    }

    @Test
    fun `test that trace gets FirebasePerformance on the main dispatcher`() = runTest {
        underTest.trace(TRACE_NAME) { }

        assertThat(firebasePerformanceThreadName).isEqualTo(MAIN_THREAD_NAME)
    }
}

private const val MAIN_THREAD_NAME = "test-main"
private const val TRACE_NAME = "trace"
