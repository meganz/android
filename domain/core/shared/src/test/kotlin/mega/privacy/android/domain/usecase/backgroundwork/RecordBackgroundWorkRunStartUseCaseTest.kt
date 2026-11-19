package mega.privacy.android.domain.usecase.backgroundwork

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLateness
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLatenessSkipReason
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunStart
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunTiming
import mega.privacy.android.domain.entity.environment.ProcessExitReason
import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import mega.privacy.android.domain.repository.EnvironmentRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.stream.Stream
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RecordBackgroundWorkRunStartUseCaseTest {

    private lateinit var underTest: RecordBackgroundWorkRunStartUseCase

    private val backgroundWorkRunTimingRepository = mock<BackgroundWorkRunTimingRepository>()
    private val environmentRepository = mock<EnvironmentRepository>()

    @BeforeAll
    fun setUp() {
        underTest = RecordBackgroundWorkRunStartUseCase(
            backgroundWorkRunTimingRepository = backgroundWorkRunTimingRepository,
            environmentRepository = environmentRepository,
        )
    }

    @BeforeEach
    fun resetMocks() = runTest {
        reset(backgroundWorkRunTimingRepository, environmentRepository)
        stubEnvironment()
    }

    @ParameterizedTest(name = "with {0}")
    @EnumSource(BackgroundWorkKind::class)
    fun `test that invoke records the start values of the run`(kind: BackgroundWorkKind) =
        runTest {
            stubPrevious(timing(), kind)

            underTest(kind = kind, isPeriodic = true, runAttemptCount = 0)

            verify(backgroundWorkRunTimingRepository).recordRunStart(
                kind,
                BackgroundWorkRunStart(
                    startedAt = NOW,
                    startedElapsedRealtime = ELAPSED,
                    bootCount = BOOT_COUNT,
                    appVersionCode = VERSION_CODE,
                ),
            )
        }

    @Test
    fun `test that invoke returns no record when nothing was recorded before`() = runTest {
        stubPrevious(null)

        val actual = underTest(kind = KIND, isPeriodic = true, runAttemptCount = 0)

        assertThat(actual).isEqualTo(
            BackgroundWorkLateness(
                dueAt = null,
                lateness = null,
                reference = null,
                isPreviousRunUnfinished = false,
                skipReasons = setOf(BackgroundWorkLatenessSkipReason.NoRecord),
            )
        )
    }

    @Test
    fun `test that invoke measures a periodic run from the end of the previous run`() = runTest {
        stubPrevious(timing())

        val actual = underTest(kind = KIND, isPeriodic = true, runAttemptCount = 0)

        assertThat(actual).isEqualTo(
            BackgroundWorkLateness(
                dueAt = NOW - 1.hours.inWholeMilliseconds,
                lateness = 1.hours,
                reference = NOW - 2.hours.inWholeMilliseconds,
                isPreviousRunUnfinished = false,
                skipReasons = emptySet(),
            )
        )
    }

    @Test
    fun `test that invoke measures a one-time run from the time it was scheduled`() = runTest {
        stubPrevious(
            timing(
                lastScheduledAt = NOW - 30.minutes.inWholeMilliseconds,
                firstRunDelay = Duration.ZERO,
            )
        )

        val actual = underTest(kind = KIND, isPeriodic = false, runAttemptCount = 0)

        assertThat(actual.dueAt).isEqualTo(NOW - 30.minutes.inWholeMilliseconds)
        assertThat(actual.lateness).isEqualTo(30.minutes)
        assertThat(actual.reference).isEqualTo(NOW - 2.hours.inWholeMilliseconds)
        assertThat(actual.skipReasons).isEmpty()
    }

    @Test
    fun `test that invoke measures the first run of a new request from the time it was scheduled`() =
        runTest {
            // The previous run scheduled the new request before its end was written.
            stubPrevious(
                timing(
                    lastScheduledAt = NOW - (4.hours + 1.minutes).inWholeMilliseconds,
                    firstRunDelay = 115.minutes,
                    lastStartedAt = NOW - 5.hours.inWholeMilliseconds,
                    lastStartedElapsedRealtime = ELAPSED - 5.hours.inWholeMilliseconds,
                    lastFinishedAt = NOW - 4.hours.inWholeMilliseconds,
                    lastFinishedElapsedRealtime = ELAPSED - 4.hours.inWholeMilliseconds,
                )
            )

            val actual = underTest(kind = KIND, isPeriodic = true, runAttemptCount = 0)

            assertThat(actual.dueAt)
                .isEqualTo(NOW - (2.hours + 6.minutes).inWholeMilliseconds)
            assertThat(actual.lateness).isEqualTo(2.hours + 6.minutes)
            assertThat(actual.skipReasons).isEmpty()
        }

    @Test
    fun `test that invoke skips a one-time run when its schedule was not recorded yet`() =
        runTest {
            stubPrevious(timing(lastScheduledAt = NOW - 10.hours.inWholeMilliseconds))

            val actual = underTest(kind = KIND, isPeriodic = false, runAttemptCount = 0)

            assertThat(actual.dueAt).isNull()
            assertThat(actual.lateness).isNull()
            assertThat(actual.skipReasons)
                .containsExactly(BackgroundWorkLatenessSkipReason.NotScheduled)
        }

    @Test
    fun `test that invoke measures the first run of a new request with elapsed time when the clock was set forward`() =
        runTest {
            whenever(environmentRepository.now).thenReturn(NOW + 10.hours.inWholeMilliseconds)
            stubPrevious(
                timing(
                    lastScheduledAt = NOW - (4.hours + 1.minutes).inWholeMilliseconds,
                    firstRunDelay = 115.minutes,
                    lastStartedAt = NOW - 5.hours.inWholeMilliseconds,
                    lastStartedElapsedRealtime = ELAPSED - 5.hours.inWholeMilliseconds,
                    lastFinishedAt = NOW - 4.hours.inWholeMilliseconds,
                    lastFinishedElapsedRealtime = ELAPSED - 4.hours.inWholeMilliseconds,
                )
            )

            val actual = underTest(kind = KIND, isPeriodic = true, runAttemptCount = 0)

            assertThat(actual.lateness).isEqualTo(2.hours + 6.minutes)
            assertThat(actual.skipReasons).isEmpty()
        }

    @Test
    fun `test that invoke measures from the time it was scheduled when no run started yet`() =
        runTest {
            stubPrevious(
                timing(
                    lastScheduledAt = NOW - 3.hours.inWholeMilliseconds,
                    firstRunDelay = 115.minutes,
                    lastStartedAt = null,
                    lastStartedElapsedRealtime = null,
                    bootCount = null,
                    appVersionCode = null,
                    lastFinishedAt = null,
                    lastFinishedElapsedRealtime = null,
                )
            )

            val actual = underTest(kind = KIND, isPeriodic = true, runAttemptCount = 0)

            assertThat(actual.lateness).isEqualTo(65.minutes)
            assertThat(actual.reference).isNull()
            assertThat(actual.isPreviousRunUnfinished).isFalse()
            assertThat(actual.skipReasons).isEmpty()
        }

    @Test
    fun `test that invoke skips the run when the work was not scheduled`() = runTest {
        stubPrevious(timing(isScheduled = false))

        val actual = underTest(kind = KIND, isPeriodic = true, runAttemptCount = 0)

        assertThat(actual.skipReasons)
            .containsExactly(BackgroundWorkLatenessSkipReason.NotScheduled)
    }

    @Test
    fun `test that invoke skips the run without lateness when the boot count changed`() =
        runTest {
            stubPrevious(timing(bootCount = BOOT_COUNT - 1))

            val actual = underTest(kind = KIND, isPeriodic = true, runAttemptCount = 0)

            assertThat(actual.lateness).isNull()
            assertThat(actual.skipReasons).containsExactly(BackgroundWorkLatenessSkipReason.Reboot)
        }

    @ParameterizedTest(name = "elapsed {0} ms and wall clock {1} ms after the previous run end")
    @MethodSource("unknownBootCountProvider")
    fun `test that invoke detects a reboot from the clocks when the boot count is unknown`(
        elapsedSincePreviousEnd: Long,
        wallSincePreviousEnd: Long,
        isReboot: Boolean,
    ) = runTest {
        whenever(environmentRepository.getBootCount()).thenReturn(null)
        whenever(environmentRepository.now).thenReturn(PREVIOUS_END + wallSincePreviousEnd)
        whenever(environmentRepository.getElapsedRealtime())
            .thenReturn(PREVIOUS_END_ELAPSED + elapsedSincePreviousEnd)
        stubPrevious(
            timing(
                lastStartedAt = PREVIOUS_END - 1.minutes.inWholeMilliseconds,
                lastStartedElapsedRealtime = PREVIOUS_END_ELAPSED - 1.minutes.inWholeMilliseconds,
                bootCount = null,
                lastFinishedAt = PREVIOUS_END,
                lastFinishedElapsedRealtime = PREVIOUS_END_ELAPSED,
            )
        )

        val actual = underTest(kind = KIND, isPeriodic = true, runAttemptCount = 0)

        assertThat(BackgroundWorkLatenessSkipReason.Reboot in actual.skipReasons)
            .isEqualTo(isReboot)
    }

    private fun unknownBootCountProvider() = Stream.of(
        Arguments.of(-1.minutes.inWholeMilliseconds, 2.hours.inWholeMilliseconds, true),
        Arguments.of(2.hours.inWholeMilliseconds, 3.hours.inWholeMilliseconds, true),
        Arguments.of(2.hours.inWholeMilliseconds, (2.hours + 4.minutes).inWholeMilliseconds, false),
    )

    @Test
    fun `test that invoke skips the run when the app was updated`() = runTest {
        stubPrevious(timing(appVersionCode = VERSION_CODE - 1))

        val actual = underTest(kind = KIND, isPeriodic = true, runAttemptCount = 0)

        assertThat(actual.lateness).isEqualTo(1.hours)
        assertThat(actual.skipReasons).containsExactly(BackgroundWorkLatenessSkipReason.AppUpdate)
    }

    @Test
    fun `test that invoke skips the first run of a process that follows a force stop`() =
        runTest {
            whenever(environmentRepository.getProcessStartElapsedRealtime())
                .thenReturn(ELAPSED - 1.minutes.inWholeMilliseconds)
            whenever(environmentRepository.getLastProcessExitReason())
                .thenReturn(ProcessExitReason.UserForceStop)
            stubPrevious(timing())

            val actual = underTest(kind = KIND, isPeriodic = true, runAttemptCount = 0)

            assertThat(actual.skipReasons)
                .containsExactly(BackgroundWorkLatenessSkipReason.ForceStop)
        }

    @Test
    fun `test that invoke does not skip a later run of a process that follows a force stop`() =
        runTest {
            whenever(environmentRepository.getProcessStartElapsedRealtime())
                .thenReturn(ELAPSED - 5.hours.inWholeMilliseconds)
            whenever(environmentRepository.getLastProcessExitReason())
                .thenReturn(ProcessExitReason.UserForceStop)
            stubPrevious(timing())

            val actual = underTest(kind = KIND, isPeriodic = true, runAttemptCount = 0)

            assertThat(actual.skipReasons).isEmpty()
            verify(environmentRepository, never()).getLastProcessExitReason()
        }

    @Test
    fun `test that invoke skips a run after a force stop when the device restarted`() =
        runTest {
            whenever(environmentRepository.getProcessStartElapsedRealtime())
                .thenReturn(1.minutes.inWholeMilliseconds)
            whenever(environmentRepository.getElapsedRealtime())
                .thenReturn(2.minutes.inWholeMilliseconds)
            whenever(environmentRepository.getLastProcessExitReason())
                .thenReturn(ProcessExitReason.UserForceStop)
            stubPrevious(timing(bootCount = BOOT_COUNT - 1))

            val actual = underTest(kind = KIND, isPeriodic = true, runAttemptCount = 0)

            assertThat(actual.skipReasons).containsExactly(
                BackgroundWorkLatenessSkipReason.Reboot,
                BackgroundWorkLatenessSkipReason.ForceStop,
            )
        }

    @Test
    fun `test that invoke skips the first run after a force stop when no run started before`() =
        runTest {
            whenever(environmentRepository.getLastProcessExitReason())
                .thenReturn(ProcessExitReason.UserForceStop)
            stubPrevious(
                timing(
                    lastScheduledAt = NOW - 10.minutes.inWholeMilliseconds,
                    firstRunDelay = Duration.ZERO,
                    lastStartedAt = null,
                    lastStartedElapsedRealtime = null,
                    lastFinishedAt = null,
                    lastFinishedElapsedRealtime = null,
                )
            )

            val actual = underTest(kind = KIND, isPeriodic = false, runAttemptCount = 0)

            assertThat(actual.skipReasons)
                .containsExactly(BackgroundWorkLatenessSkipReason.ForceStop)
        }

    @Test
    fun `test that invoke skips a retry attempt`() = runTest {
        stubPrevious(timing())

        val actual = underTest(kind = KIND, isPeriodic = true, runAttemptCount = 1)

        assertThat(actual.skipReasons).containsExactly(BackgroundWorkLatenessSkipReason.Retry)
    }

    @Test
    fun `test that invoke measures a periodic run with elapsed time when the clock was set backwards`() =
        runTest {
            whenever(environmentRepository.now).thenReturn(NOW - 3.hours.inWholeMilliseconds)
            stubPrevious(timing())

            val actual = underTest(kind = KIND, isPeriodic = true, runAttemptCount = 0)

            assertThat(actual.lateness).isEqualTo(1.hours)
            assertThat(actual.skipReasons).isEmpty()
        }

    @Test
    fun `test that invoke marks a run that started before its due time as early`() = runTest {
        stubPrevious(
            timing(
                lastFinishedAt = NOW - 30.minutes.inWholeMilliseconds,
                lastFinishedElapsedRealtime = ELAPSED - 30.minutes.inWholeMilliseconds,
            )
        )

        val actual = underTest(kind = KIND, isPeriodic = true, runAttemptCount = 0)

        assertThat(actual.lateness).isEqualTo((-30).minutes)
        assertThat(actual.skipReasons).containsExactly(BackgroundWorkLatenessSkipReason.Early)
    }

    @Test
    fun `test that invoke measures from the start of the previous run when it did not finish`() =
        runTest {
            stubPrevious(
                timing(
                    lastStartedAt = NOW - 3.hours.inWholeMilliseconds,
                    lastStartedElapsedRealtime = ELAPSED - 3.hours.inWholeMilliseconds,
                    lastFinishedAt = NOW - 5.hours.inWholeMilliseconds,
                    lastFinishedElapsedRealtime = ELAPSED - 5.hours.inWholeMilliseconds,
                )
            )

            val actual = underTest(kind = KIND, isPeriodic = true, runAttemptCount = 0)

            assertThat(actual.isPreviousRunUnfinished).isTrue()
            assertThat(actual.reference).isEqualTo(NOW - 3.hours.inWholeMilliseconds)
            assertThat(actual.lateness).isEqualTo(2.hours)
            assertThat(actual.skipReasons).isEmpty()
        }

    private suspend fun stubEnvironment() {
        whenever(environmentRepository.now).thenReturn(NOW)
        whenever(environmentRepository.getElapsedRealtime()).thenReturn(ELAPSED)
        whenever(environmentRepository.getBootCount()).thenReturn(BOOT_COUNT)
        whenever(environmentRepository.getAppVersionCode()).thenReturn(VERSION_CODE)
        whenever(environmentRepository.getProcessStartElapsedRealtime())
            .thenReturn(ELAPSED - 10.hours.inWholeMilliseconds)
        whenever(environmentRepository.getLastProcessExitReason())
            .thenReturn(ProcessExitReason.Other)
    }

    private suspend fun stubPrevious(
        previous: BackgroundWorkRunTiming?,
        kind: BackgroundWorkKind = KIND,
    ) {
        whenever(backgroundWorkRunTimingRepository.recordRunStart(eq(kind), any()))
            .thenReturn(previous)
    }

    private fun timing(
        isScheduled: Boolean = true,
        lastScheduledAt: Long? = NOW - 10.hours.inWholeMilliseconds,
        firstRunDelay: Duration = 115.minutes,
        interval: Duration = 60.minutes,
        lastStartedAt: Long? = NOW - 3.hours.inWholeMilliseconds,
        lastStartedElapsedRealtime: Long? = ELAPSED - 3.hours.inWholeMilliseconds,
        bootCount: Int? = BOOT_COUNT,
        appVersionCode: Long? = VERSION_CODE,
        lastFinishedAt: Long? = NOW - 2.hours.inWholeMilliseconds,
        lastFinishedElapsedRealtime: Long? = ELAPSED - 2.hours.inWholeMilliseconds,
    ) = BackgroundWorkRunTiming(
        isScheduled = isScheduled,
        lastScheduledAt = lastScheduledAt,
        firstRunDelay = firstRunDelay,
        interval = interval,
        lastStartedAt = lastStartedAt,
        lastStartedElapsedRealtime = lastStartedElapsedRealtime,
        bootCount = bootCount,
        appVersionCode = appVersionCode,
        lastFinishedAt = lastFinishedAt,
        lastFinishedElapsedRealtime = lastFinishedElapsedRealtime,
    )

    private companion object {
        val KIND = BackgroundWorkKind.CameraUploads
        const val NOW = 1_800_000_000_000L
        const val ELAPSED = 500_000_000L
        const val PREVIOUS_END = NOW - 7_200_000L
        const val PREVIOUS_END_ELAPSED = ELAPSED - 7_200_000L
        const val BOOT_COUNT = 42
        const val VERSION_CODE = 260_123L
    }
}
