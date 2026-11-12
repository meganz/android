package mega.privacy.android.domain.usecase.mediaplayer.audioplayer

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.continuewhereleftoff.AUDIO_RESUME_FINISHED_THRESHOLD_MS
import mega.privacy.android.domain.entity.continuewhereleftoff.CWLO_MINIMUM_PLAYBACK_THRESHOLD_MS
import mega.privacy.android.domain.entity.continuewhereleftoff.CWLO_NEAR_COMPLETION_THRESHOLD_MS
import mega.privacy.android.domain.entity.mediaplayer.MediaPlaybackInfo
import mega.privacy.android.domain.entity.mediaplayer.MediaType
import mega.privacy.android.domain.repository.MediaPlayerRepository
import mega.privacy.android.domain.usecase.continuewhereleftoff.RemoveRecentlyUsedItemUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.util.concurrent.TimeUnit
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PersistAudioPlaybackInfoUseCaseTest {

    private lateinit var underTest: PersistAudioPlaybackInfoUseCase

    private val mediaPlayerRepository = mock<MediaPlayerRepository>()
    private val removeRecentlyUsedItemUseCase = mock<RemoveRecentlyUsedItemUseCase>()

    private val mediaHandle = 1234567L
    private val totalDuration = TimeUnit.MINUTES.toMillis(20)

    @BeforeAll
    fun setUp() {
        underTest = PersistAudioPlaybackInfoUseCase(
            mediaPlayerRepository = mediaPlayerRepository,
            removeRecentlyUsedItemUseCase = removeRecentlyUsedItemUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(mediaPlayerRepository, removeRecentlyUsedItemUseCase)
    }

    private fun playbackInfo(
        currentPosition: Long,
        totalDuration: Long = this.totalDuration,
        handle: Long = mediaHandle,
    ) = MediaPlaybackInfo(
        mediaHandle = handle,
        totalDuration = totalDuration,
        currentPosition = currentPosition,
        mediaType = MediaType.Audio,
    )

    @ParameterizedTest(name = "stopped at {0} ms of {1} ms: deleted = {2}")
    @MethodSource("retentionBoundaries")
    fun `test that invoke keeps the position only between the start and the near-completion thresholds`(
        currentPosition: Long,
        totalDuration: Long,
        expectDeleted: Boolean,
    ) = runTest {
        val info = playbackInfo(currentPosition = currentPosition, totalDuration = totalDuration)

        underTest(info)

        if (expectDeleted) {
            verify(mediaPlayerRepository).deleteMediaPlaybackInfo(mediaHandle)
            verify(mediaPlayerRepository, never()).updateAndPersistPlaybackInfo(any())
        } else {
            verify(mediaPlayerRepository).updateAndPersistPlaybackInfo(info)
            verify(mediaPlayerRepository, never()).deleteMediaPlaybackInfo(any())
        }
    }

    private fun retentionBoundaries(): Stream<Arguments> = Stream.of(
        Arguments.of(CWLO_MINIMUM_PLAYBACK_THRESHOLD_MS, totalDuration, true),
        Arguments.of(CWLO_MINIMUM_PLAYBACK_THRESHOLD_MS + 1, totalDuration, false),
        Arguments.of(totalDuration - CWLO_NEAR_COMPLETION_THRESHOLD_MS, totalDuration, false),
        Arguments.of(totalDuration - CWLO_NEAR_COMPLETION_THRESHOLD_MS + 1, totalDuration, true),
        // Left inside the silent-resume window: the position stays, so the carousel entry it
        // backs can still resume.
        Arguments.of(totalDuration - AUDIO_RESUME_FINISHED_THRESHOLD_MS, totalDuration, false),
    )

    @ParameterizedTest(name = "stopped at {0} ms of {1} ms: removed from the carousel = {2}")
    @MethodSource("carouselBoundaries")
    fun `test that invoke drops the item from the carousel inside the near-completion threshold`(
        currentPosition: Long,
        totalDuration: Long,
        expectRemoved: Boolean,
    ) = runTest {
        underTest(playbackInfo(currentPosition = currentPosition, totalDuration = totalDuration))

        if (expectRemoved) {
            verify(removeRecentlyUsedItemUseCase)(mediaHandle)
        } else {
            verifyNoInteractions(removeRecentlyUsedItemUseCase)
        }
    }

    private fun carouselBoundaries(): Stream<Arguments> = Stream.of(
        Arguments.of(totalDuration - CWLO_NEAR_COMPLETION_THRESHOLD_MS + 1, totalDuration, true),
        Arguments.of(totalDuration - CWLO_NEAR_COMPLETION_THRESHOLD_MS, totalDuration, false),
        // Literal on purpose, not derived from the threshold.
        Arguments.of(totalDuration - 2_500, totalDuration, false),
        // Inside the silent-resume window but not the near-completion one: the entry stays, and
        // so does the position behind it.
        Arguments.of(totalDuration - AUDIO_RESUME_FINISHED_THRESHOLD_MS, totalDuration, false),
        // Back at the start: the position is dropped, but the entry is not this use case's to
        // remove — the player writes it on leaving.
        Arguments.of(
            TimeUnit.SECONDS.toMillis(10),
            TimeUnit.SECONDS.toMillis(40),
            false,
        ),
    )

    @Test
    fun `test that invoke still drops the item from the carousel when deleting the position fails`() =
        runTest {
            val info = playbackInfo(currentPosition = totalDuration - 1)
            val failure = RuntimeException("delete failed")
            whenever(mediaPlayerRepository.deleteMediaPlaybackInfo(mediaHandle)).thenThrow(failure)

            val thrown = assertThrows<RuntimeException> { underTest(info) }

            verify(removeRecentlyUsedItemUseCase)(mediaHandle)
            assertThat(thrown).isSameInstanceAs(failure)
        }

    @ParameterizedTest(name = "handle {0}, duration {1} ms")
    @MethodSource("unusableSnapshots")
    fun `test that invoke does nothing when the snapshot cannot be evaluated`(
        handle: Long,
        totalDuration: Long,
    ) = runTest {
        underTest(
            playbackInfo(
                currentPosition = TimeUnit.MINUTES.toMillis(10),
                totalDuration = totalDuration,
                handle = handle,
            )
        )

        verifyNoInteractions(mediaPlayerRepository, removeRecentlyUsedItemUseCase)
    }

    private fun unusableSnapshots(): Stream<Arguments> = Stream.of(
        Arguments.of(-1L, totalDuration),
        Arguments.of(mediaHandle, 0L),
    )
}
