package mega.privacy.android.data.repository.backgroundwork

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.DeviceGateway
import mega.privacy.android.data.preferences.BackgroundWorkRunTimingPreferenceDataStore
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLatenessEvent
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkNetworkConstraint
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunConditions
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunStart
import mega.privacy.android.domain.entity.environment.AppStandbyBucket
import mega.privacy.android.domain.entity.environment.BackgroundExecutionState
import mega.privacy.android.domain.entity.environment.ProcessExitReason
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class DefaultBackgroundWorkRunTimingRepositoryTest {

    @TempDir
    lateinit var tempDir: File

    private val deviceGateway = mock<DeviceGateway>()

    private fun TestScope.createUnderTest() = DefaultBackgroundWorkRunTimingRepository(
        backgroundWorkRunTimingPreferenceGateway = BackgroundWorkRunTimingPreferenceDataStore(
            dataStore = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { File(tempDir, "run_timing.preferences_pb") },
            ),
            deviceGateway = deviceGateway,
        ),
        ioDispatcher = UnconfinedTestDispatcher(testScheduler),
    )

    @Test
    fun `test that recordRunStart returns the previous record`() = runTest {
        val underTest = createUnderTest()
        whenever(deviceGateway.now).thenReturn(1_000L)
        underTest.recordScheduled(
            BackgroundWorkKind.CameraUploads,
            firstRunDelay = 115.minutes,
            interval = 60.minutes,
        )
        val firstStart = runStart(startedAt = 2_000L)
        val secondStart = runStart(startedAt = 3_000L)

        val beforeFirst = underTest.recordRunStart(BackgroundWorkKind.CameraUploads, firstStart)
        val beforeSecond = underTest.recordRunStart(BackgroundWorkKind.CameraUploads, secondStart)

        assertThat(beforeFirst?.lastScheduledAt).isEqualTo(1_000L)
        assertThat(beforeFirst?.lastStartedAt).isNull()
        assertThat(beforeSecond?.lastStartedAt).isEqualTo(2_000L)
    }

    @Test
    fun `test that recordRunStart marks the work as scheduled`() = runTest {
        val underTest = createUnderTest()
        whenever(deviceGateway.now).thenReturn(1_000L)
        underTest.recordScheduled(BackgroundWorkKind.Sync, firstRunDelay = 0.minutes, interval = 15.minutes)
        underTest.recordCancelled(BackgroundWorkKind.Sync)

        underTest.recordRunStart(BackgroundWorkKind.Sync, runStart(startedAt = 2_000L))

        assertThat(
            underTest.recordRunStart(BackgroundWorkKind.Sync, runStart(startedAt = 3_000L))
                ?.isScheduled
        ).isTrue()
    }

    @Test
    fun `test that recordCancelled clears isScheduled`() = runTest {
        val underTest = createUnderTest()
        whenever(deviceGateway.now).thenReturn(1_000L)
        underTest.recordScheduled(BackgroundWorkKind.Sync, firstRunDelay = 0.minutes, interval = 15.minutes)

        underTest.recordCancelled(BackgroundWorkKind.Sync)

        val previous = underTest.recordRunStart(BackgroundWorkKind.Sync, runStart(2_000L))
        assertThat(previous?.isScheduled).isFalse()
        assertThat(previous?.lastScheduledAt).isEqualTo(1_000L)
    }

    @Test
    fun `test that incrementLongLateCount counts within 7 days`() = runTest {
        val underTest = createUnderTest()
        val start = 10.days.inWholeMilliseconds

        underTest.incrementLongLateCount(now = start)
        underTest.incrementLongLateCount(now = start + 3.days.inWholeMilliseconds)
        val count = underTest.incrementLongLateCount(
            now = start + 7.days.inWholeMilliseconds - 1
        )

        assertThat(count).isEqualTo(3)
        assertThat(underTest.getLongLateCount(now = start + 7.days.inWholeMilliseconds - 1))
            .isEqualTo(3)
    }

    @Test
    fun `test that incrementLongLateCount resets after 7 days`() = runTest {
        val underTest = createUnderTest()
        val start = 10.days.inWholeMilliseconds
        underTest.incrementLongLateCount(now = start)
        underTest.incrementLongLateCount(now = start + 1.hours.inWholeMilliseconds)

        val count = underTest.incrementLongLateCount(now = start + 7.days.inWholeMilliseconds)

        assertThat(count).isEqualTo(1)
    }

    @Test
    fun `test that getLongLateCount returns 0 after 7 days`() = runTest {
        val underTest = createUnderTest()
        val start = 10.days.inWholeMilliseconds
        underTest.incrementLongLateCount(now = start)

        assertThat(underTest.getLongLateCount(now = start + 7.days.inWholeMilliseconds))
            .isEqualTo(0)
    }

    @Test
    fun `test that a clock set backwards does not freeze the window`() = runTest {
        val underTest = createUnderTest()
        val future = 400.days.inWholeMilliseconds
        val now = 10.days.inWholeMilliseconds
        underTest.incrementLongLateCount(now = future)

        val countAfterClockChange = underTest.incrementLongLateCount(now = now)
        val countAfterWindow = underTest.incrementLongLateCount(
            now = now + 7.days.inWholeMilliseconds
        )

        assertThat(countAfterClockChange).isEqualTo(2)
        assertThat(countAfterWindow).isEqualTo(1)
    }

    @Test
    fun `test that getLongLateCount ends the window 7 days after a clock set backwards`() =
        runTest {
            val underTest = createUnderTest()
            val future = 400.days.inWholeMilliseconds
            val now = 10.days.inWholeMilliseconds
            repeat(3) { underTest.incrementLongLateCount(now = future) }

            val countAfterClockChange = underTest.getLongLateCount(now = now)
            val countAfterWindow = underTest.getLongLateCount(now = now + 7.days.inWholeMilliseconds)

            assertThat(countAfterClockChange).isEqualTo(3)
            assertThat(countAfterWindow).isEqualTo(0)
        }

    @Test
    fun `test that pending events are capped at 50`() = runTest {
        val underTest = createUnderTest()
        val events = (1..55).map { latenessEvent(longLateCount = it) }

        events.forEach { underTest.addPendingLatenessEvent(it) }

        assertThat(underTest.takePendingLatenessEvents()).isEqualTo(events.takeLast(50))
    }

    @Test
    fun `test that takePendingLatenessEvents returns and removes the events`() = runTest {
        val underTest = createUnderTest()
        val first = latenessEvent(longLateCount = 1)
        val second = latenessEvent(longLateCount = 2, lateness = null)
        underTest.addPendingLatenessEvent(first)
        underTest.addPendingLatenessEvent(second)

        val taken = underTest.takePendingLatenessEvents()
        val takenAgain = underTest.takePendingLatenessEvents()

        assertThat(taken).containsExactly(first, second).inOrder()
        assertThat(takenAgain).isEmpty()
    }

    @Test
    fun `test that monitorPendingLatenessEvents emits the stored events`() = runTest {
        val underTest = createUnderTest()
        val event = latenessEvent(longLateCount = 1)

        underTest.monitorPendingLatenessEvents().test {
            assertThat(awaitItem()).isEmpty()
            underTest.addPendingLatenessEvent(event)
            assertThat(awaitItem()).containsExactly(event)
            underTest.takePendingLatenessEvents()
            assertThat(awaitItem()).isEmpty()
        }
    }

    @Test
    fun `test that clearAll removes the pending events`() = runTest {
        val underTest = createUnderTest()
        underTest.addPendingLatenessEvent(latenessEvent(longLateCount = 1))

        underTest.clearAll()

        assertThat(underTest.takePendingLatenessEvents()).isEmpty()
    }

    private fun latenessEvent(
        longLateCount: Int,
        lateness: Duration? = 5.hours,
    ) = BackgroundWorkLatenessEvent(
        kind = BackgroundWorkKind.Sync,
        lateness = lateness,
        isCounted = false,
        longLateCount = longLateCount,
        conditions = BackgroundWorkRunConditions(
            executionState = BackgroundExecutionState(
                isIgnoringBatteryOptimizations = true,
                isBackgroundRestricted = false,
                standbyBucket = AppStandbyBucket.Frequent,
                isPowerSaveMode = false,
                isDeviceIdleMode = true,
            ),
            isCharging = true,
            lastExit = ProcessExitReason.UserForceStop,
            isColdStart = false,
            sdk = 34,
            networkConstraint = BackgroundWorkNetworkConstraint.Unmetered,
        ),
        isReboot = false,
        isAppUpdate = true,
        isRetry = false,
        isPreviousRunUnfinished = true,
    )

    private fun runStart(startedAt: Long) = BackgroundWorkRunStart(
        startedAt = startedAt,
        startedElapsedRealtime = startedAt / 10,
        bootCount = 7,
        appVersionCode = 1234L,
    )
}
