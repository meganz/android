package mega.privacy.android.app.appstate.global.initialisation.appcreate

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLatenessEvent
import mega.privacy.android.domain.usecase.backgroundwork.MonitorPendingBackgroundWorkLatenessEventsUseCase
import mega.privacy.android.domain.usecase.backgroundwork.TakePendingBackgroundWorkLatenessEventsUseCase
import mega.privacy.mobile.analytics.event.BackgroundWorkRunLatenessEvent
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.IOException

class BackgroundWorkLatenessAnalyticsInitialiserTest {

    @get:Rule
    val analyticsRule = AnalyticsTestRule()

    private lateinit var underTest: BackgroundWorkLatenessAnalyticsInitialiser

    private val monitorPendingBackgroundWorkLatenessEventsUseCase =
        mock<MonitorPendingBackgroundWorkLatenessEventsUseCase>()
    private val takePendingBackgroundWorkLatenessEventsUseCase =
        mock<TakePendingBackgroundWorkLatenessEventsUseCase>()
    private val backgroundWorkRunLatenessEventMapper = mock<BackgroundWorkRunLatenessEventMapper>()

    private val firstEvent = mock<BackgroundWorkLatenessEvent>()
    private val secondEvent = mock<BackgroundWorkLatenessEvent>()
    private val firstTracked = mock<BackgroundWorkRunLatenessEvent>()
    private val secondTracked = mock<BackgroundWorkRunLatenessEvent>()

    @Before
    fun setUp() {
        whenever(backgroundWorkRunLatenessEventMapper(firstEvent)).thenReturn(firstTracked)
        whenever(backgroundWorkRunLatenessEventMapper(secondEvent)).thenReturn(secondTracked)
        underTest = BackgroundWorkLatenessAnalyticsInitialiser(
            monitorPendingBackgroundWorkLatenessEventsUseCase = monitorPendingBackgroundWorkLatenessEventsUseCase,
            takePendingBackgroundWorkLatenessEventsUseCase = takePendingBackgroundWorkLatenessEventsUseCase,
            backgroundWorkRunLatenessEventMapper = backgroundWorkRunLatenessEventMapper,
        )
    }

    @Test
    fun `test that stored events are tracked on start`() = runTest {
        val stored = listOf(firstEvent, secondEvent)
        whenever(monitorPendingBackgroundWorkLatenessEventsUseCase()).thenReturn(flowOf(stored))
        whenever(takePendingBackgroundWorkLatenessEventsUseCase()).thenReturn(stored)

        underTest()

        assertThat(analyticsRule.events).containsExactly(firstTracked, secondTracked).inOrder()
    }

    @Test
    fun `test that new events are tracked when stored`() = runTest {
        val pending = MutableStateFlow(emptyList<BackgroundWorkLatenessEvent>())
        whenever(monitorPendingBackgroundWorkLatenessEventsUseCase()).thenReturn(pending)
        whenever(takePendingBackgroundWorkLatenessEventsUseCase()).thenReturn(listOf(firstEvent))
        backgroundScope.launch { underTest() }
        runCurrent()
        verify(takePendingBackgroundWorkLatenessEventsUseCase, never()).invoke()

        pending.value = listOf(firstEvent)
        runCurrent()

        assertThat(analyticsRule.events).containsExactly(firstTracked)
    }

    @Test
    fun `test that later events are tracked after taking the events fails`() = runTest {
        val pending = MutableStateFlow(listOf(firstEvent))
        whenever(monitorPendingBackgroundWorkLatenessEventsUseCase()).thenReturn(pending)
        whenever(takePendingBackgroundWorkLatenessEventsUseCase())
            .thenThrow(RuntimeException("Store unavailable"))
            .thenReturn(listOf(firstEvent, secondEvent))
        backgroundScope.launch { underTest() }
        runCurrent()

        pending.value = listOf(firstEvent, secondEvent)
        runCurrent()

        assertThat(analyticsRule.events).containsExactly(firstTracked, secondTracked).inOrder()
    }

    @Test
    fun `test that the other events are tracked when tracking one event fails`() = runTest {
        val stored = listOf(firstEvent, secondEvent)
        whenever(monitorPendingBackgroundWorkLatenessEventsUseCase()).thenReturn(flowOf(stored))
        whenever(takePendingBackgroundWorkLatenessEventsUseCase()).thenReturn(stored)
        whenever(backgroundWorkRunLatenessEventMapper(firstEvent))
            .thenThrow(RuntimeException("Not mapped"))

        underTest()

        assertThat(analyticsRule.events).containsExactly(secondTracked)
    }

    @Test
    fun `test that stored events are tracked after the monitor fails`() = runTest {
        var attempt = 0
        whenever(monitorPendingBackgroundWorkLatenessEventsUseCase()).thenReturn(
            flow {
                if (attempt++ == 0) throw IOException("Store unavailable")
                emit(listOf(firstEvent))
            }
        )
        whenever(takePendingBackgroundWorkLatenessEventsUseCase()).thenReturn(listOf(firstEvent))

        underTest()

        assertThat(analyticsRule.events).containsExactly(firstTracked)
    }
}
