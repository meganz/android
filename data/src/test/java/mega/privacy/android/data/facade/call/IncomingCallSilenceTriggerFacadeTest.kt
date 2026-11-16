package mega.privacy.android.data.facade.call

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.Mockito.mockConstruction
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IncomingCallSilenceTriggerFacadeTest {

    private lateinit var underTest: IncomingCallSilenceTriggerFacade

    private val context = mock<Context>()

    @BeforeEach
    fun setUp() {
        reset(context)
        underTest = IncomingCallSilenceTriggerFacade(context = context)
    }

    @Test
    fun `test that monitorSilenceTriggers emits when a wired headset disconnects`() = runTest {
        underTest.monitorSilenceTriggers().test {
            captureReceiver().onReceive(context, intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY))

            awaitItem()
        }
    }

    @Test
    fun `test that monitorSilenceTriggers emits when the ring volume decreases`() = runTest {
        underTest.monitorSilenceTriggers().test {
            captureReceiver().onReceive(context, volumeChanged(value = VOLUME - 1))

            awaitItem()
        }
    }

    @Test
    fun `test that monitorSilenceTriggers emits when the ring volume increases`() = runTest {
        underTest.monitorSilenceTriggers().test {
            captureReceiver().onReceive(context, volumeChanged(value = VOLUME + 1))

            awaitItem()
        }
    }

    @Test
    fun `test that monitorSilenceTriggers does not emit when the volume of another stream changes`() =
        runTest {
            underTest.monitorSilenceTriggers().test {
                captureReceiver().onReceive(
                    context,
                    volumeChanged(value = VOLUME - 1, streamType = AudioManager.STREAM_MUSIC),
                )

                expectNoEvents()
            }
        }

    @Test
    fun `test that monitorSilenceTriggers does not emit when the ring volume does not change`() =
        runTest {
            underTest.monitorSilenceTriggers().test {
                captureReceiver().onReceive(context, volumeChanged(value = VOLUME))

                expectNoEvents()
            }
        }

    @Test
    fun `test that monitorSilenceTriggers listens for a disconnected headset and a volume change only`() =
        runTest {
            mockConstruction(IntentFilter::class.java).use { intentFilters ->
                underTest.monitorSilenceTriggers().test {
                    captureReceiver()
                    val intentFilter = intentFilters.constructed().single()

                    verify(intentFilter).addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
                    verify(intentFilter).addAction(VOLUME_CHANGED_ACTION)
                    verify(intentFilter, never()).addAction(Intent.ACTION_SCREEN_OFF)
                    cancelAndIgnoreRemainingEvents()
                }
            }
        }

    @Test
    fun `test that monitorSilenceTriggers unregisters the receiver when the collection ends`() =
        runTest {
            underTest.monitorSilenceTriggers().test {
                captureReceiver()
                cancelAndIgnoreRemainingEvents()
            }

            verify(context).unregisterReceiver(any())
        }

    // The test only reads the receiver that the facade registered.
    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    private fun captureReceiver(): BroadcastReceiver = argumentCaptor<BroadcastReceiver>().run {
        verify(context).registerReceiver(capture(), anyOrNull())
        firstValue
    }

    private fun intent(action: String) = mock<Intent> {
        on { this.action }.thenReturn(action)
    }

    private fun volumeChanged(
        value: Int,
        streamType: Int = AudioManager.STREAM_RING,
    ): Intent = intent(VOLUME_CHANGED_ACTION).also {
        whenever(it.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, -1)).thenReturn(streamType)
        whenever(it.getIntExtra(EXTRA_VOLUME_STREAM_VALUE, -1)).thenReturn(value)
        whenever(it.getIntExtra(EXTRA_PREV_VOLUME_STREAM_VALUE, -1)).thenReturn(VOLUME)
    }

    private companion object {
        const val VOLUME = 5
        const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"
        const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"
        const val EXTRA_VOLUME_STREAM_VALUE = "android.media.EXTRA_VOLUME_STREAM_VALUE"
        const val EXTRA_PREV_VOLUME_STREAM_VALUE = "android.media.EXTRA_PREV_VOLUME_STREAM_VALUE"
    }
}
