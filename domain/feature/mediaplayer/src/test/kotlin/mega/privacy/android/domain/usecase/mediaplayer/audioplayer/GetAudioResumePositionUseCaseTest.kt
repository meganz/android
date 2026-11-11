package mega.privacy.android.domain.usecase.mediaplayer.audioplayer

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.continuewhereleftoff.AUDIO_RESUME_FINISHED_THRESHOLD_MS
import mega.privacy.android.domain.entity.continuewhereleftoff.CWLO_NEAR_COMPLETION_THRESHOLD_MS
import mega.privacy.android.domain.entity.mediaplayer.MediaPlaybackInfo
import mega.privacy.android.domain.entity.mediaplayer.MediaType
import mega.privacy.android.domain.usecase.mediaplayer.GetMediaPlaybackInfoUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import java.util.concurrent.TimeUnit
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetAudioResumePositionUseCaseTest {

    private lateinit var underTest: GetAudioResumePositionUseCase

    private val getMediaPlaybackInfoUseCase = mock<GetMediaPlaybackInfoUseCase>()

    private val handle = 12345L

    @BeforeAll
    fun setUp() {
        underTest = GetAudioResumePositionUseCase(
            getMediaPlaybackInfoUseCase = getMediaPlaybackInfoUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getMediaPlaybackInfoUseCase)
    }

    private fun playbackInfo(
        currentPosition: Long,
        totalDuration: Long,
        mediaType: MediaType = MediaType.Audio,
    ) = MediaPlaybackInfo(
        mediaHandle = handle,
        totalDuration = totalDuration,
        currentPosition = currentPosition,
        mediaType = mediaType,
    )

    private suspend fun stubPlaybackInfo(info: MediaPlaybackInfo?) {
        whenever(getMediaPlaybackInfoUseCase(handle)).thenReturn(info)
    }

    @Test
    fun `test that invoke returns null when there is no saved playback info`() = runTest {
        stubPlaybackInfo(null)

        assertThat(underTest(handle)).isNull()
    }

    @Test
    fun `test that invoke returns null when the saved record is not audio`() = runTest {
        stubPlaybackInfo(
            playbackInfo(
                currentPosition = TimeUnit.MINUTES.toMillis(15),
                totalDuration = TimeUnit.MINUTES.toMillis(20),
                mediaType = MediaType.Video,
            )
        )

        assertThat(underTest(handle)).isNull()
    }

    @Test
    fun `test that invoke returns null when the duration is not longer than 6 minutes`() =
        runTest {
            stubPlaybackInfo(
                playbackInfo(
                    currentPosition = TimeUnit.MINUTES.toMillis(1),
                    totalDuration = TimeUnit.MINUTES.toMillis(6),
                )
            )

            assertThat(underTest(handle)).isNull()
        }

    @Test
    fun `test that invoke returns null when the duration is unknown`() = runTest {
        stubPlaybackInfo(
            playbackInfo(currentPosition = TimeUnit.MINUTES.toMillis(1), totalDuration = 0L)
        )

        assertThat(underTest(handle)).isNull()
    }

    @Test
    fun `test that invoke returns null when the saved position is zero`() = runTest {
        stubPlaybackInfo(
            playbackInfo(currentPosition = 0L, totalDuration = TimeUnit.MINUTES.toMillis(20))
        )

        assertThat(underTest(handle)).isNull()
    }

    @Test
    fun `test that invoke returns null when the saved position is not before the end`() = runTest {
        val totalDuration = TimeUnit.MINUTES.toMillis(20)
        stubPlaybackInfo(
            playbackInfo(currentPosition = totalDuration, totalDuration = totalDuration)
        )

        assertThat(underTest(handle)).isNull()
    }

    @ParameterizedTest(name = "{0} ms left")
    @MethodSource("finishedWindowRemainders")
    fun `test that invoke returns null when 30 seconds or less remain`(remaining: Long) = runTest {
        val totalDuration = TimeUnit.MINUTES.toMillis(20)
        stubPlaybackInfo(
            playbackInfo(
                currentPosition = totalDuration - remaining,
                totalDuration = totalDuration,
            )
        )

        assertThat(underTest(handle)).isNull()
    }

    private fun finishedWindowRemainders(): Stream<Arguments> = Stream.of(
        Arguments.of(AUDIO_RESUME_FINISHED_THRESHOLD_MS),
        // The narrowest remainder the store still keeps a position for.
        Arguments.of(CWLO_NEAR_COMPLETION_THRESHOLD_MS),
    )

    @Test
    fun `test that invoke returns the saved position when just over 30 seconds remain`() =
        runTest {
            val totalDuration = TimeUnit.MINUTES.toMillis(20)
            val position = totalDuration - TimeUnit.SECONDS.toMillis(31)
            stubPlaybackInfo(
                playbackInfo(currentPosition = position, totalDuration = totalDuration)
            )

            assertThat(underTest(handle)).isEqualTo(position)
        }

    @Test
    fun `test that invoke returns the saved position for short audio when a continue is requested`() =
        runTest {
            val position = TimeUnit.MINUTES.toMillis(1)
            stubPlaybackInfo(
                playbackInfo(
                    currentPosition = position,
                    totalDuration = TimeUnit.MINUTES.toMillis(3),
                )
            )

            assertThat(underTest(handle, continueRequested = true)).isEqualTo(position)
        }

    @Test
    fun `test that invoke returns the saved position when a continue is requested inside the silent-resume window`() =
        runTest {
            val totalDuration = TimeUnit.MINUTES.toMillis(3)
            val position = totalDuration - AUDIO_RESUME_FINISHED_THRESHOLD_MS
            stubPlaybackInfo(
                playbackInfo(currentPosition = position, totalDuration = totalDuration)
            )

            assertThat(underTest(handle, continueRequested = true)).isEqualTo(position)
        }

    @ParameterizedTest(name = "{0} ms left: resumed = {1}")
    @MethodSource("nearCompletionBoundaries")
    fun `test that invoke offers a requested continue only when at least the near-completion threshold remains`(
        remaining: Long,
        expectResumed: Boolean,
    ) = runTest {
        val totalDuration = TimeUnit.MINUTES.toMillis(20)
        val position = totalDuration - remaining
        stubPlaybackInfo(playbackInfo(currentPosition = position, totalDuration = totalDuration))

        val resumed = underTest(handle, continueRequested = true)

        assertThat(resumed).isEqualTo(position.takeIf { expectResumed })
    }

    private fun nearCompletionBoundaries(): Stream<Arguments> = Stream.of(
        Arguments.of(CWLO_NEAR_COMPLETION_THRESHOLD_MS + TimeUnit.SECONDS.toMillis(7), true),
        Arguments.of(CWLO_NEAR_COMPLETION_THRESHOLD_MS, true),
        Arguments.of(CWLO_NEAR_COMPLETION_THRESHOLD_MS - 1, false),
    )

    @ParameterizedTest(name = "position {0} ms of {1} ms")
    @MethodSource("unresumableRecords")
    fun `test that invoke returns null for a record a continue cannot resume`(
        currentPosition: Long,
        totalDuration: Long,
    ) = runTest {
        stubPlaybackInfo(
            playbackInfo(currentPosition = currentPosition, totalDuration = totalDuration)
        )

        assertThat(underTest(handle, continueRequested = true)).isNull()
    }

    private fun unresumableRecords(): Stream<Arguments> = Stream.of(
        // The file was replaced by a shorter version, so the position is past the end.
        Arguments.of(TimeUnit.MINUTES.toMillis(21), TimeUnit.MINUTES.toMillis(20)),
        Arguments.of(TimeUnit.MINUTES.toMillis(20), TimeUnit.MINUTES.toMillis(20)),
        Arguments.of(TimeUnit.MINUTES.toMillis(1), 0L),
    )

    @Test
    fun `test that invoke returns the saved position for long audio`() = runTest {
        val position = TimeUnit.MINUTES.toMillis(15)
        stubPlaybackInfo(
            playbackInfo(currentPosition = position, totalDuration = TimeUnit.MINUTES.toMillis(20))
        )

        assertThat(underTest(handle)).isEqualTo(position)
    }
}
