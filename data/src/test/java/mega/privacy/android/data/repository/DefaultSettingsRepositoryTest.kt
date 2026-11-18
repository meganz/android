package mega.privacy.android.data.repository

import android.content.Context
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.cache.Cache
import mega.privacy.android.data.gateway.FileGateway
import mega.privacy.android.data.gateway.MegaLocalRoomGateway
import mega.privacy.android.data.gateway.MegaLocalStorageGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.gateway.preferences.AccountPreferencesGateway
import mega.privacy.android.data.gateway.preferences.AppPreferencesGateway
import mega.privacy.android.data.gateway.preferences.CallsPreferencesGateway
import mega.privacy.android.data.gateway.preferences.ChatPreferencesGateway
import mega.privacy.android.data.gateway.preferences.FileManagementPreferencesGateway
import mega.privacy.android.data.gateway.preferences.UIPreferencesGateway
import mega.privacy.android.data.mapper.AppVersionMapper
import mega.privacy.android.data.mapper.StartScreenMapper
import mega.privacy.android.domain.entity.media.MediaTimelineSortField
import mega.privacy.android.domain.entity.media.MediaTimelineSort
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.home.HomeWidgetConfiguration
import mega.privacy.android.domain.entity.node.SortDirection
import mega.privacy.android.domain.entity.preference.NavigationItemsPreference
import mega.privacy.android.domain.entity.preference.SortingPreference
import mega.privacy.android.domain.entity.preference.StartScreenDestinationPreference
import mega.privacy.android.domain.entity.preference.ViewModePreference
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.domain.usecase.account.GetAccountTypeUseCase
import nz.mega.sdk.MegaApiJava
import nz.mega.sdk.MegaError
import nz.mega.sdk.MegaNode
import nz.mega.sdk.MegaRequest
import nz.mega.sdk.MegaRequestListenerInterface
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.NullSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.File
import java.io.IOException
import kotlin.contracts.ExperimentalContracts

/**
 * Test class for [DefaultSettingsRepository]
 */
@OptIn(ExperimentalContracts::class)
@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class DefaultSettingsRepositoryTest {
    private lateinit var underTest: DefaultSettingsRepository

    private val context: Context = mock()
    private val megaApiGateway: MegaApiGateway = mock()
    private val megaLocalStorageGateway: MegaLocalStorageGateway = mock()
    private val ioDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher()
    private val chatPreferencesGateway: ChatPreferencesGateway = mock()
    private val callsPreferencesGateway: CallsPreferencesGateway = mock()
    private val appPreferencesGateway: AppPreferencesGateway = mock()
    private val fileGateway: FileGateway = mock()
    private val uiPreferencesGateway: UIPreferencesGateway = mock()
    private val startScreenMapper: StartScreenMapper = mock()
    private val fileManagementPreferencesGateway: FileManagementPreferencesGateway = mock()
    private val fileVersionsOptionCache: Cache<Boolean> = mock()
    private val getAccountTypeUseCase: GetAccountTypeUseCase = mock()
    private val megaLocalRoomGateway = mock<MegaLocalRoomGateway>()
    private val appVersionMapper = mock<AppVersionMapper>()
    private val accountPreferencesGateway = mock<AccountPreferencesGateway>()

    @BeforeAll
    fun setUp() {
        underTest = DefaultSettingsRepository(
            context = context,
            megaApiGateway = megaApiGateway,
            megaLocalStorageGateway = megaLocalStorageGateway,
            ioDispatcher = ioDispatcher,
            chatPreferencesGateway = chatPreferencesGateway,
            callsPreferencesGateway = callsPreferencesGateway,
            appPreferencesGateway = appPreferencesGateway,
            fileGateway = fileGateway,
            uiPreferencesGateway = uiPreferencesGateway,
            startScreenMapper = startScreenMapper,
            fileManagementPreferencesGateway = fileManagementPreferencesGateway,
            fileVersionsOptionCache = fileVersionsOptionCache,
            getAccountTypeUseCase = getAccountTypeUseCase,
            megaLocalRoomGateway = megaLocalRoomGateway,
            appVersionMapper = appVersionMapper,
            accountPreferencesGateway = accountPreferencesGateway,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            context,
            megaApiGateway,
            megaLocalStorageGateway,
            chatPreferencesGateway,
            callsPreferencesGateway,
            appPreferencesGateway,
            fileGateway,
            uiPreferencesGateway,
            startScreenMapper,
            fileManagementPreferencesGateway,
            fileVersionsOptionCache,
            megaLocalRoomGateway,
            appVersionMapper,
            accountPreferencesGateway,
        )
    }

    @Test
    fun `test that setFileVersionsOption success if no error is thrown`() = runTest {
        val api = mock<MegaApiJava>()
        val request = mock<MegaRequest>()
        val error = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }

        whenever(megaApiGateway.setFileVersionsOption(any(), any())).thenAnswer {
            (it.arguments[1] as MegaRequestListenerInterface).onRequestFinish(
                api,
                request,
                error
            )
        }

        underTest.enableFileVersionsOption(true)
    }

    @Test
    fun `test that calling setFileVersionsOption thrown an exception if the api does not return successfully`() =
        runTest {
            val api = mock<MegaApiJava>()
            val request = mock<MegaRequest>()
            val error = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_OK + 1)
            }

            whenever(megaApiGateway.setFileVersionsOption(any(), any())).thenAnswer {
                (it.arguments[1] as MegaRequestListenerInterface).onRequestFinish(
                    api,
                    request,
                    error
                )
            }
            assertThrows<MegaException> {
                underTest.enableFileVersionsOption(true)
            }
        }

    @ParameterizedTest(name = "set to: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that setAskBeforeLargeDownloads saves the value in account preferences`(ask: Boolean) =
        runTest {
            underTest.setAskBeforeLargeDownloads(ask)
            verify(accountPreferencesGateway).setAskBeforeLargeDownloads(ask)
        }

    @ParameterizedTest(name = "expected: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that isAskBeforeLargeDownloads returns the account preferences value when it is stored`(
        expected: Boolean,
    ) = runTest {
        whenever(accountPreferencesGateway.isAskBeforeLargeDownloads()).thenReturn(expected)

        assertThat(underTest.isAskBeforeLargeDownloads()).isEqualTo(expected)
        verify(megaLocalStorageGateway, never()).isAskBeforeLargeDownloads()
    }

    @ParameterizedTest(name = "legacy: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that isAskBeforeLargeDownloads returns and saves the legacy value when account preferences has none`(
        legacy: Boolean,
    ) = runTest {
        whenever(accountPreferencesGateway.isAskBeforeLargeDownloads()).thenReturn(null)
        whenever(megaLocalStorageGateway.isAskBeforeLargeDownloads()).thenReturn(legacy)

        assertThat(underTest.isAskBeforeLargeDownloads()).isEqualTo(legacy)
        verify(accountPreferencesGateway).setAskBeforeLargeDownloads(legacy)
    }

    @Test
    fun `test that isAskBeforeLargeDownloads returns the legacy value when saving it fails`() =
        runTest {
            whenever(accountPreferencesGateway.isAskBeforeLargeDownloads()).thenReturn(null)
            whenever(megaLocalStorageGateway.isAskBeforeLargeDownloads()).thenReturn(false)
            whenever(accountPreferencesGateway.setAskBeforeLargeDownloads(false))
                .thenAnswer { throw IOException() }

            assertThat(underTest.isAskBeforeLargeDownloads()).isFalse()
        }

    @ParameterizedTest(name = "expected: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that isShouldPromptToSaveDestination returns the account preferences value when it is stored`(
        expected: Boolean,
    ) = runTest {
        whenever(accountPreferencesGateway.isShouldPromptToSaveDestination()).thenReturn(expected)

        assertThat(underTest.isShouldPromptToSaveDestination()).isEqualTo(expected)
        verify(megaLocalStorageGateway, never()).isShouldPromptToSaveDestination()
        verify(accountPreferencesGateway, never()).setShouldPromptToSaveDestination(any())
    }

    @ParameterizedTest(name = "legacy: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that isShouldPromptToSaveDestination returns and saves the legacy value when account preferences has none`(
        legacy: Boolean,
    ) = runTest {
        whenever(accountPreferencesGateway.isShouldPromptToSaveDestination()).thenReturn(null)
        whenever(megaLocalStorageGateway.isShouldPromptToSaveDestination()).thenReturn(legacy)

        assertThat(underTest.isShouldPromptToSaveDestination()).isEqualTo(legacy)
        verify(accountPreferencesGateway).setShouldPromptToSaveDestination(legacy)
    }

    @Test
    fun `test that isShouldPromptToSaveDestination returns the legacy value when saving it fails`() =
        runTest {
            whenever(accountPreferencesGateway.isShouldPromptToSaveDestination()).thenReturn(null)
            whenever(megaLocalStorageGateway.isShouldPromptToSaveDestination()).thenReturn(false)
            whenever(accountPreferencesGateway.setShouldPromptToSaveDestination(false))
                .thenAnswer { throw IOException() }

            assertThat(underTest.isShouldPromptToSaveDestination()).isFalse()
        }

    @Test
    fun `test that getIsFirstLaunch returns false without a legacy read when DataStore has false`() =
        runTest {
            whenever(appPreferencesGateway.monitorBoolean(FIRST_LAUNCH_KEY, true))
                .thenReturn(flowOf(false))

            assertThat(underTest.getIsFirstLaunch()).isFalse()
            verify(megaLocalStorageGateway, never()).getFirstTime()
            verify(appPreferencesGateway, never()).putBoolean(any(), any())
        }

    @Test
    fun `test that getIsFirstLaunch returns and saves false when DataStore has no value and legacy is false`() =
        runTest {
            whenever(appPreferencesGateway.monitorBoolean(FIRST_LAUNCH_KEY, true))
                .thenReturn(flowOf(true))
            whenever(megaLocalStorageGateway.getFirstTime()).thenReturn(false)

            assertThat(underTest.getIsFirstLaunch()).isFalse()
            verify(appPreferencesGateway).putBoolean(FIRST_LAUNCH_KEY, false)
        }

    @Test
    fun `test that getIsFirstLaunch returns true and saves nothing when legacy is true`() =
        runTest {
            whenever(appPreferencesGateway.monitorBoolean(FIRST_LAUNCH_KEY, true))
                .thenReturn(flowOf(true))
            whenever(megaLocalStorageGateway.getFirstTime()).thenReturn(true)

            assertThat(underTest.getIsFirstLaunch()).isTrue()
            verify(appPreferencesGateway, never()).putBoolean(any(), any())
        }

    @Test
    fun `test that getIsFirstLaunch returns null and saves nothing when legacy is null`() =
        runTest {
            whenever(appPreferencesGateway.monitorBoolean(FIRST_LAUNCH_KEY, true))
                .thenReturn(flowOf(true))
            whenever(megaLocalStorageGateway.getFirstTime()).thenReturn(null)

            assertThat(underTest.getIsFirstLaunch()).isNull()
            verify(appPreferencesGateway, never()).putBoolean(any(), any())
        }

    @Test
    fun `test that getIsFirstLaunch returns false when saving the legacy value fails`() =
        runTest {
            whenever(appPreferencesGateway.monitorBoolean(FIRST_LAUNCH_KEY, true))
                .thenReturn(flowOf(true))
            whenever(megaLocalStorageGateway.getFirstTime()).thenReturn(false)
            whenever(appPreferencesGateway.putBoolean(FIRST_LAUNCH_KEY, false))
                .thenAnswer { throw IOException() }

            assertThat(underTest.getIsFirstLaunch()).isFalse()
        }

    @ParameterizedTest(name = "expected: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that setShouldPromptToSaveDestination saves the value in account preferences only`(
        expected: Boolean,
    ) = runTest {
        underTest.setShouldPromptToSaveDestination(expected)

        verify(accountPreferencesGateway).setShouldPromptToSaveDestination(expected)
        verifyNoInteractions(megaLocalStorageGateway)
    }

    @ParameterizedTest(name = "expected: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that isAskForDownloadLocation returns the account preferences value when it is stored`(
        expected: Boolean,
    ) = runTest {
        whenever(accountPreferencesGateway.isAskForDownloadLocation()).thenReturn(expected)

        assertThat(underTest.isAskForDownloadLocation()).isEqualTo(expected)
        verify(megaLocalStorageGateway, never()).isAskForDownloadLocation()
    }

    @ParameterizedTest(name = "legacy: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that isAskForDownloadLocation returns and saves the legacy value when account preferences has none`(
        legacy: Boolean,
    ) = runTest {
        whenever(accountPreferencesGateway.isAskForDownloadLocation()).thenReturn(null)
        whenever(megaLocalStorageGateway.isAskForDownloadLocation()).thenReturn(legacy)

        assertThat(underTest.isAskForDownloadLocation()).isEqualTo(legacy)
        verify(accountPreferencesGateway).setAskForDownloadLocation(legacy)
    }

    @Test
    fun `test that isAskForDownloadLocation returns the legacy value when saving it fails`() =
        runTest {
            whenever(accountPreferencesGateway.isAskForDownloadLocation()).thenReturn(null)
            whenever(megaLocalStorageGateway.isAskForDownloadLocation()).thenReturn(false)
            whenever(accountPreferencesGateway.setAskForDownloadLocation(false))
                .thenAnswer { throw IOException() }

            assertThat(underTest.isAskForDownloadLocation()).isFalse()
        }

    @ParameterizedTest(name = "expected: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that setAskForDownloadLocation saves the value in account preferences`(
        expected: Boolean,
    ) =
        runTest {
            underTest.setAskForDownloadLocation(expected)
            verify(accountPreferencesGateway).setAskForDownloadLocation(expected)
        }

    @Test
    fun `test that getDownloadLocation returns the account preferences value when it is stored`() =
        runTest {
            whenever(accountPreferencesGateway.getDownloadLocation()).thenReturn(DOWNLOAD_PATH)

            assertThat(underTest.getDownloadLocation()).isEqualTo(DOWNLOAD_PATH)
            verify(megaLocalStorageGateway, never()).getDownloadLocation()
            verify(accountPreferencesGateway, never()).setDownloadLocation(any())
        }

    @Test
    fun `test that getDownloadLocation returns null and does not read the legacy value when an empty value is stored`() =
        runTest {
            whenever(accountPreferencesGateway.getDownloadLocation()).thenReturn("")

            assertThat(underTest.getDownloadLocation()).isNull()
            verify(megaLocalStorageGateway, never()).getDownloadLocation()
            verify(accountPreferencesGateway, never()).setDownloadLocation(any())
        }

    @Test
    fun `test that getDownloadLocation returns and saves the legacy value when account preferences has none`() =
        runTest {
            whenever(accountPreferencesGateway.getDownloadLocation()).thenReturn(null)
            whenever(megaLocalStorageGateway.getDownloadLocation()).thenReturn(DOWNLOAD_PATH)
            assertThat(underTest.getDownloadLocation()).isEqualTo(DOWNLOAD_PATH)
            verify(accountPreferencesGateway).setDownloadLocation(DOWNLOAD_PATH)
        }

    @Test
    fun `test that getDownloadLocation returns null and saves an empty value when account preferences and the legacy value are null`() =
        runTest {
            whenever(accountPreferencesGateway.getDownloadLocation()).thenReturn(null)
            whenever(megaLocalStorageGateway.getDownloadLocation()).thenReturn(null)
            assertThat(underTest.getDownloadLocation()).isNull()
            verify(accountPreferencesGateway).setDownloadLocation("")
        }

    @Test
    fun `test that getDownloadLocation returns the legacy value when saving it fails`() =
        runTest {
            whenever(accountPreferencesGateway.getDownloadLocation()).thenReturn(null)
            whenever(megaLocalStorageGateway.getDownloadLocation()).thenReturn(DOWNLOAD_PATH)
            whenever(accountPreferencesGateway.setDownloadLocation(DOWNLOAD_PATH))
                .thenAnswer { throw IOException() }

            assertThat(underTest.getDownloadLocation()).isEqualTo(DOWNLOAD_PATH)
        }

    @Test
    fun `test that setDownloadLocation saves the path in account preferences only`() = runTest {
        underTest.setDownloadLocation(DOWNLOAD_PATH)

        verify(accountPreferencesGateway).setDownloadLocation(DOWNLOAD_PATH)
        verifyNoInteractions(megaLocalStorageGateway)
    }

    @Test
    fun `test that setDownloadLocation saves an empty value in account preferences when the location is null`() =
        runTest {
            underTest.setDownloadLocation(null)

            verify(accountPreferencesGateway).setDownloadLocation("")
            verifyNoInteractions(megaLocalStorageGateway)
        }

    @Test
    fun `test that setDefaultDownloadLocation saves the default download directory in account preferences`() =
        runTest {
            val defaultDir = mock<File> {
                on { absolutePath } doReturn DOWNLOAD_PATH
            }
            whenever(fileGateway.buildDefaultDownloadDir()).thenReturn(defaultDir)

            underTest.setDefaultDownloadLocation()

            verify(defaultDir).mkdirs()
            verify(accountPreferencesGateway).setDownloadLocation(DOWNLOAD_PATH)
            verifyNoInteractions(megaLocalStorageGateway)
        }

    @ParameterizedTest(name = "expected: {0}")
    @ValueSource(booleans = [true, false])
    @NullSource
    fun `test that correct value is returned when getRaiseToHandSuggestionPreference is invoked`(
        expected: Boolean?,
    ) =
        runTest {
            whenever(callsPreferencesGateway.getRaiseToHandSuggestionPreference()).thenReturn(
                expected
            )
            assertThat(underTest.isRaiseToHandSuggestionShown()).isEqualTo(expected)
        }

    @Test
    fun `test that callPreferenceGateway is set with correct value when setRaiseToHandSuggestionShown is invoked`() =
        runTest {
            underTest.setRaiseToHandSuggestionShown()
            verify(callsPreferencesGateway).setRaiseToHandSuggestionPreference()
        }

    @ParameterizedTest(name = "enabled: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that monitorSystemCallIntegrationSetting emits the value from callsPreferencesGateway`(
        enabled: Boolean,
    ) = runTest {
        whenever(callsPreferencesGateway.monitorSystemCallIntegrationPreference())
            .thenReturn(flowOf(enabled))

        underTest.monitorSystemCallIntegrationSetting().test {
            assertThat(awaitItem()).isEqualTo(enabled)
            awaitComplete()
        }
    }

    @ParameterizedTest(name = "enabled: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that setSystemCallIntegrationSetting sets the value in callsPreferencesGateway`(
        enabled: Boolean,
    ) = runTest {
        underTest.setSystemCallIntegrationSetting(enabled)

        verify(callsPreferencesGateway).setSystemCallIntegrationPreference(enabled)
    }

    @Test
    fun `test that setSystemCallIntegrationSetting completes the save when the caller is cancelled`() =
        runTest {
            val isSaveStarted = CompletableDeferred<Unit>()
            val canSaveComplete = CompletableDeferred<Unit>()
            var isSaved = false
            callsPreferencesGateway.stub {
                onBlocking { setSystemCallIntegrationPreference(true) } doSuspendableAnswer {
                    isSaveStarted.complete(Unit)
                    canSaveComplete.await()
                    isSaved = true
                }
            }

            val job = launch { underTest.setSystemCallIntegrationSetting(true) }
            isSaveStarted.await()
            job.cancel()
            canSaveComplete.complete(Unit)
            job.join()

            assertThat(isSaved).isTrue()
        }

    @Test
    fun `test that data return from cache when fileVersionsOptionCache is not null and call getFileVersionsOption with forceRefresh false`() =
        runTest {
            val expectedFileVersionsOption = true
            whenever(fileVersionsOptionCache.get()).thenReturn(expectedFileVersionsOption)
            val actual = underTest.getFileVersionsOption(false)
            verify(fileVersionsOptionCache, times(0)).set(any())
            verify(megaApiGateway, times(0)).getFileVersionsOption(any())
            assertThat(expectedFileVersionsOption).isEqualTo(actual)
        }

    @Test
    fun `test that data return from sdk when fileVersionsOptionCache is not null and call getFileVersionsOption with forceRefresh true`() =
        runTest {
            val expectedFileVersionsOption = true
            val api = mock<MegaApiJava>()
            val request = mock<MegaRequest> {
                on { flag }.thenReturn(expectedFileVersionsOption)
            }
            val error = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_OK)
            }
            whenever(fileVersionsOptionCache.get()).thenReturn(expectedFileVersionsOption.not())
            whenever(megaApiGateway.getFileVersionsOption(any())).thenAnswer {
                (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                    api,
                    request,
                    error
                )
            }
            val actual = underTest.getFileVersionsOption(true)
            verify(fileVersionsOptionCache, times(1)).set(expectedFileVersionsOption)
            verify(megaApiGateway, times(1)).getFileVersionsOption(any())
            assertThat(expectedFileVersionsOption).isEqualTo(actual)
        }

    @Test
    fun `test that data return from sdk when fileVersionsOptionCache is null and call getFileVersionsOption with forceRefresh false`() =
        runTest {
            val expectedFileVersionsOption = true
            val api = mock<MegaApiJava>()
            val request = mock<MegaRequest> {
                on { flag }.thenReturn(expectedFileVersionsOption)
            }
            val error = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_OK)
            }
            whenever(fileVersionsOptionCache.get()).thenReturn(null)
            whenever(megaApiGateway.getFileVersionsOption(any())).thenAnswer {
                (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                    api,
                    request,
                    error
                )
            }
            val actual = underTest.getFileVersionsOption(false)
            verify(fileVersionsOptionCache, times(1)).set(expectedFileVersionsOption)
            verify(megaApiGateway, times(1)).getFileVersionsOption(any())
            assertThat(expectedFileVersionsOption).isEqualTo(actual)
        }

    @Test
    fun `test that data return from sdk when fileVersionsOptionCache is API_ENOENT and call getFileVersionsOption with forceRefresh true`() =
        runTest {
            val expectedFileVersionsOption = false
            val api = mock<MegaApiJava>()
            val request = mock<MegaRequest> {
                on { flag }.thenReturn(expectedFileVersionsOption)
            }
            val error = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_ENOENT)
            }
            whenever(fileVersionsOptionCache.get()).thenReturn(null)
            whenever(megaApiGateway.getFileVersionsOption(any())).thenAnswer {
                (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                    api,
                    request,
                    error
                )
            }
            val actual = underTest.getFileVersionsOption(true)
            verify(fileVersionsOptionCache, times(1)).set(expectedFileVersionsOption)
            verify(megaApiGateway, times(1)).getFileVersionsOption(any())
            assertThat(expectedFileVersionsOption).isEqualTo(actual)
        }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `test enableGeoTagging calls uiPreferencesGateway enableGeoTagging`(enabled: Boolean) =
        runTest {
            underTest.enableGeoTagging(enabled)
            verify(uiPreferencesGateway).enableGeoTagging(enabled)
        }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `test monitorGeoTaggingStatus returns flow from uiPreferencesGateway`(enabled: Boolean) =
        runTest {
            whenever(uiPreferencesGateway.monitorGeoTaggingStatus()).thenReturn(flowOf(enabled))

            underTest.monitorGeoTaggingStatus().test {
                assertThat(awaitItem()).isEqualTo(enabled)
                awaitComplete()
            }
        }

    @ParameterizedTest
    @ValueSource(ints = [0, 1, 2])
    fun `test setTimelineGridSize calls uiPreferencesGateway setTimelineGridSize`(value: Int) =
        runTest {
            underTest.setTimelineGridSize(value)
            verify(uiPreferencesGateway).setTimelineGridSize(value)
        }

    @ParameterizedTest
    @ValueSource(ints = [0, 1, 2])
    fun `test monitorTimelineGridSize returns flow from uiPreferencesGateway`(value: Int) =
        runTest {
            whenever(uiPreferencesGateway.monitorTimelineGridSize()).thenReturn(flowOf(value))

            underTest.monitorTimelineGridSize().test {
                assertThat(awaitItem()).isEqualTo(value)
                awaitComplete()
            }
        }

    @Test
    fun `test that setTimelineSort calls uiPreferencesGateway setTimelineSort`() = runTest {
        val sort = MediaTimelineSort(MediaTimelineSortField.DateTaken, SortDirection.Ascending)

        underTest.setTimelineSort(sort)

        verify(uiPreferencesGateway).setTimelineSort(sort)
    }

    @Test
    fun `test that monitorTimelineSort returns flow from uiPreferencesGateway`() = runTest {
        val sort = MediaTimelineSort(MediaTimelineSortField.DateAdded, SortDirection.Descending)
        whenever(uiPreferencesGateway.monitorTimelineSort()).thenReturn(flowOf(sort))

        underTest.monitorTimelineSort().test {
            assertThat(awaitItem()).isEqualTo(sort)
            awaitComplete()
        }
    }

    @ParameterizedTest
    @EnumSource(SortingPreference::class)
    fun `test setSortingPreference calls uiPreferencesGateway setSortingPreference`(
        preference: SortingPreference,
    ) = runTest {
        underTest.setSortingPreference(preference)
        verify(uiPreferencesGateway).setSortingPreference(preference.id)
    }

    @ParameterizedTest
    @EnumSource(SortingPreference::class)
    fun `test monitorSortingPreference maps the value from uiPreferencesGateway`(
        preference: SortingPreference,
    ) = runTest {
        whenever(uiPreferencesGateway.monitorSortingPreference()).thenReturn(flowOf(preference.id))

        underTest.monitorSortingPreference().test {
            assertThat(awaitItem()).isEqualTo(preference)
            awaitComplete()
        }
    }

    @Test
    fun `test monitorSortingPreference returns null when uiPreferencesGateway returns null`() =
        runTest {
            whenever(uiPreferencesGateway.monitorSortingPreference()).thenReturn(flowOf(null))

            underTest.monitorSortingPreference().test {
                assertThat(awaitItem()).isNull()
                awaitComplete()
            }
        }

    @ParameterizedTest
    @EnumSource(ViewModePreference::class)
    fun `test setViewModePreference calls uiPreferencesGateway setViewModePreference`(
        preference: ViewModePreference,
    ) = runTest {
        underTest.setViewModePreference(preference)
        verify(uiPreferencesGateway).setViewModePreference(preference.id)
    }

    @ParameterizedTest
    @EnumSource(ViewModePreference::class)
    fun `test monitorViewModePreference maps the value from uiPreferencesGateway`(
        preference: ViewModePreference,
    ) = runTest {
        whenever(uiPreferencesGateway.monitorViewModePreference()).thenReturn(flowOf(preference.id))

        underTest.monitorViewModePreference().test {
            assertThat(awaitItem()).isEqualTo(preference)
            awaitComplete()
        }
    }

    @Test
    fun `test monitorViewModePreference returns null when uiPreferencesGateway returns null`() =
        runTest {
            whenever(uiPreferencesGateway.monitorViewModePreference()).thenReturn(flowOf(null))

            underTest.monitorViewModePreference().test {
                assertThat(awaitItem()).isNull()
                awaitComplete()
            }
        }

    @Test
    fun `setRubbishBinAutopurgePeriod completes successfully`() = runTest {
        val days = 30
        val api = mock<MegaApiJava>()
        val request = mock<MegaRequest>()
        val error = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }

        whenever(megaApiGateway.setRubbishBinAutopurgePeriod(any(), any())).thenAnswer {
            (it.arguments[1] as MegaRequestListenerInterface).onRequestFinish(
                api,
                request,
                error
            )
        }

        underTest.setRubbishBinAutopurgePeriod(days)
    }

    @Test
    fun `getRubbishBinAutopurgePeriod returns correct period when API_OK`() = runTest {
        val expectedDays = 30
        val api = mock<MegaApiJava>()
        val request = mock<MegaRequest> {
            on { number }.thenReturn(expectedDays.toLong())
        }
        val error = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }

        whenever(megaApiGateway.getRubbishBinAutopurgePeriod(any())).thenAnswer {
            (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                api,
                request,
                error
            )
        }

        val actualDays = underTest.getRubbishBinAutopurgePeriod()
        assertThat(actualDays).isEqualTo(expectedDays)
    }

    @Test
    fun `getRubbishBinAutopurgePeriod returns default period for free account when API_ENOENT`() =
        runTest {
            val expectedDays = 30
            val api = mock<MegaApiJava>()
            val request = mock<MegaRequest>()
            val error = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_ENOENT)
            }

            whenever(getAccountTypeUseCase()).thenReturn(AccountType.FREE)
            whenever(megaApiGateway.getRubbishBinAutopurgePeriod(any())).thenAnswer {
                (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                    api,
                    request,
                    error
                )
            }

            val actualDays = underTest.getRubbishBinAutopurgePeriod()
            assertThat(actualDays).isEqualTo(expectedDays)
        }

    @Test
    fun `getRubbishBinAutopurgePeriod returns default period for pro account when API_ENOENT`() =
        runTest {
            val expectedDays = 90
            val api = mock<MegaApiJava>()
            val request = mock<MegaRequest>()
            val error = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_ENOENT)
            }

            whenever(getAccountTypeUseCase()).thenReturn(AccountType.PRO_I)
            whenever(megaApiGateway.getRubbishBinAutopurgePeriod(any())).thenAnswer {
                (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                    api,
                    request,
                    error
                )
            }

            val actualDays = underTest.getRubbishBinAutopurgePeriod()
            assertThat(actualDays).isEqualTo(expectedDays)
        }

    @Test
    fun `getRubbishBinAutopurgePeriod throws exception when API error occurs`() = runTest {
        val api = mock<MegaApiJava>()
        val request = mock<MegaRequest>()
        val error = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_EFAILED)
        }

        whenever(megaApiGateway.getRubbishBinAutopurgePeriod(any())).thenAnswer {
            (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                api,
                request,
                error
            )
        }

        assertThrows<MegaException> {
            underTest.getRubbishBinAutopurgePeriod()
        }
    }

    @ParameterizedTest(name = "expected: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that isRubbishBinAutopurgeEnabled returns the correct value from the gateway`(
        expected: Boolean,
    ) = runTest {
        whenever(megaApiGateway.serverSideRubbishBinAutopurgeEnabled()).thenReturn(expected)
        assertThat(underTest.isRubbishBinAutopurgeEnabled()).isEqualTo(expected)
    }

    @Test
    fun `test that value passed to set auto accept is passed on to the gateway`() = runTest {
        val expected = true
        val megaError = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }
        val request = mock<MegaRequest> {
            on { flag }.thenReturn(expected)
            on { type }.thenReturn(MegaRequest.TYPE_SET_ATTR_USER)
            on { paramType }.thenReturn(MegaApiJava.USER_ATTR_CONTACT_LINK_VERIFICATION)
        }
        val api = mock<MegaApiJava>()
        whenever(megaApiGateway.setContactLinksOption(any(), any())).thenAnswer {
            (it.arguments[1] as MegaRequestListenerInterface).onRequestFinish(
                api,
                request,
                megaError
            )
        }

        underTest.setContactLinksOption(expected)
        verify(megaApiGateway).setContactLinksOption(eq(expected), any())
    }


    @Test
    fun `test that set start preference destination calls the gateway with the correct value`() =
        runTest {
            val expected = "test"
            underTest.setStartScreenPreferenceDestination(
                StartScreenDestinationPreference(
                    expected
                )
            )

            verify(uiPreferencesGateway).setSerialisedStartScreenPreferenceDestination(expected)
        }

    @Test
    fun `test that monitorStartScreenPreferenceDestination returns the correct value from the gateway`() =
        runTest {
            val serialisedDestination = "test"
            val expected = StartScreenDestinationPreference(serialisedDestination)
            whenever(uiPreferencesGateway.monitorSerialisedStartScreenPreferenceDestination()).thenReturn(
                flowOf(serialisedDestination)
            )

            underTest.monitorStartScreenPreferenceDestination().test {
                assertThat(awaitItem()).isEqualTo(expected)
                awaitComplete()
            }
        }

    @Test
    fun `test that setNavigationItemsPreference calls the gateway with the serialised item ids`() =
        runTest {
            underTest.setNavigationItemsPreference(
                NavigationItemsPreference(
                    orderedVisibleItemIds = listOf("home", "photos", "chat"),
                )
            )

            verify(uiPreferencesGateway).setSerialisedNavigationItemsPreference(
                """["home","photos","chat"]"""
            )
        }

    @Test
    fun `test that monitorNavigationItemsPreference returns the deserialised preference from the gateway`() =
        runTest {
            whenever(uiPreferencesGateway.monitorSerialisedNavigationItemsPreference())
                .thenReturn(flowOf("""["home","photos","chat"]"""))

            underTest.monitorNavigationItemsPreference().test {
                assertThat(awaitItem()).isEqualTo(
                    NavigationItemsPreference(
                        orderedVisibleItemIds = listOf("home", "photos", "chat"),
                    )
                )
                awaitComplete()
            }
        }

    @Test
    fun `test that monitorNavigationItemsPreference returns null when the preference is not set`() =
        runTest {
            whenever(uiPreferencesGateway.monitorSerialisedNavigationItemsPreference())
                .thenReturn(flowOf(null))

            underTest.monitorNavigationItemsPreference().test {
                assertThat(awaitItem()).isNull()
                awaitComplete()
            }
        }

    @Test
    fun `test that monitorNavigationItemsPreference returns null when deserialisation fails`() =
        runTest {
            whenever(uiPreferencesGateway.monitorSerialisedNavigationItemsPreference())
                .thenReturn(flowOf("not valid json"))

            underTest.monitorNavigationItemsPreference().test {
                assertThat(awaitItem()).isNull()
                awaitComplete()
            }
        }

    @Test
    fun `test that setCustomiseNavigationTooltipShown calls the gateway`() = runTest {
        underTest.setCustomiseNavigationTooltipShown()

        verify(uiPreferencesGateway).setCustomiseNavigationTooltipShown()
    }

    @ParameterizedTest(name = "gateway value: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that monitorCustomiseNavigationTooltipShown returns the value from the gateway`(
        shown: Boolean,
    ) = runTest {
        whenever(uiPreferencesGateway.monitorCustomiseNavigationTooltipShown())
            .thenReturn(flowOf(shown))

        underTest.monitorCustomiseNavigationTooltipShown().test {
            assertThat(awaitItem()).isEqualTo(shown)
            awaitComplete()
        }
    }

    @Test
    fun `test that monitorCustomiseNavigationTooltipShown returns false when the preference is not set`() =
        runTest {
            whenever(uiPreferencesGateway.monitorCustomiseNavigationTooltipShown())
                .thenReturn(flowOf(null))

            underTest.monitorCustomiseNavigationTooltipShown().test {
                assertThat(awaitItem()).isFalse()
                awaitComplete()
            }
        }

    @Test
    fun `test that monitorAskBeforePreviewDownloads returns the value from the gateway`() =
        runTest {
            whenever(appPreferencesGateway.monitorBoolean(any(), any())).thenReturn(flowOf(false))

            underTest.monitorAskBeforePreviewDownloads().test {
                assertThat(awaitItem()).isFalse()
                awaitComplete()
            }
        }

    @Test
    fun `test that setAskBeforePreviewDownloads stores the value in the gateway`() = runTest {
        underTest.setAskBeforePreviewDownloads(false)

        verify(appPreferencesGateway).putBoolean(any(), eq(false))
    }

    @Test
    fun `test that monitorHomeScreenWidgetConfiguration returns the values from the gateway`() =
        runTest {
            val expected = listOf(mock<HomeWidgetConfiguration>())
            megaLocalRoomGateway.stub {
                on { monitorHomeScreenWidgetConfigurations() }.thenReturn(flow {
                    emit(expected)
                    awaitCancellation()
                }
                )
            }

            underTest.monitorHomeScreenWidgetConfiguration().test {
                assertThat(awaitItem()).isEqualTo(expected)
            }
        }

    @ParameterizedTest(name = "flag: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that getContactLinksOption returns the request flag when the request succeeds`(
        flagValue: Boolean,
    ) = runTest {
        val api = mock<MegaApiJava>()
        val request = mock<MegaRequest> {
            on { type }.thenReturn(MegaRequest.TYPE_GET_ATTR_USER)
            on { paramType }.thenReturn(MegaApiJava.USER_ATTR_CONTACT_LINK_VERIFICATION)
            on { flag }.thenReturn(flagValue)
        }
        val error = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }

        whenever(megaApiGateway.getContactLinksOption(any())).thenAnswer {
            (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                api,
                request,
                error
            )
        }

        assertThat(underTest.getContactLinksOption()).isEqualTo(flagValue)
    }

    @Test
    fun `test that getContactLinksOption returns true when the option has never been set`() =
        runTest {
            val api = mock<MegaApiJava>()
            val request = mock<MegaRequest> {
                on { type }.thenReturn(MegaRequest.TYPE_GET_ATTR_USER)
                on { paramType }.thenReturn(MegaApiJava.USER_ATTR_CONTACT_LINK_VERIFICATION)
            }
            val error = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_ENOENT)
            }

            whenever(megaApiGateway.getContactLinksOption(any())).thenAnswer {
                (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                    api,
                    request,
                    error
                )
            }

            assertThat(underTest.getContactLinksOption()).isTrue()
        }

    @Test
    fun `test that getContactLinksOption throws an exception when the request fails`() = runTest {
        val api = mock<MegaApiJava>()
        val request = mock<MegaRequest> {
            on { type }.thenReturn(MegaRequest.TYPE_GET_ATTR_USER)
            on { paramType }.thenReturn(MegaApiJava.USER_ATTR_CONTACT_LINK_VERIFICATION)
        }
        val error = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_EFAILED)
        }

        whenever(megaApiGateway.getContactLinksOption(any())).thenAnswer {
            (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                api,
                request,
                error
            )
        }

        assertThrows<MegaException> {
            underTest.getContactLinksOption()
        }
    }

    @ParameterizedTest(name = "show: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that setShowCopyright saves the value in account preferences`(show: Boolean) =
        runTest {
            underTest.setShowCopyright(show)

            verify(accountPreferencesGateway).setShowCopyright(show)
        }

    @Test
    fun `test that setShowCopyright saves true when there are no public links`() = runTest {
        whenever(megaApiGateway.getPublicLinks()).thenReturn(emptyList())

        underTest.setShowCopyright()

        verify(accountPreferencesGateway).setShowCopyright(true)
    }

    @Test
    fun `test that setShowCopyright saves false when there are public links`() = runTest {
        whenever(megaApiGateway.getPublicLinks()).thenReturn(listOf(mock<MegaNode>()))

        underTest.setShowCopyright()

        verify(accountPreferencesGateway).setShowCopyright(false)
    }
}

private const val DOWNLOAD_PATH = "/storage/emulated/0/Download/MEGA Downloads"
