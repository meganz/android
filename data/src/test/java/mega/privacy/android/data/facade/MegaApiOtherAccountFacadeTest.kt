package mega.privacy.android.data.facade

import com.google.common.truth.Truth.assertThat
import dagger.Lazy
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.data.gateway.preferences.AppPreferencesGateway
import mega.privacy.android.data.mapper.apiserver.ApiServerMapper
import mega.privacy.android.data.mapper.login.LoginExceptionMapper
import mega.privacy.android.data.preferences.API_SERVER
import mega.privacy.android.data.preferences.ApiServerPreference
import mega.privacy.android.domain.entity.account.AccountSession
import mega.privacy.android.domain.entity.apiserver.ApiServer
import mega.privacy.android.domain.exception.LoginLoggedOutFromOtherLocation
import mega.privacy.android.domain.exception.LoginUnknownStatus
import mega.privacy.android.domain.exception.LoginWrongEmailOrPassword
import mega.privacy.android.domain.exception.MegaException
import nz.mega.sdk.MegaApiAndroid
import nz.mega.sdk.MegaChatApi
import nz.mega.sdk.MegaChatApiAndroid
import nz.mega.sdk.MegaChatError
import nz.mega.sdk.MegaChatRequestListenerInterface
import nz.mega.sdk.MegaError
import nz.mega.sdk.MegaRequestListenerInterface
import nz.mega.sdk.MegaUser
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doNothing
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.concurrent.TimeoutException
import java.util.stream.Stream

@ExtendWith(CoroutineMainDispatcherExtension::class)
class MegaApiOtherAccountFacadeTest {

    private lateinit var underTest: MegaApiOtherAccountFacade

    private lateinit var megaApi: MegaApiAndroid
    private lateinit var megaChatApi: MegaChatApiAndroid
    private val appPreferencesGateway = mock<AppPreferencesGateway>()
    private var megaApiCreations = 0
    private var megaChatApiCreations = 0

    @BeforeEach
    fun setUp() {
        megaApi = mock()
        megaChatApi = mock()
        megaApiCreations = 0
        megaChatApiCreations = 0
        stubApiServer(ApiServer.Production)
        stubRequests(MegaError.API_OK)
        stubChatRequests(MegaChatError.ERROR_OK)
        whenever(megaChatApi.initState).thenReturn(MegaChatApi.INIT_NOT_DONE)
        whenever(megaChatApi.init(SESSION)).thenReturn(MegaChatApi.INIT_OFFLINE_SESSION)
        whenever(megaApi.myEmail).thenReturn(EMAIL)
        whenever(megaApi.dumpSession()).thenReturn(SESSION)
        val user = mock<MegaUser> { on { handle } doReturn HANDLE }
        whenever(megaApi.myUser).thenReturn(user)
        underTest = MegaApiOtherAccountFacade(
            megaApiOtherAccountLazy = Lazy { megaApiCreations++; megaApi },
            megaChatApiOtherAccountLazy = Lazy { megaChatApiCreations++; megaChatApi },
            apiServerPreference = ApiServerPreference(appPreferencesGateway, ApiServerMapper()),
            loginExceptionMapper = LoginExceptionMapper(),
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @Test
    fun `test that login returns the account session when the login succeeds`() = runTest {
        val result = underTest.login(EMAIL, PASSWORD, null)

        assertThat(result).isEqualTo(AccountSession(EMAIL, SESSION, HANDLE))
        inOrder(megaApi) {
            verify(megaApi).login(any(), any(), any<MegaRequestListenerInterface>())
            verify(megaApi).localLogout(any<MegaRequestListenerInterface>())
        }
    }

    @Test
    fun `test that login uses multiFactorAuthLogin when a pin is given`() = runTest {
        underTest.login(EMAIL, PASSWORD, PIN)

        verify(megaApi).multiFactorAuthLogin(
            any(), any(), any(), any<MegaRequestListenerInterface>()
        )
        verify(megaApi, never()).login(any(), any(), any<MegaRequestListenerInterface>())
    }

    @Test
    fun `test that login returns the given email when the SDK has no email`() = runTest {
        whenever(megaApi.myEmail).thenReturn(null)

        assertThat(underTest.login(EMAIL, PASSWORD, null).email).isEqualTo(EMAIL)
    }

    @Test
    fun `test that login throws the login exception and logs out locally when the login fails`() =
        runTest {
            stubLogin(MegaError.API_ENOENT)

            assertThrows<LoginWrongEmailOrPassword> { underTest.login(EMAIL, PASSWORD, null) }

            verify(megaApi).localLogout(any<MegaRequestListenerInterface>())
        }

    @Test
    fun `test that login throws LoginUnknownStatus named login when the error is unknown`() =
        runTest {
            stubLogin(MegaError.API_EINTERNAL)

            val exception = assertThrows<LoginUnknownStatus> {
                underTest.login(EMAIL, PASSWORD, null)
            }

            assertThat(exception.megaException.methodName).isEqualTo("login")
        }

    @Test
    fun `test that login throws IllegalStateException when the local logout fails`() = runTest {
        stubLocalLogout(MegaError.API_EACCESS)

        assertThrows<IllegalStateException> { underTest.login(EMAIL, PASSWORD, null) }
    }

    @Test
    fun `test that login throws TimeoutException and logs out locally when the request hangs`() =
        runTest {
            doNothing().whenever(megaApi).login(any(), any(), any<MegaRequestListenerInterface>())

            assertThrows<TimeoutException> { underTest.login(EMAIL, PASSWORD, null) }

            verify(megaApi).localLogout(any<MegaRequestListenerInterface>())
        }

    @Test
    fun `test that validateSession logs out locally when the session is valid`() = runTest {
        underTest.validateSession(SESSION)

        inOrder(megaApi) {
            verify(megaApi).fastLogin(any(), any<MegaRequestListenerInterface>())
            verify(megaApi).localLogout(any<MegaRequestListenerInterface>())
        }
    }

    @Test
    fun `test that validateSession throws LoginLoggedOutFromOtherLocation when it is rejected`() =
        runTest {
            stubFastLogin(MegaError.API_ESID)

            assertThrows<LoginLoggedOutFromOtherLocation> { underTest.validateSession(SESSION) }

            verify(megaApi).localLogout(any<MegaRequestListenerInterface>())
        }

    @Test
    fun `test that validateSession throws IllegalStateException when the local logout hangs`() =
        runTest {
            doNothing().whenever(megaApi).localLogout(any<MegaRequestListenerInterface>())

            assertThrows<IllegalStateException> { underTest.validateSession(SESSION) }
        }

    @Test
    fun `test that validateSession resets the instance first when the last local logout failed`() =
        runTest {
            stubLocalLogout(MegaError.API_EACCESS)
            assertThrows<IllegalStateException> { underTest.validateSession(SESSION) }
            stubLocalLogout(MegaError.API_OK)

            underTest.validateSession(SESSION)

            inOrder(megaApi) {
                verify(megaApi).fastLogin(any(), any<MegaRequestListenerInterface>())
                verify(megaApi, times(2)).localLogout(any<MegaRequestListenerInterface>())
                verify(megaApi).fastLogin(any(), any<MegaRequestListenerInterface>())
                verify(megaApi).localLogout(any<MegaRequestListenerInterface>())
            }
        }

    @Test
    fun `test that validateSession fails without its request when the instance cannot be reset`() =
        runTest {
            stubLocalLogout(MegaError.API_EACCESS)
            assertThrows<IllegalStateException> { underTest.validateSession(SESSION) }

            assertThrows<IllegalStateException> { underTest.validateSession(SESSION) }

            verify(megaApi, times(1)).fastLogin(any(), any<MegaRequestListenerInterface>())
        }

    @ParameterizedTest(name = "when the selected server is {0}")
    @MethodSource("provideKeyPinningByServer")
    fun `test that validateSession applies the selected API server before its request`(
        apiServer: ApiServer,
        supportsKeyPinning: Boolean,
    ) = runTest {
        stubApiServer(apiServer)

        underTest.validateSession(SESSION)

        inOrder(megaApi) {
            verify(megaApi).setPublicKeyPinning(supportsKeyPinning)
            verify(megaApi).changeApiUrl(apiServer.url, !supportsKeyPinning)
            verify(megaApi).fastLogin(any(), any<MegaRequestListenerInterface>())
        }
    }

    @Test
    fun `test that the SDK instance is not created when the facade is created`() {
        assertThat(megaApiCreations).isEqualTo(0)
        assertThat(megaChatApiCreations).isEqualTo(0)
    }

    @Test
    fun `test that login and validateSession do not create the chat engine`() = runTest {
        underTest.login(EMAIL, PASSWORD, null)
        underTest.validateSession(SESSION)

        assertThat(megaApiCreations).isGreaterThan(0)
        assertThat(megaChatApiCreations).isEqualTo(0)
    }

    @Test
    fun `test that logout logs out the chat engine and the SDK when the session is valid`() =
        runTest {
            underTest.logout(SESSION)

            inOrder(megaApi, megaChatApi) {
                verify(megaChatApi).init(SESSION)
                verify(megaApi).fastLogin(any(), any<MegaRequestListenerInterface>())
                verify(megaChatApi).logout(any<MegaChatRequestListenerInterface>())
                verify(megaApi).logout(any<MegaRequestListenerInterface>())
            }
            verify(megaApi, never()).localLogout(any<MegaRequestListenerInterface>())
        }

    @Test
    fun `test that logout logs out the chat engine locally when the session is already invalid`() =
        runTest {
            stubFastLogin(MegaError.API_ESID)

            underTest.logout(SESSION)

            verify(megaChatApi).localLogout(any<MegaChatRequestListenerInterface>())
            verify(megaChatApi, never()).logout(any<MegaChatRequestListenerInterface>())
            verify(megaApi, never()).logout(any<MegaRequestListenerInterface>())
        }

    @Test
    fun `test that logout skips the chat logout when the chat init fails`() = runTest {
        whenever(megaChatApi.init(SESSION)).thenReturn(MegaChatApi.INIT_ERROR)

        underTest.logout(SESSION)

        verify(megaChatApi, never()).logout(any<MegaChatRequestListenerInterface>())
        verify(megaApi).logout(any<MegaRequestListenerInterface>())
    }

    @Test
    fun `test that logout logs out the SDK when the chat logout fails`() = runTest {
        doAnswer { finishChatRequest(it.getArgument(0), MegaChatError.ERROR_ACCESS) }
            .whenever(megaChatApi).logout(any<MegaChatRequestListenerInterface>())

        underTest.logout(SESSION)

        verify(megaApi).logout(any<MegaRequestListenerInterface>())
    }

    @Test
    fun `test that logout logs out the SDK when the chat logout hangs`() = runTest {
        doNothing().whenever(megaChatApi).logout(any<MegaChatRequestListenerInterface>())

        underTest.logout(SESSION)

        verify(megaApi).logout(any<MegaRequestListenerInterface>())
    }

    @Test
    fun `test that logout throws TimeoutException and logs out locally when the SDK logout hangs`() =
        runTest {
            doNothing().whenever(megaApi).logout(any<MegaRequestListenerInterface>())

            assertThrows<TimeoutException> { underTest.logout(SESSION) }

            verify(megaChatApi).localLogout(any<MegaChatRequestListenerInterface>())
            verify(megaApi).localLogout(any<MegaRequestListenerInterface>())
        }

    @Test
    fun `test that logout succeeds when the SDK logout returns API_ESID`() = runTest {
        stubLogout(MegaError.API_ESID)

        underTest.logout(SESSION)

        verify(megaApi, never()).localLogout(any<MegaRequestListenerInterface>())
    }

    @Test
    fun `test that logout logs out both instances locally when the SDK logout fails`() = runTest {
        stubLogout(MegaError.API_EAGAIN)

        assertThrows<MegaException> { underTest.logout(SESSION) }

        verify(megaChatApi).localLogout(any<MegaChatRequestListenerInterface>())
        verify(megaApi).localLogout(any<MegaRequestListenerInterface>())
    }

    @Test
    fun `test that logout logs out both instances locally when the fast login fails`() = runTest {
        stubFastLogin(MegaError.API_EINTERNAL)

        assertThrows<LoginUnknownStatus> { underTest.logout(SESSION) }

        verify(megaChatApi).localLogout(any<MegaChatRequestListenerInterface>())
        verify(megaApi).localLogout(any<MegaRequestListenerInterface>())
        verify(megaApi, never()).logout(any<MegaRequestListenerInterface>())
    }

    @Test
    fun `test that logout logs out the chat engine locally first when it is still initialised`() =
        runTest {
            whenever(megaChatApi.initState).thenReturn(MegaChatApi.INIT_OFFLINE_SESSION)

            underTest.logout(SESSION)

            inOrder(megaChatApi) {
                verify(megaChatApi).localLogout(any<MegaChatRequestListenerInterface>())
                verify(megaChatApi).init(SESSION)
            }
        }

    @Test
    fun `test that logout fails without its request when the chat engine cannot be reset`() =
        runTest {
            whenever(megaChatApi.initState).thenReturn(MegaChatApi.INIT_OFFLINE_SESSION)
            doAnswer { finishChatRequest(it.getArgument(0), MegaChatError.ERROR_ACCESS) }
                .whenever(megaChatApi).localLogout(any<MegaChatRequestListenerInterface>())

            assertThrows<IllegalStateException> { underTest.logout(SESSION) }

            verify(megaChatApi, never()).init(any())
            verify(megaApi, never()).fastLogin(any(), any<MegaRequestListenerInterface>())
        }

    private fun stubApiServer(apiServer: ApiServer) {
        whenever(appPreferencesGateway.monitorInt(API_SERVER, ApiServer.Production.value))
            .thenReturn(flowOf(apiServer.value))
    }

    private fun stubRequests(errorCode: Int) {
        stubLogin(errorCode)
        stubFastLogin(errorCode)
        stubLocalLogout(errorCode)
        stubLogout(errorCode)
        doAnswer { finishRequest(it.getArgument(3), errorCode) }
            .whenever(megaApi)
            .multiFactorAuthLogin(any(), any(), any(), any<MegaRequestListenerInterface>())
    }

    private fun stubLogin(errorCode: Int) {
        doAnswer { finishRequest(it.getArgument(2), errorCode) }
            .whenever(megaApi).login(any(), any(), any<MegaRequestListenerInterface>())
    }

    private fun stubFastLogin(errorCode: Int) {
        doAnswer { finishRequest(it.getArgument(1), errorCode) }
            .whenever(megaApi).fastLogin(any(), any<MegaRequestListenerInterface>())
    }

    private fun stubLocalLogout(errorCode: Int) {
        doAnswer { finishRequest(it.getArgument(0), errorCode) }
            .whenever(megaApi).localLogout(any<MegaRequestListenerInterface>())
    }

    private fun stubLogout(errorCode: Int) {
        doAnswer { finishRequest(it.getArgument(0), errorCode) }
            .whenever(megaApi).logout(any<MegaRequestListenerInterface>())
    }

    private fun stubChatRequests(errorCode: Int) {
        doAnswer { finishChatRequest(it.getArgument(0), errorCode) }
            .whenever(megaChatApi).localLogout(any<MegaChatRequestListenerInterface>())
        doAnswer { finishChatRequest(it.getArgument(0), errorCode) }
            .whenever(megaChatApi).logout(any<MegaChatRequestListenerInterface>())
    }

    private fun finishRequest(listener: MegaRequestListenerInterface, code: Int) {
        val error = mock<MegaError> { on { errorCode } doReturn code }
        listener.onRequestFinish(megaApi, mock(), error)
    }

    private fun finishChatRequest(listener: MegaChatRequestListenerInterface, code: Int) {
        val error = mock<MegaChatError> { on { errorCode } doReturn code }
        listener.onRequestFinish(megaChatApi, mock(), error)
    }

    private companion object {
        const val EMAIL = "user@example.com"
        const val PASSWORD = "password"
        const val PIN = "123456"
        const val SESSION = "session"
        const val HANDLE = 111L

        @JvmStatic
        fun provideKeyPinningByServer(): Stream<Arguments> = Stream.of(
            Arguments.of(ApiServer.Production, true),
            Arguments.of(ApiServer.Staging, true),
            Arguments.of(ApiServer.Bt1444, false),
            Arguments.of(ApiServer.Sandbox3, false),
        )
    }
}
