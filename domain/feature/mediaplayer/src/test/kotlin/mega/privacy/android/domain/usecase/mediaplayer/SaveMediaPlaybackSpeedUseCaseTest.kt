package mega.privacy.android.domain.usecase.mediaplayer

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.mediaplayer.MediaPlaybackInfo
import mega.privacy.android.domain.entity.mediaplayer.MediaPlaybackSpeed
import mega.privacy.android.domain.entity.mediaplayer.MediaType
import mega.privacy.android.domain.repository.MediaPlayerRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SaveMediaPlaybackSpeedUseCaseTest {
    private lateinit var underTest: SaveMediaPlaybackSpeedUseCase

    private val mediaPlayerRepository = mock<MediaPlayerRepository>()

    @BeforeAll
    fun setUp() {
        underTest = SaveMediaPlaybackSpeedUseCase(mediaPlayerRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(mediaPlayerRepository)
    }

    @Test
    fun `test that invoke stores the speed when it is not the default speed`() = runTest {
        underTest(mediaHandle = HANDLE, speed = 1.5f, mediaType = MediaType.Audio)

        verify(mediaPlayerRepository).insertOrUpdateMediaPlaybackSpeed(
            MediaPlaybackSpeed(
                mediaHandle = HANDLE,
                speed = 1.5f,
                mediaType = MediaType.Audio,
            )
        )
    }

    @Test
    fun `test that invoke stores the media type it is given`() = runTest {
        underTest(mediaHandle = HANDLE, speed = 0.75f, mediaType = MediaType.Video)

        verify(mediaPlayerRepository).insertOrUpdateMediaPlaybackSpeed(
            MediaPlaybackSpeed(
                mediaHandle = HANDLE,
                speed = 0.75f,
                mediaType = MediaType.Video,
            )
        )
    }

    @Test
    fun `test that invoke deletes the stored speed when the speed is the default speed`() =
        runTest {
            underTest(
                mediaHandle = HANDLE,
                speed = MediaPlaybackSpeed.DEFAULT_SPEED,
                mediaType = MediaType.Audio,
            )

            verify(mediaPlayerRepository).deleteMediaPlaybackSpeed(HANDLE)
        }

    @Test
    fun `test that invoke deletes the stored speed when the speed rounds to the default speed`() =
        runTest {
            underTest(mediaHandle = HANDLE, speed = 1.01f, mediaType = MediaType.Audio)

            verify(mediaPlayerRepository).deleteMediaPlaybackSpeed(HANDLE)
        }

    @Test
    fun `test that invoke stores the speed one step away from the default speed`() = runTest {
        underTest(mediaHandle = HANDLE, speed = 1.05f, mediaType = MediaType.Audio)

        verify(mediaPlayerRepository).insertOrUpdateMediaPlaybackSpeed(
            MediaPlaybackSpeed(
                mediaHandle = HANDLE,
                speed = 1.05f,
                mediaType = MediaType.Audio,
            )
        )
    }

    @Test
    fun `test that invoke does nothing when the media handle is invalid`() = runTest {
        underTest(
            mediaHandle = MediaPlaybackInfo.INVALID_MEDIA_HANDLE,
            speed = 1.5f,
            mediaType = MediaType.Audio,
        )

        verifyNoInteractions(mediaPlayerRepository)
    }

    companion object {
        private const val HANDLE = 123456L
    }
}
