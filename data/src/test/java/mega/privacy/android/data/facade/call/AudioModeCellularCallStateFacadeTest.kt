package mega.privacy.android.data.facade.call

import android.media.AudioManager
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AudioModeCellularCallStateFacadeTest {

    private lateinit var underTest: AudioModeCellularCallStateFacade

    private val audioManager = mock<AudioManager>()

    @BeforeEach
    fun setUp() {
        reset(audioManager)
        underTest = AudioModeCellularCallStateFacade(audioManager = audioManager)
    }

    @Test
    fun `test that monitorIsCellularCallInProgress emits true when the mode is in call`() =
        runTest {
            whenever(audioManager.mode).thenReturn(AudioManager.MODE_IN_CALL)

            underTest.monitorIsCellularCallInProgress().test {
                assertThat(awaitItem()).isTrue()
            }
        }

    @ParameterizedTest(name = "mode {0}")
    @ValueSource(
        ints = [
            AudioManager.MODE_NORMAL,
            AudioManager.MODE_RINGTONE,
            AudioManager.MODE_IN_COMMUNICATION,
        ]
    )
    fun `test that monitorIsCellularCallInProgress emits false when the mode is not in call`(
        mode: Int,
    ) = runTest {
        whenever(audioManager.mode).thenReturn(mode)

        underTest.monitorIsCellularCallInProgress().test {
            assertThat(awaitItem()).isFalse()
        }
    }

    @Test
    fun `test that monitorIsCellularCallInProgress emits the changes of the mode`() = runTest {
        whenever(audioManager.mode).thenReturn(AudioManager.MODE_IN_COMMUNICATION)

        underTest.monitorIsCellularCallInProgress().test {
            assertThat(awaitItem()).isFalse()
            val listener = captureListener()

            listener.onModeChanged(AudioManager.MODE_RINGTONE)
            listener.onModeChanged(AudioManager.MODE_IN_CALL)
            assertThat(awaitItem()).isTrue()

            listener.onModeChanged(AudioManager.MODE_IN_COMMUNICATION)
            assertThat(awaitItem()).isFalse()
        }
    }

    @Test
    fun `test that monitorIsCellularCallInProgress removes the listener when the collection stops`() =
        runTest {
            lateinit var listener: AudioManager.OnModeChangedListener
            underTest.monitorIsCellularCallInProgress().test {
                awaitItem()
                listener = captureListener()
                cancelAndIgnoreRemainingEvents()
            }

            verify(audioManager).removeOnModeChangedListener(listener)
        }

    private fun captureListener(): AudioManager.OnModeChangedListener {
        val captor = argumentCaptor<AudioManager.OnModeChangedListener>()
        verify(audioManager).addOnModeChangedListener(any(), captor.capture())
        return captor.firstValue
    }
}
