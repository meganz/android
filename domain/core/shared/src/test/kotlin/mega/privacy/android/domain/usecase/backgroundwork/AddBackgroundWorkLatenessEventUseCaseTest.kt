package mega.privacy.android.domain.usecase.backgroundwork

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLateness
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLatenessEvent
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLatenessSkipReason
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkNetworkConstraint
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunConditions
import mega.privacy.android.domain.entity.environment.AppStandbyBucket
import mega.privacy.android.domain.entity.environment.BackgroundExecutionState
import mega.privacy.android.domain.entity.environment.ProcessExitReason
import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import mega.privacy.android.domain.repository.EnvironmentRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AddBackgroundWorkLatenessEventUseCaseTest {

    private lateinit var underTest: AddBackgroundWorkLatenessEventUseCase

    private val backgroundWorkRunTimingRepository = mock<BackgroundWorkRunTimingRepository>()
    private val environmentRepository = mock<EnvironmentRepository>()
    private val random = mock<Random>()

    private val conditions = BackgroundWorkRunConditions(
        executionState = BackgroundExecutionState(
            isIgnoringBatteryOptimizations = false,
            isBackgroundRestricted = false,
            standbyBucket = AppStandbyBucket.Rare,
            isPowerSaveMode = true,
            isDeviceIdleMode = false,
        ),
        isCharging = false,
        lastExit = ProcessExitReason.Other,
        isColdStart = true,
        sdk = 35,
        networkConstraint = BackgroundWorkNetworkConstraint.None,
    )

    @BeforeAll
    fun setUp() {
        underTest = AddBackgroundWorkLatenessEventUseCase(
            backgroundWorkRunTimingRepository = backgroundWorkRunTimingRepository,
            environmentRepository = environmentRepository,
            random = random,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(backgroundWorkRunTimingRepository, environmentRepository, random)
        whenever(environmentRepository.now).thenReturn(NOW)
        backgroundWorkRunTimingRepository.stub {
            onBlocking { getLongLateCount(any()) }.thenReturn(0)
        }
    }

    @ParameterizedTest(name = "lateness {0} minutes")
    @ValueSource(longs = [180, 181, 600, 3000])
    fun `test that a run at or above 3 hours always stores an event`(minutes: Long) = runTest {
        whenever(random.nextDouble()).thenReturn(0.99)

        underTest(
            kind = BackgroundWorkKind.CameraUploads,
            lateness = lateness(minutes.minutes),
            conditions = conditions,
            isCounted = false,
        )

        verify(backgroundWorkRunTimingRepository).addPendingLatenessEvent(any())
    }

    @Test
    fun `test that a run below 3 hours stores an event when sampled`() = runTest {
        whenever(random.nextDouble()).thenReturn(0.09)

        underTest(
            kind = BackgroundWorkKind.Sync,
            lateness = lateness(179.minutes),
            conditions = conditions,
            isCounted = false,
        )

        verify(backgroundWorkRunTimingRepository).addPendingLatenessEvent(any())
    }

    @ParameterizedTest(name = "random {0}")
    @ValueSource(doubles = [0.1, 0.5, 0.99])
    fun `test that a run below 3 hours stores no event when not sampled`(value: Double) = runTest {
        whenever(random.nextDouble()).thenReturn(value)

        underTest(
            kind = BackgroundWorkKind.Sync,
            lateness = lateness(2.hours),
            conditions = conditions,
            isCounted = false,
        )

        verify(backgroundWorkRunTimingRepository, never()).addPendingLatenessEvent(any())
    }

    @Test
    fun `test that a run without lateness is sampled like a run below 3 hours`() = runTest {
        whenever(random.nextDouble()).thenReturn(0.5)

        underTest(
            kind = BackgroundWorkKind.CameraUploads,
            lateness = lateness(null, BackgroundWorkLatenessSkipReason.Reboot),
            conditions = conditions,
            isCounted = false,
        )

        verify(backgroundWorkRunTimingRepository, never()).addPendingLatenessEvent(any())
    }

    @Test
    fun `test that a negative lateness is sampled like a run below 3 hours`() = runTest {
        whenever(random.nextDouble()).thenReturn(0.5)

        underTest(
            kind = BackgroundWorkKind.CameraUploads,
            lateness = lateness((-5).minutes, BackgroundWorkLatenessSkipReason.Early),
            conditions = conditions,
            isCounted = false,
        )

        verify(backgroundWorkRunTimingRepository, never()).addPendingLatenessEvent(any())
    }

    @Test
    fun `test that the stored event carries the run values and the long-late count`() = runTest {
        whenever(backgroundWorkRunTimingRepository.getLongLateCount(NOW)).thenReturn(3)
        val runLateness = BackgroundWorkLateness(
            dueAt = 1L,
            lateness = 9.hours,
            reference = 1L,
            isPreviousRunUnfinished = true,
            skipReasons = setOf(
                BackgroundWorkLatenessSkipReason.AppUpdate,
                BackgroundWorkLatenessSkipReason.Retry,
            ),
        )

        underTest(
            kind = BackgroundWorkKind.CameraUploads,
            lateness = runLateness,
            conditions = conditions,
            isCounted = true,
        )

        val captor = argumentCaptor<BackgroundWorkLatenessEvent>()
        verify(backgroundWorkRunTimingRepository).addPendingLatenessEvent(captor.capture())
        assertThat(captor.firstValue).isEqualTo(
            BackgroundWorkLatenessEvent(
                kind = BackgroundWorkKind.CameraUploads,
                lateness = 9.hours,
                isCounted = true,
                longLateCount = 3,
                conditions = conditions,
                isReboot = false,
                isAppUpdate = true,
                isRetry = true,
                isPreviousRunUnfinished = true,
            )
        )
    }

    @Test
    fun `test that the stored event reports a reboot`() = runTest {
        whenever(random.nextDouble()).thenReturn(0.0)

        underTest(
            kind = BackgroundWorkKind.Sync,
            lateness = lateness(null, BackgroundWorkLatenessSkipReason.Reboot),
            conditions = conditions,
            isCounted = false,
        )

        val captor = argumentCaptor<BackgroundWorkLatenessEvent>()
        verify(backgroundWorkRunTimingRepository).addPendingLatenessEvent(captor.capture())
        assertThat(captor.firstValue.isReboot).isTrue()
        assertThat(captor.firstValue.lateness).isNull()
    }

    private fun lateness(
        value: Duration?,
        vararg skipReasons: BackgroundWorkLatenessSkipReason,
    ) = BackgroundWorkLateness(
        dueAt = null,
        lateness = value,
        reference = null,
        isPreviousRunUnfinished = false,
        skipReasons = skipReasons.toSet(),
    )

    private companion object {
        const val NOW = 1_000_000L
    }
}
