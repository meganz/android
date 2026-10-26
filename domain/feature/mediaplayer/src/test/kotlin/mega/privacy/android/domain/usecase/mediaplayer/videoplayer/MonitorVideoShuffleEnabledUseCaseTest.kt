package mega.privacy.android.domain.usecase.mediaplayer.videoplayer

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.MediaPlayerRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorVideoShuffleEnabledUseCaseTest {
    private lateinit var underTest: MonitorVideoShuffleEnabledUseCase

    private val mediaPlayerRepository = mock<MediaPlayerRepository>()

    @BeforeAll
    fun initialise() {
        underTest = MonitorVideoShuffleEnabledUseCase(mediaPlayerRepository = mediaPlayerRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(mediaPlayerRepository)
    }

    @Test
    fun `test that invoke returns false when the saved value is null`() = runTest {
        mediaPlayerRepository.stub {
            on { monitorVideoShuffleEnabled() }.thenReturn(flowOf(null))
        }

        underTest().test {
            assertThat(awaitItem()).isFalse()
            awaitComplete()
        }
    }

    @Test
    fun `test that invoke returns the saved value unchanged`() = runTest {
        mediaPlayerRepository.stub {
            on { monitorVideoShuffleEnabled() }.thenReturn(flowOf(true))
        }

        underTest().test {
            assertThat(awaitItem()).isTrue()
            awaitComplete()
        }
    }
}
