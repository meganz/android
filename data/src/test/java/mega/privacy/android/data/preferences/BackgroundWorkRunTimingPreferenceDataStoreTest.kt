package mega.privacy.android.data.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.DeviceGateway
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunStart
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunTiming
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

class BackgroundWorkRunTimingPreferenceDataStoreTest {

    @TempDir
    lateinit var tempDir: File

    private val deviceGateway = mock<DeviceGateway>()

    private fun TestScope.createUnderTest() = BackgroundWorkRunTimingPreferenceDataStore(
        dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempDir, "run_timing.preferences_pb") },
        ),
        deviceGateway = deviceGateway,
    )

    @ParameterizedTest(name = "with {0}")
    @EnumSource(BackgroundWorkKind::class)
    fun `test that a record survives a round trip`(kind: BackgroundWorkKind) = runTest {
        val underTest = createUnderTest()
        whenever(deviceGateway.now).thenReturn(1_000L)

        underTest.recordScheduled(kind, firstRunDelay = 115.minutes, interval = 60.minutes)
        underTest.recordRunStart(kind, runStart)
        underTest.recordRunEnd(kind, finishedAt = 9_000L, finishedElapsedRealtime = 800L)

        assertThat(underTest.recordRunStart(kind, runStart)).isEqualTo(
            BackgroundWorkRunTiming(
                isScheduled = true,
                lastScheduledAt = 1_000L,
                firstRunDelay = 115.minutes,
                interval = 60.minutes,
                lastStartedAt = runStart.startedAt,
                lastStartedElapsedRealtime = runStart.startedElapsedRealtime,
                bootCount = runStart.bootCount,
                appVersionCode = runStart.appVersionCode,
                lastFinishedAt = 9_000L,
                lastFinishedElapsedRealtime = 800L,
            )
        )
    }

    @Test
    fun `test that the kinds are isolated`() = runTest {
        val underTest = createUnderTest()
        whenever(deviceGateway.now).thenReturn(1_000L)

        underTest.recordScheduled(
            BackgroundWorkKind.CameraUploads,
            firstRunDelay = 115.minutes,
            interval = 60.minutes,
        )
        underTest.clearRunTiming(BackgroundWorkKind.Sync)

        assertThat(underTest.recordRunStart(BackgroundWorkKind.Sync, runStart)).isNull()
        assertThat(underTest.recordRunStart(BackgroundWorkKind.CameraUploads, runStart))
            .isNotNull()
    }

    @Test
    fun `test that clearRunTiming removes the record`() = runTest {
        val underTest = createUnderTest()
        whenever(deviceGateway.now).thenReturn(1_000L)
        underTest.recordScheduled(
            BackgroundWorkKind.CameraUploads,
            firstRunDelay = 0.minutes,
            interval = 60.minutes,
        )

        underTest.clearRunTiming(BackgroundWorkKind.CameraUploads)

        assertThat(underTest.recordRunStart(BackgroundWorkKind.CameraUploads, runStart)).isNull()
    }

    @Test
    fun `test that clearAll removes every record, the long-late count and the dismissal time`() =
        runTest {
            val underTest = createUnderTest()
            whenever(deviceGateway.now).thenReturn(1_000L)
            BackgroundWorkKind.entries.forEach {
                underTest.recordScheduled(it, firstRunDelay = 0.minutes, interval = 60.minutes)
            }
            underTest.incrementLongLateCount(now = 1_000L, window = 7.days)
            underTest.setPromptDismissedAt(1_000L)

            underTest.clearAll()

            BackgroundWorkKind.entries.forEach {
                assertThat(underTest.recordRunStart(it, runStart)).isNull()
            }
            assertThat(underTest.getLongLateCount(now = 1_000L, window = 7.days)).isEqualTo(0)
            assertThat(underTest.monitorPromptDismissedAt().first()).isNull()
        }

    @Test
    fun `test that recordCancelled and recordRunEnd do not create a record`() = runTest {
        val underTest = createUnderTest()

        underTest.recordCancelled(BackgroundWorkKind.CameraUploads)
        underTest.recordRunEnd(
            BackgroundWorkKind.CameraUploads,
            finishedAt = 9_000L,
            finishedElapsedRealtime = 800L,
        )

        assertThat(underTest.recordRunStart(BackgroundWorkKind.CameraUploads, runStart)).isNull()
    }

    @Test
    fun `test that recordRunStart does not create a record`() = runTest {
        val underTest = createUnderTest()

        underTest.recordRunStart(BackgroundWorkKind.CameraUploads, runStart)

        assertThat(underTest.recordRunStart(BackgroundWorkKind.CameraUploads, runStart)).isNull()
    }

    @Test
    fun `test that a null boot count is stored as null`() = runTest {
        val underTest = createUnderTest()
        whenever(deviceGateway.now).thenReturn(1_000L)
        underTest.recordScheduled(BackgroundWorkKind.Sync, firstRunDelay = 0.minutes, interval = 15.minutes)

        underTest.recordRunStart(BackgroundWorkKind.Sync, runStart.copy(bootCount = 4))
        underTest.recordRunStart(BackgroundWorkKind.Sync, runStart.copy(bootCount = null))

        assertThat(underTest.recordRunStart(BackgroundWorkKind.Sync, runStart)?.bootCount)
            .isNull()
    }

    @Test
    fun `test that getLongLateCount returns 0 when nothing was counted`() = runTest {
        val underTest = createUnderTest()

        assertThat(underTest.getLongLateCount(now = 1_000L, window = 7.days)).isEqualTo(0)
    }

    @Test
    fun `test that setPromptDismissedAt is emitted by monitorPromptDismissedAt`() = runTest {
        val underTest = createUnderTest()

        underTest.monitorPromptDismissedAt().test {
            assertThat(awaitItem()).isNull()
            underTest.setPromptDismissedAt(5_000L)
            assertThat(awaitItem()).isEqualTo(5_000L)
        }
    }

    @Test
    fun `test that unreadable pending events are dropped`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempDir, "run_timing.preferences_pb") },
        )
        dataStore.edit { it[stringPreferencesKey("PENDING_LATENESS_EVENTS")] = "{not json" }
        val underTest = BackgroundWorkRunTimingPreferenceDataStore(
            dataStore = dataStore,
            deviceGateway = deviceGateway,
        )

        assertThat(underTest.monitorPendingLatenessEvents().first()).isEmpty()
        assertThat(underTest.takePendingLatenessEvents()).isEmpty()
    }

    private val runStart = BackgroundWorkRunStart(
        startedAt = 5_000L,
        startedElapsedRealtime = 300L,
        bootCount = 7,
        appVersionCode = 1234L,
    )
}
