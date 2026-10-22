package mega.privacy.android.data.repository

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import mega.privacy.android.data.gateway.api.MegaApiGateway
import nz.mega.sdk.MegaCancelToken
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class CancelTokenProviderTest {
    private val megaApiGateway: MegaApiGateway = mock()
    private val megaCancelToken = mock<MegaCancelToken>()

    private lateinit var underTest: CancelTokenProvider

    @BeforeAll
    fun setup() {
        underTest = CancelTokenProvider(megaApiGateway)
    }

    @BeforeEach
    fun reset() = runTest {
        reset(megaApiGateway, megaCancelToken)
        underTest.cancelCurrentToken()
    }

    @Test
    fun `test that api gateway is fetched to get the cancel token`() = runTest {
        underTest.getOrCreateCancelToken()
        verify(megaApiGateway).createCancelToken()

    }

    @Test
    fun `test that api gateway is not fetched again if the token is not cancelled between calls`() =
        runTest {
            stubTokenCreation()
            underTest.getOrCreateCancelToken()
            underTest.getOrCreateCancelToken()
            verify(megaApiGateway).createCancelToken()
        }

    @Test
    fun `test that api gateway is fetched again if the token is cancelled between calls`() =
        runTest {
            stubTokenCreation()
            underTest.getOrCreateCancelToken()
            underTest.cancelCurrentToken()
            underTest.getOrCreateCancelToken()
            verify(megaApiGateway, times(2)).createCancelToken()
        }

    @Test
    fun `test that api gateway is fetched again if the token is invalidated between calls`() =
        runTest {
            stubTokenCreation()
            underTest.getOrCreateCancelToken()
            underTest.invalidateCurrentToken()
            underTest.getOrCreateCancelToken()
            verify(megaApiGateway, times(2)).createCancelToken()
        }

    @Test
    fun `test that api gateway is fetched again if cancel and create new token is called`() =
        runTest {
            stubTokenCreation()
            underTest.getOrCreateCancelToken()
            underTest.cancelAndCreateNewToken()
            verify(megaApiGateway, times(2)).createCancelToken()
        }

    @Test
    fun `test that current token is cancelled when cancel current token is called`() = runTest {
        stubTokenCreation()
        underTest.getOrCreateCancelToken()
        underTest.cancelCurrentToken()
        verify(megaCancelToken).cancel()
    }

    @Test
    fun `test that current token is not cancelled twice when cancel current token is called twice`() =
        runTest {
            stubTokenCreation()
            underTest.getOrCreateCancelToken()
            underTest.cancelCurrentToken()
            underTest.cancelCurrentToken()
            verify(megaCancelToken).cancel()
        }

    @Test
    fun `test that withCallToken gives each call a new token`() = runTest {
        val first = mock<MegaCancelToken>()
        val second = mock<MegaCancelToken>()
        whenever(megaApiGateway.createCancelToken()).thenReturn(first, second)

        val tokens = listOf(
            underTest.withCallToken { it },
            underTest.withCallToken { it },
        )

        assertThat(tokens).containsExactly(first, second).inOrder()
    }

    @Test
    fun `test that withCallToken cancels its token when the calling coroutine is cancelled during the call`() =
        runTest {
            val callToken = mock<MegaCancelToken>()
            whenever(megaApiGateway.createCancelToken()).thenReturn(callToken)
            val callStarted = CompletableDeferred<Unit>()

            val call = launch {
                underTest.withCallToken {
                    callStarted.complete(Unit)
                    awaitCancellation()
                }
            }
            callStarted.await()
            call.cancelAndJoin()

            verify(callToken).cancel()
        }

    @Test
    fun `test that withCallToken cancels its token while the call blocks its thread`() = runTest {
        val cancelled = CountDownLatch(1)
        val callToken = mock<MegaCancelToken>()
        doAnswer { cancelled.countDown() }.whenever(callToken).cancel()
        whenever(megaApiGateway.createCancelToken()).thenReturn(callToken)
        val callStarted = CountDownLatch(1)

        val call = launch(Dispatchers.IO) {
            underTest.withCallToken {
                callStarted.countDown()
                // Blocks like an SDK call does, until its token is cancelled
                cancelled.await(BLOCKED_CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            }
        }
        withContext(Dispatchers.IO) {
            callStarted.await(BLOCKED_CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        }
        call.cancelAndJoin()

        assertThat(cancelled.count).isEqualTo(0)
    }

    @Test
    fun `test that withCallToken does not cancel its token after the call returns`() = runTest {
        val callToken = mock<MegaCancelToken>()
        whenever(megaApiGateway.createCancelToken()).thenReturn(callToken)

        val result = underTest.withCallToken { "result" }

        assertThat(result).isEqualTo("result")
        verify(callToken, never()).cancel()
    }

    @Test
    fun `test that withCallToken does not cancel its token after the call fails`() = runTest {
        val callToken = mock<MegaCancelToken>()
        whenever(megaApiGateway.createCancelToken()).thenReturn(callToken)

        val result = runCatching {
            underTest.withCallToken { throw IllegalStateException("call failed") }
        }

        assertThat(result.exceptionOrNull()).isInstanceOf(IllegalStateException::class.java)
        verify(callToken, never()).cancel()
    }

    @Test
    fun `test that cancelling the shared token does not cancel a call token`() = runTest {
        val sharedToken = mock<MegaCancelToken>()
        val callToken = mock<MegaCancelToken>()
        whenever(megaApiGateway.createCancelToken()).thenReturn(sharedToken, callToken)
        underTest.getOrCreateCancelToken()

        underTest.withCallToken { underTest.cancelCurrentToken() }

        verify(sharedToken).cancel()
        verify(callToken, never()).cancel()
    }

    @Test
    fun `test that withCallToken leaves the shared token as it was`() = runTest {
        val sharedToken = mock<MegaCancelToken>()
        val callToken = mock<MegaCancelToken>()
        whenever(megaApiGateway.createCancelToken()).thenReturn(sharedToken, callToken)
        val shared = underTest.getOrCreateCancelToken()

        underTest.withCallToken { }

        assertThat(underTest.getOrCreateCancelToken()).isSameInstanceAs(shared)
    }

    @Test
    fun `test that withCallToken cancels its token when no worker of the call dispatcher is free`() =
        runTest {
            val cancelled = CountDownLatch(1)
            val callToken = mock<MegaCancelToken>()
            doAnswer { cancelled.countDown() }.whenever(callToken).cancel()
            whenever(megaApiGateway.createCancelToken()).thenReturn(callToken)
            val callStarted = CountDownLatch(1)
            val singleWorker = Dispatchers.IO.limitedParallelism(1)

            val call = launch(singleWorker) {
                underTest.withCallToken {
                    callStarted.countDown()
                    cancelled.await(BLOCKED_CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                }
            }
            withContext(Dispatchers.IO) {
                callStarted.await(BLOCKED_CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            }
            call.cancelAndJoin()

            verify(callToken).cancel()
        }

    private fun stubTokenCreation() {
        whenever(megaApiGateway.createCancelToken()).thenReturn(megaCancelToken)
    }

    private companion object {
        const val BLOCKED_CALL_TIMEOUT_SECONDS = 5L
    }
}
