package mega.privacy.android.domain.usecase

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.SlideshowRepository
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

class SaveSlideshowVideoSoundSettingUseCaseTest {
    private lateinit var underTest: SaveSlideshowVideoSoundSettingUseCase

    private val slideshowRepository = mock<SlideshowRepository>()

    @Before
    fun setUp() {
        underTest = SaveSlideshowVideoSoundSettingUseCase(slideshowRepository = slideshowRepository)
    }

    @Test
    fun `test that invoke saves the value in the repository`() = runTest {
        underTest(isEnabled = true)

        verify(slideshowRepository).saveVideoSoundSetting(true)
    }
}
