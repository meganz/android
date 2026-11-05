package mega.privacy.android.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkInfo
import android.os.Handler
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.ConnectivityState
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.RegisterExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DefaultNetworkRepositoryTest {

    private val context = mock<Context>()
    private val connectivityManager = mock<ConnectivityManager>()
    private val wifiNetwork = mock<Network>()
    private val mobileNetwork = mock<Network>()
    private val vpnNetwork = mock<Network>()
    private val vpnCapabilities = capabilities(NetworkCapabilities.TRANSPORT_VPN)
    private val wifiCapabilities = capabilities(NetworkCapabilities.TRANSPORT_WIFI)
    private val mobileCapabilities = capabilities(NetworkCapabilities.TRANSPORT_CELLULAR)
    private val connectedNetworkInfo = mock<NetworkInfo> {
        on { isConnected } doReturn true
    }

    @BeforeEach
    fun resetMocks() {
        reset(context, connectivityManager)
        whenever(context.getSystemService(ConnectivityManager::class.java))
            .thenReturn(connectivityManager)
        whenever(context.getSystemService(Context.CONNECTIVITY_SERVICE))
            .thenReturn(connectivityManager)
        @Suppress("DEPRECATION")
        whenever(connectivityManager.activeNetworkInfo).thenReturn(connectedNetworkInfo)
    }

    @Test
    fun `test that onCapabilitiesChanged emits Connected without Wi-Fi when activeNetwork still reports Wi-Fi`() =
        runTest(StandardTestDispatcher(TestCoroutineScheduler())) {
            stubActiveNetwork(wifiNetwork, wifiCapabilities)
            val underTest = createRepository()

            underTest.monitorConnectivityChanges().test {
                assertThat(awaitItem()).isEqualTo(ConnectivityState.Connected(isOnWifi = true))

                captureCallback().onCapabilitiesChanged(mobileNetwork, mobileCapabilities)
                advanceTimeBy(DEBOUNCE_MILLIS)

                assertThat(awaitItem()).isEqualTo(ConnectivityState.Connected(isOnWifi = false))
            }
        }

    @Test
    fun `test that onCapabilitiesChanged emits on Wi-Fi when activeNetwork still reports mobile`() =
        runTest(StandardTestDispatcher(TestCoroutineScheduler())) {
            stubActiveNetwork(mobileNetwork, mobileCapabilities)
            val underTest = createRepository()

            underTest.monitorConnectivityChanges().test {
                assertThat(awaitItem()).isEqualTo(ConnectivityState.Connected(isOnWifi = false))

                captureCallback().onCapabilitiesChanged(wifiNetwork, wifiCapabilities)
                advanceTimeBy(DEBOUNCE_MILLIS)

                assertThat(awaitItem()).isEqualTo(ConnectivityState.Connected(isOnWifi = true))
            }
        }

    @Test
    fun `test that onCapabilitiesChanged emits Disconnected when the network is suspended`() =
        runTest(StandardTestDispatcher(TestCoroutineScheduler())) {
            stubActiveNetwork(wifiNetwork, wifiCapabilities)
            val underTest = createRepository()
            val suspendedCapabilities = capabilities(
                NetworkCapabilities.TRANSPORT_WIFI,
                isSuspended = true,
            )

            underTest.monitorConnectivityChanges().test {
                assertThat(awaitItem()).isEqualTo(ConnectivityState.Connected(isOnWifi = true))

                captureCallback().onCapabilitiesChanged(wifiNetwork, suspendedCapabilities)
                advanceTimeBy(DEBOUNCE_MILLIS)

                assertThat(awaitItem()).isEqualTo(ConnectivityState.Disconnected)
            }
        }

    @Test
    fun `test that onCapabilitiesChanged emits on Wi-Fi when a VPN runs over Wi-Fi`() =
        runTest(StandardTestDispatcher(TestCoroutineScheduler())) {
            stubActiveNetwork(mobileNetwork, mobileCapabilities)
            whenever(connectivityManager.getNetworkCapabilities(wifiNetwork))
                .thenReturn(wifiCapabilities)
            @Suppress("DEPRECATION")
            whenever(connectivityManager.allNetworks).thenReturn(arrayOf(wifiNetwork, vpnNetwork))
            val underTest = createRepository()

            underTest.monitorConnectivityChanges().test {
                assertThat(awaitItem()).isEqualTo(ConnectivityState.Connected(isOnWifi = false))

                captureCallback().onCapabilitiesChanged(vpnNetwork, vpnCapabilities)
                advanceTimeBy(DEBOUNCE_MILLIS)

                assertThat(awaitItem()).isEqualTo(ConnectivityState.Connected(isOnWifi = true))
            }
        }

    @Test
    fun `test that onCapabilitiesChanged emits Connected without Wi-Fi when a VPN runs over mobile`() =
        runTest(StandardTestDispatcher(TestCoroutineScheduler())) {
            stubActiveNetwork(wifiNetwork, wifiCapabilities)
            @Suppress("DEPRECATION")
            whenever(connectivityManager.allNetworks).thenReturn(arrayOf(mobileNetwork, vpnNetwork))
            whenever(connectivityManager.getNetworkCapabilities(mobileNetwork))
                .thenReturn(mobileCapabilities)
            val underTest = createRepository()

            underTest.monitorConnectivityChanges().test {
                assertThat(awaitItem()).isEqualTo(ConnectivityState.Connected(isOnWifi = true))

                captureCallback().onCapabilitiesChanged(vpnNetwork, vpnCapabilities)
                advanceTimeBy(DEBOUNCE_MILLIS)

                assertThat(awaitItem()).isEqualTo(ConnectivityState.Connected(isOnWifi = false))
            }
        }

    @Test
    fun `test that onLost emits Disconnected when no network is connected`() =
        runTest(StandardTestDispatcher(TestCoroutineScheduler())) {
            stubActiveNetwork(wifiNetwork, wifiCapabilities)
            val underTest = createRepository()

            underTest.monitorConnectivityChanges().test {
                assertThat(awaitItem()).isEqualTo(ConnectivityState.Connected(isOnWifi = true))

                @Suppress("DEPRECATION")
                whenever(connectivityManager.activeNetworkInfo).thenReturn(null)
                captureCallback().onLost(wifiNetwork)
                advanceTimeBy(DEBOUNCE_MILLIS)

                assertThat(awaitItem()).isEqualTo(ConnectivityState.Disconnected)
            }
        }

    private fun TestScope.createRepository() = DefaultNetworkRepository(
        context = context,
        megaApi = mock(),
        applicationScope = backgroundScope,
        ioDispatcher = StandardTestDispatcher(testScheduler),
        appEventGateway = mock(),
    )

    private fun TestScope.captureCallback(): ConnectivityManager.NetworkCallback {
        runCurrent()
        val captor = argumentCaptor<ConnectivityManager.NetworkCallback>()
        verify(connectivityManager).registerDefaultNetworkCallback(captor.capture(), any<Handler>())
        return captor.firstValue
    }

    private fun stubActiveNetwork(network: Network, capabilities: NetworkCapabilities) {
        whenever(connectivityManager.activeNetwork).thenReturn(network)
        whenever(connectivityManager.getNetworkCapabilities(network)).thenReturn(capabilities)
    }

    private fun capabilities(transport: Int, isSuspended: Boolean = false) =
        mock<NetworkCapabilities> {
            on { hasTransport(transport) } doReturn true
            on {
                hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_SUSPENDED)
            } doReturn !isSuspended
        }

    companion object {
        private const val DEBOUNCE_MILLIS = 301L

        // The scheduler of the main dispatcher is never advanced, so that the
        // `ProcessLifecycleOwner` jobs in the repository do not run on the JVM.
        @JvmField
        @RegisterExtension
        val mainDispatcherExtension =
            CoroutineMainDispatcherExtension(StandardTestDispatcher(TestCoroutineScheduler()))
    }
}
