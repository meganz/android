package mega.privacy.android.domain.usecase

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.SlideshowRepository
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class MonitorSlideshowVideoSoundSettingUseCaseTest {
    private lateinit var underTest: MonitorSlideshowVideoSoundSettingUseCase

    private val slideshowRepository = mock<SlideshowRepository>()

    @Before
    fun setUp() {
        underTest = MonitorSlideshowVideoSoundSettingUseCase(slideshowRepository = slideshowRepository)
    }

    @Test
    fun `test that invoke emits the values of the repository`() = runTest {
        whenever(slideshowRepository.monitorVideoSoundSetting()).thenReturn(flowOf(null, true, false))

        underTest().test {
            assertThat(awaitItem()).isNull()
            assertThat(awaitItem()).isTrue()
            assertThat(awaitItem()).isFalse()
            awaitComplete()
        }
    }
}
