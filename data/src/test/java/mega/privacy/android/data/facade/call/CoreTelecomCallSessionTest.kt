package mega.privacy.android.data.facade.call

import androidx.core.telecom.CallControlScope
import androidx.core.telecom.CallEndpointCompat
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import mega.privacy.android.data.gateway.call.SystemCallListener
import mega.privacy.android.data.mapper.call.CallEndpointTypeMapper
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.seconds

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CoreTelecomCallSessionTest {

    private lateinit var underTest: CoreTelecomCallSession

    private val listener = mock<SystemCallListener>()
    private val callControlScope = mock<CallControlScope>()

    private lateinit var isMuted: Channel<Boolean>
    private val addedAudioControls = mutableListOf<CoreTelecomCallAudioControl>()
    private val removedAudioControls = mutableListOf<CoreTelecomCallAudioControl>()

    @BeforeEach
    fun setUp() {
        reset(listener, callControlScope)
        addedAudioControls.clear()
        removedAudioControls.clear()
        isMuted = Channel(Channel.UNLIMITED)
        // core-telecom closes these channels only when the setup of the call fails, so the flows
        // never complete during a call.
        whenever(callControlScope.isMuted).thenReturn(isMuted.receiveAsFlow())
        whenever(callControlScope.currentCallEndpoint)
            .thenReturn(Channel<CallEndpointCompat>().receiveAsFlow())
        whenever(callControlScope.availableEndpoints)
            .thenReturn(Channel<List<CallEndpointCompat>>().receiveAsFlow())
        underTest = CoreTelecomCallSession(
            listener = listener,
            callEndpointTypeMapper = CallEndpointTypeMapper(),
            addAudioControl = { addedAudioControls.add(it) },
            removeAudioControl = { removedAudioControls.add(it) },
        )
    }

    @Test
    fun `test that start publishes the audio control`() = runTest {
        withCallScope {
            underTest.start(callControlScopeIn(it))

            assertThat(addedAudioControls).hasSize(1)
            underTest.end()
        }
    }

    @Test
    fun `test that end lets the call scope complete when the system disconnects the call`() =
        runTest {
            // CallsManager.addCall is a coroutineScope that waits for the coroutines that are
            // launched in its CallControlScope, so the call scope completes only when end
            // cancels the collectors.
            withTimeout(5.seconds) {
                withCallScope {
                    underTest.start(callControlScopeIn(it))
                    launch { underTest.end() }
                }
            }

            assertThat(removedAudioControls).containsExactlyElementsIn(addedAudioControls)
        }

    @Test
    fun `test that end removes the audio control only once when it is called again`() = runTest {
        withCallScope {
            underTest.start(callControlScopeIn(it))
            underTest.end()
            underTest.end()
        }

        assertThat(removedAudioControls).hasSize(1)
    }

    @Test
    fun `test that start does nothing when the call already ended`() = runTest {
        withCallScope {
            underTest.end()
            underTest.start(callControlScopeIn(it))
        }

        assertThat(addedAudioControls).isEmpty()
        assertThat(removedAudioControls).isEmpty()
    }

    @Test
    fun `test that start sends only the mute changes after the first value`() = runTest {
        withCallScope {
            underTest.start(callControlScopeIn(it))
            isMuted.send(false)
            isMuted.send(true)
            isMuted.send(true)
            isMuted.send(false)
            testScheduler.advanceUntilIdle()
            underTest.end()
        }

        verify(listener).onMuteChanged(true)
        verify(listener).onMuteChanged(false)
    }

    @Test
    fun `test that start sends no mute change when the mute state does not change`() = runTest {
        withCallScope {
            underTest.start(callControlScopeIn(it))
            isMuted.send(true)
            testScheduler.advanceUntilIdle()
            underTest.end()
        }

        verify(listener, never()).onMuteChanged(true)
    }

    private suspend fun withCallScope(block: suspend (CoroutineContext) -> Unit) =
        coroutineScope { block(coroutineContext) }

    private fun callControlScopeIn(context: CoroutineContext): CallControlScope {
        whenever(callControlScope.coroutineContext).thenReturn(context)
        return callControlScope
    }
}
