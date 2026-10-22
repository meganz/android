package mega.privacy.android.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import mega.privacy.android.data.gateway.api.MegaApiGateway
import nz.mega.sdk.MegaCancelToken
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Source of the SDK cancel tokens.
 *
 * [getOrCreateCancelToken] returns one shared token, for the flows that cancel the running work
 * from another component, such as the transfer start dialog. [withCallToken] gives one call a
 * token of its own, which only the coroutine of that call cancels. The SDK allows any number of
 * tokens, but one token must not be used by more than one operation at the same time.
 */
@Singleton
internal class CancelTokenProvider @Inject constructor(
    private val megaApiGateway: MegaApiGateway,
) {

    private var megaCancelToken: MegaCancelToken? = null
    private val mutex = Mutex()

    /**
     * Get the current cancel token or creates a new one if it doesn't exist or it's already cancelled
     * @return [MegaCancelToken] to be used for sdk calls, please don't cancel it directly, use [cancelCurrentToken]
     */
    suspend fun getOrCreateCancelToken(): MegaCancelToken =
        mutex.withLock {
            megaCancelToken?.takeIf {
                !it.isCancelled //should not be necessary, but we can't guarantee any direct cancellation of [MegaCancelToken]
            } ?: ((megaApiGateway.createCancelToken()).also {
                megaCancelToken = it
            })
        }

    /**
     * Runs [block] with a cancel token of its own, which no other caller can cancel.
     *
     * The token is cancelled when the calling coroutine is cancelled before [block] returns, so
     * that the SDK stops the call instead of completing a call whose result nobody reads. The
     * token is not cancelled after [block] returns, because each cancel makes the SDK iterate
     * over its whole transfer queue once.
     *
     * The SDK does not take ownership of the token and reads it until the call returns, so the
     * token must stay referenced for the whole call; the SDK can crash if the token is garbage
     * collected earlier.
     *
     * @param block the SDK call, which receives the token to pass to the SDK
     */
    suspend fun <T> withCallToken(block: suspend (MegaCancelToken) -> T): T = coroutineScope {
        val token = megaApiGateway.createCancelToken()
        val callJob = coroutineContext.job
        // The SDK call blocks its thread, so the cancel must come from another coroutine. The
        // watcher runs on Dispatchers.Unconfined so that the cancel runs on the cancelling thread
        // at once, and does not wait for a free worker of the call dispatcher, which the blocked
        // SDK calls can all occupy.
        val cancelOnCancellation = launch(Dispatchers.Unconfined) {
            try {
                awaitCancellation()
            } finally {
                if (callJob.isCancelled) token.cancel()
            }
        }
        try {
            block(token)
        } finally {
            // Joined so that the watcher checks callJob before a failure of block cancels it
            cancelOnCancellation.cancelAndJoin()
        }
    }

    /**
     * Cancel the current cancel token, if exists, and creates a new one
     * @return [MegaCancelToken] to be used for sdk calls, please don't cancel it directly, use [cancelCurrentToken]
     */
    suspend fun cancelAndCreateNewToken(): MegaCancelToken {
        cancelCurrentToken()
        return getOrCreateCancelToken()
    }

    /**
     * Cancel and invalidates the current cancel token, if exists
     */
    suspend fun cancelCurrentToken() {
        megaCancelToken?.cancel()
        invalidateCurrentToken()
    }

    /**
     * Invalidates the current token, it won't be accessible anymore but won't be cancelled
     */
    suspend fun invalidateCurrentToken() {
        mutex.withLock {
            megaCancelToken = null
        }
    }
}