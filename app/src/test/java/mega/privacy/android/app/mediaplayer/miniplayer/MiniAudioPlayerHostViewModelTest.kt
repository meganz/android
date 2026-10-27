package mega.privacy.android.app.mediaplayer.miniplayer

import androidx.lifecycle.ViewModelStore
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.feature.mediaplayer.data.AudioPlayerSessionSignals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MiniAudioPlayerHostViewModelTest {

    private companion object {
        const val HOST = "mega.privacy.android.app.appstate.MegaActivity"
        const val OTHER_HOST = "mega.privacy.android.app.presentation.videosection.VideoSectionActivity"
        const val BAR = "bar-1"
        const val OTHER_BAR = "bar-2"
    }

    private lateinit var underTest: MiniAudioPlayerHostViewModel

    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private lateinit var sessionSignals: AudioPlayerSessionSignals

    @BeforeEach
    fun setUp() {
        reset(getFeatureFlagValueUseCase)
        sessionSignals = AudioPlayerSessionSignals()
    }

    private suspend fun stubFlags(revamp: Boolean, phaseTwo: Boolean) {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerRevamp)).thenReturn(revamp)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerPhaseTwo)).thenReturn(phaseTwo)
    }

    private fun initViewModel() {
        underTest = MiniAudioPlayerHostViewModel(getFeatureFlagValueUseCase, sessionSignals)
    }

    /**
     * The flags are read lazily, so nothing has been resolved until a host collects. Hosts rely on
     * this to render neither bar rather than the wrong one.
     */
    @Test
    fun `test that isComposeMiniPlayerEnabled is null until it is collected`() = runTest {
        stubFlags(revamp = true, phaseTwo = true)
        initViewModel()

        assertThat(underTest.isComposeMiniPlayerEnabled.value).isNull()
    }

    @Test
    fun `test that isComposeMiniPlayerEnabled is true when both flags are enabled`() = runTest {
        stubFlags(revamp = true, phaseTwo = true)
        initViewModel()

        assertThat(underTest.isComposeMiniPlayerEnabled.filterNotNull().first()).isTrue()
    }

    @Test
    fun `test that isComposeMiniPlayerEnabled is false when the revamp flag is disabled`() =
        runTest {
            stubFlags(revamp = false, phaseTwo = true)
            initViewModel()

            assertThat(underTest.isComposeMiniPlayerEnabled.filterNotNull().first()).isFalse()
        }

    @Test
    fun `test that isComposeMiniPlayerEnabled is false when the phase two flag is disabled`() =
        runTest {
            stubFlags(revamp = true, phaseTwo = false)
            initViewModel()

            assertThat(underTest.isComposeMiniPlayerEnabled.filterNotNull().first()).isFalse()
        }

    @Test
    fun `test that onBarVisibilityChanged records the visibility under this host's key`() =
        runTest {
            initViewModel()

            underTest.onBarVisibilityChanged(HOST, BAR, visible = true)
            assertThat(sessionSignals.isMiniPlayerVisibleIn(HOST)).isTrue()

            underTest.onBarVisibilityChanged(HOST, BAR, visible = false)

            assertThat(sessionSignals.isMiniPlayerVisibleIn(HOST)).isFalse()
        }

    @Test
    fun `test that a host records nothing for a screen it does not belong to`() = runTest {
        initViewModel()

        underTest.onBarVisibilityChanged(HOST, BAR, visible = true)

        // A launch from another screen must not be answered by this host's bar.
        assertThat(sessionSignals.isMiniPlayerVisibleIn(OTHER_HOST)).isFalse()
    }

    @Test
    fun `test that one host leaving keeps the bar another host still shows`() = runTest {
        initViewModel()
        underTest.onBarVisibilityChanged(HOST, BAR, visible = true)
        underTest.onBarVisibilityChanged(HOST, OTHER_BAR, visible = true)

        underTest.onBarVisibilityChanged(HOST, BAR, visible = false)

        // A screen can place two hosts; the one that stays is still showing a bar.
        assertThat(sessionSignals.isMiniPlayerVisibleIn(HOST)).isTrue()
    }

    @Test
    fun `test that clearing the ViewModel withdraws only this activity's bars`() = runTest {
        initViewModel()
        underTest.onBarVisibilityChanged(HOST, BAR, visible = true)
        sessionSignals.setMiniPlayerVisible(OTHER_HOST, OTHER_BAR, visible = true)

        ViewModelStore().apply { put("mini_player_host", underTest) }.clear()

        assertThat(sessionSignals.isMiniPlayerVisibleIn(HOST)).isFalse()
        // Another activity's bar is still on screen and must keep answering for itself.
        assertThat(sessionSignals.isMiniPlayerVisibleIn(OTHER_HOST)).isTrue()
    }

    @Test
    fun `test that clearing a ViewModel that never showed a bar withdraws nothing`() = runTest {
        initViewModel()
        sessionSignals.setMiniPlayerVisible(OTHER_HOST, OTHER_BAR, visible = true)

        ViewModelStore().apply { put("mini_player_host", underTest) }.clear()

        assertThat(sessionSignals.isMiniPlayerVisibleIn(OTHER_HOST)).isTrue()
    }

    @Test
    fun `test that isComposeMiniPlayerEnabled is false when reading the flags fails`() = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerRevamp))
            .thenThrow(RuntimeException("flag error"))
        initViewModel()

        assertThat(underTest.isComposeMiniPlayerEnabled.filterNotNull().first()).isFalse()
    }
}
