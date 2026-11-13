package mega.privacy.android.app.meeting.facade

import android.app.Application
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.main.megachat.AppRTCAudioManager
import mega.privacy.android.app.meeting.CallAudioRoutingController
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.domain.entity.call.CallAudioScenario
import mega.privacy.android.domain.usecase.call.SilenceIncomingCallAlertUseCase
import mega.privacy.android.domain.usecase.call.StartCallRingbackUseCase
import mega.privacy.android.domain.usecase.call.StopCallRingbackUseCase
import mega.privacy.android.domain.usecase.call.StopIncomingCallAlertUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.MockedConstruction
import org.mockito.Mockito.mockConstruction
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RTCAudioManagerFacadeTest {

    private lateinit var underTest: RTCAudioManagerFacade
    private lateinit var audioManagers: MockedConstruction<AppRTCAudioManager>

    private val application = mock<Application>()
    private val callAudioRoutingController = mock<CallAudioRoutingController>()
    private val silenceIncomingCallAlertUseCase = mock<SilenceIncomingCallAlertUseCase>()
    private val stopIncomingCallAlertUseCase = mock<StopIncomingCallAlertUseCase>()
    private val startCallRingbackUseCase = mock<StartCallRingbackUseCase>()
    private val stopCallRingbackUseCase = mock<StopCallRingbackUseCase>()

    @BeforeEach
    fun setUp() {
        reset(
            application,
            callAudioRoutingController,
            silenceIncomingCallAlertUseCase,
            stopIncomingCallAlertUseCase,
            startCallRingbackUseCase,
            stopCallRingbackUseCase,
        )
        audioManagers = mockConstruction(AppRTCAudioManager::class.java)
        underTest = RTCAudioManagerFacade(
            application = application,
            callAudioRoutingController = callAudioRoutingController,
            silenceIncomingCallAlertUseCase = silenceIncomingCallAlertUseCase,
            stopIncomingCallAlertUseCase = stopIncomingCallAlertUseCase,
            startCallRingbackUseCase = startCallRingbackUseCase,
            stopCallRingbackUseCase = stopCallRingbackUseCase,
            mainDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @AfterEach
    fun tearDown() {
        audioManagers.close()
    }

    @Test
    fun `test that createOrUpdateAudioManager starts the routing and the ringback for an outgoing call`() {
        underTest.createOrUpdateAudioManager(false, Constants.AUDIO_MANAGER_CALL_OUTGOING)

        verify(callAudioRoutingController).start(CallAudioScenario.AudioCall)
        verify(startCallRingbackUseCase).invoke()
        assertThat(underTest.audioManager).isNotNull()
    }

    @Test
    fun `test that removeRTCAudioManager stops the manager, the ringback and the routing`() {
        underTest.createOrUpdateAudioManager(true, Constants.AUDIO_MANAGER_CALL_IN_PROGRESS)
        val manager = audioManagers.constructed().single()

        underTest.removeRTCAudioManager()

        verify(manager).stop()
        verify(stopCallRingbackUseCase).invoke()
        verify(callAudioRoutingController).stop()
        assertThat(underTest.audioManager).isNull()
    }

    @Test
    fun `test that handOverToCallAudioOwner stops the manager and the ringback and waits for the routing to end`() =
        runTest {
            underTest.createOrUpdateAudioManager(false, Constants.AUDIO_MANAGER_CALL_OUTGOING)
            val manager = audioManagers.constructed().single()

            underTest.handOverToCallAudioOwner()

            verify(manager).stop()
            verify(stopCallRingbackUseCase).invoke()
            verify(callAudioRoutingController).stopAndJoin()
            verify(callAudioRoutingController, never()).stop()
            assertThat(underTest.audioManager).isNull()
        }

    @Test
    fun `test that createOrUpdateAudioManager does nothing after handOverToCallAudioOwner`() =
        runTest {
            underTest.handOverToCallAudioOwner()
            reset(callAudioRoutingController, stopCallRingbackUseCase)

            underTest.createOrUpdateAudioManager(false, Constants.AUDIO_MANAGER_CALL_OUTGOING)

            verifyNoInteractions(callAudioRoutingController, startCallRingbackUseCase)
            assertThat(audioManagers.constructed()).isEmpty()
            assertThat(underTest.audioManager).isNull()
        }

    @Test
    fun `test that removeRTCAudioManager, stopSounds and updateRTCAudioMangerTypeStatus do not stop the ringback after handOverToCallAudioOwner`() =
        runTest {
            underTest.handOverToCallAudioOwner()
            reset(callAudioRoutingController, stopCallRingbackUseCase)

            underTest.removeRTCAudioManager()
            underTest.stopSounds()
            underTest.updateRTCAudioMangerTypeStatus(Constants.AUDIO_MANAGER_CALL_IN_PROGRESS)

            verifyNoInteractions(callAudioRoutingController, stopCallRingbackUseCase)
        }

    @Test
    fun `test that stopIncomingCallAlert stops the alert after handOverToCallAudioOwner`() =
        runTest {
            underTest.handOverToCallAudioOwner()

            underTest.stopIncomingCallAlert(CHAT_ID)

            verify(stopIncomingCallAlertUseCase).invoke(CHAT_ID)
        }

    @Test
    fun `test that handOverToCallAudioOwner stops the legacy audio once when it is called again`() =
        runTest {
            underTest.handOverToCallAudioOwner()
            underTest.handOverToCallAudioOwner()

            verify(stopCallRingbackUseCase).invoke()
            verify(callAudioRoutingController, never()).start(any())
        }

    companion object {
        private const val CHAT_ID = 1L
    }
}
