package mega.privacy.android.domain.usecase.mediaplayer

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.mediaplayer.MediaPlaybackSpeed
import mega.privacy.android.domain.entity.mediaplayer.MediaType
import mega.privacy.android.domain.repository.MediaPlayerRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetMediaPlaybackSpeedUseCaseTest {
    private lateinit var underTest: GetMediaPlaybackSpeedUseCase

    private val mediaPlayerRepository = mock<MediaPlayerRepository>()

    @BeforeAll
    fun setUp() {
        underTest = GetMediaPlaybackSpeedUseCase(mediaPlayerRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(mediaPlayerRepository)
    }

    @Test
    fun `test that invoke returns the stored speed`() = runTest {
        whenever(mediaPlayerRepository.getMediaPlaybackSpeed(HANDLE)).thenReturn(
            MediaPlaybackSpeed(
                mediaHandle = HANDLE,
                speed = 1.5f,
                mediaType = MediaType.Audio,
            )
        )

        assertThat(underTest(HANDLE)).isEqualTo(1.5f)
    }

    @Test
    fun `test that invoke returns the default speed when the item has no stored speed`() = runTest {
        whenever(mediaPlayerRepository.getMediaPlaybackSpeed(HANDLE)).thenReturn(null)

        assertThat(underTest(HANDLE)).isEqualTo(MediaPlaybackSpeed.DEFAULT_SPEED)
    }

    companion object {
        private const val HANDLE = 123456L
    }
}
