package mega.privacy.android.data.facade

import dagger.Lazy
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import mega.privacy.android.data.extensions.toException
import mega.privacy.android.data.gateway.api.MegaApiOtherAccountGateway
import mega.privacy.android.data.gateway.preferences.AppPreferencesGateway
import mega.privacy.android.data.listener.OptionalMegaChatRequestListenerInterface
import mega.privacy.android.data.listener.OptionalMegaRequestListenerInterface
import mega.privacy.android.data.mapper.apiserver.ApiServerMapper
import mega.privacy.android.data.mapper.login.LoginExceptionMapper
import mega.privacy.android.data.preferences.API_SERVER
import mega.privacy.android.data.qualifier.MegaApiOtherAccount
import mega.privacy.android.domain.entity.account.AccountSession
import mega.privacy.android.domain.entity.apiserver.ApiServer
import mega.privacy.android.domain.qualifier.IoDispatcher
import nz.mega.sdk.MegaApiAndroid
import nz.mega.sdk.MegaChatApi
import nz.mega.sdk.MegaChatApiAndroid
import nz.mega.sdk.MegaChatError
import nz.mega.sdk.MegaChatRequestListenerInterface
import nz.mega.sdk.MegaError
import nz.mega.sdk.MegaRequestListenerInterface
import timber.log.Timber
import java.util.concurrent.TimeoutException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.seconds

/**
 * [MegaApiOtherAccountGateway] that uses one more SDK instance, with the base path of the signed-in
 * instance. The instance and its chat engine are kept until the process ends, because the SDK has
 * no release method.
 */
@Singleton
internal class MegaApiOtherAccountFacade @Inject constructor(
    @MegaApiOtherAccount private val megaApiOtherAccountLazy: Lazy<MegaApiAndroid>,
    @MegaApiOtherAccount private val megaChatApiOtherAccountLazy: Lazy<MegaChatApiAndroid>,
    private val appPreferencesGateway: AppPreferencesGateway,
    private val apiServerMapper: ApiServerMapper,
    private val loginExceptionMapper: LoginExceptionMapper,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : MegaApiOtherAccountGateway {

    private val megaApi: MegaApiAndroid
        get() = megaApiOtherAccountLazy.get()

    // Created at the first `logout`, because only `logout` uses the chat engine.
    private val chatApi: MegaChatApiAndroid
        get() = megaChatApiOtherAccountLazy.get()

    private val mutex = Mutex()

    // True when the last local logout failed. The instance can then still be signed in, so the
    // next call must reset it first.
    private var resetPending = false

    override suspend fun login(email: String, password: String, pin: String?) =
        runThenLogOutLocally {
            val methodName = if (pin == null) "login" else "multiFactorAuthLogin"
            val error = awaitRequest {
                if (pin == null) {
                    megaApi.login(email, password, it)
                } else {
                    megaApi.multiFactorAuthLogin(email, password, pin, it)
                }
            }
            if (error.errorCode != MegaError.API_OK) throw loginExceptionMapper(error, methodName)
            AccountSession(
                email = megaApi.myEmail ?: email,
                session = megaApi.dumpSession(),
                myHandle = megaApi.myUser?.handle ?: -1L,
            )
        }

    // This instance has no global listeners, so a rejected session does not log out the app.
    override suspend fun validateSession(session: String) = runThenLogOutLocally {
        val error = awaitRequest { megaApi.fastLogin(session, it) }
        if (error.errorCode != MegaError.API_OK) throw loginExceptionMapper(error, "fastLogin")
    }

    override suspend fun logout(session: String) = runExclusive {
        try {
            removeSession(session)
        } catch (error: Throwable) {
            // The SDK instance and the chat engine log out locally, so that the session stays
            // valid on the server and `logout` can be called again.
            runCatching { logOutChatLocally() }.onFailure(error::addSuppressed)
            runCatching { logOutLocally() }.onFailure(error::addSuppressed)
            throw error
        }
    }

    private suspend fun removeSession(session: String) {
        // `init` keeps the session of an initialised chat engine, so it must log out locally first,
        // or the chat logout deletes the cache of the wrong session.
        if (chatApi.initState != MegaChatApi.INIT_NOT_DONE) {
            check(logOutChatLocally()) { "The chat engine is still initialised" }
        }
        // The chat engine deletes its cache only on its own logout, which needs init first.
        val chatInitState = chatApi.init(session)
        val loginError = withRequestTimeout { awaitRequest { megaApi.fastLogin(session, it) } }
        when (loginError.errorCode) {
            MegaError.API_OK -> Unit
            MegaError.API_ESID -> {
                // The SDK has logged out and removed its cache by itself. The chat engine must
                // still log out, because the next init fails while it is initialised.
                logOutChatLocally()
                return
            }

            else -> throw loginExceptionMapper(loginError, "fastLogin")
        }
        // init logs the chat engine out by itself when it returns INIT_ERROR.
        if (chatInitState != MegaChatApi.INIT_ERROR) {
            val chatError = withTimeoutOrNull(REQUEST_TIMEOUT) {
                awaitChatRequest { chatApi.logout(it) }
            }
            if (chatError?.errorCode != MegaChatError.ERROR_OK) {
                Timber.w("Chat logout failed: ${chatError?.errorCode}")
            }
        }
        val logoutError = withRequestTimeout { awaitRequest { megaApi.logout(it) } }
        // API_ESID: the server invalidated the session before this logout.
        val code = logoutError.errorCode
        if (code != MegaError.API_OK && code != MegaError.API_ESID) {
            throw logoutError.toException("logout")
        }
    }

    /**
     * Throws [TimeoutException] instead of a cancellation, so that a caller can tell a timeout
     * apart from its own cancellation.
     */
    private suspend fun <T : Any> withRequestTimeout(block: suspend () -> T): T =
        withTimeoutOrNull(REQUEST_TIMEOUT) { block() }
            ?: throw TimeoutException("The request did not finish in $REQUEST_TIMEOUT")

    /**
     * Runs [block] and then logs out locally. The local logout keeps the session valid on the
     * server, and it also cancels a request that timed out.
     *
     * @throws IllegalStateException When [block] succeeds but the local logout fails, because the
     * signed-in instance shares the cache and must not use the session of this instance.
     */
    private suspend fun <T : Any> runThenLogOutLocally(block: suspend () -> T): T =
        runExclusive {
            val result = runCatching { withRequestTimeout { block() } }
            val loggedOut = logOutLocally()
            result.getOrThrow().also {
                check(loggedOut) { "The instance is still signed in after a successful call" }
            }
        }

    // One call at a time, because the calls share the instance.
    private suspend fun <T> runExclusive(block: suspend () -> T): T =
        withContext(ioDispatcher) {
            mutex.withLock {
                if (resetPending) check(logOutLocally()) { "The instance could not be reset" }
                applyApiServer()
                block()
            }
        }

    /**
     * Applies the API server selected in the app, because a session is valid only on the server
     * that created it, and the selection can change between calls.
     */
    private suspend fun applyApiServer() {
        val apiServer = apiServerMapper(
            appPreferencesGateway.monitorInt(API_SERVER, ApiServer.Production.value).first()
        )
        // Same rule as UpdateApiServerUseCase.
        val supportsKeyPinning = apiServer != ApiServer.Sandbox3 && apiServer != ApiServer.Bt1444
        megaApi.setPublicKeyPinning(supportsKeyPinning)
        megaApi.changeApiUrl(apiServer.url, !supportsKeyPinning)
    }

    /**
     * @return False when the local logout fails, and then the next call resets the instance first.
     */
    private suspend fun logOutLocally(): Boolean = withContext(NonCancellable) {
        val error = withTimeoutOrNull(LOCAL_LOGOUT_TIMEOUT) {
            awaitRequest { megaApi.localLogout(it) }
        }
        resetPending = error?.errorCode != MegaError.API_OK
        if (resetPending) Timber.w("Local logout failed: ${error?.errorCode}")
        !resetPending
    }

    private suspend fun logOutChatLocally(): Boolean = withContext(NonCancellable) {
        val error = withTimeoutOrNull(LOCAL_LOGOUT_TIMEOUT) {
            awaitChatRequest { chatApi.localLogout(it) }
        }
        val loggedOut = error?.errorCode == MegaChatError.ERROR_OK
        if (!loggedOut) Timber.w("Chat local logout failed: ${error?.errorCode}")
        loggedOut
    }

    private suspend fun awaitRequest(
        request: (MegaRequestListenerInterface) -> Unit,
    ): MegaError = suspendCancellableCoroutine { continuation ->
        request(
            OptionalMegaRequestListenerInterface(
                onRequestFinish = { _, error -> continuation.resume(error) }
            )
        )
    }

    private suspend fun awaitChatRequest(
        request: (MegaChatRequestListenerInterface) -> Unit,
    ): MegaChatError = suspendCancellableCoroutine { continuation ->
        request(
            OptionalMegaChatRequestListenerInterface(
                onRequestFinish = { _, error -> continuation.resume(error) }
            )
        )
    }

    private companion object {
        // The SDK retries a request forever when it cannot send it, for example when the device
        // is offline, so every request needs a timeout.
        val REQUEST_TIMEOUT = 30.seconds
        val LOCAL_LOGOUT_TIMEOUT = 10.seconds
    }
}
