package mega.privacy.android.data.facade.call

import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.MockedConstruction
import org.mockito.Mockito.mockConstruction
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.never
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CallAudioModeFacadeTest {

    private lateinit var underTest: CallAudioModeFacade

    private val audioManager = mock<AudioManager>()
    private val focusRequest = mock<AudioFocusRequest>()
    private val audioAttributes = mock<AudioAttributes>()

    private lateinit var focusRequestBuilders: MockedConstruction<AudioFocusRequest.Builder>
    private lateinit var audioAttributesBuilders: MockedConstruction<AudioAttributes.Builder>

    @BeforeEach
    fun setUp() {
        reset(audioManager)
        focusRequestBuilders = mockConstruction(AudioFocusRequest.Builder::class.java) { builder, _ ->
            whenever(builder.setAudioAttributes(anyOrNull())).thenReturn(builder)
            whenever(builder.build()).thenReturn(focusRequest)
        }
        audioAttributesBuilders = mockConstruction(AudioAttributes.Builder::class.java) { builder, _ ->
            whenever(builder.setUsage(any())).thenReturn(builder)
            whenever(builder.setContentType(any())).thenReturn(builder)
            whenever(builder.build()).thenReturn(audioAttributes)
        }
        whenever(audioManager.mode).thenReturn(AudioManager.MODE_NORMAL)
        underTest = CallAudioModeFacade(audioManager = audioManager)
    }

    @AfterEach
    fun tearDown() {
        focusRequestBuilders.close()
        audioAttributesBuilders.close()
    }

    @Test
    fun `test that enterCommunicationMode requests audio focus and sets the communication mode`() {
        underTest.enterCommunicationMode()

        inOrder(audioManager) {
            verify(audioManager).requestAudioFocus(focusRequest)
            verify(audioManager).mode = AudioManager.MODE_IN_COMMUNICATION
        }
    }

    @Test
    fun `test that enterCommunicationMode builds a voice communication focus request`() {
        underTest.enterCommunicationMode()

        val attributesBuilder = audioAttributesBuilders.constructed().single()
        verify(attributesBuilder).setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
        verify(attributesBuilder).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        verify(focusRequestBuilders.constructed().single()).setAudioAttributes(audioAttributes)
    }

    @Test
    fun `test that enterCommunicationMode does nothing when communication mode is already active`() {
        underTest.enterCommunicationMode()
        reset(audioManager)

        underTest.enterCommunicationMode()

        verifyNoInteractions(audioManager)
    }

    @Test
    fun `test that exitCommunicationMode abandons audio focus and restores the previous mode`() {
        whenever(audioManager.mode).thenReturn(AudioManager.MODE_RINGTONE)
        underTest.enterCommunicationMode()

        underTest.exitCommunicationMode()

        inOrder(audioManager) {
            verify(audioManager).abandonAudioFocusRequest(focusRequest)
            verify(audioManager).mode = AudioManager.MODE_RINGTONE
        }
    }

    @Test
    fun `test that exitCommunicationMode does nothing when communication mode is not active`() {
        underTest.exitCommunicationMode()

        verifyNoInteractions(audioManager)
    }

    @Test
    fun `test that enterCommunicationMode works again after exitCommunicationMode`() {
        underTest.enterCommunicationMode()
        underTest.exitCommunicationMode()
        reset(audioManager)

        underTest.enterCommunicationMode()

        verify(audioManager).mode = AudioManager.MODE_IN_COMMUNICATION
    }

    @Test
    fun `test that enterCommunicationMode turns off the microphone mute when the microphone is muted`() {
        whenever(audioManager.isMicrophoneMute).thenReturn(true)

        underTest.enterCommunicationMode()

        verify(audioManager).isMicrophoneMute = false
    }

    @Test
    fun `test that enterCommunicationMode does not change the microphone mute when the microphone is not muted`() {
        whenever(audioManager.isMicrophoneMute).thenReturn(false)

        underTest.enterCommunicationMode()

        verify(audioManager, never()).isMicrophoneMute = any()
    }

    @Test
    fun `test that exitCommunicationMode turns the microphone mute on again when enterCommunicationMode turned it off`() {
        whenever(audioManager.isMicrophoneMute).thenReturn(true, false)
        underTest.enterCommunicationMode()

        underTest.exitCommunicationMode()

        verify(audioManager).isMicrophoneMute = true
    }

    @Test
    fun `test that exitCommunicationMode does not change the microphone mute when another component already muted it`() {
        whenever(audioManager.isMicrophoneMute).thenReturn(true, true)
        underTest.enterCommunicationMode()

        underTest.exitCommunicationMode()

        verify(audioManager, never()).isMicrophoneMute = true
    }

    @Test
    fun `test that exitCommunicationMode does not mute the microphone when enterCommunicationMode did not unmute it`() {
        whenever(audioManager.isMicrophoneMute).thenReturn(false)
        underTest.enterCommunicationMode()

        underTest.exitCommunicationMode()

        verify(audioManager, never()).isMicrophoneMute = any()
    }
}
