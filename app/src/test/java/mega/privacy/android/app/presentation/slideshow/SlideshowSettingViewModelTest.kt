package mega.privacy.android.app.presentation.slideshow

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.presentation.imagepreview.slideshow.model.SlideshowSettingViewModel
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.slideshow.SlideshowOrder
import mega.privacy.android.domain.entity.slideshow.SlideshowSpeed
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.MonitorSlideshowOrderSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowRepeatSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowSpeedSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowVideoSoundSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowVideosSettingUseCase
import mega.privacy.android.domain.usecase.SaveSlideshowOrderSettingUseCase
import mega.privacy.android.domain.usecase.SaveSlideshowRepeatSettingUseCase
import mega.privacy.android.domain.usecase.SaveSlideshowSpeedSettingUseCase
import mega.privacy.android.domain.usecase.SaveSlideshowVideoSoundSettingUseCase
import mega.privacy.android.domain.usecase.SaveSlideshowVideosSettingUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import kotlin.test.assertEquals
import kotlin.test.fail

@OptIn(ExperimentalCoroutinesApi::class)
class SlideshowSettingViewModelTest {
    private lateinit var underTest: SlideshowSettingViewModel

    private val monitorSlideshowOrderSettingUseCase: MonitorSlideshowOrderSettingUseCase = mock()
    private val monitorSlideshowSpeedSettingUseCase: MonitorSlideshowSpeedSettingUseCase = mock()
    private val monitorSlideshowRepeatSettingUseCase: MonitorSlideshowRepeatSettingUseCase = mock()
    private val saveSlideshowOrderSettingUseCase: SaveSlideshowOrderSettingUseCase = mock()
    private val saveSlideshowSpeedSettingUseCase: SaveSlideshowSpeedSettingUseCase = mock()
    private val saveSlideshowRepeatSettingUseCase: SaveSlideshowRepeatSettingUseCase = mock()
    private val monitorSlideshowVideosSettingUseCase: MonitorSlideshowVideosSettingUseCase = mock()
    private val saveSlideshowVideosSettingUseCase: SaveSlideshowVideosSettingUseCase = mock()
    private val monitorSlideshowVideoSoundSettingUseCase: MonitorSlideshowVideoSoundSettingUseCase =
        mock()
    private val saveSlideshowVideoSoundSettingUseCase: SaveSlideshowVideoSoundSettingUseCase =
        mock()
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase = mock()

    @BeforeEach
    fun setUp() {
        whenever(monitorSlideshowOrderSettingUseCase.invoke())
            .thenReturn(flowOf())

        whenever(monitorSlideshowSpeedSettingUseCase.invoke())
            .thenReturn(flowOf())

        whenever(monitorSlideshowRepeatSettingUseCase.invoke())
            .thenReturn(flowOf())

        whenever(monitorSlideshowVideosSettingUseCase.invoke())
            .thenReturn(flowOf())

        whenever(monitorSlideshowVideoSoundSettingUseCase.invoke())
            .thenReturn(flowOf())

        getFeatureFlagValueUseCase.stub {
            onBlocking { invoke(ApiFeatures.SlideshowVideoPlayback) } doReturn false
        }
    }

    private fun createSUT() = SlideshowSettingViewModel(
        monitorSlideshowOrderSettingUseCase = monitorSlideshowOrderSettingUseCase,
        monitorSlideshowSpeedSettingUseCase = monitorSlideshowSpeedSettingUseCase,
        monitorSlideshowRepeatSettingUseCase = monitorSlideshowRepeatSettingUseCase,
        saveSlideshowOrderSettingUseCase = saveSlideshowOrderSettingUseCase,
        saveSlideshowSpeedSettingUseCase = saveSlideshowSpeedSettingUseCase,
        saveSlideshowRepeatSettingUseCase = saveSlideshowRepeatSettingUseCase,
        monitorSlideshowVideosSettingUseCase = monitorSlideshowVideosSettingUseCase,
        saveSlideshowVideosSettingUseCase = saveSlideshowVideosSettingUseCase,
        monitorSlideshowVideoSoundSettingUseCase = monitorSlideshowVideoSoundSettingUseCase,
        saveSlideshowVideoSoundSettingUseCase = saveSlideshowVideoSoundSettingUseCase,
        getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
    )

    @Test
    fun `test that monitor order setting receives correct result`() = runTest {
        // given
        val expectedSetting = SlideshowOrder.Shuffle
        whenever(monitorSlideshowOrderSettingUseCase.invoke())
            .thenReturn(flowOf(expectedSetting))

        // when
        underTest = createSUT()

        // then
        underTest.state.drop(1).test {
            val actualSetting = awaitItem().order
            assertEquals(expectedSetting, actualSetting)
        }
    }

    @Test
    fun `test that monitor speed setting receives correct result`() = runTest {
        // given
        val expectedSetting = SlideshowSpeed.Normal
        whenever(monitorSlideshowSpeedSettingUseCase.invoke())
            .thenReturn(flowOf(expectedSetting))

        // when
        underTest = createSUT()

        // then
        underTest.state.drop(1).test {
            val actualSetting = awaitItem().speed
            assertEquals(expectedSetting, actualSetting)
        }
    }

    @Test
    fun `test that monitor repeat setting receives correct result`() = runTest {
        // given
        val expectedSetting = true
        whenever(monitorSlideshowRepeatSettingUseCase.invoke())
            .thenReturn(flowOf(expectedSetting))

        // when
        underTest = createSUT()

        // then
        underTest.state.drop(1).test {
            val actualSetting = awaitItem().repeat
            assertEquals(expectedSetting, actualSetting)
        }
    }

    @Test
    fun `test that save order setting works properly`() = runTest {
        // given
        whenever(saveSlideshowOrderSettingUseCase.invoke(any()))
            .thenReturn(Unit)

        // when
        underTest = createSUT()

        // then
        try {
            underTest.saveOrderSetting(order = SlideshowOrder.Shuffle)
        } catch (e: Exception) {
            fail(message = "${e.message}")
        }
    }

    @Test
    fun `test that save speed setting works properly`() = runTest {
        // given
        whenever(saveSlideshowSpeedSettingUseCase.invoke(any()))
            .thenReturn(Unit)

        // when
        underTest = createSUT()

        // then
        try {
            underTest.saveSpeedSetting(speed = SlideshowSpeed.Normal)
        } catch (e: Exception) {
            fail(message = "${e.message}")
        }
    }

    @Test
    fun `test that save repeat setting works properly`() = runTest {
        // given
        whenever(saveSlideshowRepeatSettingUseCase.invoke(any()))
            .thenReturn(Unit)

        // when
        underTest = createSUT()

        // then
        try {
            underTest.saveRepeatSetting(isRepeat = false)
        } catch (e: Exception) {
            fail(message = "${e.message}")
        }
    }

    @Test
    fun `test that videos is true when the videos setting is on`() = runTest {
        whenever(monitorSlideshowVideosSettingUseCase.invoke()).thenReturn(flowOf(true))

        underTest = createSUT()
        advanceUntilIdle()

        assertThat(underTest.state.value.videos).isTrue()
    }

    @Test
    fun `test that videos is false when the videos setting was never set`() = runTest {
        whenever(monitorSlideshowVideosSettingUseCase.invoke()).thenReturn(flowOf(true, null))

        underTest = createSUT()
        advanceUntilIdle()

        assertThat(underTest.state.value.videos).isFalse()
    }

    @Test
    fun `test that videoSound is false when the video sound setting is off`() = runTest {
        whenever(monitorSlideshowVideoSoundSettingUseCase.invoke()).thenReturn(flowOf(false))

        underTest = createSUT()
        advanceUntilIdle()

        assertThat(underTest.state.value.videoSound).isFalse()
    }

    @Test
    fun `test that videoSound is true when the video sound setting was never set`() = runTest {
        whenever(monitorSlideshowVideoSoundSettingUseCase.invoke())
            .thenReturn(flowOf(false, null))

        underTest = createSUT()
        advanceUntilIdle()

        assertThat(underTest.state.value.videoSound).isTrue()
    }

    @Test
    fun `test that saveVideoSoundSetting saves the value`() = runTest {
        underTest = createSUT()

        underTest.saveVideoSoundSetting(isEnabled = false)
        advanceUntilIdle()

        verify(saveSlideshowVideoSoundSettingUseCase).invoke(false)
    }

    @Test
    fun `test that isVideoPlaybackFeatureEnabled is true when the feature flag is on`() = runTest {
        getFeatureFlagValueUseCase.stub {
            onBlocking { invoke(ApiFeatures.SlideshowVideoPlayback) } doReturn true
        }

        underTest = createSUT()
        advanceUntilIdle()

        assertThat(underTest.state.value.isVideoPlaybackFeatureEnabled).isTrue()
    }

    @Test
    fun `test that isVideoPlaybackFeatureEnabled is false when the feature flag is off`() =
        runTest {
            underTest = createSUT()
            advanceUntilIdle()

            verify(getFeatureFlagValueUseCase).invoke(ApiFeatures.SlideshowVideoPlayback)
            assertThat(underTest.state.value.isVideoPlaybackFeatureEnabled).isFalse()
        }

    @Test
    fun `test that isVideoPlaybackFeatureEnabled is false when reading the feature flag fails`() =
        runTest {
            getFeatureFlagValueUseCase.stub {
                onBlocking { invoke(ApiFeatures.SlideshowVideoPlayback) } doThrow RuntimeException()
            }

            underTest = createSUT()
            advanceUntilIdle()

            assertThat(underTest.state.value.isVideoPlaybackFeatureEnabled).isFalse()
        }

    @Test
    fun `test that saveVideosSetting does not fail when saving throws`() = runTest {
        saveSlideshowVideosSettingUseCase.stub {
            onBlocking { invoke(true) } doThrow RuntimeException()
        }
        underTest = createSUT()

        underTest.saveVideosSetting(isEnabled = true)
        advanceUntilIdle()

        verify(saveSlideshowVideosSettingUseCase).invoke(true)
    }

    @Test
    fun `test that saveVideosSetting saves the value`() = runTest {
        underTest = createSUT()

        underTest.saveVideosSetting(isEnabled = true)
        advanceUntilIdle()

        verify(saveSlideshowVideosSettingUseCase).invoke(true)
    }

    companion object {
        @JvmField
        @RegisterExtension
        val extension = CoroutineMainDispatcherExtension(StandardTestDispatcher())
    }
}
