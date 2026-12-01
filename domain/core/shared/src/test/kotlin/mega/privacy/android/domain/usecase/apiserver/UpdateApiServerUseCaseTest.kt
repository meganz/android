package mega.privacy.android.domain.usecase.apiserver

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.apiserver.ApiServer
import mega.privacy.android.domain.repository.apiserver.ApiServerRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever
import java.util.stream.Stream

@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UpdateApiServerUseCaseTest {

    private lateinit var underTest: UpdateApiServerUseCase

    private val apiServerRepository = mock<ApiServerRepository>()
    private val getCurrentApiServerUseCase = mock<GetCurrentApiServerUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = UpdateApiServerUseCase(apiServerRepository, getCurrentApiServerUseCase)
    }

    @BeforeEach
    fun resetMocks() {
        reset(apiServerRepository, getCurrentApiServerUseCase)
    }

    @ParameterizedTest(name = " if current api is {0}, stored api is {1} and new api is {2} ")
    @MethodSource("provideNoChangeParameters")
    fun `test that update api server does nothing when the server does not change`(
        currentApi: ApiServer?,
        storedApi: ApiServer,
        newApi: ApiServer?,
    ) = runTest {
        whenever(getCurrentApiServerUseCase()).thenReturn(storedApi)

        underTest.invoke(currentApi, newApi)

        verifyNoInteractions(apiServerRepository)
    }

    @ParameterizedTest(name = " if current api is {0}, stored api is {1} and new api is {2}, pinning is {4} for {3} ")
    @MethodSource("provideChangeParameters")
    fun `test that update api server sets the pinning of the target server`(
        currentApi: ApiServer?,
        storedApi: ApiServer,
        newApi: ApiServer?,
        expectedApi: ApiServer,
        expectedPinning: Boolean,
    ) = runTest {
        whenever(getCurrentApiServerUseCase()).thenReturn(storedApi)

        underTest.invoke(currentApi, newApi)

        verify(apiServerRepository).setPublicKeyPinning(expectedPinning)
        verify(apiServerRepository).changeApi(expectedApi.url, !expectedPinning)
        verify(apiServerRepository).setNewApi(expectedApi)
        verifyNoMoreInteractions(apiServerRepository)
        if (currentApi != null) verifyNoInteractions(getCurrentApiServerUseCase)
    }

    private fun provideNoChangeParameters(): Stream<Arguments> = Stream.of(
        Arguments.of(ApiServer.Production, ApiServer.Production, ApiServer.Production),
        Arguments.of(ApiServer.Production, ApiServer.Production, null),
        Arguments.of(ApiServer.Staging, ApiServer.Staging, ApiServer.Staging),
        Arguments.of(ApiServer.Bt1444, ApiServer.Bt1444, ApiServer.Bt1444),
        Arguments.of(ApiServer.Sandbox3, ApiServer.Sandbox3, ApiServer.Sandbox3),
        Arguments.of(null, ApiServer.Production, null),
    )

    private fun provideChangeParameters(): Stream<Arguments> = Stream.of(
        // Switch in the app.
        Arguments.of(ApiServer.Production, ApiServer.Production, ApiServer.Staging, ApiServer.Staging, true),
        Arguments.of(ApiServer.Production, ApiServer.Production, ApiServer.Bt1444, ApiServer.Bt1444, false),
        Arguments.of(ApiServer.Production, ApiServer.Production, ApiServer.Sandbox3, ApiServer.Sandbox3, false),
        Arguments.of(ApiServer.Staging, ApiServer.Staging, ApiServer.Production, ApiServer.Production, true),
        Arguments.of(ApiServer.Staging, ApiServer.Staging, ApiServer.Bt1444, ApiServer.Bt1444, false),
        Arguments.of(ApiServer.Staging, ApiServer.Staging, ApiServer.Sandbox3, ApiServer.Sandbox3, false),
        Arguments.of(ApiServer.Bt1444, ApiServer.Bt1444, ApiServer.Production, ApiServer.Production, true),
        Arguments.of(ApiServer.Bt1444, ApiServer.Bt1444, ApiServer.Staging, ApiServer.Staging, true),
        Arguments.of(ApiServer.Bt1444, ApiServer.Bt1444, ApiServer.Sandbox3, ApiServer.Sandbox3, false),
        Arguments.of(ApiServer.Sandbox3, ApiServer.Sandbox3, ApiServer.Production, ApiServer.Production, true),
        Arguments.of(ApiServer.Sandbox3, ApiServer.Sandbox3, ApiServer.Staging, ApiServer.Staging, true),
        Arguments.of(ApiServer.Sandbox3, ApiServer.Sandbox3, ApiServer.Bt1444, ApiServer.Bt1444, false),
        // currentApi is used instead of the stored server.
        Arguments.of(ApiServer.Staging, ApiServer.Production, ApiServer.Bt1444, ApiServer.Bt1444, false),
        // The stored server is read when currentApi is null.
        Arguments.of(null, ApiServer.Sandbox3, ApiServer.Production, ApiServer.Production, true),
        // App start with the stored server.
        Arguments.of(null, ApiServer.Staging, null, ApiServer.Staging, true),
        Arguments.of(null, ApiServer.Bt1444, null, ApiServer.Bt1444, false),
        Arguments.of(null, ApiServer.Sandbox3, null, ApiServer.Sandbox3, false),
        Arguments.of(ApiServer.Staging, ApiServer.Staging, null, ApiServer.Staging, true),
        Arguments.of(ApiServer.Bt1444, ApiServer.Bt1444, null, ApiServer.Bt1444, false),
        Arguments.of(ApiServer.Sandbox3, ApiServer.Sandbox3, null, ApiServer.Sandbox3, false),
    )
}