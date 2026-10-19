package mega.privacy.android.data.facade.call

import android.media.AudioAttributes
import android.os.VibrationEffect
import android.os.Vibrator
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
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IncomingCallVibrationFacadeTest {

    private lateinit var underTest: IncomingCallVibrationFacade

    private val vibrator = mock<Vibrator>()
    private val effect = mock<VibrationEffect>()
    private val audioAttributes = mock<AudioAttributes>()

    private lateinit var vibrationEffect: MockedStatic<VibrationEffect>
    private lateinit var audioAttributesBuilders: MockedConstruction<AudioAttributes.Builder>

    @BeforeEach
    fun setUp() {
        reset(vibrator)
        vibrationEffect = mockStatic(VibrationEffect::class.java)
        vibrationEffect.`when`<VibrationEffect> {
            VibrationEffect.createWaveform(any<LongArray>(), eq(0))
        }.thenReturn(effect)
        audioAttributesBuilders = mockConstruction(AudioAttributes.Builder::class.java) { builder, _ ->
            whenever(builder.setUsage(any())).thenReturn(builder)
            whenever(builder.setContentType(any())).thenReturn(builder)
            whenever(builder.build()).thenReturn(audioAttributes)
        }
        underTest = IncomingCallVibrationFacade(vibrator = vibrator)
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
}
