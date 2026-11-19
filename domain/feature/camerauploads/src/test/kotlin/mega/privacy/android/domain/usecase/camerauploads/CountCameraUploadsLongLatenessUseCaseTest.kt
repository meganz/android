package mega.privacy.android.domain.usecase.camerauploads

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLateness
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLatenessSkipReason
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsRecord
import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import mega.privacy.android.domain.repository.EnvironmentRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CountCameraUploadsLongLatenessUseCaseTest {

    private lateinit var underTest: CountCameraUploadsLongLatenessUseCase

    private val backgroundWorkRunTimingRepository = mock<BackgroundWorkRunTimingRepository>()
    private val environmentRepository = mock<EnvironmentRepository>()

    @BeforeAll
    fun setUp() {
        underTest = CountCameraUploadsLongLatenessUseCase(
            backgroundWorkRunTimingRepository = backgroundWorkRunTimingRepository,
            environmentRepository = environmentRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(backgroundWorkRunTimingRepository, environmentRepository)
        whenever(environmentRepository.now).thenReturn(NOW)
    }

    @Test
    fun `test that invoke counts a long-late run that found media waiting longer than the threshold`() =
        runTest {
            val actual = underTest(lateness(), listOf(recordWaiting(9.hours)))

            assertThat(actual).isTrue()
            verify(backgroundWorkRunTimingRepository).incrementLongLateCount(NOW)
        }

    @Test
    fun `test that invoke does not count a run that is exactly at the threshold`() = runTest {
        val actual = underTest(
            lateness(lateness = 8.hours),
            listOf(recordWaiting(9.hours)),
        )

        assertThat(actual).isFalse()
        verify(backgroundWorkRunTimingRepository, never()).incrementLongLateCount(any())
    }

    @Test
    fun `test that invoke does not count a run when no media waited longer than the threshold`() =
        runTest {
            val actual = underTest(
                lateness(),
                listOf(recordWaiting(8.hours), recordWaiting(1.hours)),
            )

            assertThat(actual).isFalse()
            verify(backgroundWorkRunTimingRepository, never()).incrementLongLateCount(any())
        }

    @Test
    fun `test that invoke does not count a run when the media is older than the reference`() =
        runTest {
            val actual = underTest(
                lateness(),
                listOf(record(REFERENCE), record(REFERENCE - 1.hours.inWholeMilliseconds)),
            )

            assertThat(actual).isFalse()
            verify(backgroundWorkRunTimingRepository, never()).incrementLongLateCount(any())
        }

    @Test
    fun `test that invoke does not count a run when no media is pending`() = runTest {
        val actual = underTest(lateness(), emptyList())

        assertThat(actual).isFalse()
        verify(backgroundWorkRunTimingRepository, never()).incrementLongLateCount(any())
    }

    @ParameterizedTest(name = "with {0}")
    @EnumSource(BackgroundWorkLatenessSkipReason::class)
    fun `test that invoke does not count a skipped run`(reason: BackgroundWorkLatenessSkipReason) =
        runTest {
            val actual = underTest(
                lateness(skipReasons = setOf(reason)),
                listOf(recordWaiting(9.hours)),
            )

            assertThat(actual).isFalse()
            verify(backgroundWorkRunTimingRepository, never()).incrementLongLateCount(any())
        }

    @Test
    fun `test that invoke does not count a run without a lateness or a reference`() = runTest {
        val records = listOf(recordWaiting(9.hours))

        assertThat(underTest(lateness(lateness = null), records)).isFalse()
        assertThat(underTest(lateness(reference = null), records)).isFalse()
        verify(backgroundWorkRunTimingRepository, never()).incrementLongLateCount(any())
    }

    @Test
    fun `test that invoke counts a run only once when several media waited`() = runTest {
        val actual = underTest(
            lateness(),
            listOf(recordWaiting(9.hours), recordWaiting(10.hours)),
        )

        assertThat(actual).isTrue()
        verify(backgroundWorkRunTimingRepository).incrementLongLateCount(NOW)
    }

    private fun lateness(
        lateness: Duration? = LATENESS,
        reference: Long? = REFERENCE,
        skipReasons: Set<BackgroundWorkLatenessSkipReason> = emptySet(),
    ) = BackgroundWorkLateness(
        dueAt = RUN_START - LATENESS.inWholeMilliseconds,
        lateness = lateness,
        reference = reference,
        isPreviousRunUnfinished = false,
        skipReasons = skipReasons,
    )

    private fun record(timestamp: Long) = mock<CameraUploadsRecord> {
        on { this.timestamp }.thenReturn(timestamp)
    }

    private fun recordWaiting(waited: Duration) = record(RUN_START - waited.inWholeMilliseconds)

    private companion object {
        val LATENESS = 8.hours + 1.minutes
        const val NOW = 1_800_000_000_000L
        const val RUN_START = NOW - 1_000L
        val REFERENCE = RUN_START - 20.hours.inWholeMilliseconds
    }
}
