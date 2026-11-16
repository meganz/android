package mega.privacy.android.data.repository.call

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.call.IncomingCallAlertMode
import mega.privacy.android.data.gateway.call.IncomingCallAlertModeGateway
import mega.privacy.android.data.gateway.call.IncomingCallRingtoneGateway
import mega.privacy.android.data.gateway.call.IncomingCallSilenceTriggerGateway
import mega.privacy.android.data.gateway.call.IncomingCallVibrationGateway
import mega.privacy.android.domain.entity.call.CallTone
import mega.privacy.android.domain.repository.CallSoundRepository
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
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
class IncomingCallAlertRepositoryImplTest {

    private lateinit var underTest: IncomingCallAlertRepositoryImpl

    private val incomingCallAlertModeGateway = mock<IncomingCallAlertModeGateway>()
    private val incomingCallRingtoneGateway = mock<IncomingCallRingtoneGateway>()
    private val incomingCallVibrationGateway = mock<IncomingCallVibrationGateway>()
    private val incomingCallSilenceTriggerGateway = mock<IncomingCallSilenceTriggerGateway>()
    private val callSoundRepository = mock<CallSoundRepository>()

    private lateinit var applicationScope: CoroutineScope
    private lateinit var silenceTriggers: MutableSharedFlow<Unit>
    private lateinit var vibrationInterruptions: MutableSharedFlow<Unit>

    private val ringAndVibrate = IncomingCallAlertMode(
        playRingtone = true,
        playCallWaitingTone = false,
        vibrate = true,
        requestAudioFocus = true,
    )

    private val callWaiting = IncomingCallAlertMode(
        playRingtone = false,
        playCallWaitingTone = true,
        vibrate = false,
        requestAudioFocus = false,
    )

    @BeforeEach
    fun setUp() {
        reset(
            incomingCallAlertModeGateway,
            incomingCallRingtoneGateway,
            incomingCallVibrationGateway,
            incomingCallSilenceTriggerGateway,
            callSoundRepository,
        )
        silenceTriggers = MutableSharedFlow()
        vibrationInterruptions = MutableSharedFlow()
        whenever(incomingCallAlertModeGateway.getAlertMode()).thenReturn(ringAndVibrate)
        whenever(incomingCallSilenceTriggerGateway.monitorSilenceTriggers()).thenReturn(silenceTriggers)
        whenever(incomingCallVibrationGateway.monitorInterruptions()).thenReturn(vibrationInterruptions)
        applicationScope = CoroutineScope(UnconfinedTestDispatcher())
        underTest = IncomingCallAlertRepositoryImpl(
            incomingCallAlertModeGateway = incomingCallAlertModeGateway,
            incomingCallRingtoneGateway = incomingCallRingtoneGateway,
            incomingCallVibrationGateway = incomingCallVibrationGateway,
            incomingCallSilenceTriggerGateway = incomingCallSilenceTriggerGateway,
            callSoundRepository = callSoundRepository,
            applicationScope = applicationScope,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @AfterEach
    fun tearDown() {
        applicationScope.cancel()
    }

    @Test
    fun `test that startAlert plays the ringtone with audio focus and vibrates`() {
        underTest.startAlert(CHAT_ID)

        verify(incomingCallRingtoneGateway).play(requestAudioFocus = true)
        verify(incomingCallVibrationGateway).vibrate()
    }

    @Test
    fun `test that startAlert does not start the call-waiting tone when the ringtone plays`() {
        underTest.startAlert(CHAT_ID)

        verify(callSoundRepository, never()).startTone(any())
    }

    @Test
    fun `test that startAlert starts the call-waiting tone instead of the ringtone when the mode is call waiting`() {
        whenever(incomingCallAlertModeGateway.getAlertMode()).thenReturn(callWaiting)

        underTest.startAlert(CHAT_ID)

        verify(callSoundRepository).startTone(CallTone.CallWaiting)
        verify(incomingCallRingtoneGateway, never()).play(any())
        verify(incomingCallVibrationGateway, never()).vibrate()
    }

    @Test
    fun `test that silenceAlert stops the call-waiting tone when the mode is call waiting`() {
        whenever(incomingCallAlertModeGateway.getAlertMode()).thenReturn(callWaiting)
        underTest.startAlert(CHAT_ID)

        underTest.silenceAlert()

        verify(callSoundRepository).stopTone(CallTone.CallWaiting)
    }

    @Test
    fun `test that ignoreAlert stops the call-waiting tone when the mode is call waiting`() {
        whenever(incomingCallAlertModeGateway.getAlertMode()).thenReturn(callWaiting)
        underTest.startAlert(CHAT_ID)

        underTest.ignoreAlert(CHAT_ID)

        verify(callSoundRepository).stopTone(CallTone.CallWaiting)
    }

    @Test
    fun `test that stopAlert stops the call-waiting tone when the mode is call waiting`() {
        whenever(incomingCallAlertModeGateway.getAlertMode()).thenReturn(callWaiting)
        underTest.startAlert(CHAT_ID)

        underTest.stopAlert(CHAT_ID)

        verify(callSoundRepository).stopTone(CallTone.CallWaiting)
    }

    @Test
    fun `test that startAlert stops the call-waiting tone before it starts the alert of another chat`() {
        whenever(incomingCallAlertModeGateway.getAlertMode()).thenReturn(callWaiting)
        underTest.startAlert(CHAT_ID)

        underTest.startAlert(OTHER_CHAT_ID)

        inOrder(callSoundRepository) {
            verify(callSoundRepository).startTone(CallTone.CallWaiting)
            verify(callSoundRepository).stopTone(CallTone.CallWaiting)
            verify(callSoundRepository).startTone(CallTone.CallWaiting)
        }
    }

    @Test
    fun `test that startAlert does not stop the call-waiting tone when the alert continues`() {
        whenever(incomingCallAlertModeGateway.getAlertMode()).thenReturn(callWaiting)

        underTest.startAlert(CHAT_ID)

        verify(callSoundRepository, never()).stopTone(any())
    }

    @Test
    fun `test that startAlert only vibrates when the mode is vibrate`() {
        whenever(incomingCallAlertModeGateway.getAlertMode()).thenReturn(
            IncomingCallAlertMode(
                playRingtone = false,
                playCallWaitingTone = false,
                vibrate = true,
                requestAudioFocus = false,
            )
        )

        underTest.startAlert(CHAT_ID)

        verify(incomingCallRingtoneGateway, never()).play(any())
        verify(callSoundRepository, never()).startTone(any())
        verify(incomingCallVibrationGateway).vibrate()
    }

    @Test
    fun `test that startAlert does nothing when the mode is silent`() {
        whenever(incomingCallAlertModeGateway.getAlertMode()).thenReturn(
            IncomingCallAlertMode(
                playRingtone = false,
                playCallWaitingTone = false,
                vibrate = false,
                requestAudioFocus = false,
            )
        )

        underTest.startAlert(CHAT_ID)

        verify(incomingCallRingtoneGateway, never()).play(any())
        verify(callSoundRepository, never()).startTone(any())
        verify(incomingCallVibrationGateway, never()).vibrate()
        verifyNoInteractions(incomingCallSilenceTriggerGateway)
    }

    @Test
    fun `test that startAlert does not restart the alert when the same chat is alerting`() {
        underTest.startAlert(CHAT_ID)
        underTest.startAlert(CHAT_ID)

        verify(incomingCallRingtoneGateway, times(1)).play(any())
        verify(incomingCallRingtoneGateway, never()).stop()
    }

    @Test
    fun `test that startAlert stops the previous alert and starts again when another chat starts`() {
        underTest.startAlert(CHAT_ID)
        underTest.startAlert(OTHER_CHAT_ID)

        inOrder(incomingCallRingtoneGateway, incomingCallVibrationGateway) {
            verify(incomingCallRingtoneGateway).play(true)
            verify(incomingCallVibrationGateway).vibrate()
            verify(incomingCallRingtoneGateway).stop()
            verify(incomingCallVibrationGateway).cancel()
            verify(incomingCallRingtoneGateway).play(true)
            verify(incomingCallVibrationGateway).vibrate()
        }
    }

    @Test
    fun `test that silenceAlert stops the ringtone and the vibration`() {
        underTest.startAlert(CHAT_ID)

        underTest.silenceAlert()

        verify(incomingCallRingtoneGateway).stop()
        verify(incomingCallVibrationGateway).cancel()
    }

    @Test
    fun `test that startAlert does not restart the alert when the chat was silenced`() {
        underTest.startAlert(CHAT_ID)
        underTest.silenceAlert()

        underTest.startAlert(CHAT_ID)

        verify(incomingCallRingtoneGateway, times(1)).play(any())
    }

    @Test
    fun `test that silenceAlert does nothing when no alert is active`() {
        underTest.silenceAlert()

        verifyNoInteractions(incomingCallRingtoneGateway, incomingCallVibrationGateway)
    }

    @Test
    fun `test that a silence trigger stops the alert and keeps the chat silenced`() = runTest {
        underTest.startAlert(CHAT_ID)

        silenceTriggers.emit(Unit)
        underTest.startAlert(CHAT_ID)

        verify(incomingCallRingtoneGateway).stop()
        verify(incomingCallVibrationGateway).cancel()
        verify(incomingCallRingtoneGateway, times(1)).play(any())
    }

    @Test
    fun `test that startAlert vibrates again when the vibration is interrupted`() = runTest {
        underTest.startAlert(CHAT_ID)

        vibrationInterruptions.emit(Unit)

        verify(incomingCallVibrationGateway, times(2)).vibrate()
        verify(incomingCallVibrationGateway, never()).cancel()
    }

    @Test
    fun `test that startAlert keeps the ringtone when the vibration restart fails`() = runTest {
        whenever(incomingCallVibrationGateway.vibrate())
            .then { }
            .thenThrow(IllegalStateException())
        underTest.startAlert(CHAT_ID)

        vibrationInterruptions.emit(Unit)

        verify(incomingCallRingtoneGateway, never()).stop()
        assertThat(silenceTriggers.subscriptionCount.value).isEqualTo(1)
    }

    @Test
    fun `test that silenceAlert stops monitoring the vibration interruptions`() {
        underTest.startAlert(CHAT_ID)

        underTest.silenceAlert()

        assertThat(vibrationInterruptions.subscriptionCount.value).isEqualTo(0)
    }

    @Test
    fun `test that startAlert does not monitor the vibration interruptions when the mode does not vibrate`() {
        whenever(incomingCallAlertModeGateway.getAlertMode()).thenReturn(callWaiting)

        underTest.startAlert(CHAT_ID)

        verify(incomingCallVibrationGateway, never()).monitorInterruptions()
    }

    @Test
    fun `test that stopAlert stops the ringtone and the vibration`() {
        underTest.startAlert(CHAT_ID)

        underTest.stopAlert(CHAT_ID)

        verify(incomingCallRingtoneGateway).stop()
        verify(incomingCallVibrationGateway).cancel()
    }

    @Test
    fun `test that stopAlert does nothing when another chat is alerting`() {
        underTest.startAlert(CHAT_ID)

        underTest.stopAlert(OTHER_CHAT_ID)
        underTest.startAlert(CHAT_ID)

        verify(incomingCallRingtoneGateway, times(1)).play(any())
        verify(incomingCallRingtoneGateway, never()).stop()
        verify(incomingCallVibrationGateway, never()).cancel()
    }

    @Test
    fun `test that stopAlert keeps the chat silenced when another chat is silenced`() {
        underTest.startAlert(CHAT_ID)
        underTest.silenceAlert()

        underTest.stopAlert(OTHER_CHAT_ID)
        underTest.startAlert(CHAT_ID)

        verify(incomingCallRingtoneGateway, times(1)).play(any())
    }

    @Test
    fun `test that startAlert starts the alert again when the silenced chat was stopped`() {
        underTest.startAlert(CHAT_ID)
        underTest.silenceAlert()
        underTest.stopAlert(CHAT_ID)

        underTest.startAlert(CHAT_ID)

        verify(incomingCallRingtoneGateway, times(2)).play(any())
    }

    @Test
    fun `test that ignoreAlert stops the ringtone and the vibration when the chat is alerting`() {
        underTest.startAlert(CHAT_ID)

        underTest.ignoreAlert(CHAT_ID)

        verify(incomingCallRingtoneGateway).stop()
        verify(incomingCallVibrationGateway).cancel()
    }

    @Test
    fun `test that ignoreAlert does not stop the alert when another chat is alerting`() {
        underTest.startAlert(CHAT_ID)

        underTest.ignoreAlert(OTHER_CHAT_ID)

        verify(incomingCallRingtoneGateway, never()).stop()
        verify(incomingCallVibrationGateway, never()).cancel()
    }

    @Test
    fun `test that startAlert does not alert for an ignored chat until the chat is stopped`() {
        underTest.startAlert(CHAT_ID)
        underTest.ignoreAlert(CHAT_ID)

        underTest.startAlert(CHAT_ID)
        verify(incomingCallRingtoneGateway, times(1)).play(any())

        underTest.stopAlert(CHAT_ID)
        underTest.startAlert(CHAT_ID)
        verify(incomingCallRingtoneGateway, times(2)).play(any())
    }

    @Test
    fun `test that startAlert does not alert for an ignored chat after another chat alerted`() {
        underTest.ignoreAlert(CHAT_ID)
        underTest.startAlert(OTHER_CHAT_ID)
        underTest.stopAlert(OTHER_CHAT_ID)

        underTest.startAlert(CHAT_ID)

        verify(incomingCallRingtoneGateway, times(1)).play(any())
    }

    @Test
    fun `test that startAlert does not alert for a silenced chat after another chat alerted`() {
        underTest.startAlert(CHAT_ID)
        underTest.silenceAlert()
        underTest.startAlert(OTHER_CHAT_ID)

        underTest.startAlert(CHAT_ID)

        verify(incomingCallRingtoneGateway, times(2)).play(any())
    }

    @Test
    fun `test that startAlert alerts for a later call when the ringtone fails`() {
        whenever(incomingCallRingtoneGateway.play(any()))
            .thenThrow(IllegalStateException())
            .then { }
        underTest.startAlert(CHAT_ID)

        underTest.startAlert(OTHER_CHAT_ID)

        verify(incomingCallRingtoneGateway, times(2)).play(any())
        verify(incomingCallVibrationGateway, times(1)).vibrate()
    }

    @Test
    fun `test that startAlert alerts for a later call when getAlertMode fails`() {
        whenever(incomingCallAlertModeGateway.getAlertMode())
            .thenThrow(IllegalStateException())
            .thenReturn(ringAndVibrate)
        underTest.startAlert(CHAT_ID)

        underTest.startAlert(OTHER_CHAT_ID)

        verify(incomingCallRingtoneGateway, times(1)).play(requestAudioFocus = true)
        verify(incomingCallVibrationGateway, times(1)).vibrate()
    }

    private companion object {
        const val CHAT_ID = 1L
        const val OTHER_CHAT_ID = 2L
    }
}
