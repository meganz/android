package mega.privacy.android.domain.usecase.network

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.ConnectivityState
import mega.privacy.android.domain.repository.NetworkRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorIsOnWifiNetworkUseCaseTest {
    private lateinit var underTest: MonitorIsOnWifiNetworkUseCase

    private val networkRepository = mock<NetworkRepository>()

    @BeforeAll
    fun setUp() {
        underTest = MonitorIsOnWifiNetworkUseCase(networkRepository = networkRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(networkRepository)
    }

    @ParameterizedTest(name = "{0} gives {1}")
    @MethodSource("provideConnectivityStates")
    fun `test that invoke maps the current connectivity state`(
        state: ConnectivityState,
        expected: Boolean,
    ) = runTest {
        networkRepository.stub {
            onBlocking { getCurrentConnectivityState() }.thenReturn(state)
            on { monitorConnectivityChanges() }.thenReturn(emptyFlow())
        }

        underTest().test {
            assertThat(awaitItem()).isEqualTo(expected)
            awaitComplete()
        }
    }

    @Test
    fun `test that invoke emits false when reading the current connectivity state fails`() =
        runTest {
            networkRepository.stub {
                onBlocking { getCurrentConnectivityState() }.thenThrow(RuntimeException())
                on { monitorConnectivityChanges() }.thenReturn(emptyFlow())
            }

            underTest().test {
                assertThat(awaitItem()).isFalse()
                awaitComplete()
            }
        }

    @Test
    fun `test that invoke emits false when connectivity changes from Wi-Fi to mobile`() = runTest {
        val connectivityFlow =
            MutableStateFlow<ConnectivityState>(ConnectivityState.Connected(isOnWifi = true))
        networkRepository.stub {
            onBlocking { getCurrentConnectivityState() }
                .thenReturn(ConnectivityState.Connected(isOnWifi = true))
            on { monitorConnectivityChanges() }.thenReturn(connectivityFlow)
        }

        underTest().test {
            assertThat(awaitItem()).isTrue()
            connectivityFlow.value = ConnectivityState.Connected(isOnWifi = false)
            assertThat(awaitItem()).isFalse()
        }
    }

    @Test
    fun `test that invoke does not emit again when the value does not change`() = runTest {
        val connectivityFlow =
            MutableStateFlow<ConnectivityState>(ConnectivityState.Connected(isOnWifi = false))
        networkRepository.stub {
            onBlocking { getCurrentConnectivityState() }
                .thenReturn(ConnectivityState.Connected(isOnWifi = false))
            on { monitorConnectivityChanges() }.thenReturn(connectivityFlow)
        }

        underTest().test {
            assertThat(awaitItem()).isFalse()
            connectivityFlow.value = ConnectivityState.Disconnected
            expectNoEvents()
        }
    }

    private fun provideConnectivityStates(): Stream<Arguments> = Stream.of(
        Arguments.of(ConnectivityState.Connected(isOnWifi = true), true),
        Arguments.of(ConnectivityState.Connected(isOnWifi = false), false),
        Arguments.of(ConnectivityState.Disconnected, false),
    )
}
