package mega.privacy.android.data.repository.apiServer

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.api.MegaApiFolderGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.gateway.preferences.AppPreferencesGateway
import mega.privacy.android.data.mapper.apiserver.ApiServerMapper
import mega.privacy.android.data.preferences.API_SERVER
import mega.privacy.android.data.preferences.ApiServerPreference
import mega.privacy.android.data.repository.apiserver.ApiServerRepositoryImpl
import mega.privacy.android.domain.entity.apiserver.ApiServer
import mega.privacy.android.domain.repository.apiserver.ApiServerRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever

@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ApiServerRepositoryImplTest {

    private lateinit var underTest: ApiServerRepository

    private val megaApiGateway = mock<MegaApiGateway>()
    private val megaApiFolderGateway = mock<MegaApiFolderGateway>()
    private val apiServerMapper = ApiServerMapper()
    private val appPreferencesGateway = mock<AppPreferencesGateway>()

    @BeforeAll
    fun setup() {
        underTest = ApiServerRepositoryImpl(
            megaApiGateway = megaApiGateway,
            megaApiFolderGateway = megaApiFolderGateway,
            ioDispatcher = UnconfinedTestDispatcher(),
            apiServerPreference = ApiServerPreference(appPreferencesGateway, apiServerMapper),
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(megaApiGateway, megaApiFolderGateway, appPreferencesGateway)
    }

    @ParameterizedTest(name = " with {0} value as param")
    @ValueSource(booleans = [true, false])
    fun `test that set public key pinning invokes megaApi`(enable: Boolean) = runTest {
        underTest.setPublicKeyPinning(enable)
        verify(megaApiGateway).setPublicKeyPinning(enable)
        verifyNoMoreInteractions(megaApiGateway)
    }

    @ParameterizedTest(name = " with {0} value as param")
    @ValueSource(booleans = [true, false])
    fun `test that set public key pinning invokes megaApiFolder`(enable: Boolean) = runTest {
        underTest.setPublicKeyPinning(enable)
        verify(megaApiFolderGateway).setPublicKeyPinning(enable)
        verifyNoMoreInteractions(megaApiFolderGateway)
    }

    @ParameterizedTest(name = " with {0} value as param")
    @ValueSource(booleans = [true, false])
    fun `test that change api url invokes megaApi`(disablePkp: Boolean) = runTest {
        val apiUrl = "apiURL"
        underTest.changeApi(apiUrl, disablePkp)
        verify(megaApiGateway).changeApiUrl(apiUrl, disablePkp)
        verifyNoMoreInteractions(megaApiGateway)
    }

    @ParameterizedTest(name = " with {0} value as param")
    @ValueSource(booleans = [true, false])
    fun `test that change api url invokes megaApiFolder`(disablePkp: Boolean) = runTest {
        val apiUrl = "apiURL"
        underTest.changeApi(apiUrl, disablePkp)
        verify(megaApiFolderGateway).changeApiUrl(apiUrl, disablePkp)
        verifyNoMoreInteractions(megaApiFolderGateway)
    }

    // The stub matches only the default Production.value, so this also checks the default argument.
    @ParameterizedTest(name = " with {0}")
    @EnumSource(ApiServer::class)
    fun `test that getCurrentApi returns the stored api server`(apiServer: ApiServer) = runTest {
        whenever(appPreferencesGateway.monitorInt(API_SERVER, ApiServer.Production.value))
            .thenReturn(flowOf(apiServer.value))

        assertThat(underTest.getCurrentApi()).isEqualTo(apiServer)
    }

    @ParameterizedTest(name = " with {0}")
    @EnumSource(ApiServer::class)
    fun `test that setNewApi stores the api server value`(apiServer: ApiServer) = runTest {
        underTest.setNewApi(apiServer)

        verify(appPreferencesGateway).putInt(API_SERVER, apiServer.value)
        verifyNoMoreInteractions(appPreferencesGateway)
    }
}
