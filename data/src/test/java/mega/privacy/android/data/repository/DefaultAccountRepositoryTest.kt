package mega.privacy.android.data.repository

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.AppEventGateway
import mega.privacy.android.data.gateway.CacheGateway
import mega.privacy.android.data.gateway.FileGateway
import mega.privacy.android.data.gateway.MegaLocalRoomGateway
import mega.privacy.android.data.gateway.MegaLocalStorageGateway
import mega.privacy.android.data.gateway.api.MegaApiFolderGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.gateway.api.MegaChatApiGateway
import mega.privacy.android.data.gateway.preferences.AccountPreferencesGateway
import mega.privacy.android.data.gateway.preferences.AppPreferencesGateway
import mega.privacy.android.data.gateway.preferences.CallsPreferencesGateway
import mega.privacy.android.data.gateway.preferences.CameraUploadsSettingsPreferenceGateway
import mega.privacy.android.data.gateway.preferences.ChatPreferencesGateway
import mega.privacy.android.data.gateway.preferences.ChatSettingsPreferenceGateway
import mega.privacy.android.data.gateway.preferences.CredentialsPreferencesGateway
import mega.privacy.android.data.gateway.preferences.EphemeralCredentialsGateway
import mega.privacy.android.data.gateway.preferences.UIPreferencesGateway
import mega.privacy.android.data.listener.OptionalMegaChatRequestListenerInterface
import mega.privacy.android.data.listener.OptionalMegaRequestListenerInterface
import mega.privacy.android.data.mapper.AccountDetailMapper
import mega.privacy.android.data.mapper.AccountDetailMapper.Companion.HAS_SESSIONS_DETAILS
import mega.privacy.android.data.mapper.AccountDetailMapper.Companion.HAS_STORAGE_DETAILS
import mega.privacy.android.data.mapper.AchievementsOverviewMapper
import mega.privacy.android.data.mapper.MegaAchievementMapper
import mega.privacy.android.data.mapper.StorageStateMapper
import mega.privacy.android.data.mapper.SubscriptionOptionListMapper
import mega.privacy.android.data.mapper.UserAccountMapper
import mega.privacy.android.data.mapper.UserUpdateMapper
import mega.privacy.android.data.mapper.account.AccountInactivityMapper
import mega.privacy.android.data.mapper.account.RecoveryKeyToFileMapper
import mega.privacy.android.data.mapper.changepassword.PasswordStrengthMapper
import mega.privacy.android.data.mapper.contact.MyAccountCredentialsMapper
import mega.privacy.android.data.mapper.contact.UserChangeMapper
import mega.privacy.android.data.mapper.contact.UserMapper
import mega.privacy.android.data.mapper.contact.UserVisibilityMapper
import mega.privacy.android.data.mapper.login.AccountSessionMapper
import mega.privacy.android.data.mapper.settings.CookieSettingsIntMapper
import mega.privacy.android.data.mapper.settings.CookieSettingsMapper
import mega.privacy.android.data.mapper.EventMapper
import mega.privacy.android.data.model.GlobalUpdate
import mega.privacy.android.data.repository.account.DefaultAccountRepository
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.Currency
import mega.privacy.android.domain.entity.LastPurgeEvent
import mega.privacy.android.domain.entity.account.AccountInactivity
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.SubscriptionOption
import mega.privacy.android.domain.entity.account.AccountDetail
import mega.privacy.android.domain.entity.account.CurrencyPoint
import mega.privacy.android.domain.entity.achievement.AchievementType
import mega.privacy.android.domain.entity.achievement.AchievementsOverview
import mega.privacy.android.domain.entity.achievement.MegaAchievement
import mega.privacy.android.domain.entity.featureflag.MiscLoadedState
import mega.privacy.android.domain.entity.login.EphemeralCredentials
import mega.privacy.android.domain.entity.settings.cookie.CookieType
import mega.privacy.android.domain.entity.user.UserCredentials
import mega.privacy.android.domain.entity.user.UserId
import mega.privacy.android.domain.entity.user.UserUpdate
import mega.privacy.android.domain.exception.ChangeEmailException
import mega.privacy.android.domain.exception.ChatNotInitializedException
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.domain.exception.ResetPasswordLinkException
import mega.privacy.android.domain.exception.account.ConfirmCancelAccountException
import mega.privacy.android.domain.exception.account.ConfirmChangeEmailException
import mega.privacy.android.domain.exception.account.CreateAccountException
import mega.privacy.android.domain.exception.account.QueryCancelLinkException
import mega.privacy.android.domain.exception.account.QueryChangeEmailLinkException
import mega.privacy.android.domain.repository.AccountRepository
import mega.privacy.android.domain.usecase.domainmigration.GetDomainNameUseCase
import nz.mega.sdk.MegaAccountDetails
import nz.mega.sdk.MegaAccountSession
import nz.mega.sdk.MegaAchievementsDetails
import nz.mega.sdk.MegaApiJava
import nz.mega.sdk.MegaChatError
import nz.mega.sdk.MegaChatRequest
import nz.mega.sdk.MegaCurrency
import nz.mega.sdk.MegaError
import nz.mega.sdk.MegaError.API_EACCESS
import nz.mega.sdk.MegaError.API_EEXPIRED
import nz.mega.sdk.MegaError.API_EINTERNAL
import nz.mega.sdk.MegaPricing
import nz.mega.sdk.MegaRequest
import nz.mega.sdk.MegaRequestListenerInterface
import nz.mega.sdk.MegaEvent
import nz.mega.sdk.MegaUser
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.NullSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File
import java.io.IOException
import java.util.stream.Stream
import kotlin.contracts.ExperimentalContracts
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@ExperimentalContracts
class DefaultAccountRepositoryTest {
    private lateinit var underTest: AccountRepository

    private val megaApiGateway = mock<MegaApiGateway>()
    private val megaChatApiGateway = mock<MegaChatApiGateway>()
    private val megaApiFolderGateway = mock<MegaApiFolderGateway>()
    private val localStorageGateway = mock<MegaLocalStorageGateway>()
    private val userAccountMapper = UserAccountMapper()
    private val currencyMapper = ::Currency
    private val subscriptionOptionListMapper = mock<SubscriptionOptionListMapper>()
    private val megaAchievementMapper = mock<MegaAchievementMapper>()
    private val achievementsOverviewMapper = mock<AchievementsOverviewMapper>()
    private val accountSessionMapper = mock<AccountSessionMapper>()
    private val chatPreferencesGateway = mock<ChatPreferencesGateway>()
    private val callsPreferencesGateway = mock<CallsPreferencesGateway>()
    private val accountPreferencesGateway = mock<AccountPreferencesGateway>()
    private val cacheGateway = mock<CacheGateway>()
    private val passwordStrengthMapper = mock<PasswordStrengthMapper>()
    private val myAccountCredentialsMapper = mock<MyAccountCredentialsMapper>()
    private val ephemeralCredentialsGateway = mock<EphemeralCredentialsGateway>()
    private val megaLocalRoomGateway = mock<MegaLocalRoomGateway>()
    private val fileGateway = mock<FileGateway>()
    private val recoveryKeyToFileMapper = mock<RecoveryKeyToFileMapper>()
    private val cameraUploadsSettingsPreferenceGateway =
        mock<CameraUploadsSettingsPreferenceGateway>()
    private val chatSettingsPreferenceGateway = mock<ChatSettingsPreferenceGateway>()
    private val cookieSettingsMapper = mock<CookieSettingsMapper>()
    private val cookieSettingsIntMapper = mock<CookieSettingsIntMapper>()
    private val credentialsPreferencesGateway = mock<CredentialsPreferencesGateway>()
    private val uiPreferencesGateway = mock<UIPreferencesGateway>()
    private val getDomainNameUseCase = mock<GetDomainNameUseCase>()
    private val userUpdateMapper =
        mock<UserUpdateMapper> {
            on { invoke(any()) } doReturn UserUpdate(
                changes = emptyMap(),
                emailMap = emptyMap()
            )
        }
    private val accountDetailMapper = mock<AccountDetailMapper>()
    private val storageStateMapper = mock<StorageStateMapper>()
    private val eventMapper = mock<EventMapper>()
    private val accountInactivityMapper = mock<AccountInactivityMapper>()
    private val appPreferencesGateway = mock<AppPreferencesGateway>()

    private val pricing = mock<MegaPricing> {
        on { numProducts }.thenReturn(1)
        on { getHandle(0) }.thenReturn(1560943707714440503)
        on { getProLevel(0) }.thenReturn(1)
        on { getMonths(0) }.thenReturn(1)
        on { getGBStorage(0) }.thenReturn(450)
        on { getGBTransfer(0) }.thenReturn(450)
        on { getAmount(0) }.thenReturn(13)
    }

    private val currency = mock<MegaCurrency> {
        on { currencyName }.thenReturn("EUR")
    }

    private val appEventGateway: AppEventGateway = mock()

    private lateinit var userMapper: UserMapper

    private val subscriptionOption = SubscriptionOption(
        accountType = AccountType.PRO_I,
        months = 1,
        handle = 1560943707714440503,
        storage = 450,
        transfer = 450,
        amount = CurrencyPoint.SystemCurrencyPoint(13),
        currency = currencyMapper("EUR"),
        sku = "com.mega.pro1.monthly",
        hasOffer = false,
    )
    private val mockEmail = "my@email.com"
    private val excludeFileNames = setOf(
        "test1.txt",
    )

    @BeforeEach
    fun resetMocks() {
        reset(
            megaApiGateway,
            megaChatApiGateway,
            megaApiFolderGateway,
            localStorageGateway,
            subscriptionOptionListMapper,
            megaAchievementMapper,
            achievementsOverviewMapper,
            myAccountCredentialsMapper,
            accountSessionMapper,
            chatPreferencesGateway,
            callsPreferencesGateway,
            accountPreferencesGateway,
            cacheGateway,
            passwordStrengthMapper,
            appEventGateway,
            ephemeralCredentialsGateway,
            megaLocalRoomGateway,
            fileGateway,
            recoveryKeyToFileMapper,
            cameraUploadsSettingsPreferenceGateway,
            chatSettingsPreferenceGateway,
            cookieSettingsMapper,
            cookieSettingsIntMapper,
            credentialsPreferencesGateway,
            accountDetailMapper,
            storageStateMapper,
            uiPreferencesGateway,
            getDomainNameUseCase,
            accountInactivityMapper,
            appPreferencesGateway,
        )
        whenever(
            accountDetailMapper(any(), any(), anyOrNull(), anyOrNull(), anyOrNull())
        ).thenReturn(AccountDetail())
    }


    @BeforeAll
    fun setUp() {
        userMapper = UserMapper(UserChangeMapper(), UserVisibilityMapper())
        underTest = DefaultAccountRepository(
            context = mock(),
            megaApiGateway = megaApiGateway,
            megaChatApiGateway = megaChatApiGateway,
            megaApiFolderGateway = megaApiFolderGateway,
            ioDispatcher = UnconfinedTestDispatcher(),
            userUpdateMapper = userUpdateMapper,
            localStorageGateway = localStorageGateway,
            userAccountMapper = userAccountMapper,
            currencyMapper = currencyMapper,
            subscriptionOptionListMapper = subscriptionOptionListMapper,
            megaAchievementMapper = megaAchievementMapper,
            achievementsOverviewMapper = achievementsOverviewMapper,
            myAccountCredentialsMapper = myAccountCredentialsMapper,
            accountDetailMapper = accountDetailMapper,
            accountSessionMapper = accountSessionMapper,
            chatPreferencesGateway = chatPreferencesGateway,
            callsPreferencesGateway = callsPreferencesGateway,
            accountPreferencesGateway = accountPreferencesGateway,
            cacheGateway = cacheGateway,
            passwordStrengthMapper = passwordStrengthMapper,
            appEventGateway = appEventGateway,
            ephemeralCredentialsGateway = { ephemeralCredentialsGateway },
            megaLocalRoomGateway = megaLocalRoomGateway,
            fileGateway = fileGateway,
            recoveryKeyToFileMapper = recoveryKeyToFileMapper,
            cameraUploadsSettingsPreferenceGateway = cameraUploadsSettingsPreferenceGateway,
            chatSettingsPreferenceGateway = chatSettingsPreferenceGateway,
            cookieSettingsMapper = cookieSettingsMapper,
            cookieSettingsIntMapper = cookieSettingsIntMapper,
            credentialsPreferencesGateway = { credentialsPreferencesGateway },
            userMapper = userMapper,
            storageStateMapper = storageStateMapper,
            uiPreferencesGateway = uiPreferencesGateway,
            excludeFileNames = excludeFileNames,
            getDomainNameUseCase = getDomainNameUseCase,
            eventMapper = eventMapper,
            accountInactivityMapper = accountInactivityMapper,
            appPreferencesGateway = appPreferencesGateway,
        )

    }

    @Test
    fun `test that get account does not throw exception if email is null`() = runTest {
        val expectedUserIdObj = null
        whenever(megaChatApiGateway.getMyEmail()).thenReturn(null)
        megaApiGateway.stub {
            on { isMasterBusinessAccount() }.thenReturn(false)
            on { getLoggedInUser() }.thenReturn(expectedUserIdObj)
        }

        assertThat(underTest.getUserAccount()).isNotNull()
    }

    @Test
    fun `test that user id is included in account info if user is logged in`() = runTest {
        val expectedUserId = 4L
        val expectedUserIdObj = UserId(expectedUserId)
        val user = mock<MegaUser> {
            on { handle }.thenReturn(expectedUserId)
            on { email }.thenReturn(mockEmail)
        }
        megaApiGateway.stub {
            on { isMasterBusinessAccount() }.thenReturn(false)
            on { getLoggedInUser() }.thenReturn(user)
        }

        assertThat(underTest.getUserAccount().userId).isEqualTo(expectedUserIdObj)
    }

    @Test
    fun `test that user update is returned when onUsersUpdate is called with non null user list value`() =
        runTest {
            val userList = arrayListOf(mock<MegaUser>())
            whenever(megaApiGateway.globalUpdates).thenReturn(
                flowOf(
                    GlobalUpdate.OnUsersUpdate(
                        userList
                    )
                )
            )
            underTest.monitorUserUpdates().test {
                assertThat(awaitItem()).isInstanceOf(UserUpdate::class.java)
                awaitComplete()
            }
        }

    @Test
    fun `test that no user update is returned when onUsersUpdate is returned with null user list value`() =
        runTest {
            whenever(megaApiGateway.globalUpdates).thenReturn(flowOf(GlobalUpdate.OnUsersUpdate(null)))
            underTest.monitorUserUpdates().test {
                awaitComplete()
            }
        }

    @Test
    fun `test that get subscription options returns successfully if no error is thrown`() =
        runTest {
            val api = mock<MegaApiJava>()
            val request = mock<MegaRequest> {
                on { pricing }.thenReturn(pricing)
                on { currency }.thenReturn(currency)
            }
            val error = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_OK)
            }

            whenever(
                subscriptionOptionListMapper(
                    request
                )
            ).thenReturn(
                listOf(subscriptionOption)
            )

            whenever(megaApiGateway.getPricing(any())).thenAnswer {
                (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                    api,
                    request,
                    error
                )
            }

            val actual = underTest.getSubscriptionOptions()

            assertThat(actual[0]).isSameInstanceAs(subscriptionOption)
        }

    @Test
    fun `test that get subscription options throws an exception when the api returns an error`() =
        runTest {
            val api = mock<MegaApiJava>()
            val request = mock<MegaRequest> {
                on { pricing }.thenReturn(pricing)
                on { currency }.thenReturn(currency)
            }
            val error = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_OK + 1)
            }

            whenever(
                subscriptionOptionListMapper(
                    request
                )
            ).thenReturn(
                listOf(subscriptionOption)
            )

            whenever(megaApiGateway.getPricing(any())).thenAnswer {
                (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                    api,
                    request,
                    error
                )
            }
            assertThrows<MegaException> {
                underTest.getSubscriptionOptions()
            }
        }

    @Test
    fun `test that account achievement data is successfully returned`() = runTest {
        val megaAchievementsDetails = mock<MegaAchievementsDetails>()
        val megaAchievement = mock<MegaAchievement>()

        whenever(
            megaAchievementMapper(
                megaAchievementsDetails,
                AchievementType.INVALID_ACHIEVEMENT,
                0L
            )
        ).thenReturn(megaAchievement)

        val megaApiJava = mock<MegaApiJava>()
        val megaError = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }

        val megaRequest = mock<MegaRequest> {
            on { getMegaAchievementsDetails() }.thenReturn(megaAchievementsDetails)
        }

        whenever(megaApiGateway.getAccountAchievements(any())).thenAnswer {
            ((it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                megaApiJava,
                megaRequest,
                megaError
            ))
        }

        val actual = underTest.getAccountAchievements(AchievementType.INVALID_ACHIEVEMENT, 0L)
        assertThat(actual).isSameInstanceAs(megaAchievement)
    }

    @Test
    fun `test that account achievement overview is successfully returned`() = runTest {
        val megaAchievementsDetails = mock<MegaAchievementsDetails>()
        val achievementsOverview = AchievementsOverview(listOf(), listOf(), 0L, 0L, 0)


        whenever(achievementsOverviewMapper(megaAchievementsDetails))
            .thenReturn(achievementsOverview)

        val megaApiJava = mock<MegaApiJava>()
        val megaError = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }

        val megaRequest = mock<MegaRequest> {
            on { getMegaAchievementsDetails() }.thenReturn(megaAchievementsDetails)
        }

        whenever(megaApiGateway.getAccountAchievements(any())).thenAnswer {
            ((it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                megaApiJava,
                megaRequest,
                megaError
            ))
        }

        val actual = underTest.getAccountAchievementsOverview()
        assertThat(actual).isSameInstanceAs(achievementsOverview)
    }

    @Test
    fun `test that retryPendingConnections returns success when MegaChatApi returns ERROR_OK`() =
        runTest {

            val megaError = mock<MegaChatError> {
                on { errorCode }.thenReturn(MegaChatError.ERROR_OK)
            }

            val megaRequest = mock<MegaChatRequest> {
                on { type }.thenReturn(MegaChatRequest.TYPE_RETRY_PENDING_CONNECTIONS)
            }

            whenever(megaChatApiGateway.retryPendingConnections(any(), any())).thenAnswer {
                ((it.arguments[1]) as OptionalMegaChatRequestListenerInterface).onRequestFinish(
                    mock(),
                    megaRequest,
                    megaError,
                )
            }

            underTest.retryChatPendingConnections(false)
        }

    @Test
    fun `test that retryPendingConnections finishes with ChatNotInitializedException when MegaChatApi returns ERROR_ACCESS`() =
        runTest {

            val megaError = mock<MegaChatError> {
                on { errorCode }.thenReturn(MegaChatError.ERROR_ACCESS)
            }

            val megaRequest = mock<MegaChatRequest> {
                on { type }.thenReturn(MegaChatRequest.TYPE_RETRY_PENDING_CONNECTIONS)
            }

            whenever(megaChatApiGateway.retryPendingConnections(any(), any())).thenAnswer {
                ((it.arguments[1]) as OptionalMegaChatRequestListenerInterface).onRequestFinish(
                    mock(),
                    megaRequest,
                    megaError,
                )
            }
            assertThrows<ChatNotInitializedException> {
                underTest.retryChatPendingConnections(false)
            }
        }

    @Test
    fun `test that retryPendingConnections finishes with general MegaException when MegaChatApi returns errors other than ERROR_ACCESS or ERROR_OK`() =
        runTest {

            val megaError = mock<MegaChatError> {
                on { errorCode }.thenReturn(MegaChatError.ERROR_NOENT)
            }

            val megaRequest = mock<MegaChatRequest> {
                on { type }.thenReturn(MegaChatRequest.TYPE_RETRY_PENDING_CONNECTIONS)
            }

            whenever(megaChatApiGateway.retryPendingConnections(any(), any())).thenAnswer {
                ((it.arguments[1]) as OptionalMegaChatRequestListenerInterface).onRequestFinish(
                    mock(),
                    megaRequest,
                    megaError,
                )
            }

            assertThrows<MegaException> {
                underTest.retryChatPendingConnections(false)
            }
        }

    @Test
    fun `test that getSpecificAccountDetail saves the account details timestamp in seconds when storage details are returned`() =
        runTest {
            whenever(megaApiGateway.getRootNode()).thenReturn(mock())
            stubSpecificAccountDetails(accountDetailsRequest(numDetails = HAS_STORAGE_DETAILS))
            val before = System.currentTimeMillis() / 1000

            underTest.getSpecificAccountDetail(storage = true, transfer = false, pro = false)

            val after = System.currentTimeMillis() / 1000
            val captor = argumentCaptor<Long>()
            verify(accountPreferencesGateway).setAccountDetailsTimeStamp(captor.capture())
            assertThat(captor.firstValue).isIn(before..after)
        }

    @Test
    fun `test that getSpecificAccountDetail does not save the account details timestamp when the root node is missing`() =
        runTest {
            whenever(megaApiGateway.getRootNode()).thenReturn(null)
            stubSpecificAccountDetails(accountDetailsRequest(numDetails = HAS_STORAGE_DETAILS))

            underTest.getSpecificAccountDetail(storage = true, transfer = false, pro = false)

            verify(accountPreferencesGateway, never()).setAccountDetailsTimeStamp(any())
        }

    @Test
    fun `test that getSpecificAccountDetail does not save the account details timestamp when storage details are missing`() =
        runTest {
            whenever(megaApiGateway.getRootNode()).thenReturn(mock())
            stubSpecificAccountDetails(accountDetailsRequest(numDetails = 0))

            underTest.getSpecificAccountDetail(storage = false, transfer = true, pro = false)

            verify(accountPreferencesGateway, never()).setAccountDetailsTimeStamp(any())
        }

    @Test
    fun `test that getSpecificAccountDetail updates the account detail when saving the timestamp fails`() =
        runTest {
            whenever(megaApiGateway.getRootNode()).thenReturn(mock())
            whenever(accountPreferencesGateway.setAccountDetailsTimeStamp(any()))
                .thenAnswer { throw IOException() }
            stubSpecificAccountDetails(accountDetailsRequest(numDetails = HAS_STORAGE_DETAILS))

            underTest.getSpecificAccountDetail(storage = true, transfer = false, pro = false)

            verify(appEventGateway).broadcastMyAccountUpdate(any())
        }

    @Test
    fun `test that getSpecificAccountDetail finishes with general MegaException when MegaChatApi returns errors other than ERROR_ACCESS or ERROR_OK`() =
        runTest {

            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaChatError.ERROR_NOENT)
            }

            val megaRequest = mock<MegaRequest> {
                on { type }.thenReturn(MegaRequest.TYPE_ACCOUNT_DETAILS)
            }

            whenever(
                megaApiGateway.getSpecificAccountDetails(
                    storage = any(),
                    transfer = any(),
                    pro = any(),
                    listener = any()
                )
            ).thenAnswer {
                ((it.arguments[3]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    megaRequest,
                    megaError,
                )
            }

            assertThrows<MegaException> {
                underTest.getSpecificAccountDetail(storage = true, transfer = false, pro = false)
            }
        }

    @Test
    fun `test that getMyCredentials returns valid credentials if api returns valid credentials`() =
        runTest {
            val validCredentials = "KJ9hFK67vhj3cNCIUHAi8ccwciojiot4hVE5yab3"
            val expectedCredentials = myAccountCredentialsMapper(validCredentials)

            whenever(megaApiGateway.myCredentials).thenReturn(validCredentials)
            assertThat(underTest.getMyCredentials()).isEqualTo(expectedCredentials)
        }

    @Test
    fun `test that getMyCredentials returns null if api returns null`() =
        runTest {
            whenever(megaApiGateway.myCredentials).thenReturn(null)
            assertThat(underTest.getMyCredentials()).isNull()
        }

    @Test
    fun `test that getExtendedAccountDetails saves the extended account details timestamp when a session is returned`() =
        runTest {
            val accountDetails = mock<MegaAccountDetails> {
                on { getSession(0) }.thenReturn(mock<MegaAccountSession>())
            }
            stubExtendedAccountDetails(
                accountDetailsRequest(numDetails = HAS_SESSIONS_DETAILS, accountDetails = accountDetails)
            )

            underTest.getExtendedAccountDetails(
                sessions = true,
                purchases = false,
                transactions = false
            )

            verify(accountPreferencesGateway).setExtendedAccountDetailsTimeStamp(any())
        }

    @Test
    fun `test that getExtendedAccountDetails does not save the extended account details timestamp when there is no session`() =
        runTest {
            val accountDetails = mock<MegaAccountDetails> {
                on { getSession(0) }.thenReturn(null)
            }
            stubExtendedAccountDetails(
                accountDetailsRequest(numDetails = HAS_SESSIONS_DETAILS, accountDetails = accountDetails)
            )

            underTest.getExtendedAccountDetails(
                sessions = true,
                purchases = false,
                transactions = false
            )

            verify(accountPreferencesGateway, never()).setExtendedAccountDetailsTimeStamp(any())
        }

    @Test
    fun `test that getExtendedAccountDetails saves the extended account details timestamp when saving the account details timestamp fails`() =
        runTest {
            val accountDetails = mock<MegaAccountDetails> {
                on { getSession(0) }.thenReturn(mock<MegaAccountSession>())
            }
            whenever(megaApiGateway.getRootNode()).thenReturn(mock())
            whenever(accountPreferencesGateway.setAccountDetailsTimeStamp(any()))
                .thenAnswer { throw IOException() }
            stubExtendedAccountDetails(
                accountDetailsRequest(
                    numDetails = HAS_STORAGE_DETAILS or HAS_SESSIONS_DETAILS,
                    accountDetails = accountDetails,
                )
            )

            underTest.getExtendedAccountDetails(
                sessions = true,
                purchases = false,
                transactions = false
            )

            verify(accountPreferencesGateway).setExtendedAccountDetailsTimeStamp(any())
        }

    @Test
    fun `test that getExtendedAccountDetails finishes with general MegaException when MegaChatApi returns errors other than ERROR_ACCESS or ERROR_OK`() =
        runTest {
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaChatError.ERROR_NOENT)
            }

            val megaRequest = mock<MegaRequest> {
                on { type }.thenReturn(MegaRequest.TYPE_ACCOUNT_DETAILS)
            }

            whenever(
                megaApiGateway.getExtendedAccountDetails(
                    sessions = any(),
                    purchases = any(),
                    transactions = any(),
                    listener = any()
                )
            ).thenAnswer {
                ((it.arguments[3]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    megaRequest,
                    megaError,
                )
            }
            assertThrows<MegaException> {
                underTest.getExtendedAccountDetails(
                    sessions = true,
                    purchases = false,
                    transactions = false
                )
            }
        }


    @Test
    fun `test that requestAccount saves the account details timestamp when MegaApi returns ERROR_OK`() =
        runTest {
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaChatError.ERROR_OK)
            }
            val megaRequest = accountDetailsRequest(numDetails = HAS_STORAGE_DETAILS)
            whenever(megaApiGateway.getRootNode()).thenReturn(mock())
            whenever(megaApiGateway.getAccountDetails(listener = any())).thenAnswer {
                ((it.arguments[0]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    megaRequest,
                    megaError,
                )
            }

            underTest.requestAccount()

            verify(accountPreferencesGateway).setAccountDetailsTimeStamp(any())
        }

    private fun accountDetailsRequest(
        numDetails: Int,
        accountDetails: MegaAccountDetails = mock(),
    ) = mock<MegaRequest> {
        on { type }.thenReturn(MegaRequest.TYPE_ACCOUNT_DETAILS)
        on { this.numDetails }.thenReturn(numDetails)
        on { megaAccountDetails }.thenReturn(accountDetails)
    }

    private fun stubSpecificAccountDetails(request: MegaRequest) {
        whenever(
            megaApiGateway.getSpecificAccountDetails(
                storage = any(),
                transfer = any(),
                pro = any(),
                listener = any()
            )
        ).thenAnswer {
            ((it.arguments[3]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                request,
                okError(),
            )
        }
    }

    private fun stubExtendedAccountDetails(request: MegaRequest) {
        whenever(
            megaApiGateway.getExtendedAccountDetails(
                sessions = any(),
                purchases = any(),
                transactions = any(),
                listener = any()
            )
        ).thenAnswer {
            ((it.arguments[3]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                request,
                okError(),
            )
        }
    }

    private fun okError() = mock<MegaError> {
        on { errorCode }.thenReturn(MegaError.API_OK)
    }

    @Test
    fun `test that requestAccount finishes with general MegaException when MegaChatApi returns errors other than ERROR_ACCESS or ERROR_OK`() =
        runTest {
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaChatError.ERROR_NOENT)
            }

            val megaRequest = mock<MegaRequest> {
                on { type }.thenReturn(MegaRequest.TYPE_ACCOUNT_DETAILS)
            }

            whenever(megaApiGateway.getAccountDetails(listener = any())).thenAnswer {
                ((it.arguments[0]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    megaRequest,
                    megaError,
                )
            }

            assertThrows<MegaException> {
                underTest.requestAccount()
            }
        }

    @Test
    fun `test that resetAccountDetailsTimeStamp clears the timestamp in account preferences`() =
        runTest {
            underTest.resetAccountDetailsTimeStamp()
            verify(accountPreferencesGateway).clearAccountDetailsTimeStamp()
        }

    @Test
    fun `test that resetExtendedAccountDetailsTimestamp clears the timestamp in account preferences`() =
        runTest {
            underTest.resetExtendedAccountDetailsTimestamp()
            verify(accountPreferencesGateway).clearExtendedAccountDetailsTimeStamp()
        }

    @Test
    fun `test that getAccountDetailsTimeStampInSeconds returns the stored timestamp`() =
        runTest {
            whenever(accountPreferencesGateway.getAccountDetailsTimeStamp()).thenReturn(1234L)
            assertThat(underTest.getAccountDetailsTimeStampInSeconds()).isEqualTo("1234")
        }

    @Test
    fun `test that getAccountDetailsTimeStampInSeconds returns null when no timestamp is stored`() =
        runTest {
            whenever(accountPreferencesGateway.getAccountDetailsTimeStamp()).thenReturn(null)
            assertThat(underTest.getAccountDetailsTimeStampInSeconds()).isNull()
        }

    @Test
    fun `test that getExtendedAccountDetailsTimeStampInSeconds returns the stored timestamp`() =
        runTest {
            whenever(accountPreferencesGateway.getExtendedAccountDetailsTimeStamp())
                .thenReturn(5678L)
            assertThat(underTest.getExtendedAccountDetailsTimeStampInSeconds()).isEqualTo("5678")
        }

    @ParameterizedTest(name = "stored: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that shouldShowCopyright returns the value stored in account preferences`(
        stored: Boolean,
    ) = runTest {
        whenever(accountPreferencesGateway.getShowCopyright()).thenReturn(stored)

        assertThat(underTest.shouldShowCopyright()).isEqualTo(stored)
        verify(localStorageGateway, never()).shouldShowCopyright()
    }

    @ParameterizedTest(name = "legacy: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that shouldShowCopyright returns and saves the legacy value when account preferences has no value`(
        legacy: Boolean,
    ) = runTest {
        whenever(accountPreferencesGateway.getShowCopyright()).thenReturn(null)
        whenever(localStorageGateway.shouldShowCopyright()).thenReturn(legacy)

        assertThat(underTest.shouldShowCopyright()).isEqualTo(legacy)
        verify(accountPreferencesGateway).setShowCopyright(legacy)
    }

    @Test
    fun `test that shouldShowCopyright returns the legacy value when saving it to account preferences fails`() =
        runTest {
            whenever(accountPreferencesGateway.getShowCopyright()).thenReturn(null)
            whenever(localStorageGateway.shouldShowCopyright()).thenReturn(false)
            whenever(accountPreferencesGateway.setShowCopyright(any()))
                .thenAnswer { throw IOException() }

            assertThat(underTest.shouldShowCopyright()).isFalse()
        }

    @Test
    fun `test that getExtendedAccountDetailsTimeStampInSeconds returns null when no timestamp is stored`() =
        runTest {
            whenever(accountPreferencesGateway.getExtendedAccountDetailsTimeStamp())
                .thenReturn(null)
            assertThat(underTest.getExtendedAccountDetailsTimeStampInSeconds()).isNull()
        }

    @Test
    fun `test that deleteContactLink throws MegaException when error happens`() = runTest {
        val megaError = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_EACCESS)
        }

        val megaRequest = mock<MegaRequest> {
            on { type }.thenReturn(MegaRequest.TYPE_CONTACT_LINK_DELETE)
        }
        val handle = 100L

        whenever(
            megaApiGateway.contactLinkDelete(
                handle = eq(handle),
                listener = any()
            )
        ).thenAnswer {
            ((it.arguments[1]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                megaRequest,
                megaError,
            )
        }

        assertThrows<MegaException> {
            underTest.deleteContactLink(handle)
        }
    }

    @Test
    fun `test that deleteContactLink is success when MegaApi returns API_OK`() = runTest {
        val megaError = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }

        val megaRequest = mock<MegaRequest> {
            on { type }.thenReturn(MegaRequest.TYPE_CONTACT_LINK_DELETE)
        }
        val handle = 100L

        whenever(
            megaApiGateway.contactLinkDelete(
                handle = eq(handle),
                listener = any()
            )
        ).thenAnswer {
            ((it.arguments[1]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                megaRequest,
                megaError,
            )
        }

        underTest.deleteContactLink(handle)
    }

    @ParameterizedTest
    @MethodSource("domainProvider")
    fun `test that createContactLink returns success`(domain: String) = runTest {
        whenever(getDomainNameUseCase()) doReturn domain
        val expectedHandle = 100L
        val base64Value = "mycontactlink"
        val renew = true
        val megaError = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }
        val megaRequest = mock<MegaRequest> {
            on { type }.thenReturn(MegaRequest.TYPE_CONTACT_LINK_CREATE)
            on { nodeHandle }.thenReturn(expectedHandle)
        }
        whenever(
            megaApiGateway.contactLinkCreate(
                renew = eq(renew),
                listener = any()
            )
        ).thenAnswer {
            ((it.arguments[1] as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                megaRequest,
                megaError
            ))
        }

        whenever(megaApiGateway.handleToBase64(expectedHandle)).thenReturn(base64Value)

        assertThat(underTest.createContactLink(renew)).isEqualTo("https://$domain/C!$base64Value")
    }

    private fun domainProvider() = listOf("mega.nz", "mega.app")

    @Test
    fun `test that createContactLink throws exception when MegaApi returns failure`() = runTest {
        val megaError = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_EACCESS)
        }
        val megaRequest = mock<MegaRequest> {
            on { type }.thenReturn(MegaRequest.TYPE_CONTACT_LINK_CREATE)
        }
        whenever(
            megaApiGateway.contactLinkCreate(
                renew = any(),
                listener = any()
            )
        ).thenAnswer {
            ((it.arguments[1] as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                megaRequest,
                megaError
            ))
        }

        assertThrows<MegaException> {
            underTest.createContactLink(renew = true)
        }
    }


    @Test
    fun `test that MegaApiGateway method is invoked when getting accountEmail`() = runTest {
        underTest.getAccountEmail()
        verify(megaApiGateway).accountEmail
    }

    @Test
    fun `test that MegaApiGateway method is invoked when calling isMegaApiLoggedIn`() = runTest {
        underTest.isMegaApiLoggedIn()
        verify(megaApiGateway).isMegaApiLoggedIn()
    }

    @Test
    fun `test that MegaApiGateway is invoked for getting current user and session while saving credentials`() =
        runTest {
            mockGetUserDataSuccess()
            underTest.saveAccountCredentials()
            verify(megaApiGateway).myUser
            verify(megaApiGateway).dumpSession
        }

    @Test
    fun `test that credentialsPreferencesGateway is invoked for saving session and clearing ephemeral while saving credentials`() =
        runTest {
            val email = "test@mega.io"
            val session = "AFasdffW456sdfg"
            val handle = 1536456L
            val user = mock<MegaUser> {
                on { this.email }.thenReturn(email)
                on { this.handle }.thenReturn(handle)
            }
            whenever(megaApiGateway.myUser).thenReturn(user)
            whenever(megaApiGateway.dumpSession).thenReturn(session)
            mockGetUserDataSuccess()
            underTest.saveAccountCredentials()
            verify(credentialsPreferencesGateway).saveSession(session)
            verify(credentialsPreferencesGateway).saveEmail(email)
            verify(ephemeralCredentialsGateway).clear()
        }

    @Test
    fun `test that saveAccountCredentials keeps the stored email when the email of the user is blank`() =
        runTest {
            val user = mock<MegaUser> {
                on { email }.thenReturn("")
                on { handle }.thenReturn(1536456L)
            }
            whenever(megaApiGateway.myUser).thenReturn(user)
            whenever(megaApiGateway.dumpSession).thenReturn("AFasdffW456sdfg")
            mockGetUserDataSuccess()
            underTest.saveAccountCredentials()
            verify(credentialsPreferencesGateway, never()).saveEmail(any())
        }

    private fun mockGetUserDataSuccess() {
        val megaError = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }

        whenever(
            megaApiGateway.getUserData(listener = any())
        ).thenAnswer {
            ((it.arguments[0]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                mock(),
                megaError,
            )
        }
    }

    @Test
    fun `test that account session is returned while saving credentials`() = runTest {
        val email = "test@mega.io"
        val session = "AFasdffW456sdfg"
        val handle = 1536456L
        val user = mock<MegaUser> {
            on { this.email }.thenReturn(email)
            on { this.handle }.thenReturn(handle)
        }
        whenever(megaApiGateway.myUser).thenReturn(user)
        whenever(megaApiGateway.dumpSession).thenReturn(session)
        mockGetUserDataSuccess()
        assertThat(underTest.saveAccountCredentials())
            .isEqualTo(accountSessionMapper(email, session, handle))
    }

    @Test
    fun `test that saveSession is not called when session is null`() = runTest {
        val email = "test@mega.io"
        val handle = 1536456L
        val user = mock<MegaUser> {
            on { this.email }.thenReturn(email)
            on { this.handle }.thenReturn(handle)
        }
        whenever(megaApiGateway.myUser).thenReturn(user)
        whenever(megaApiGateway.dumpSession).thenReturn(null)
        mockGetUserDataSuccess()
        underTest.saveAccountCredentials()
        verify(credentialsPreferencesGateway, never()).saveSession(any())
        verify(ephemeralCredentialsGateway).clear()
    }

    @Test
    fun `test that MegaLocalStorageGateway is invoked for getting account credentials`() =
        runTest {
            whenever(credentialsPreferencesGateway.monitorCredentials()).thenReturn(flowOf(null))
            underTest.getAccountCredentials()
            verify(credentialsPreferencesGateway).monitorCredentials()
        }

    @Test
    fun `test that changeEmail return new email when API returns success`() = runTest {
        val expectedEmail = "myEmail"
        val megaError = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }
        val megaRequest = mock<MegaRequest> {
            on { email }.thenReturn(expectedEmail)
        }
        whenever(megaApiGateway.changeEmail(any(), any())).thenAnswer {
            ((it.arguments[1] as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                megaRequest,
                megaError
            ))
        }
        val actualEmail = underTest.changeEmail(expectedEmail)
        assertEquals(expectedEmail, actualEmail)
    }

    @Test
    fun `test that changeEmail throw EmailInUse exception when API returns API_EACCESS error code`() =
        runTest {
            val expectedEmail = "myEmail"
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_EACCESS)
            }
            val megaRequest = mock<MegaRequest> {
                on { email }.thenReturn(expectedEmail)
            }
            whenever(megaApiGateway.changeEmail(any(), any())).thenAnswer {
                ((it.arguments[1] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    megaRequest,
                    megaError
                ))
            }
            assertThrows<ChangeEmailException.EmailInUse> {
                underTest.changeEmail(expectedEmail)
            }
        }


    @Test
    fun `test that changeEmail throw AlreadyRequested exception when API returns API_EEXIST error code`() =
        runTest {
            val expectedEmail = "myEmail"
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_EEXIST)
            }
            val megaRequest = mock<MegaRequest> {
                on { email }.thenReturn(expectedEmail)
            }
            whenever(megaApiGateway.changeEmail(any(), any())).thenAnswer {
                ((it.arguments[1] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    megaRequest,
                    megaError
                ))
            }
            assertThrows<ChangeEmailException.AlreadyRequested> {
                underTest.changeEmail(expectedEmail)
            }
        }

    @Test
    fun `test that changeEmail throw Unknown exception when API returns common error code`() =
        runTest {
            val expectedEmail = "myEmail"
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_EAGAIN)
            }
            val megaRequest = mock<MegaRequest> {
                on { email }.thenReturn(expectedEmail)
            }
            whenever(megaApiGateway.changeEmail(any(), any())).thenAnswer {
                ((it.arguments[1] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    megaRequest,
                    megaError
                ))
            }
            assertThrows<ChangeEmailException.Unknown> {
                underTest.changeEmail(expectedEmail)
            }
        }

    @Test
    fun `test that changeEmail throws TooManyAttemptsException when API_ETOOMANY error occurs`() =
        runTest {
            val expectedEmail = "myEmail"
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_ETOOMANY)
            }
            val megaRequest = mock<MegaRequest> {
                on { email }.thenReturn(expectedEmail)
            }
            whenever(megaApiGateway.changeEmail(any(), any())).thenAnswer {
                ((it.arguments[1] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    megaRequest,
                    megaError
                ))
            }
            assertThrows<ChangeEmailException.TooManyAttemptsException> {
                underTest.changeEmail(expectedEmail)
            }
        }

    @Test
    fun `test that MegaApiFolderGateway is invoked when resetting accountAuth`() = runTest {
        underTest.resetAccountAuth()
        verify(megaApiFolderGateway).setAccountAuth(null)
    }

    @Test
    fun `test that MegaLocalStorageGateway is invoked for clearing account preferences`() =
        runTest {
            underTest.clearAccountPreferences()
            verify(credentialsPreferencesGateway).clear()
            verify(localStorageGateway).clearPreferences()
            verify(megaLocalRoomGateway).clearOffline()
            verify(localStorageGateway).clearContacts()
            verify(localStorageGateway).clearNonContacts()
            verify(localStorageGateway).clearChatItems()
            verify(localStorageGateway).clearAttributes()
            verify(megaLocalRoomGateway).deleteAllCompletedTransfers()
            verify(chatSettingsPreferenceGateway).clearPreferences()
            verify(megaLocalRoomGateway).deleteAllBackups()
            verify(cameraUploadsSettingsPreferenceGateway).clearPreferences()
        }

    @Test
    fun `test that clearAccountPreferences deletes the chat draft messages`() = runTest {
        underTest.clearAccountPreferences()

        verify(megaLocalRoomGateway).deleteAllChatPendingChanges()
    }

    @Test
    fun `test that clearAccountPreferences saves false as the first launch flag after clearPreferences`() =
        runTest {
            underTest.clearAccountPreferences()

            inOrder(localStorageGateway, appPreferencesGateway) {
                verify(localStorageGateway).clearPreferences()
                verify(appPreferencesGateway).putBoolean(FIRST_LAUNCH_KEY, false)
            }
        }

    @Test
    fun `test that clearAccountPreferences clears the remaining preferences when saving the first launch flag fails`() =
        runTest {
            whenever(appPreferencesGateway.putBoolean(FIRST_LAUNCH_KEY, false))
                .thenAnswer { throw IOException() }

            underTest.clearAccountPreferences()

            verify(credentialsPreferencesGateway).clear()
            verify(megaLocalRoomGateway).clearOffline()
            verify(uiPreferencesGateway).clearSerialisedNavigationItemsPreference()
        }

    @Test
    fun `test that clearAccountPreferences saves the first launch flag when a later cleanup step fails`() =
        runTest {
            whenever(localStorageGateway.clearNonContacts()).thenAnswer { throw RuntimeException() }

            runCatching { underTest.clearAccountPreferences() }

            verify(appPreferencesGateway).putBoolean(FIRST_LAUNCH_KEY, false)
        }

    @Test
    fun `test that setUserHasLoggedIn saves false as the first launch flag`() = runTest {
        underTest.setUserHasLoggedIn()

        verify(appPreferencesGateway).putBoolean(FIRST_LAUNCH_KEY, false)
    }

    @Test
    fun `test that setUserHasLoggedIn does not throw when saving the first launch flag fails`() =
        runTest {
            whenever(appPreferencesGateway.putBoolean(FIRST_LAUNCH_KEY, false))
                .thenAnswer { throw IOException() }

            assertDoesNotThrow { underTest.setUserHasLoggedIn() }
        }

    @Test
    fun `test that CallsPreferencesGateway is invoked for clearing account preferences`() =
        runTest {
            underTest.clearAccountPreferences()
            verify(callsPreferencesGateway).clearPreferences()
        }

    @Test
    fun `test that ChatPreferencesGateway is invoked for clearing account preferences`() =
        runTest {
            underTest.clearAccountPreferences()
            verify(chatPreferencesGateway).clearPreferences()
        }

    @Test
    fun `test that AccountPreferencesGateway is invoked for clearing account preferences`() =
        runTest {
            underTest.clearAccountPreferences()
            verify(accountPreferencesGateway).clearPreferences()
        }

    @Test
    fun `test that clearAccountPreferences clears the navigation items preference`() =
        runTest {
            underTest.clearAccountPreferences()
            verify(uiPreferencesGateway).clearSerialisedNavigationItemsPreference()
        }

    @Test
    fun `test that monitorShow2FADialog is invoked when get2FADialogPreference called`() = runTest {
        whenever(accountPreferencesGateway.monitorShow2FADialog()).thenReturn(flowOf(false))
        underTest.get2FADialogPreference()
        verify(accountPreferencesGateway).monitorShow2FADialog()
    }

    @Test
    fun `test that setDisplay2FADialog is invoked when update2FADialogPreference called`() =
        runTest {
            underTest.update2FADialogPreference(true)
            verify(accountPreferencesGateway).setDisplay2FADialog(true)
        }

    @Test
    fun `test that multiFactorAuthEnabled is invoked when is2FAEnabled called`() =
        runTest {
            whenever(megaApiGateway.accountEmail).thenReturn("email")
            whenever(megaApiGateway.multiFactorAuthEnabled(eq("email"), any())).thenAnswer {
                (it.arguments[1] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock {
                        on { type }.thenReturn(MegaRequest.TYPE_MULTI_FACTOR_AUTH_CHECK)
                        on { flag }.thenReturn(true)
                    },
                    mock { on { errorCode }.thenReturn(MegaError.API_OK) }
                )
            }
            val isEnabled = underTest.is2FAEnabled()
            assertThat(isEnabled).isTrue()
            verify(megaApiGateway).multiFactorAuthEnabled(eq("email"), any())
        }

    @Test
    fun `test that CacheFolderGateway is invoked when clearing app data and cache`() =
        runTest {
            underTest.clearAppDataAndCache()
            verify(cacheGateway).clearCacheDirectory()
            verify(cacheGateway).clearAppData(excludeFileNames)
            verify(cacheGateway).clearSdkCache()
        }

    @Test
    fun `test that clearAppDataAndCache keeps the SDK cache when clearSdkCache is false`() =
        runTest {
            underTest.clearAppDataAndCache(clearSdkCache = false)
            verify(cacheGateway).clearCacheDirectory()
            verify(cacheGateway).clearAppData(excludeFileNames)
            verify(cacheGateway, never()).clearSdkCache()
        }

    @Test
    fun `test that clearAccountPreferences keeps the credentials when clearCredentials is false`() =
        runTest {
            underTest.clearAccountPreferences(clearCredentials = false)
            verify(credentialsPreferencesGateway, never()).clear()
            verify(localStorageGateway).clearPreferences()
            verify(megaLocalRoomGateway).clearOffline()
        }

    @Test
    fun `test that getLatestTargetCopyPreference is not invoked whenever latestTargetTimeStamp is over 60 minutes old`() =
        runTest {
            val latestTargetTimestamp = System.currentTimeMillis().minus(3700000)
            whenever(accountPreferencesGateway.getLatestTargetTimestampCopyPreference()).thenReturn(
                flowOf(latestTargetTimestamp)
            )
            underTest.getLatestTargetCopyPreference()
            verify(accountPreferencesGateway, never()).getLatestTargetCopyPreference()
        }

    @Test
    fun `test that getLatestTargetCopyPreference is invoked whenever latestTargetTimeStamp is less than 60 minutes old`() =
        runTest {
            val latestTargetTimestamp = System.currentTimeMillis().minus(3500000)
            whenever(accountPreferencesGateway.getLatestTargetTimestampCopyPreference()).thenReturn(
                flowOf(latestTargetTimestamp)
            )
            whenever(accountPreferencesGateway.getLatestTargetCopyPreference()).thenReturn(
                flowOf(1234)
            )
            underTest.getLatestTargetCopyPreference()
            verify(accountPreferencesGateway).getLatestTargetCopyPreference()
        }

    @Test
    fun `test that setLatestTargetCopyPreference is invoked when setLatestTargetPathPreference called`() =
        runTest {
            val handle = 1234L
            underTest.setLatestTargetCopyPreference(handle)
            verify(accountPreferencesGateway).setLatestTargetCopyPreference(handle)
        }

    @Test
    fun `test that getLatestTargetMovePreference is not invoked whenever latestTargetTimeStamp is over 60 minutes old`() =
        runTest {
            val latestTargetTimestamp = System.currentTimeMillis().minus(3700000)
            whenever(accountPreferencesGateway.getLatestTargetTimestampMovePreference()).thenReturn(
                flowOf(latestTargetTimestamp)
            )
            underTest.getLatestTargetMovePreference()
            verify(accountPreferencesGateway, never()).getLatestTargetMovePreference()
        }

    @Test
    fun `test that getLatestTargetMovePreference is invoked whenever latestTargetTimeStamp is less than 60 minutes old`() =
        runTest {
            val latestTargetTimestamp = System.currentTimeMillis().minus(3500000)
            whenever(accountPreferencesGateway.getLatestTargetTimestampMovePreference()).thenReturn(
                flowOf(latestTargetTimestamp)
            )
            whenever(accountPreferencesGateway.getLatestTargetMovePreference()).thenReturn(
                flowOf(1234)
            )
            underTest.getLatestTargetMovePreference()
            verify(accountPreferencesGateway).getLatestTargetMovePreference()
        }

    @Test
    fun `test that setLatestTargetMovePreference is invoked when setLatestTargetMovePreference called`() =
        runTest {
            val handle = 1234L
            underTest.setLatestTargetMovePreference(handle)
            verify(accountPreferencesGateway).setLatestTargetMovePreference(handle)
        }

    @Test
    fun `test that ephemeralCredentialsGateway saveEphemeral invoke when calling saveEphemeral`() =
        runTest {
            val ephemeral = mock<EphemeralCredentials>()
            underTest.saveEphemeral(ephemeral)
            verify(ephemeralCredentialsGateway).save(ephemeral)
        }

    @Test
    fun `test that ephemeralCredentialsGateway clear invoke when calling clearEphemeral`() =
        runTest {
            underTest.clearEphemeral()
            verify(ephemeralCredentialsGateway).clear()
        }

    @Test
    fun `test that ephemeralCredentialsGateway monitorEphemeralCredentials invoke when calling monitorEphemeralCredentials`() =
        runTest {
            underTest.monitorEphemeralCredentials()
            verify(ephemeralCredentialsGateway).monitorEphemeralCredentials()
        }

    @Test
    fun `test that appEventGateway monitorRefreshSession invoke when calling monitorRefreshSession`() =
        runTest {
            underTest.monitorRefreshSession()
            verify(appEventGateway).monitorRefreshSession()
        }

    @Test
    fun `test that appEventGateway broadcastRefreshSession invoke when calling broadcastRefreshSession`() =
        runTest {
            underTest.broadcastRefreshSession()
            verify(appEventGateway).broadcastRefreshSession()
        }

    @Test
    fun `test that invoke correctly when call renameMkFileIfNeeded`() =
        runTest {
            val relativePath = "/Mega.txt"
            val newName = "newName"
            val file = mock<File>()
            whenever(fileGateway.buildExternalStorageFile(relativePath)).thenReturn(file)
            underTest.renameRecoveryKeyFile(relativePath, newName)
            verify(fileGateway).buildExternalStorageFile(relativePath)
            verify(fileGateway).renameFile(file, newName)
        }

    @Test
    fun `test that valid file is returned when getRecoveryKeyFile is invoked and recovery key is valid `() =
        runTest {
            val recoveryKey = "qwerty"
            val file = mock<File>()
            whenever(megaApiGateway.getExportMasterKey()).thenReturn(recoveryKey)
            whenever(recoveryKeyToFileMapper(recoveryKey)).thenReturn(file)
            val result = underTest.getRecoveryKeyFile()
            assertThat(result).isEqualTo(file)
        }

    @Test
    fun `test that null is returned when getRecoveryKeyFile is invoked and getExportMasterKey is null`() =
        runTest {
            whenever(megaApiGateway.getExportMasterKey()).thenReturn(null)
            val result = underTest.getRecoveryKeyFile()
            assertThat(result).isNull()
        }

    @Test
    fun `test that isCookieBannerEnabled returns general MegaException when MegaApi returns errors other than API_EACCESS or API_OK`() =
        runTest {

            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_EEXIST)
            }

            whenever(
                megaApiGateway.getUserData(listener = any())
            ).thenAnswer {
                ((it.arguments[0]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    megaError,
                )
            }

            assertThrows<MegaException> {
                underTest.isCookieBannerEnabled()
            }
        }


    private fun provideGetCookieSettingsParameters() = listOf(
        Arguments.of(
            MegaError.API_OK, setOf(CookieType.ADVERTISEMENT, CookieType.ANALYTICS)
        ),
        Arguments.of(MegaError.API_ENOENT, emptySet<CookieType>()),
    )

    @ParameterizedTest(name = "return cookie settings: {1} when MegaApi returns error code: {0}")
    @MethodSource("provideGetCookieSettingsParameters")
    fun `test that getCookieSettings returns the right cookie settings when MegaApi returns specific Mega Errors`(
        input: Int,
        expectedCookieSettings: Set<CookieType>,
    ) = runTest {

        val megaError = mock<MegaError> {
            on { errorCode }.thenReturn(input)
        }

        whenever(cookieSettingsMapper(any())).thenReturn(expectedCookieSettings)
        whenever(
            megaApiGateway.getCookieSettings(listener = any())
        ).thenAnswer {
            ((it.arguments[0]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                mock(),
                megaError,
            )
        }

        val result = underTest.getCookieSettings()
        assertThat(result).isEqualTo(expectedCookieSettings)
    }

    @Test
    fun `test that getCookieSettings returns general MegaException when MegaApi returns errors other than API_ENOENT or API_OK`() =
        runTest {

            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_EEXIST)
            }

            whenever(
                megaApiGateway.getCookieSettings(listener = any())
            ).thenAnswer {
                ((it.arguments[0]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    megaError,
                )
            }

            assertThrows<MegaException> {
                underTest.getCookieSettings()
            }
        }

    @Test
    fun `test that isCookieBannerEnabled returns success when MegaApi returns API_OK`() = runTest {
        val megaError = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }

        whenever(
            megaApiGateway.getUserData(listener = any())
        ).thenAnswer {
            ((it.arguments[0]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                mock(),
                megaError,
            )
        }

        underTest.isCookieBannerEnabled()
        verify(megaApiGateway).isCookieBannerEnabled()
    }

    @Test
    fun `test that setCookieSettings is success when MegaApi returns API_OK`() = runTest {
        val cookieSettings = setOf(CookieType.ADVERTISEMENT, CookieType.ANALYTICS)
        val megaError = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }

        whenever(
            megaApiGateway.setCookieSettings(
                any(),
                listener = any()
            )
        ).thenAnswer {
            ((it.arguments[1]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                mock(),
                megaError,
            )
        }

        underTest.setCookieSettings(cookieSettings)
    }

    @Test
    fun `test that setCookieSettings returns general MegaException when MegaApi returns errors other than API_OK`() =
        runTest {

            val cookieSettings = setOf(CookieType.ADVERTISEMENT, CookieType.ANALYTICS)
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_EEXIST)
            }

            whenever(
                megaApiGateway.setCookieSettings(
                    any(),
                    listener = any()
                )
            ).thenAnswer {
                ((it.arguments[1]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    megaError,
                )
            }

            assertThrows<MegaException> {
                underTest.setCookieSettings(cookieSettings)
            }
        }

    @Test
    fun `test that appEventGateway invokes monitorCookieSettingsSaved when calling monitorCookieSettingsSaved`() =
        runTest {
            underTest.monitorCookieSettingsSaved()
            verify(appEventGateway).monitorCookieSettings
        }

    @Test
    fun `test that appEventGateway invokes broadcastCookieSettings when calling broadcastCookieSettings`() =
        runTest {
            val cookieSettings = setOf(CookieType.ADVERTISEMENT, CookieType.ANALYTICS)
            underTest.broadcastCookieSettings(cookieSettings)
            verify(appEventGateway).broadcastCookieSettings(cookieSettings)
        }

    @Test
    fun `test that kill other sessions is successful`() = runTest {
        val megaError = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }
        whenever(megaApiGateway.getInvalidHandle()).thenReturn(-1L)
        whenever(
            megaApiGateway.killSession(
                sessionHandle = any(),
                listener = any(),
            )
        ).thenAnswer {
            ((it.arguments[1]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                api = mock(),
                request = mock(),
                error = megaError,
            )
        }
        assertDoesNotThrow { underTest.killOtherSessions() }
    }

    @Test
    fun `test that kill other sessions throws a mega exception when the sdk returns an error`() =
        runTest {
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_EFAILED)
            }
            whenever(megaApiGateway.getInvalidHandle()).thenReturn(-1L)
            whenever(
                megaApiGateway.killSession(
                    sessionHandle = any(),
                    listener = any(),
                )
            ).thenAnswer {
                ((it.arguments[1]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock(),
                    error = megaError,
                )
            }
            assertThrows<MegaException> { underTest.killOtherSessions() }
        }

    @Test
    fun `test that confirm cancel account is successful`() = runTest {
        val megaError = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }
        whenever(
            megaApiGateway.confirmCancelAccount(
                link = any(),
                pwd = any(),
                listener = any(),
            )
        ).thenAnswer {
            ((it.arguments[2]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                api = mock(),
                request = mock(),
                error = megaError,
            )
        }
        assertDoesNotThrow {
            underTest.confirmCancelAccount(
                cancellationLink = "cancellation/link",
                accountPassword = "accountPassword"
            )
        }
    }

    @Test
    fun `test that confirm cancel account throws an incorrect password mega exception when the sdk finds the password incorrect`() =
        runTest {
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_ENOENT)
            }
            whenever(
                megaApiGateway.confirmCancelAccount(
                    link = any(),
                    pwd = any(),
                    listener = any(),
                )
            ).thenAnswer {
                ((it.arguments[2]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock(),
                    error = megaError,
                )
            }
            assertThrows<ConfirmCancelAccountException.IncorrectPassword> {
                underTest.confirmCancelAccount(
                    cancellationLink = "cancellation/link",
                    accountPassword = "accountPassword"
                )
            }
        }

    @Test
    fun `test that confirm cancel account throws an unknown mega exception when the sdk returns a different error`() =
        runTest {
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_ENOENT + 1)
            }
            whenever(
                megaApiGateway.confirmCancelAccount(
                    link = any(),
                    pwd = any(),
                    listener = any(),
                )
            ).thenAnswer {
                ((it.arguments[2]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock(),
                    error = megaError,
                )
            }
            assertThrows<ConfirmCancelAccountException.Unknown> {
                underTest.confirmCancelAccount(
                    cancellationLink = "cancellation/link",
                    accountPassword = "accountPassword"
                )
            }
        }

    @Test
    fun `test that confirm change email returns the new email address when the sdk is successful`() =
        runTest {
            val expectedEmail = "newemail@gmail.com"
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_OK)
            }
            val megaRequest = mock<MegaRequest> {
                on { email }.thenReturn(expectedEmail)
            }
            whenever(
                megaApiGateway.confirmChangeEmail(
                    link = any(),
                    pwd = any(),
                    listener = any(),
                )
            ).thenAnswer {
                ((it.arguments[2]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = megaRequest,
                    error = megaError,
                )
            }
            val actualEmail = underTest.confirmChangeEmail(
                changeEmailLink = "change/email/link",
                accountPassword = "accountPassword",
            )
            assertThat(actualEmail).isEqualTo(expectedEmail)
        }

    @Test
    fun `test that confirm change email throws an email already in use mega exception when the sdk finds the email already in use`() =
        runTest {
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_EEXIST)
            }
            whenever(
                megaApiGateway.confirmChangeEmail(
                    link = any(),
                    pwd = any(),
                    listener = any(),
                )
            ).thenAnswer {
                ((it.arguments[2]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock(),
                    error = megaError,
                )
            }
            assertThrows<ConfirmChangeEmailException.EmailAlreadyInUse> {
                underTest.confirmChangeEmail(
                    changeEmailLink = "change/email/link",
                    accountPassword = "accountPassword",
                )
            }
        }

    @Test
    fun `test that confirm change email throws an incorrect password mega exception when the sdk finds the password incorrect`() =
        runTest {
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_ENOENT)
            }
            whenever(
                megaApiGateway.confirmChangeEmail(
                    link = any(),
                    pwd = any(),
                    listener = any(),
                )
            ).thenAnswer {
                ((it.arguments[2]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock(),
                    error = megaError,
                )
            }
            assertThrows<ConfirmChangeEmailException.IncorrectPassword> {
                underTest.confirmChangeEmail(
                    changeEmailLink = "change/email/link",
                    accountPassword = "accountPassword",
                )
            }
        }

    @Test
    fun `test that confirm change email throws an unknown mega exception when the sdk returns a different error`() =
        runTest {
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(API_EEXPIRED)
            }
            whenever(
                megaApiGateway.confirmChangeEmail(
                    link = any(),
                    pwd = any(),
                    listener = any(),
                )
            ).thenAnswer {
                ((it.arguments[2]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock(),
                    error = megaError,
                )
            }
            assertThrows<ConfirmChangeEmailException.Unknown> {
                underTest.confirmChangeEmail(
                    changeEmailLink = "change/email/link",
                    accountPassword = "accountPassword",
                )
            }
        }

    @Test
    fun `test that get user data returns Unit when the sdk is successful`() = runTest {
        // Given
        val megaErrorCode = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }
        whenever(
            megaApiGateway.getUserData(
                listener = any()
            )
        ).thenAnswer {
            ((it.arguments[0]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                api = mock(),
                request = mock(),
                error = megaErrorCode
            )
        }

        // When
        val actual = underTest.getUserData()

        // Then
        verify(appEventGateway).broadcastMiscState(MiscLoadedState.MethodCalled)
        verify(megaApiGateway).getUserData(any())
        assertThat(actual).isEqualTo(Unit)
    }

    @Test
    fun `test that get user data saves email when accountEmail exists`() = runTest {
        // Given
        val email = "test@mega.io"
        val megaErrorCode = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }
        whenever(megaApiGateway.accountEmail).thenReturn(email)
        whenever(
            megaApiGateway.getUserData(
                listener = any()
            )
        ).thenAnswer {
            ((it.arguments[0]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                api = mock(),
                request = mock(),
                error = megaErrorCode
            )
        }

        // When
        underTest.getUserData()

        // Then
        verify(appEventGateway).broadcastMiscState(MiscLoadedState.MethodCalled)
        verify(megaApiGateway).getUserData(any())
        verify(credentialsPreferencesGateway).saveEmail(email)
    }

    @ParameterizedTest(name = "when the sdk returns {0} error code which is not a success code")
    @MethodSource("provideMegaError")
    fun `test that get user data throws an error`(megaError: Int) = runTest {
        // Given
        val megaErrorCode = mock<MegaError> {
            on { errorCode }.thenReturn(megaError)
        }
        whenever(
            megaApiGateway.getUserData(
                listener = any()
            )
        ).thenAnswer {
            ((it.arguments[0]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                api = mock(),
                request = mock(),
                error = megaErrorCode
            )
        }

        // Then
        assertThrows<MegaException> {
            underTest.getUserData()
        }
        verify(appEventGateway).broadcastMiscState(MiscLoadedState.MethodCalled)
    }

    private fun provideMegaError() = Stream.of(
        Arguments.of(MegaError.API_EINTERNAL),
        Arguments.of(MegaError.API_EARGS),
        Arguments.of(MegaError.API_EAGAIN),
        Arguments.of(MegaError.API_ERATELIMIT),
        Arguments.of(MegaError.API_EFAILED),
        Arguments.of(MegaError.API_ETOOMANY),
        Arguments.of(MegaError.API_ERANGE),
        Arguments.of(API_EEXPIRED),
        Arguments.of(MegaError.API_ENOENT),
        Arguments.of(MegaError.API_ECIRCULAR),
        Arguments.of(MegaError.API_EACCESS),
        Arguments.of(MegaError.API_EEXIST),
        Arguments.of(MegaError.API_EINCOMPLETE),
        Arguments.of(MegaError.API_EKEY),
        Arguments.of(MegaError.API_ESID),
        Arguments.of(MegaError.API_EBLOCKED),
        Arguments.of(MegaError.API_EOVERQUOTA),
        Arguments.of(MegaError.API_ETEMPUNAVAIL),
        Arguments.of(MegaError.API_ETOOMANYCONNECTIONS),
        Arguments.of(MegaError.API_EWRITE),
        Arguments.of(MegaError.API_EREAD),
        Arguments.of(MegaError.API_EAPPKEY),
        Arguments.of(MegaError.API_ESSL),
        Arguments.of(MegaError.API_EGOINGOVERQUOTA),
        Arguments.of(MegaError.API_EMFAREQUIRED),
        Arguments.of(MegaError.API_EMASTERONLY),
        Arguments.of(MegaError.API_EBUSINESSPASTDUE),
        Arguments.of(MegaError.API_EPAYWALL),
        Arguments.of(MegaError.PAYMENT_ECARD),
        Arguments.of(MegaError.PAYMENT_EBILLING),
        Arguments.of(MegaError.PAYMENT_EFRAUD),
        Arguments.of(MegaError.PAYMENT_ETOOMANY),
        Arguments.of(MegaError.PAYMENT_EBALANCE),
        Arguments.of(MegaError.PAYMENT_EGENERIC),
        Arguments.of(MegaError.LOCAL_ENOSPC)
    )

    @Test
    fun `test that the sdk broadcast the update user data event when execute the broadcast method in repository`() =
        runTest {
            // When
            underTest.broadcastUpdateUserData()

            // Then
            verify(appEventGateway).broadcastUpdateUserData()
        }

    @Test
    fun `test that update user data should receives events when execute the sdk is broadcasting`() =
        runTest {
            // Given
            val updateUserDataEvent = MutableSharedFlow<Unit>()
            whenever(appEventGateway.monitorUpdateUserData()).thenReturn(updateUserDataEvent)

            underTest.monitorUpdateUserData().test {
                // When
                updateUserDataEvent.emit(Unit)

                // Then
                assertThat(expectMostRecentItem()).isEqualTo(Unit)
            }
        }

    @Test
    fun `test that monitorLastRegisteredEmail is invoked when monitorLastRegisteredEmail called`() =
        runTest {
            whenever(accountPreferencesGateway.monitorLastRegisteredEmail()).thenReturn(
                flowOf("email")
            )
            underTest.getLastRegisteredEmail()
            verify(accountPreferencesGateway).monitorLastRegisteredEmail()
        }

    @Test
    fun `test that setLastRegisteredEmail is invoked when saveLastRegisteredEmail called`() =
        runTest {
            underTest.saveLastRegisteredEmail("email")
            verify(accountPreferencesGateway).setLastRegisteredEmail("email")
        }

    @Test
    fun `test that clearLastRegisteredEmail is invoked when clearLastRegisteredEmail called`() =
        runTest {
            underTest.clearLastRegisteredEmail()
            verify(accountPreferencesGateway).clearLastRegisteredEmail()
        }

    @Test
    fun `test that query cancel link returns the queried link when the sdk is successful`() =
        runTest {
            val expectedLink = "expected/link"
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_OK)
            }
            val megaRequest = mock<MegaRequest> {
                on { link }.thenReturn(expectedLink)
            }
            whenever(
                megaApiGateway.queryCancelLink(
                    link = any(),
                    listener = any(),
                )
            ).thenAnswer {
                ((it.arguments[1]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = megaRequest,
                    error = megaError,
                )
            }

            val actualLink = underTest.queryCancelLink("link/to/query")
            assertThat(actualLink).isEqualTo(expectedLink)
        }

    @Test
    fun `test that query cancel link throws an unrelated account cancellation link mega exception`() =
        runTest {
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_EACCESS)
            }
            whenever(
                megaApiGateway.queryCancelLink(
                    link = any(),
                    listener = any(),
                )
            ).thenAnswer {
                ((it.arguments[1]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock(),
                    error = megaError,
                )
            }

            assertThrows<QueryCancelLinkException.UnrelatedAccountCancellationLink> {
                underTest.queryCancelLink("link/to/query")
            }
        }

    @Test
    fun `test that query cancel link throws an expired account cancellation link mega exception`() =
        runTest {
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(API_EEXPIRED)
            }
            whenever(
                megaApiGateway.queryCancelLink(
                    link = any(),
                    listener = any(),
                )
            ).thenAnswer {
                ((it.arguments[1]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock(),
                    error = megaError,
                )
            }

            assertThrows<QueryCancelLinkException.ExpiredAccountCancellationLink> {
                underTest.queryCancelLink("link/to/query")
            }
        }

    @Test
    fun `test that query cancel link throws an unknown mega exception when the sdk returns a different error`() =
        runTest {
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_ENOENT)
            }
            whenever(
                megaApiGateway.queryCancelLink(
                    link = any(),
                    listener = any(),
                )
            ).thenAnswer {
                ((it.arguments[1]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock(),
                    error = megaError,
                )
            }

            assertThrows<QueryCancelLinkException.Unknown> {
                underTest.queryCancelLink("link/to/query")
            }
        }

    @Test
    fun `test that query change email link returns the queried link when the sdk is successful`() =
        runTest {
            val expectedLink = "expected/email/link"
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_OK)
            }
            val megaRequest = mock<MegaRequest> {
                on { link }.thenReturn(expectedLink)
            }
            whenever(
                megaApiGateway.queryChangeEmailLink(
                    link = any(),
                    listener = any(),
                )
            ).thenAnswer {
                ((it.arguments[1]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = megaRequest,
                    error = megaError,
                )
            }

            val actualLink = underTest.queryChangeEmailLink("email/link/to/query")
            assertThat(actualLink).isEqualTo(expectedLink)
        }

    @Test
    fun `test that query change email link throws a link not generated mega exception`() =
        runTest {
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_EACCESS)
            }
            whenever(
                megaApiGateway.queryChangeEmailLink(
                    link = any(),
                    listener = any(),
                )
            ).thenAnswer {
                ((it.arguments[1]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock(),
                    error = megaError,
                )
            }

            assertThrows<QueryChangeEmailLinkException.LinkNotGenerated> {
                underTest.queryChangeEmailLink("email/link/to/query")
            }
        }

    @Test
    fun `test that query change email link throws an unknown mega exception when the sdk returns a different error`() =
        runTest {
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_ENOENT)
            }
            whenever(
                megaApiGateway.queryChangeEmailLink(
                    link = any(),
                    listener = any(),
                )
            ).thenAnswer {
                ((it.arguments[1]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock(),
                    error = megaError,
                )
            }

            assertThrows<QueryChangeEmailLinkException.Unknown> {
                underTest.queryChangeEmailLink("email/link/to/query")
            }
        }

    @Test
    fun `test that the sdk successfully cancels a registration process`() = runTest {
        val megaErrorCode = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }
        val email = "test@test.com"
        val megaRequest = mock<MegaRequest> {
            on { it.email }.thenReturn(email)
        }
        whenever(
            megaApiGateway.cancelCreateAccount(
                listener = any()
            )
        ).thenAnswer {
            ((it.arguments[0]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                api = mock(),
                request = megaRequest,
                error = megaErrorCode
            )
        }

        val actual = underTest.cancelCreateAccount()

        assertThat(actual).isEqualTo(email)
        verify(megaApiGateway).cancelCreateAccount(any())
    }

    @Test
    fun `test that monitor credentials returns correctly`() = runTest {
        val credentials = mock<UserCredentials>()
        whenever(credentialsPreferencesGateway.monitorCredentials()).thenReturn(flowOf(credentials))
        underTest.monitorCredentials().test {
            assertThat(awaitItem()).isEqualTo(credentials)
            awaitComplete()
        }
    }

    @Test
    fun `test that credentialsPreferencesGateway calls save when setCredentials called`() =
        runTest {
            val credentials = mock<UserCredentials>()
            underTest.setCredentials(credentials)
            verify(credentialsPreferencesGateway).save(credentials)
        }

    @Test
    fun `test that credentialsPreferencesGateway calls clear when clearCredentials called`() =
        runTest {
            underTest.clearCredentials()
            verify(credentialsPreferencesGateway).clear()
        }

    @ParameterizedTest
    @NullSource
    @MethodSource("provideMyUser")
    fun `test that the correct mapped user is returned when getting the current user`(user: MegaUser?) =
        runTest {
            whenever(megaApiGateway.myUser) doReturn user

            val actual = underTest.getCurrentUser()

            val expected = user?.let { userMapper(it) }
            assertThat(actual).isEqualTo(expected)
        }

    private fun provideMyUser() = Stream.of(
        Arguments.of(
            mock<MegaUser> {
                on { handle }.thenReturn(1L)
                on { email }.thenReturn(mockEmail)
            }
        )
    )

    @Test
    fun `test that current storage state is returned when getStorageState is called`() = runTest {
        val expectedStorageState = StorageState.Green
        whenever(megaApiGateway.getUserAttribute(any(), any())).thenAnswer {
            (it.arguments[1] as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                mock {
                    on { number }.thenReturn(0)
                },
                mock {
                    on { errorCode }.thenReturn(MegaError.API_OK)
                }
            )
        }
        whenever(storageStateMapper(any())).thenReturn(expectedStorageState)
        val result = underTest.getStorageState()
        assertThat(result).isEqualTo(expectedStorageState)
    }

    @Test
    fun `test that get storage state throws an exception when the api returns an error`() =
        runTest {
            val api = mock<MegaApiJava>()
            val request = mock<MegaRequest> {
                on { number }.thenReturn(-9)
            }
            val error = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_OK + 1)
            }

            whenever(megaApiGateway.getUserAttribute(any(), any())).thenAnswer {
                (it.arguments[1] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api,
                    request,
                    error
                )
            }
            whenever(storageStateMapper(any())).thenReturn(StorageState.Unknown)
            assertThrows<MegaException> {
                underTest.getStorageState()
            }
        }

    @Test
    fun `test that uiPreferencesGateway sets timestamp when almost full storage quota banner was closed`() =
        runTest {
            val timestamp = 123456L
            underTest.setAlmostFullStorageBannerClosingTimestamp(timestamp)
            verify(uiPreferencesGateway).setAlmostFullStorageBannerClosingTimestamp(timestamp)
        }

    @Test
    fun `test that uiPreferencesGateway invokes monitorAlmostFullStorageBannerClosingTimestamp function`() =
        runTest {
            val timestamp = 123456L
            whenever(uiPreferencesGateway.monitorAlmostFullStorageBannerClosingTimestamp()).thenReturn(
                flowOf(timestamp)
            )
            underTest.monitorAlmostFullStorageBannerClosingTimestamp().test {
                assertThat(awaitItem()).isEqualTo(timestamp)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that create account is successful when SDK returns success`() =
        runTest {
            val userEmail = "email"
            val userPassword = "password"
            val userSessionKey = "sessionKey"
            val userFirstName = "firstName"
            val userLastName = "lastName"

            val expectedResult = EphemeralCredentials(
                email = userEmail,
                password = userPassword,
                session = userSessionKey,
                firstName = userFirstName,
                lastName = userLastName
            )
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_OK)
            }
            val megaRequest = mock<MegaRequest> {
                on { email }.thenReturn(userEmail)
                on { password }.thenReturn(userPassword)
                on { sessionKey }.thenReturn(userSessionKey)
                on { name }.thenReturn(userFirstName)
                on { text }.thenReturn(userLastName)
            }
            whenever(
                megaApiGateway.createAccount(
                    email = any(),
                    password = any(),
                    firstName = any(),
                    lastName = any(),
                    listener = any(),
                )
            ).thenAnswer {
                ((it.arguments[4]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = megaRequest,
                    error = megaError,
                )
            }
            val actualResult = underTest.createAccount(
                email = userEmail,
                password = userPassword,
                firstName = userFirstName,
                lastName = userLastName
            )
            assertThat(actualResult).isEqualTo(expectedResult)
        }

    @Test
    fun `test that create account throws AccountAlreadyExists Exception when SDK returns account exists error`() =
        runTest {
            val userEmail = "email"
            val userPassword = "password"
            val userFirstName = "firstName"
            val userLastName = "lastName"

            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_EEXIST)
            }
            val megaRequest = mock<MegaRequest>()

            whenever(
                megaApiGateway.createAccount(
                    email = any(),
                    password = any(),
                    firstName = any(),
                    lastName = any(),
                    listener = any(),
                )
            ).thenAnswer {
                ((it.arguments[4]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = megaRequest,
                    error = megaError,
                )
            }

            assertThrows<CreateAccountException.AccountAlreadyExists> {
                underTest.createAccount(
                    email = userEmail,
                    password = userPassword,
                    firstName = userFirstName,
                    lastName = userLastName
                )
            }
        }

    @Test
    fun `test that create account throws Unknown Exception when SDK returns generic error`() =
        runTest {
            val userEmail = "email"
            val userPassword = "password"
            val userFirstName = "firstName"
            val userLastName = "lastName"

            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_EINTERNAL)
            }
            val megaRequest = mock<MegaRequest>()

            whenever(
                megaApiGateway.createAccount(
                    email = any(),
                    password = any(),
                    firstName = any(),
                    lastName = any(),
                    listener = any(),
                )
            ).thenAnswer {
                ((it.arguments[4]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = megaRequest,
                    error = megaError,
                )
            }

            assertThrows<CreateAccountException.Unknown> {
                underTest.createAccount(
                    email = userEmail,
                    password = userPassword,
                    firstName = userFirstName,
                    lastName = userLastName
                )
            }
        }

    @Test
    fun `test that monitorMiscState is invoked when monitorMiscState called`() =
        runTest {
            val flow = flowOf(MiscLoadedState.FlagsReady)
            whenever(appEventGateway.monitorMiscState()).thenReturn(flow)
            underTest.monitorMiscState().test {
                assertThat(awaitItem()).isEqualTo(MiscLoadedState.FlagsReady)
                awaitComplete()
            }
        }

    @Test
    fun `test that getCurrentMiscState is invoked when getCurrentMiscState called`() =
        runTest {
            val state = MiscLoadedState.FlagsReady
            whenever(appEventGateway.getCurrentMiscState()).thenReturn(state)
            assertThat(underTest.getCurrentMiscState()).isEqualTo(state)
            verify(appEventGateway).getCurrentMiscState()
        }

    @Test
    fun `test that appEventGateway invokes broadcastMiscState when calling broadcastMiscState`() =
        runTest {
            val state = MiscLoadedState.FlagsReady
            underTest.broadcastMiscState(state)
            verify(appEventGateway).broadcastMiscState(state)
        }

    @Test
    fun `test resumeCreateAccount throws MegaException`() = runTest {
        val session = "test_session"
        val megaError = mock<MegaError> {
            on { errorCode } doReturn MegaError.API_EFAILED
        }

        whenever(megaApiGateway.resumeCreateAccount(any(), any())).thenAnswer {
            val listener = it.arguments[1] as OptionalMegaRequestListenerInterface
            listener.onRequestFinish(mock(), mock(), megaError)
        }

        assertThrows<MegaException> {
            underTest.resumeCreateAccount(session)
        }
    }

    @Test
    fun `test that resumeCreateAccount returns success`() = runTest {
        val session = "test_session"
        whenever(megaApiGateway.resumeCreateAccount(any(), any())).thenAnswer {
            (it.arguments[1] as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                mock(),
                mock { on { errorCode }.thenReturn(MegaError.API_OK) }
            )
        }
        assertDoesNotThrow {
            underTest.resumeCreateAccount(session)
        }
    }

    @Test
    fun `test that queryResetPasswordLink returns email when link is valid`() = runTest {
        val link = "validLink"
        val email = "test@example.com"
        val isRequiredRecoveryKey = false
        val request = mock<MegaRequest> {
            on { this.email }.thenReturn(email)
            on { this.flag }.thenReturn(isRequiredRecoveryKey)
        }

        whenever(megaApiGateway.queryResetPasswordLink(eq(link), any())).thenAnswer {
            (it.arguments[1] as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                request,
                mock { on { errorCode }.thenReturn(MegaError.API_OK) }
            )
        }

        val result = underTest.queryResetPasswordLink(link)

        assertThat(result.email).isEqualTo(email)
        assertThat(result.isRequiredRecoveryKey).isEqualTo(isRequiredRecoveryKey)
    }

    @Test
    fun `test that queryResetPasswordLink throws LinkExpired exception when link is expired`() =
        runTest {
            val link = "expiredLink"

            whenever(megaApiGateway.queryResetPasswordLink(eq(link), any())).thenAnswer {
                (it.arguments[1] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(API_EEXPIRED) }
                )
            }

            val exception = assertThrows<ResetPasswordLinkException.LinkExpired> {
                underTest.queryResetPasswordLink(link)
            }

            assertThat(exception).isInstanceOf(ResetPasswordLinkException.LinkExpired::class.java)
        }

    @Test
    fun `test that queryResetPasswordLink throws LinkAccessDenied exception when link is unrelated`() =
        runTest {
            val link = "unrelatedLink"

            whenever(megaApiGateway.queryResetPasswordLink(eq(link), any())).thenAnswer {
                (it.arguments[1] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(API_EACCESS) }
                )
            }

            val exception = assertThrows<ResetPasswordLinkException.LinkAccessDenied> {
                underTest.queryResetPasswordLink(link)
            }

            assertThat(exception).isInstanceOf(ResetPasswordLinkException.LinkAccessDenied::class.java)
        }

    @Test
    fun `test that queryResetPasswordLink throws LinkInvalid exception for other errors`() =
        runTest {
            val link = "invalidLink"

            whenever(megaApiGateway.queryResetPasswordLink(eq(link), any())).thenAnswer {
                (it.arguments[1] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock(),
                    mock { on { errorCode }.thenReturn(API_EINTERNAL) }
                )
            }

            val exception = assertThrows<ResetPasswordLinkException.LinkInvalid> {
                underTest.queryResetPasswordLink(link)
            }

            assertThat(exception).isInstanceOf(ResetPasswordLinkException.LinkInvalid::class.java)
        }

    // generate unit test for 2 new functions setLoggedOutFromAnotherLocation and monitorLoggedOutFromAnotherLocation

    @Test
    fun `test that setLoggedOutFromAnotherLocation is invoked when setLoggedOutFromAnotherLocation called`() =
        runTest {
            val isLoggedOut = true
            underTest.setLoggedOutFromAnotherLocation(isLoggedOut)
            verify(appEventGateway).setLoggedOutFromAnotherLocation(isLoggedOut)
        }

    @Test
    fun `test that monitorLoggedOutFromAnotherLocation is invoked when monitorLoggedOutFromAnotherLocation called`() =
        runTest {
            whenever(appEventGateway.monitorLoggedOutFromAnotherLocation()).thenReturn(flowOf(true))
            underTest.monitorLoggedOutFromAnotherLocation().test {
                assertThat(awaitItem()).isEqualTo(true)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that setIsUnverifiedBusinessAccount is invoked when setIsUnverifiedBusinessAccount called`() =
        runTest {
            val isUnverified = true
            underTest.setIsUnverifiedBusinessAccount(isUnverified)
            verify(appEventGateway).setIsUnverifiedBusinessAccount(isUnverified)
        }

    @Test
    fun `test that monitorIsUnverifiedBusinessAccount is invoked when monitorIsUnverifiedBusinessAccount called`() =
        runTest {
            whenever(appEventGateway.monitorIsUnverifiedBusinessAccount()).thenReturn(flowOf(true))
            underTest.monitorIsUnverifiedBusinessAccount().test {
                assertThat(awaitItem()).isEqualTo(true)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that setLastPurgeAcknowledged succeeds when MegaApi returns API_OK`() = runTest {
        val ts = 1_700_000_000L
        val megaError = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }
        val megaRequest = mock<MegaRequest>()
        whenever(
            megaApiGateway.setLastPurgeAcknowledged(ts = eq(ts), listener = any())
        ).thenAnswer {
            ((it.arguments[1]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                megaRequest,
                megaError,
            )
        }

        underTest.setLastPurgeAcknowledged(ts)

        verify(megaApiGateway).setLastPurgeAcknowledged(ts = eq(ts), listener = any())
    }

    @Test
    fun `test that setLastPurgeAcknowledged throws MegaException when MegaApi returns an error`() =
        runTest {
            val ts = 1_700_000_000L
            val megaError = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_EACCESS)
            }
            val megaRequest = mock<MegaRequest>()
            whenever(
                megaApiGateway.setLastPurgeAcknowledged(ts = eq(ts), listener = any())
            ).thenAnswer {
                ((it.arguments[1]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    megaRequest,
                    megaError,
                )
            }

            assertThrows<MegaException> {
                underTest.setLastPurgeAcknowledged(ts)
            }
        }

    @Test
    fun `test that monitorSuppressedPurgeTimestamp emits the timestamp set by setSuppressedPurgeTimestamp`() =
        runTest {
            val ts = 1_700_000_000L

            underTest.monitorSuppressedPurgeTimestamp().test {
                assertThat(awaitItem()).isNull()

                underTest.setSuppressedPurgeTimestamp(ts)

                assertThat(awaitItem()).isEqualTo(ts)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that monitorAccountInactivity emits the account inactivity mapped from a last purge event`() =
        runTest {
            val megaEvent = mock<MegaEvent>()
            val lastPurgeEvent = LastPurgeEvent(
                handle = 1L,
                ts = 1_700_000_000L,
                reason = REASON_INACTIVE,
                warningTs = null,
                lastActiveTs = 1_704_067_200L,
            )
            val expected = AccountInactivity(inactivityMonths = 3, purgeTimestamp = 1_700_000_000L)
            whenever(megaApiGateway.globalUpdates)
                .thenReturn(flowOf(GlobalUpdate.OnEvent(megaEvent)))
            whenever(eventMapper(megaEvent)).thenReturn(lastPurgeEvent)
            whenever(accountInactivityMapper(lastPurgeEvent)).thenReturn(expected)

            underTest.monitorAccountInactivity().test {
                assertThat(awaitItem()).isEqualTo(expected)
                awaitComplete()
            }
        }

    @Test
    fun `test that monitorAccountInactivity does not emit when the mapper returns null`() =
        runTest {
            val megaEvent = mock<MegaEvent>()
            val lastPurgeEvent = LastPurgeEvent(
                handle = 1L,
                ts = 1_700_000_000L,
                reason = REASON_NOT_INACTIVE,
                warningTs = null,
                lastActiveTs = 0L,
            )
            whenever(megaApiGateway.globalUpdates)
                .thenReturn(flowOf(GlobalUpdate.OnEvent(megaEvent)))
            whenever(eventMapper(megaEvent)).thenReturn(lastPurgeEvent)
            whenever(accountInactivityMapper(lastPurgeEvent)).thenReturn(null)

            underTest.monitorAccountInactivity().test {
                awaitComplete()
            }
        }

    private companion object {
        private const val REASON_INACTIVE = 4
        private const val REASON_NOT_INACTIVE = 1
    }
}
