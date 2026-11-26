package mega.privacy.android.domain.usecase.mediaplayer.videoplayer

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.mediaplayer.MediaPlaybackInfo
import mega.privacy.android.domain.entity.mediaplayer.MediaType
import mega.privacy.android.domain.entity.mediaplayer.PlaybackInformation
import mega.privacy.android.domain.usecase.MonitorPlaybackTimesUseCase
import mega.privacy.android.domain.usecase.mediaplayer.GetMediaPlaybackInfoUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetVideoResumePositionUseCaseTest {

    private lateinit var underTest: GetVideoResumePositionUseCase

    private val getMediaPlaybackInfoUseCase = mock<GetMediaPlaybackInfoUseCase>()
    private val monitorPlaybackTimesUseCase = mock<MonitorPlaybackTimesUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = GetVideoResumePositionUseCase(
            getMediaPlaybackInfoUseCase = getMediaPlaybackInfoUseCase,
            monitorPlaybackTimesUseCase = monitorPlaybackTimesUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getMediaPlaybackInfoUseCase, monitorPlaybackTimesUseCase)
    }

    @Test
    fun `test that invoke returns the database positions of the videos that have one`() =
        runTest {
            whenever(getMediaPlaybackInfoUseCase(HANDLE)).thenReturn(databaseInfo(HANDLE, MediaType.Video))
            whenever(getMediaPlaybackInfoUseCase(OTHER_HANDLE)).thenReturn(null)

            val positions = underTest(listOf(HANDLE, OTHER_HANDLE), fromDatabase = true)

            assertThat(positions).containsExactly(HANDLE, DATABASE_POSITION)
            verify(monitorPlaybackTimesUseCase, never()).invoke()
        }

    @Test
    fun `test that invoke ignores a database record that belongs to an audio item`() = runTest {
        whenever(getMediaPlaybackInfoUseCase(HANDLE)).thenReturn(databaseInfo(HANDLE, MediaType.Audio))

        assertThat(underTest(listOf(HANDLE), fromDatabase = true)).isEmpty()
    }

    @Test
    fun `test that invoke returns the stored positions of the videos that have one`() = runTest {
        whenever(monitorPlaybackTimesUseCase()).thenReturn(
            flowOf(mapOf(HANDLE to PlaybackInformation(HANDLE, DURATION, STORED_POSITION)))
        )

        val positions = underTest(listOf(HANDLE, OTHER_HANDLE), fromDatabase = false)

        assertThat(positions).containsExactly(HANDLE, STORED_POSITION)
        verify(getMediaPlaybackInfoUseCase, never()).invoke(any())
    }

    @Test
    fun `test that invoke reads the stored times once for all the videos`() = runTest {
        whenever(monitorPlaybackTimesUseCase()).thenReturn(flowOf(emptyMap()))

        underTest(listOf(HANDLE, OTHER_HANDLE), fromDatabase = false)

        verify(monitorPlaybackTimesUseCase, times(1)).invoke()
    }

    @Test
    fun `test that invoke returns no positions when there are no stored times`() = runTest {
        whenever(monitorPlaybackTimesUseCase()).thenReturn(flowOf(null))

        assertThat(underTest(listOf(HANDLE), fromDatabase = false)).isEmpty()
    }

    @Test
    fun `test that invoke throws when the database read fails`() = runTest {
        whenever(getMediaPlaybackInfoUseCase(HANDLE)).thenThrow(RuntimeException())

        assertThrows<RuntimeException> { underTest(listOf(HANDLE), fromDatabase = true) }
    }

    private fun databaseInfo(handle: Long, type: MediaType) = MediaPlaybackInfo(
        mediaHandle = handle,
        totalDuration = DURATION,
        currentPosition = DATABASE_POSITION,
        mediaType = type,
    )

    private companion object {
        const val HANDLE = 1234L
        const val OTHER_HANDLE = 5678L
        const val DURATION = 600_000L
        const val DATABASE_POSITION = 120_000L
        const val STORED_POSITION = 90_000L
    }
}
