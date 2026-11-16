package mega.privacy.android.data.facade.call

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import app.cash.turbine.test
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.MockedConstruction
import org.mockito.MockedStatic
import org.mockito.Mockito.mockConstruction
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import kotlin.time.Duration.Companion.milliseconds

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IncomingCallVibrationFacadeTest {

    private lateinit var underTest: IncomingCallVibrationFacade

    private val context = mock<Context>()
    private val vibrator = mock<Vibrator>()
    private val effect = mock<VibrationEffect>()
    private val audioAttributes = mock<AudioAttributes>()

    private lateinit var vibrationEffect: MockedStatic<VibrationEffect>
    private lateinit var audioAttributesBuilders: MockedConstruction<AudioAttributes.Builder>

    @BeforeEach
    fun setUp() {
        reset(context, vibrator)
        vibrationEffect = mockStatic(VibrationEffect::class.java)
        vibrationEffect.`when`<VibrationEffect> {
            VibrationEffect.createWaveform(any<LongArray>(), eq(0))
        }.thenReturn(effect)
        audioAttributesBuilders = mockConstruction(AudioAttributes.Builder::class.java) { builder, _ ->
            whenever(builder.setUsage(any())).thenReturn(builder)
            whenever(builder.setContentType(any())).thenReturn(builder)
            whenever(builder.build()).thenReturn(audioAttributes)
        }
        underTest = IncomingCallVibrationFacade(context = context, vibrator = vibrator)
    }

    @AfterEach
    fun tearDown() {
        vibrationEffect.close()
        audioAttributesBuilders.close()
    }

    @Suppress("DEPRECATION")
    @Test
    fun `test that vibrate starts the repeating effect with the ringtone attributes`() {
        whenever(vibrator.hasVibrator()).thenReturn(true)

        underTest.vibrate()

        verify(vibrator).vibrate(effect, audioAttributes)
    }

    @Suppress("DEPRECATION")
    @Test
    fun `test that vibrate does nothing when the device has no vibrator`() {
        whenever(vibrator.hasVibrator()).thenReturn(false)

        underTest.vibrate()

        verify(vibrator, never()).vibrate(anyOrNull<VibrationEffect>(), anyOrNull<AudioAttributes>())
    }

    @Test
    fun `test that cancel stops the vibration`() {
        underTest.cancel()

        verify(vibrator).cancel()
    }

    @Test
    fun `test that monitorInterruptions emits after the delay when the screen turns off`() =
        runTest {
            underTest.monitorInterruptions().test {
                captureReceiver().onReceive(context, mock<Intent>())

                advanceTimeBy(SCREEN_OFF_CANCEL_DELAY - 1.milliseconds)
                expectNoEvents()
                advanceTimeBy(1.milliseconds)
                runCurrent()
                awaitItem()
            }
        }

    @Test
    fun `test that monitorInterruptions listens for the screen off broadcast`() = runTest {
        mockConstruction(IntentFilter::class.java).use { intentFilters ->
            underTest.monitorInterruptions().test {
                captureReceiver()

                verify(intentFilters.constructed().single()).addAction(Intent.ACTION_SCREEN_OFF)
                cancelAndIgnoreRemainingEvents()
            }
        }
    }

    @Test
    fun `test that monitorInterruptions unregisters the receiver when the collection ends`() =
        runTest {
            underTest.monitorInterruptions().test {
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

    private companion object {
        val SCREEN_OFF_CANCEL_DELAY = 500.milliseconds
    }
}
