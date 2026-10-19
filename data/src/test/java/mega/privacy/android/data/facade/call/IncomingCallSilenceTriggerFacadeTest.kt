package mega.privacy.android.data.facade.call

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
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
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IncomingCallSilenceTriggerFacadeTest {

    private lateinit var underTest: IncomingCallSilenceTriggerFacade

    private val context = mock<Context>()
    private val contentResolver = mock<ContentResolver>()
    private val audioManager = mock<AudioManager>()

    @BeforeEach
    fun setUp() {
        reset(context, contentResolver, audioManager)
        whenever(context.contentResolver).thenReturn(contentResolver)
        whenever(audioManager.getStreamVolume(AudioManager.STREAM_RING)).thenReturn(VOLUME)
        underTest = IncomingCallSilenceTriggerFacade(context = context, audioManager = audioManager)
    }

    // The test only reads the receiver that the facade registered.
    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    @Test
    fun `test that monitorSilenceTriggers emits when a broadcast is received`() = runTest {
        underTest.monitorSilenceTriggers().test {
            val receiver = argumentCaptor<BroadcastReceiver>().run {
                verify(context).registerReceiver(capture(), anyOrNull())
                firstValue
            }

            receiver.onReceive(context, mock<Intent>())

            awaitItem()
        }
    }

    @Test
    fun `test that monitorSilenceTriggers listens only for a disconnected headset`() = runTest {
        mockConstruction(IntentFilter::class.java).use { intentFilters ->
            underTest.monitorSilenceTriggers().test {
                captureObserver()
                val intentFilter = intentFilters.constructed().single()

                verify(intentFilter).addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
                verify(intentFilter, never()).addAction(Intent.ACTION_SCREEN_OFF)
                cancelAndIgnoreRemainingEvents()
            }
        }
    }

    @Test
    fun `test that monitorSilenceTriggers emits when the ring volume decreases`() = runTest {
        underTest.monitorSilenceTriggers().test {
            val observer = captureObserver()
            whenever(audioManager.getStreamVolume(AudioManager.STREAM_RING)).thenReturn(VOLUME - 1)

            observer.onChange(false)

            awaitItem()
        }
    }

    @Test
    fun `test that monitorSilenceTriggers emits when the ring volume increases`() = runTest {
        underTest.monitorSilenceTriggers().test {
            val observer = captureObserver()
            whenever(audioManager.getStreamVolume(AudioManager.STREAM_RING)).thenReturn(VOLUME + 1)

            observer.onChange(false)

            awaitItem()
        }
    }

    @Test
    fun `test that monitorSilenceTriggers does not emit when the ring volume does not change`() =
        runTest {
            underTest.monitorSilenceTriggers().test {
                val observer = captureObserver()

                observer.onChange(false)

                expectNoEvents()
            }
        }

    @Test
    fun `test that monitorSilenceTriggers compares the ring volume with the last change`() =
        runTest {
            underTest.monitorSilenceTriggers().test {
                val observer = captureObserver()
                whenever(audioManager.getStreamVolume(AudioManager.STREAM_RING)).thenReturn(VOLUME + 1)
                observer.onChange(false)
                awaitItem()

                observer.onChange(false)

                expectNoEvents()
            }
        }

    @Test
    fun `test that monitorSilenceTriggers unregisters the listeners when the collection ends`() =
        runTest {
            underTest.monitorSilenceTriggers().test {
                captureObserver()
                cancelAndIgnoreRemainingEvents()
            }

            verify(contentResolver).unregisterContentObserver(any())
            verify(context).unregisterReceiver(any())
        }

    private fun captureObserver(): ContentObserver = argumentCaptor<ContentObserver>().run {
        verify(contentResolver).registerContentObserver(anyOrNull(), eq(true), capture())
        firstValue
    }

    private companion object {
        const val VOLUME = 5
    }
}
