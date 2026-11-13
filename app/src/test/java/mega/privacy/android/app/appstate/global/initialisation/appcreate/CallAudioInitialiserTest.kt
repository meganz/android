package mega.privacy.android.app.appstate.global.initialisation.appcreate

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.meeting.gateway.RTCAudioManagerGateway
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.call.MonitorCallAudioUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CallAudioInitialiserTest {

    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val monitorCallAudioUseCase = mock<MonitorCallAudioUseCase>()
    private val rtcAudioManagerGateway = mock<RTCAudioManagerGateway>()

    private var applicationScope: TestScope? = null
    private var ownerFailures = 0

    @BeforeEach
    fun resetMocks() {
        reset(getFeatureFlagValueUseCase, monitorCallAudioUseCase, rtcAudioManagerGateway)
        ownerFailures = 0
        // The owner never returns normally. The stub is set once, because a second stub calls
        // the first one, which waits for cancellation.
        monitorCallAudioUseCase.stub {
            onBlocking { invoke() } doSuspendableAnswer {
                if (ownerFailures > 0) {
                    ownerFailures--
                    throw RuntimeException("owner failed")
                }
                awaitCancellation()
            }
        }
    }

    @AfterEach
    fun cancelApplicationScope() {
        applicationScope?.cancel()
        applicationScope = null
    }

    @Test
    fun `test that invoke hands the call audio over and starts the owner when the flag is on`() =
        runTest {
            val scope = createApplicationScope()
            whenever(getFeatureFlagValueUseCase(ApiFeatures.CallAudioOwner)).thenReturn(true)
            val underTest = createUnderTest(scope)

            underTest()
            scope.runCurrent()

            inOrder(rtcAudioManagerGateway, monitorCallAudioUseCase) {
                verify(rtcAudioManagerGateway).handOverToCallAudioOwner()
                verify(monitorCallAudioUseCase).invoke()
            }
        }

    @Test
    fun `test that invoke does not start the owner when the flag is off`() = runTest {
        val scope = createApplicationScope()
        whenever(getFeatureFlagValueUseCase(ApiFeatures.CallAudioOwner)).thenReturn(false)
        val underTest = createUnderTest(scope)

        underTest()
        scope.runCurrent()

        verifyNoInteractions(rtcAudioManagerGateway, monitorCallAudioUseCase)
    }

    @Test
    fun `test that invoke does not start the owner when the flag read fails`() = runTest {
        val scope = createApplicationScope()
        whenever(getFeatureFlagValueUseCase(ApiFeatures.CallAudioOwner))
            .thenThrow(RuntimeException("flag failed"))
        val underTest = createUnderTest(scope)

        underTest()
        scope.runCurrent()

        verifyNoInteractions(rtcAudioManagerGateway, monitorCallAudioUseCase)
    }

    @Test
    fun `test that invoke does not read the flag before the application scope runs`() = runTest {
        val scope = createApplicationScope()
        val underTest = createUnderTest(scope)

        underTest()

        verifyNoInteractions(getFeatureFlagValueUseCase)
    }

    @Test
    fun `test that invoke starts the owner again after the restart delay when it fails`() =
        runTest {
            val scope = createApplicationScope()
            whenever(getFeatureFlagValueUseCase(ApiFeatures.CallAudioOwner)).thenReturn(true)
            ownerFailures = 1
            val underTest = createUnderTest(scope)

            underTest()
            scope.runCurrent()
            verify(monitorCallAudioUseCase).invoke()

            scope.advanceTimeBy(CallAudioInitialiser.RESTART_DELAY)
            scope.runCurrent()

            verify(monitorCallAudioUseCase, times(2)).invoke()
            verify(rtcAudioManagerGateway).handOverToCallAudioOwner()
        }

    private fun TestScope.createApplicationScope() =
        TestScope(StandardTestDispatcher(testScheduler)).also { applicationScope = it }

    private fun createUnderTest(scope: TestScope) = CallAudioInitialiser(
        getFeatureFlagValueUseCase = { getFeatureFlagValueUseCase },
        monitorCallAudioUseCase = { monitorCallAudioUseCase },
        rtcAudioManagerGateway = { rtcAudioManagerGateway },
        applicationScope = scope,
    )
}
