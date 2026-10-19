package mega.privacy.android.data.repository.call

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

    private lateinit var applicationScope: CoroutineScope
    private lateinit var silenceTriggers: MutableSharedFlow<Unit>

    private val ringAndVibrate =
        IncomingCallAlertMode(playRingtone = true, vibrate = true, requestAudioFocus = true)

    @BeforeEach
    fun setUp() {
        reset(
            incomingCallAlertModeGateway,
            incomingCallRingtoneGateway,
            incomingCallVibrationGateway,
            incomingCallSilenceTriggerGateway,
        )
        silenceTriggers = MutableSharedFlow()
        whenever(incomingCallAlertModeGateway.getAlertMode()).thenReturn(ringAndVibrate)
        whenever(incomingCallSilenceTriggerGateway.monitorSilenceTriggers()).thenReturn(silenceTriggers)
        applicationScope = CoroutineScope(UnconfinedTestDispatcher())
        underTest = IncomingCallAlertRepositoryImpl(
            incomingCallAlertModeGateway = incomingCallAlertModeGateway,
            incomingCallRingtoneGateway = incomingCallRingtoneGateway,
            incomingCallVibrationGateway = incomingCallVibrationGateway,
            incomingCallSilenceTriggerGateway = incomingCallSilenceTriggerGateway,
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
    fun `test that startAlert plays the ringtone without audio focus and does not vibrate when the mode is in call`() {
        whenever(incomingCallAlertModeGateway.getAlertMode()).thenReturn(
            IncomingCallAlertMode(playRingtone = true, vibrate = false, requestAudioFocus = false)
        )

        underTest.startAlert(CHAT_ID)

        verify(incomingCallRingtoneGateway).play(requestAudioFocus = false)
        verify(incomingCallVibrationGateway, never()).vibrate()
    }

    @Test
    fun `test that startAlert only vibrates when the mode is vibrate`() {
        whenever(incomingCallAlertModeGateway.getAlertMode()).thenReturn(
            IncomingCallAlertMode(playRingtone = false, vibrate = true, requestAudioFocus = false)
        )

        underTest.startAlert(CHAT_ID)

        verify(incomingCallRingtoneGateway, never()).play(any())
        verify(incomingCallVibrationGateway).vibrate()
    }

    @Test
    fun `test that startAlert does nothing when the mode is silent`() {
        whenever(incomingCallAlertModeGateway.getAlertMode()).thenReturn(
            IncomingCallAlertMode(playRingtone = false, vibrate = false, requestAudioFocus = false)
        )

        underTest.startAlert(CHAT_ID)

        verify(incomingCallRingtoneGateway, never()).play(any())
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
