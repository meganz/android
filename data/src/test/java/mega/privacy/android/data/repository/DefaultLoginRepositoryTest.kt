package mega.privacy.android.data.repository

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import mega.privacy.android.data.facade.security.SetLogoutFlagWrapper
import mega.privacy.android.data.gateway.AppEventGateway
import mega.privacy.android.data.gateway.api.MegaApiFolderGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.gateway.api.MegaChatApiGateway
import mega.privacy.android.data.gateway.preferences.CredentialsPreferencesGateway
import mega.privacy.android.data.gateway.preferences.LogoutCleanupPreferencesGateway
import mega.privacy.android.data.listener.OptionalMegaRequestListenerInterface
import mega.privacy.android.data.mapper.login.FetchNodesUpdateMapper
import mega.privacy.android.data.mapper.login.LoginExceptionMapper
import mega.privacy.android.data.mapper.login.TemporaryWaitingErrorMapper
import mega.privacy.android.domain.entity.Progress
import mega.privacy.android.domain.entity.login.FetchNodesUpdate
import mega.privacy.android.domain.entity.login.LoginStatus
import mega.privacy.android.domain.entity.login.TemporaryWaitingError
import mega.privacy.android.domain.exception.ChatLoggingOutException
import mega.privacy.android.domain.exception.ChatNotInitializedErrorStatus
import mega.privacy.android.domain.exception.ChatNotInitializedUnknownStatus
import mega.privacy.android.domain.exception.LoginBlockedAccount
import mega.privacy.android.domain.exception.LoginLoggedOutFromOtherLocation
import mega.privacy.android.domain.exception.LoginMultiFactorAuthRequired
import mega.privacy.android.domain.exception.LoginRequireValidation
import mega.privacy.android.domain.exception.LoginTooManyAttempts
import mega.privacy.android.domain.exception.LoginUnknownStatus
import mega.privacy.android.domain.exception.LoginWrongEmailOrPassword
import mega.privacy.android.domain.exception.LoginWrongMultiFactorAuth
import mega.privacy.android.domain.exception.account.CreateAccountException
import mega.privacy.android.domain.exception.login.FetchNodesBlockedAccount
import mega.privacy.android.domain.exception.login.FetchNodesErrorAccess
import mega.privacy.android.domain.exception.login.FetchNodesUnknownStatus
import nz.mega.sdk.MegaApiJava
import nz.mega.sdk.MegaChatApi
import nz.mega.sdk.MegaChatError
import nz.mega.sdk.MegaChatRequest
import nz.mega.sdk.MegaChatRequestListenerInterface
import nz.mega.sdk.MegaError
import nz.mega.sdk.MegaRequest
import nz.mega.sdk.MegaRequestListenerInterface
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.never
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultLoginRepositoryTest {

    private lateinit var underTest: DefaultLoginRepository

    private val megaApiGateway = mock<MegaApiGateway>()
    private val megaApiFolderGateway = mock<MegaApiFolderGateway>()
    private val megaChatApiGateway = mock<MegaChatApiGateway>()
    private val appEventGateway = mock<AppEventGateway>()
    private val fetchNodesUpdateMapper = mock<FetchNodesUpdateMapper>()
    private val temporaryWaitingErrorMapper = mock<TemporaryWaitingErrorMapper>()
    private val setLogoutFlagWrapper = mock<SetLogoutFlagWrapper>()
    private val credentialsPreferencesGateway = mock<CredentialsPreferencesGateway>()
    private val logoutCleanupPreferencesGateway = mock<LogoutCleanupPreferencesGateway>()
    private val testScope = CoroutineScope(UnconfinedTestDispatcher())

    private val email = "test@email.com"
    private val password = "testPassword"
    private val pin2F = "123456"
    private val session = "k251rn435k"

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        underTest = DefaultLoginRepository(
            megaApiGateway = megaApiGateway,
            megaApiFolderGateway = megaApiFolderGateway,
            megaChatApiGateway = megaChatApiGateway,
            ioDispatcher = UnconfinedTestDispatcher(),
            appEventGateway = appEventGateway,
            fetchNodesUpdateMapper = fetchNodesUpdateMapper,
            temporaryWaitingErrorMapper = temporaryWaitingErrorMapper,
            applicationScope = testScope,
            setLogoutFlagWrapper = setLogoutFlagWrapper,
            credentialsPreferencesGateway = { credentialsPreferencesGateway },
            logoutCleanupPreferencesGateway = logoutCleanupPreferencesGateway,
            loginExceptionMapper = LoginExceptionMapper(),
        )
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `test that initMega throws ChatNotInitializedException when megaChat init state is INIT_NOT_DONE and init result is INIT_ERROR`() =
        runTest {
            whenever(megaChatApiGateway.initState).thenReturn(MegaChatApi.INIT_NOT_DONE)
            whenever(megaChatApiGateway.init(any())).thenReturn(MegaChatApi.INIT_ERROR)

            assertThrows<ChatNotInitializedErrorStatus> { underTest.initMegaChat("session_id") }
        }

    @Test
    fun `test that initMega throws ChatNotInitializedException when megaChat init state is INIT_ERROR and init result is INIT_ERROR`() =
        runTest {
            whenever(megaChatApiGateway.initState).thenReturn(MegaChatApi.INIT_ERROR)
            whenever(megaChatApiGateway.init(any())).thenReturn(MegaChatApi.INIT_ERROR)

            assertThrows<ChatNotInitializedErrorStatus> { underTest.initMegaChat("session_id") }
        }


    @Test
    fun `test that initMega throws ChatNotInitializedException when megaChat initState is INIT_TERMINATED`() =
        runTest {
            whenever(megaChatApiGateway.initState).thenReturn(MegaChatApi.INIT_TERMINATED)
            assertThrows<ChatLoggingOutException> { underTest.initMegaChat("session_id") }
        }

    @Test
    fun `test that MegaChatApiGateway init is invoked when megaChat initState is INIT_NOT_DONE`() =
        runTest {
            whenever(megaChatApiGateway.initState).thenReturn(MegaChatApi.INIT_NOT_DONE)
            val sessionId = "session_id"
            underTest.initMegaChat(sessionId)
            verify(megaChatApiGateway).init(sessionId)
        }

    @Test
    fun `test that AppEventGateway is invoked when broadcastLogout is launched`() = runTest {
        underTest.broadcastLogout()
        verify(appEventGateway).broadcastLogout()
    }

    @Test
    fun `test that AppEventGateway is invoked when monitorLogout is received`() = runTest {
        underTest.monitorLogout()
        verify(appEventGateway).monitorLogout()
    }

    @Test
    fun `test that initMegaChat without session throws ChatNotInitializedException ErrorStatus when megaChat init state is INIT_NOT_DONE and init result is INIT_ERROR`() =
        runTest {
            whenever(megaChatApiGateway.initState).thenReturn(MegaChatApi.INIT_NOT_DONE)
            whenever(megaChatApiGateway.init(null)).thenReturn(MegaChatApi.INIT_ERROR)

            assertThrows<ChatNotInitializedErrorStatus> { underTest.initMegaChat() }

        }

    @Test
    fun `test that initMegaChat without session throws ChatNotInitializedException ErrorStatus when megaChat init state is INIT_ERROR and init result is INIT_ERROR`() =
        runTest {
            whenever(megaChatApiGateway.initState).thenReturn(MegaChatApi.INIT_NOT_DONE)
            whenever(megaChatApiGateway.init(null)).thenReturn(MegaChatApi.INIT_ERROR)

            assertThrows<ChatNotInitializedErrorStatus> { underTest.initMegaChat() }
        }

    @Test
    fun `test that initMegaChat without session throws ChatNotInitializedException UnknownStatus when megaChat init state is INIT_NOT_DONE and init result is INIT_NOT_DONE`() =
        runTest {
            whenever(megaChatApiGateway.initState).thenReturn(MegaChatApi.INIT_NOT_DONE)
            whenever(megaChatApiGateway.init(null)).thenReturn(MegaChatApi.INIT_NOT_DONE)

            assertThrows<ChatNotInitializedUnknownStatus> { underTest.initMegaChat() }
        }

    @Test
    fun `test that initMegaChat without session finish with success when megaChat initState is INIT_NOT_DONE and init result is INIT_WAITING_NEW_SESSION`() =
        runTest {
            whenever(megaChatApiGateway.initState).thenReturn(MegaChatApi.INIT_NOT_DONE)
            whenever(megaChatApiGateway.init(null)).thenReturn(MegaChatApi.INIT_WAITING_NEW_SESSION)

            underTest.initMegaChat()
            verify(megaChatApiGateway).init(null)
        }

    @Test
    fun `test that login returns LoginStarted if the request starts`() = runTest {
        val listenerCaptor = argumentCaptor<OptionalMegaRequestListenerInterface>()

        underTest.login(email, password).test {
            verify(megaApiGateway).login(any(), any(), listenerCaptor.capture())
            val listener = listenerCaptor.firstValue
            listener.onRequestStart(mock(), mock())
            assertThat(awaitItem()).isEqualTo(LoginStatus.LoginStarted)
        }
    }

    @Test
    fun `test that login returns LoginSucceed if the request finishes with success`() = runTest {
        val listenerCaptor = argumentCaptor<OptionalMegaRequestListenerInterface>()
        val error = mock<MegaError> { on { errorCode }.thenReturn(MegaError.API_OK) }

        underTest.login(email, password).test {
            verify(megaApiGateway).login(any(), any(), listenerCaptor.capture())
            val listener = listenerCaptor.firstValue
            listener.onRequestFinish(mock(), mock(), error)
            val value = verify(megaApiGateway).getAccountAuth()
            verify(megaApiFolderGateway).setAccountAuth(value)
            assertThat(awaitItem()).isEqualTo(LoginStatus.LoginSucceed)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that login returns LoginMultiFactorAuthRequired if the request fails with API_EMFAREQUIRED`() =
        runTest {
            whenever(megaApiGateway.login(any(), any(), any())).thenAnswer {
                (it.arguments[2] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(MegaError.API_EMFAREQUIRED) }
                )
            }

            underTest.login(email, password).test {
                assertThat(awaitError()).isInstanceOf(LoginMultiFactorAuthRequired::class.java)
            }
        }

    @Test
    fun `test that login returns LoginLoggedOutFromOtherLocation if the request fails with API_ESID`() =
        runTest {
            whenever(megaApiGateway.login(any(), any(), any())).thenAnswer {
                (it.arguments[2] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(MegaError.API_ESID) }
                )
            }

            underTest.login(email, password).test {
                assertThat(awaitError()).isInstanceOf(LoginLoggedOutFromOtherLocation::class.java)
            }
        }

    @Test
    fun `test that login returns LoginWrongEmailOrPassword if the request fails with API_ENOENT`() =
        runTest {
            whenever(megaApiGateway.login(any(), any(), any())).thenAnswer {
                (it.arguments[2] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(MegaError.API_ENOENT) }
                )
            }

            underTest.login(email, password).test {
                assertThat(awaitError()).isInstanceOf(LoginWrongEmailOrPassword::class.java)
            }
        }

    @Test
    fun `test that login returns LoginTooManyAttempts if the request fails with API_ETOOMANY`() =
        runTest {
            whenever(megaApiGateway.login(any(), any(), any())).thenAnswer {
                (it.arguments[2] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(MegaError.API_ETOOMANY) }
                )
            }

            underTest.login(email, password).test {
                assertThat(awaitError()).isInstanceOf(LoginTooManyAttempts::class.java)
            }
        }

    @Test
    fun `test that login returns LoginRequireValidation if the request fails with API_EINCOMPLETE`() =
        runTest {
            whenever(megaApiGateway.login(any(), any(), any())).thenAnswer {
                (it.arguments[2] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(MegaError.API_EINCOMPLETE) }
                )
            }

            underTest.login(email, password).test {
                assertThat(awaitError()).isInstanceOf(LoginRequireValidation::class.java)
            }
        }

    @Test
    fun `test that login returns LoginBlockedAccount if the request fails with API_EBLOCKED`() =
        runTest {
            whenever(megaApiGateway.login(any(), any(), any())).thenAnswer {
                (it.arguments[2] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(MegaError.API_EBLOCKED) }
                )
            }

            underTest.login(email, password).test {
                assertThat(awaitError()).isInstanceOf(LoginBlockedAccount::class.java)
            }
        }

    @Test
    fun `test that login returns LoginUnknownStatus if the request fails with non contemplated error`() =
        runTest {
            whenever(megaApiGateway.login(any(), any(), any())).thenAnswer {
                (it.arguments[2] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(MegaError.LOCAL_ENOSPC) }
                )
            }

            underTest.login(email, password).test {
                assertThat(awaitError()).isInstanceOf(LoginUnknownStatus::class.java)
            }
        }

    @Test
    fun `test that login with 2FA returns LoginStarted if the request starts`() = runTest {
        val listenerCaptor = argumentCaptor<OptionalMegaRequestListenerInterface>()

        underTest.multiFactorAuthLogin(email, password, pin2F).test {
            verify(megaApiGateway)
                .multiFactorAuthLogin(any(), any(), any(), listenerCaptor.capture())
            val listener = listenerCaptor.firstValue
            listener.onRequestStart(mock(), mock())
            assertThat(awaitItem()).isEqualTo(LoginStatus.LoginStarted)
        }
    }

    @Test
    fun `test that login with 2FA returns LoginSucceed if the request finishes with success`() =
        runTest {
            val listenerCaptor = argumentCaptor<OptionalMegaRequestListenerInterface>()
            val error = mock<MegaError> { on { errorCode }.thenReturn(MegaError.API_OK) }

            underTest.multiFactorAuthLogin(email, password, pin2F).test {
                verify(megaApiGateway)
                    .multiFactorAuthLogin(any(), any(), any(), listenerCaptor.capture())
                val listener = listenerCaptor.firstValue
                listener.onRequestFinish(mock(), mock(), error)
                val value = verify(megaApiGateway).getAccountAuth()
                verify(megaApiFolderGateway).setAccountAuth(value)
                assertThat(awaitItem()).isEqualTo(LoginStatus.LoginSucceed)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that login with 2FA returns LoginWrongMultiFactorAuth if the request fails with API_EFAILED`() =
        runTest {
            whenever(megaApiGateway.multiFactorAuthLogin(any(), any(), any(), any())).thenAnswer {
                (it.arguments[3] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(MegaError.API_EFAILED) }
                )
            }

            underTest.multiFactorAuthLogin(email, password, pin2F).test {
                assertThat(awaitError()).isInstanceOf(LoginWrongMultiFactorAuth::class.java)
            }
        }

    @Test
    fun `test that login with 2FA returns LoginWrongMultiFactorAuth if the request fails with API_EEXPIRED`() =
        runTest {
            whenever(megaApiGateway.multiFactorAuthLogin(any(), any(), any(), any())).thenAnswer {
                (it.arguments[3] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(MegaError.API_EEXPIRED) }
                )
            }

            underTest.multiFactorAuthLogin(email, password, pin2F).test {
                assertThat(awaitError()).isInstanceOf(LoginWrongMultiFactorAuth::class.java)
            }
        }

    @Test
    fun `test that login with 2FA returns LoginLoggedOutFromOtherLocation if the request fails with API_ESID`() =
        runTest {
            whenever(megaApiGateway.multiFactorAuthLogin(any(), any(), any(), any())).thenAnswer {
                (it.arguments[3] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(MegaError.API_ESID) }
                )
            }

            underTest.multiFactorAuthLogin(email, password, pin2F).test {
                assertThat(awaitError()).isInstanceOf(LoginLoggedOutFromOtherLocation::class.java)
            }
        }

    @Test
    fun `test that login with 2FA returns LoginTooManyAttempts if the request fails with API_ETOOMANY`() =
        runTest {
            whenever(megaApiGateway.multiFactorAuthLogin(any(), any(), any(), any())).thenAnswer {
                (it.arguments[3] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(MegaError.API_ETOOMANY) }
                )
            }

            underTest.multiFactorAuthLogin(email, password, pin2F).test {
                assertThat(awaitError()).isInstanceOf(LoginTooManyAttempts::class.java)
            }
        }

    @Test
    fun `test that login with 2FA returns LoginRequireValidation if the request fails with API_EINCOMPLETE`() =
        runTest {
            whenever(megaApiGateway.multiFactorAuthLogin(any(), any(), any(), any())).thenAnswer {
                (it.arguments[3] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(MegaError.API_EINCOMPLETE) }
                )
            }

            underTest.multiFactorAuthLogin(email, password, pin2F).test {
                assertThat(awaitError()).isInstanceOf(LoginRequireValidation::class.java)
            }
        }

    @Test
    fun `test that login with 2FA returns LoginBlockedAccount if the request fails with API_EBLOCKED`() =
        runTest {
            whenever(megaApiGateway.multiFactorAuthLogin(any(), any(), any(), any())).thenAnswer {
                (it.arguments[3] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(MegaError.API_EBLOCKED) }
                )
            }

            underTest.multiFactorAuthLogin(email, password, pin2F).test {
                assertThat(awaitError()).isInstanceOf(LoginBlockedAccount::class.java)
            }
        }

    @Test
    fun `test that login with 2FA returns LoginUnknownStatus if the request fails with non contemplated error`() =
        runTest {
            whenever(megaApiGateway.multiFactorAuthLogin(any(), any(), any(), any())).thenAnswer {
                (it.arguments[3] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(MegaError.LOCAL_ENOSPC) }
                )
            }

            underTest.multiFactorAuthLogin(email, password, pin2F).test {
                assertThat(awaitError()).isInstanceOf(LoginUnknownStatus::class.java)
            }
        }

    @Test
    fun `test that fast login flow returns LoginStarted if the request starts`() = runTest {
        val listenerCaptor = argumentCaptor<OptionalMegaRequestListenerInterface>()

        underTest.fastLoginFlow(session).test {
            verify(megaApiGateway).fastLogin(any(), listenerCaptor.capture())
            val listener = listenerCaptor.firstValue
            listener.onRequestStart(mock(), mock())
            assertThat(awaitItem()).isEqualTo(LoginStatus.LoginStarted)
        }
    }

    @Test
    fun `test that fast login flow returns LoginSucceed if the request finishes with success`() =
        runTest {
            val listenerCaptor = argumentCaptor<OptionalMegaRequestListenerInterface>()
            val error = mock<MegaError> { on { errorCode }.thenReturn(MegaError.API_OK) }

            underTest.fastLoginFlow(session).test {
                verify(megaApiGateway).fastLogin(any(), listenerCaptor.capture())
                val listener = listenerCaptor.firstValue
                listener.onRequestFinish(mock(), mock(), error)
                val value = verify(megaApiGateway).getAccountAuth()
                verify(megaApiFolderGateway).setAccountAuth(value)
                assertThat(awaitItem()).isEqualTo(LoginStatus.LoginSucceed)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that fast login flow returns LoginResumed when the request is updated`() =
        runTest {
            val listenerCaptor = argumentCaptor<OptionalMegaRequestListenerInterface>()
            underTest.fastLoginFlow(session).test {
                verify(megaApiGateway).fastLogin(any(), listenerCaptor.capture())
                val listener = listenerCaptor.firstValue
                listener.onRequestUpdate(mock(), mock())
                assertThat(awaitItem()).isEqualTo(LoginStatus.LoginResumed)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that fastLogin returns LoginWaiting when onRequestTemporaryError`() =
        runTest {
            val listenerCaptor = argumentCaptor<OptionalMegaRequestListenerInterface>()
            val request = mock<MegaRequest>()
            val error = mock<MegaError> { on { errorCode }.thenReturn(MegaError.API_EAGAIN) }

            whenever(megaApiGateway.getWaitingReason()).thenReturn(MegaError.API_EAGAIN)
            whenever(temporaryWaitingErrorMapper(MegaError.API_EAGAIN)).thenReturn(
                TemporaryWaitingError.ServerIssues
            )

            underTest.fastLoginFlow(session).test {
                verify(megaApiGateway).fastLogin(any(), listenerCaptor.capture())
                listenerCaptor.firstValue.onRequestTemporaryError(mock(), request, error)
                val result = awaitItem()
                assertThat(result).isInstanceOf(LoginStatus.LoginWaiting::class.java)
                assertThat((result as LoginStatus.LoginWaiting).error).isEqualTo(
                    TemporaryWaitingError.ServerIssues
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that fast login flow returns LoginLoggedOutFromOtherLocation if the request fails with API_ESID`() =
        runTest {
            whenever(megaApiGateway.fastLogin(any(), any())).thenAnswer {
                (it.arguments[1] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(MegaError.API_ESID) }
                )
            }

            underTest.fastLoginFlow(session).test {
                assertThat(awaitError()).isInstanceOf(LoginLoggedOutFromOtherLocation::class.java)
            }
        }

    @Test
    fun `test that fast login flow returns LoginBlockedAccount if the request fails with API_EBLOCKED`() =
        runTest {
            whenever(megaApiGateway.fastLogin(any(), any())).thenAnswer {
                (it.arguments[1] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(MegaError.API_EBLOCKED) }
                )
            }

            underTest.fastLoginFlow(session).test {
                assertThat(awaitError()).isInstanceOf(LoginBlockedAccount::class.java)
            }
        }

    @Test
    fun `test that fast login flow returns LoginUnknownStatus if the request fails with non contemplated error`() =
        runTest {
            whenever(megaApiGateway.fastLogin(any(), any())).thenAnswer {
                (it.arguments[1] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(MegaError.LOCAL_ENOSPC) }
                )
            }

            underTest.fastLoginFlow(session).test {
                assertThat(awaitError()).isInstanceOf(LoginUnknownStatus::class.java)
            }
        }

    @Test
    fun `test that refresh MegaChat url invokes chat api`() = runTest {
        underTest.refreshMegaChatUrl()
        verify(megaChatApiGateway).refreshUrl()
    }

    @Test
    fun `test that fetch nodes flow returns FetchNodesErrorAccess if the request fails with API_EACCESS`() =
        runTest {
            whenever(megaApiGateway.fetchNodes(any())).thenAnswer {
                (it.arguments[0] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(MegaError.API_EACCESS) }
                )
            }

            underTest.fetchNodesFlow().test {
                assertThat(awaitError()).isInstanceOf(FetchNodesErrorAccess::class.java)
            }
        }

    @Test
    fun `test that fetch nodes flow returns FetchNodesBlockedAccount if the request fails with API_EBLOCKED`() =
        runTest {
            whenever(megaApiGateway.fetchNodes(any())).thenAnswer {
                (it.arguments[0] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(MegaError.API_EBLOCKED) }
                )
            }

            underTest.fetchNodesFlow().test {
                assertThat(awaitError()).isInstanceOf(FetchNodesBlockedAccount::class.java)
            }
        }

    @Test
    fun `test that fetch nodes flow returns FetchNodesUnknownStatus if the request fails with non contemplated error`() =
        runTest {
            whenever(megaApiGateway.fetchNodes(any())).thenAnswer {
                (it.arguments[0] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(MegaError.LOCAL_ENOSPC) }
                )
            }

            underTest.fetchNodesFlow().test {
                assertThat(awaitError()).isInstanceOf(FetchNodesUnknownStatus::class.java)
            }
        }

    @Test
    fun `test that fetch nodes flow returns FetchNodesUpdate with only Progress when onRequestUpdate`() =
        runTest {
            val listenerCaptor = argumentCaptor<OptionalMegaRequestListenerInterface>()
            val request = mock<MegaRequest> {
                on { totalBytes }.thenReturn(500L)
                on { transferredBytes }.thenReturn(350L)
            }
            val expectedProgress = Progress((350 / 500).toFloat())
            val expectedUpdate = FetchNodesUpdate(expectedProgress, null)

            whenever(fetchNodesUpdateMapper(request)).thenReturn(expectedUpdate)

            underTest.fetchNodesFlow().test {
                verify(megaApiGateway).fetchNodes(listenerCaptor.capture())
                val listener = listenerCaptor.firstValue
                listener.onRequestUpdate(mock(), request)
                assertThat(awaitItem()).isEqualTo(expectedUpdate)
                assertThat(expectedUpdate.progress).isEqualTo(expectedProgress)
                assertThat(expectedUpdate.temporaryError).isNull()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that fetch nodes flow returns FetchNodesUpdate with Progress and FetchNodesTemporaryError when onRequestTemporaryError`() =
        runTest {
            val listenerCaptor = argumentCaptor<OptionalMegaRequestListenerInterface>()
            val request = mock<MegaRequest> {
                on { totalBytes }.thenReturn(500L)
                on { transferredBytes }.thenReturn(350L)
            }
            val error = mock<MegaError> { on { errorCode }.thenReturn(MegaError.API_EAGAIN) }
            val expectedProgress = Progress((350 / 500).toFloat())
            val expectedUpdate = FetchNodesUpdate(expectedProgress)

            whenever(megaApiGateway.getWaitingReason()).thenReturn(MegaError.API_EAGAIN)
            whenever(temporaryWaitingErrorMapper(MegaError.API_EAGAIN)).thenReturn(
                TemporaryWaitingError.ServerIssues
            )
            whenever(fetchNodesUpdateMapper(request)).thenReturn(expectedUpdate)

            underTest.fetchNodesFlow().test {
                verify(megaApiGateway).fetchNodes(listenerCaptor.capture())
                listenerCaptor.firstValue.onRequestTemporaryError(mock(), request, error)
                assertThat(awaitItem()).isEqualTo(expectedUpdate)
                assertThat(expectedUpdate.progress).isEqualTo(expectedProgress)
                assertThat(awaitItem().temporaryError).isEqualTo(TemporaryWaitingError.ServerIssues)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that fetch nodes flow returns FetchNodesUpdate with only complete Progress when request finish with success`() =
        runTest {
            val listenerCaptor = argumentCaptor<OptionalMegaRequestListenerInterface>()
            val error = mock<MegaError> { on { errorCode }.thenReturn(MegaError.API_OK) }
            val expectedProgress = Progress(1F)
            val expectedUpdate = FetchNodesUpdate(expectedProgress, null)

            whenever(fetchNodesUpdateMapper(null)).thenReturn(expectedUpdate)

            underTest.fetchNodesFlow().test {
                verify(megaApiGateway).fetchNodes(listenerCaptor.capture())
                val listener = listenerCaptor.firstValue
                listener.onRequestFinish(mock(), mock(), error)
                assertThat(awaitItem()).isEqualTo(expectedUpdate)
                assertThat(expectedUpdate.progress).isEqualTo(expectedProgress)
                assertThat(expectedUpdate.temporaryError).isNull()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that set logout flag calls the wrapper`() {
        val inProgress = true
        underTest.setLogoutInProgressFlag(inProgress)

        verify(setLogoutFlagWrapper).invoke(inProgress)
    }

    @ParameterizedTest(name = "return session transfer url {0}")
    @MethodSource("provideSessionTransferURLParameters")
    fun `test that get session transfer url returns successfully if no error is thrown`(
        url: String?,
    ) =
        runTest {
            val api = mock<MegaApiJava>()
            val request = mock<MegaRequest> {
                on { type }.thenReturn(MegaRequest.TYPE_GET_SESSION_TRANSFER_URL)
                on { link }.thenReturn(url)
            }
            val error = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_OK)
            }

            whenever(megaApiGateway.getSessionTransferURL(any(), any())).thenAnswer {
                (it.arguments[1] as MegaRequestListenerInterface).onRequestFinish(
                    api,
                    request,
                    error
                )
            }

            val actual = underTest.getSessionTransferURL("test")
            assertThat(actual).isEqualTo(url)
        }

    @Test
    fun `test that get session transfer url returns null when the request fails`() = runTest {
        val api = mock<MegaApiJava>()
        val request = mock<MegaRequest> {
            on { type }.thenReturn(MegaRequest.TYPE_GET_SESSION_TRANSFER_URL)
        }
        val error = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_EACCESS)
        }

        whenever(megaApiGateway.getSessionTransferURL(any(), any())).thenAnswer {
            (it.arguments[1] as MegaRequestListenerInterface).onRequestFinish(
                api,
                request,
                error
            )
        }

        assertThat(underTest.getSessionTransferURL("test")).isNull()
    }

    @Test
    fun `test that the sign-up link is sent with the correct email and name`() = runTest {
        val email = "test@test.com"
        val fullName = "fullName"
        val error = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }
        val megaRequest = mock<MegaRequest> {
            on { it.email }.thenReturn(email)
        }
        whenever(
            megaApiGateway.resendSignupLink(
                eq(email),
                eq(fullName),
                any()
            )
        ).thenAnswer {
            ((it.arguments[2]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                megaRequest,
                error,
            )
        }

        val actual = underTest.resendSignupLink(email, fullName)

        assertThat(actual).isEqualTo(email)
        verify(megaApiGateway).resendSignupLink(eq(email), eq(fullName), any())
    }

    @Test
    fun `resendSignupLink throws AccountAlreadyExists when API_EEXIST error occurs`() = runTest {
        val email = "test@test.com"
        val fullName = "fullName"
        val error = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_EEXIST)
            on { errorString }.thenReturn("Account already exists")
        }
        whenever(
            megaApiGateway.resendSignupLink(
                eq(email),
                eq(fullName),
                any()
            )
        ).thenAnswer {
            ((it.arguments[2]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                mock(),
                error,
            )
        }

        val exception = assertThrows<CreateAccountException.AccountAlreadyExists> {
            underTest.resendSignupLink(email, fullName)
        }
        assertThat(exception.message).isEqualTo("Account already exists")
    }

    @Test
    fun `resendSignupLink throws TooManyAttemptsException when API_ETOOMANY error occurs`() =
        runTest {
            val email = "test@test.com"
            val fullName = "fullName"
            val error = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_ETOOMANY)
                on { errorString }.thenReturn("Too many concurrent connections or transfers")
            }
            whenever(
                megaApiGateway.resendSignupLink(
                    eq(email),
                    eq(fullName),
                    any()
                )
            ).thenAnswer {
                ((it.arguments.last()) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    error,
                )
            }

            val exception = assertThrows<CreateAccountException.TooManyAttemptsException> {
                underTest.resendSignupLink(email, fullName)
            }
            assertThat(exception.message).isEqualTo("Too many concurrent connections or transfers")
        }

    @Test
    fun `test that logout successfully then credentialsPreferencesGateway calls clear`() = runTest {
        val error = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }
        whenever(megaApiGateway.logout(any())).thenAnswer {
            (it.arguments[0] as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                mock(),
                error
            )
        }
        underTest.logout()
        verify(credentialsPreferencesGateway).clear()
    }

    @Test
    fun `test that logout records the pending clean-up before the SDK logout and the credentials are cleared`() =
        runTest {
            val error = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_OK)
            }
            whenever(megaApiGateway.logout(any())).thenAnswer {
                (it.arguments[0] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    error
                )
            }

            underTest.logout()

            inOrder(logoutCleanupPreferencesGateway, megaApiGateway, credentialsPreferencesGateway) {
                verify(logoutCleanupPreferencesGateway).setLogoutCleanupPending(true)
                verify(megaApiGateway).logout(any())
                verify(credentialsPreferencesGateway).clear()
            }
            verify(logoutCleanupPreferencesGateway, never()).setLogoutCleanupPending(false)
        }

    @Test
    fun `test that logout keeps the pending clean-up and the credentials when the SDK logout fails`() =
        runTest {
            val error = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_EACCESS)
            }
            whenever(megaApiGateway.logout(any())).thenAnswer {
                (it.arguments[0] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    error
                )
            }

            runCatching { underTest.logout() }

            verify(logoutCleanupPreferencesGateway, never()).setLogoutCleanupPending(false)
            verify(credentialsPreferencesGateway, never()).clear()
        }

    @Test
    fun `test that localLogout invokes megaApiGateway localLogout`() = runTest {
        val error = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }
        whenever(megaApiGateway.localLogout(any())).thenAnswer {
            (it.arguments[0] as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                mock(),
                error
            )
        }

        underTest.localLogout()

        verify(megaApiGateway).localLogout(any())
    }

    @Test
    fun `test that chatLocalLogout invokes megaChatApiGateway localLogout`() = runTest {
        val listenerCaptor = argumentCaptor<MegaChatRequestListenerInterface>()
        val error = mock<MegaChatError> {
            on { errorCode }.thenReturn(MegaChatError.ERROR_OK)
        }
        val request = mock<MegaChatRequest>()

        whenever(megaChatApiGateway.localLogout(any())).thenAnswer {
            (it.arguments[0] as MegaChatRequestListenerInterface).onRequestFinish(
                mock(),
                request,
                error
            )
        }

        underTest.chatLocalLogout()

        verify(megaChatApiGateway).localLogout(listenerCaptor.capture())
    }

    companion object {
        @JvmStatic
        fun provideSessionTransferURLParameters() = listOf(
            Arguments.of("https://mega.app/test"),
            Arguments.of(null),
        )
    }
}