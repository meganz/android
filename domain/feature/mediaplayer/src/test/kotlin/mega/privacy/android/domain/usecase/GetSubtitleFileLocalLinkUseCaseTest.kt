package mega.privacy.android.domain.usecase

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.MediaPlayerRepository
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetSubtitleFileLocalLinkUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetSubtitleFileLocalLinkUseCaseTest {
    private lateinit var underTest: GetSubtitleFileLocalLinkUseCase
    private val mediaPlayerRepository = mock<MediaPlayerRepository>()

    private val handle = 123L

    @BeforeAll
    fun setUp() {
        underTest = GetSubtitleFileLocalLinkUseCase(mediaPlayerRepository = mediaPlayerRepository)
    }

    @BeforeEach
    fun resetMock() {
        reset(mediaPlayerRepository)
    }

    @Test
    fun `test that invoke returns the link from the repository`() = runTest {
        val link = "http://127.0.0.1:4443/abc/subtitle.srt"
        whenever(mediaPlayerRepository.getSubtitleFileLocalLink(handle)).thenReturn(link)

        assertThat(underTest(handle)).isEqualTo(link)
    }

    @Test
    fun `test that invoke returns null when the repository returns null`() = runTest {
        whenever(mediaPlayerRepository.getSubtitleFileLocalLink(handle)).thenReturn(null)

        assertThat(underTest(handle)).isNull()
    }
}
