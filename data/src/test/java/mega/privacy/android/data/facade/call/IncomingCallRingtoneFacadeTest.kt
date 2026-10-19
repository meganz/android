package mega.privacy.android.data.facade.call

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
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
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IncomingCallRingtoneFacadeTest {

    private lateinit var underTest: IncomingCallRingtoneFacade

    private val context = mock<Context>()
    private val audioManager = mock<AudioManager>()
    private val ringtone = mock<Ringtone>()
    private val focusRequest = mock<AudioFocusRequest>()
    private val audioAttributes = mock<AudioAttributes>()

    private lateinit var ringtoneManager: MockedStatic<RingtoneManager>
    private lateinit var focusRequestBuilders: MockedConstruction<AudioFocusRequest.Builder>
    private lateinit var audioAttributesBuilders: MockedConstruction<AudioAttributes.Builder>

    @BeforeEach
    fun setUp() {
        reset(context, audioManager, ringtone)
        ringtoneManager = mockStatic(RingtoneManager::class.java)
        ringtoneManager.`when`<Ringtone?> { RingtoneManager.getRingtone(any(), anyOrNull()) }
            .thenReturn(ringtone)
        focusRequestBuilders = mockConstruction(AudioFocusRequest.Builder::class.java) { builder, _ ->
            whenever(builder.setAudioAttributes(anyOrNull())).thenReturn(builder)
            whenever(builder.build()).thenReturn(focusRequest)
        }
        audioAttributesBuilders = mockConstruction(AudioAttributes.Builder::class.java) { builder, _ ->
            whenever(builder.setUsage(any())).thenReturn(builder)
            whenever(builder.setContentType(any())).thenReturn(builder)
            whenever(builder.build()).thenReturn(audioAttributes)
        }
        whenever(audioManager.requestAudioFocus(any<AudioFocusRequest>()))
            .thenReturn(AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        underTest = IncomingCallRingtoneFacade(context = context, audioManager = audioManager)
    }

    @AfterEach
    fun tearDown() {
        ringtoneManager.close()
        focusRequestBuilders.close()
        audioAttributesBuilders.close()
    }

    @Test
    fun `test that play takes the audio focus and plays the ringtone in a loop`() {
        underTest.play(requestAudioFocus = true)

        inOrder(ringtone, audioManager) {
            verify(ringtone).audioAttributes = audioAttributes
            verify(ringtone).isLooping = true
            verify(audioManager).requestAudioFocus(focusRequest)
            verify(ringtone).play()
        }
    }

    @Test
    fun `test that play does not take the audio focus when it is not requested`() {
        underTest.play(requestAudioFocus = false)

        verify(ringtone).play()
        verify(audioManager, never()).requestAudioFocus(any())
    }

    @Test
    fun `test that play does nothing when the device has no ringtone`() {
        ringtoneManager.`when`<Ringtone?> { RingtoneManager.getRingtone(any(), anyOrNull()) }
            .thenReturn(null)

        underTest.play(requestAudioFocus = true)

        verifyNoInteractions(audioManager)
    }

    @Test
    fun `test that stop stops the ringtone and abandons the audio focus`() {
        underTest.play(requestAudioFocus = true)

        underTest.stop()

        verify(ringtone).stop()
        verify(audioManager).abandonAudioFocusRequest(focusRequest)
    }

    @Test
    fun `test that stop does not abandon the audio focus when the audio focus request fails`() {
        whenever(audioManager.requestAudioFocus(any<AudioFocusRequest>()))
            .thenReturn(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        underTest.play(requestAudioFocus = true)

        underTest.stop()

        verify(ringtone).play()
        verify(ringtone).stop()
        verify(audioManager, never()).abandonAudioFocusRequest(any())
    }

    @Test
    fun `test that stop does not abandon the audio focus when play did not take it`() {
        underTest.play(requestAudioFocus = false)

        underTest.stop()

        verify(ringtone).stop()
        verify(audioManager, never()).abandonAudioFocusRequest(any())
    }

    @Test
    fun `test that play stops the previous ringtone first`() {
        underTest.play(requestAudioFocus = true)

        underTest.play(requestAudioFocus = true)

        verify(ringtone, times(1)).stop()
        verify(audioManager, times(1)).abandonAudioFocusRequest(focusRequest)
        verify(ringtone, times(2)).play()
    }

    @Test
    fun `test that stop does nothing when the ringtone is not playing`() {
        underTest.stop()

        verifyNoInteractions(ringtone, audioManager)
    }
}
