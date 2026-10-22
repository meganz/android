package mega.privacy.android.data.repository.call

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import mega.privacy.android.data.gateway.call.CallSoundPlayerGateway
import mega.privacy.android.domain.entity.call.CallCue
import mega.privacy.android.domain.entity.call.CallTone
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.any
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CallSoundRepositoryImplTest {

    private lateinit var underTest: CallSoundRepositoryImpl

    private val callSoundPlayerGateway = mock<CallSoundPlayerGateway>()

    private lateinit var applicationScope: CoroutineScope

    @BeforeEach
    fun setUp() {
        reset(callSoundPlayerGateway)
        applicationScope = CoroutineScope(UnconfinedTestDispatcher())
        underTest = CallSoundRepositoryImpl(
            callSoundPlayerGateway = callSoundPlayerGateway,
            applicationScope = applicationScope,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @AfterEach
    fun tearDown() {
        applicationScope.cancel()
    }

    @Test
    fun `test that init does not use the player`() {
        verifyNoInteractions(callSoundPlayerGateway)
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(CallTone::class)
    fun `test that startTone plays the tone`(tone: CallTone) {
        underTest.startTone(tone)

        verify(callSoundPlayerGateway).playTone(tone)
    }

    @Test
    fun `test that startTone does not play the tone again when the tone is already started`() {
        underTest.startTone(CallTone.Ringback)
        underTest.startTone(CallTone.Ringback)

        verify(callSoundPlayerGateway, times(1)).playTone(CallTone.Ringback)
    }

    @Test
    fun `test that stopTone stops the tone when the tone is the only started tone`() {
        underTest.startTone(CallTone.Ringback)
        underTest.stopTone(CallTone.Ringback)

        inOrder(callSoundPlayerGateway) {
            verify(callSoundPlayerGateway).playTone(CallTone.Ringback)
            verify(callSoundPlayerGateway).stopTone()
        }
    }

    @Test
    fun `test that stopTone does nothing when no tone is started`() {
        underTest.stopTone(CallTone.Ringback)

        verifyNoInteractions(callSoundPlayerGateway)
    }

    @Test
    fun `test that stopTone does not stop another tone`() {
        underTest.startTone(CallTone.Ringback)
        underTest.stopTone(CallTone.CallWaiting)

        verify(callSoundPlayerGateway, never()).stopTone()
    }

    @Test
    fun `test that startTone replaces the ringback when the call waiting tone starts`() {
        underTest.startTone(CallTone.Ringback)
        underTest.startTone(CallTone.CallWaiting)

        inOrder(callSoundPlayerGateway) {
            verify(callSoundPlayerGateway).playTone(CallTone.Ringback)
            verify(callSoundPlayerGateway).playTone(CallTone.CallWaiting)
        }
    }

    @Test
    fun `test that startTone does not replace the call waiting tone when the ringback starts`() {
        underTest.startTone(CallTone.CallWaiting)
        underTest.startTone(CallTone.Ringback)

        verify(callSoundPlayerGateway).playTone(CallTone.CallWaiting)
        verify(callSoundPlayerGateway, never()).playTone(CallTone.Ringback)
    }

    @Test
    fun `test that stopTone plays the ringback again when the call waiting tone stops`() {
        underTest.startTone(CallTone.Ringback)
        underTest.startTone(CallTone.CallWaiting)
        underTest.stopTone(CallTone.CallWaiting)

        inOrder(callSoundPlayerGateway) {
            verify(callSoundPlayerGateway).playTone(CallTone.Ringback)
            verify(callSoundPlayerGateway).playTone(CallTone.CallWaiting)
            verify(callSoundPlayerGateway).playTone(CallTone.Ringback)
        }
        verify(callSoundPlayerGateway, never()).stopTone()
    }

    @Test
    fun `test that stopTone keeps the call waiting tone when the ringback stops`() {
        underTest.startTone(CallTone.Ringback)
        underTest.startTone(CallTone.CallWaiting)
        underTest.stopTone(CallTone.Ringback)

        verify(callSoundPlayerGateway, times(1)).playTone(CallTone.CallWaiting)
        verify(callSoundPlayerGateway, never()).stopTone()
    }

    @Test
    fun `test that startTone plays the next tone when the player fails`() {
        whenever(callSoundPlayerGateway.playTone(CallTone.Ringback))
            .thenThrow(IllegalStateException())

        underTest.startTone(CallTone.Ringback)
        underTest.startTone(CallTone.CallWaiting)

        verify(callSoundPlayerGateway).playTone(CallTone.CallWaiting)
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(CallCue::class)
    fun `test that playCue plays the cue`(cue: CallCue) {
        underTest.playCue(cue)

        verify(callSoundPlayerGateway).playCue(cue)
    }

    @Test
    fun `test that playCue plays the cues in the order of the calls`() {
        underTest.playCue(CallCue.ParticipantJoined)
        underTest.playCue(CallCue.ParticipantLeft)

        inOrder(callSoundPlayerGateway) {
            verify(callSoundPlayerGateway).playCue(CallCue.ParticipantJoined)
            verify(callSoundPlayerGateway).playCue(CallCue.ParticipantLeft)
        }
    }

    @Test
    fun `test that playCue does not change the tone`() {
        underTest.startTone(CallTone.Ringback)
        underTest.playCue(CallCue.Reconnecting)

        verify(callSoundPlayerGateway, times(1)).playTone(any())
        verify(callSoundPlayerGateway, never()).stopTone()
    }

    @Test
    fun `test that playCue plays the next cue when the player fails`() {
        whenever(callSoundPlayerGateway.playCue(CallCue.CallEnded))
            .thenThrow(IllegalStateException())

        underTest.playCue(CallCue.CallEnded)
        underTest.playCue(CallCue.ParticipantJoined)

        verify(callSoundPlayerGateway).playCue(CallCue.ParticipantJoined)
    }
}
