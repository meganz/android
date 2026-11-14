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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.data.gateway.AppEventGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.mapper.EventMapper
import mega.privacy.android.data.model.GlobalUpdate
import mega.privacy.android.domain.entity.ConnectivityState
import mega.privacy.android.domain.entity.Event
import mega.privacy.android.domain.entity.NetworkActivityChannel
import mega.privacy.android.domain.entity.NetworkActivityEvent
import mega.privacy.android.domain.entity.NetworkActivityType
import mega.privacy.android.domain.entity.SecureConnectionState
import mega.privacy.android.domain.entity.UnknownEvent
import nz.mega.sdk.MegaEvent
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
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
    private val megaApi = mock<MegaApiGateway>()
    private val appEventGateway = mock<AppEventGateway>()
    private val eventMapper = mock<EventMapper>()
    private val wifiNetwork = mock<Network>()
    private val mobileNetwork = mock<Network>()
    private val vpnNetwork = mock<Network>()
    private val vpnCapabilities = capabilities(NetworkCapabilities.TRANSPORT_VPN)
    private val wifiCapabilities = capabilities(NetworkCapabilities.TRANSPORT_WIFI)
    private val mobileCapabilities = capabilities(NetworkCapabilities.TRANSPORT_CELLULAR)
    private val connectedNetworkInfo = mock<NetworkInfo> {
        on { isConnected } doReturn true
    }
    private val blockedNetworkInfo = mock<NetworkInfo> {
        on { isConnected } doReturn false
    }

    private val sslVerificationFailed = MutableSharedFlow<Unit>()
    private val logout = MutableSharedFlow<Boolean>()
    private val globalUpdates = MutableSharedFlow<GlobalUpdate>()
    private val megaEvent = mock<MegaEvent>()

    @BeforeEach
    fun resetMocks() {
        reset(context, connectivityManager, megaApi, appEventGateway, eventMapper)
        whenever(context.getSystemService(ConnectivityManager::class.java))
            .thenReturn(connectivityManager)
        whenever(context.getSystemService(Context.CONNECTIVITY_SERVICE))
            .thenReturn(connectivityManager)
        @Suppress("DEPRECATION")
        whenever(connectivityManager.activeNetworkInfo).thenReturn(connectedNetworkInfo)
        whenever(appEventGateway.monitorSslVerificationFailed()).thenReturn(sslVerificationFailed)
        whenever(appEventGateway.monitorLogout()).thenReturn(logout)
        whenever(megaApi.globalUpdates).thenReturn(globalUpdates)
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

    @Test
    fun `test that onBlockedStatusChanged emits Connected when the network is unblocked`() =
        runTest(StandardTestDispatcher(TestCoroutineScheduler())) {
            stubActiveNetwork(wifiNetwork, wifiCapabilities)
            @Suppress("DEPRECATION")
            whenever(connectivityManager.activeNetworkInfo).thenReturn(blockedNetworkInfo)
            val underTest = createRepository()

            underTest.monitorConnectivityChanges().test {
                assertThat(awaitItem()).isEqualTo(ConnectivityState.Disconnected)

                captureCallback().onBlockedStatusChanged(wifiNetwork, false)
                advanceTimeBy(DEBOUNCE_MILLIS)

                assertThat(awaitItem()).isEqualTo(ConnectivityState.Connected(isOnWifi = true))
            }
        }

    @Test
    fun `test that onBlockedStatusChanged does not emit when the network is blocked`() =
        runTest(StandardTestDispatcher(TestCoroutineScheduler())) {
            stubActiveNetwork(wifiNetwork, wifiCapabilities)
            val underTest = createRepository()

            underTest.monitorConnectivityChanges().test {
                assertThat(awaitItem()).isEqualTo(ConnectivityState.Connected(isOnWifi = true))

                captureCallback().onBlockedStatusChanged(wifiNetwork, true)
                advanceTimeBy(DEBOUNCE_MILLIS)

                expectNoEvents()
            }
        }

    @Test
    fun `test that monitorSecureConnectionState returns Verified when nothing has failed`() =
        runTest(UnconfinedTestDispatcher(TestCoroutineScheduler())) {
            val underTest = createRepository()

            assertThat(underTest.monitorSecureConnectionState().value)
                .isEqualTo(SecureConnectionState.Verified)
        }

    @Test
    fun `test that monitorSecureConnectionState returns FailedUnacknowledged when SSL verification fails`() =
        runTest(UnconfinedTestDispatcher(TestCoroutineScheduler())) {
            val underTest = createRepository()

            sslVerificationFailed.emit(Unit)

            assertThat(underTest.monitorSecureConnectionState().value)
                .isEqualTo(SecureConnectionState.FailedUnacknowledged)
        }

    @Test
    fun `test that monitorSecureConnectionState emits once when SSL verification fails again`() =
        runTest(UnconfinedTestDispatcher(TestCoroutineScheduler())) {
            val underTest = createRepository()

            underTest.monitorSecureConnectionState().test {
                assertThat(awaitItem()).isEqualTo(SecureConnectionState.Verified)
                sslVerificationFailed.emit(Unit)
                assertThat(awaitItem()).isEqualTo(SecureConnectionState.FailedUnacknowledged)
                sslVerificationFailed.emit(Unit)
                sslVerificationFailed.emit(Unit)
                expectNoEvents()
            }
        }

    @Test
    fun `test that monitorSecureConnectionState returns FailedAcknowledged when the failure is acknowledged`() =
        runTest(UnconfinedTestDispatcher(TestCoroutineScheduler())) {
            val underTest = createRepository()
            sslVerificationFailed.emit(Unit)

            underTest.acknowledgeSecureConnectionFailure()

            assertThat(underTest.monitorSecureConnectionState().value)
                .isEqualTo(SecureConnectionState.FailedAcknowledged)
        }

    @Test
    fun `test that monitorSecureConnectionState stays FailedAcknowledged when SSL verification fails again`() =
        runTest(UnconfinedTestDispatcher(TestCoroutineScheduler())) {
            val underTest = createRepository()
            sslVerificationFailed.emit(Unit)
            underTest.acknowledgeSecureConnectionFailure()

            sslVerificationFailed.emit(Unit)

            assertThat(underTest.monitorSecureConnectionState().value)
                .isEqualTo(SecureConnectionState.FailedAcknowledged)
        }

    @Test
    fun `test that monitorSecureConnectionState stays Verified when acknowledged without a failure`() =
        runTest(UnconfinedTestDispatcher(TestCoroutineScheduler())) {
            val underTest = createRepository()

            underTest.acknowledgeSecureConnectionFailure()

            assertThat(underTest.monitorSecureConnectionState().value)
                .isEqualTo(SecureConnectionState.Verified)
        }

    @Test
    fun `test that monitorSecureConnectionState returns FailedUnacknowledged when a new failure follows a verified response`() =
        runTest(UnconfinedTestDispatcher(TestCoroutineScheduler())) {
            val underTest = createRepository()
            sslVerificationFailed.emit(Unit)
            underTest.acknowledgeSecureConnectionFailure()
            emitEvent(verifiedResponse)

            sslVerificationFailed.emit(Unit)

            assertThat(underTest.monitorSecureConnectionState().value)
                .isEqualTo(SecureConnectionState.FailedUnacknowledged)
        }

    @ParameterizedTest(name = "acknowledged {0}")
    @MethodSource("provideFailedStates")
    fun `test that monitorSecureConnectionState returns Verified when a verified response is received`(
        acknowledged: Boolean,
    ) = runTest(UnconfinedTestDispatcher(TestCoroutineScheduler())) {
        val underTest = createRepository()
        failSecureConnection(underTest, acknowledged)

        emitEvent(verifiedResponse)

        assertThat(underTest.monitorSecureConnectionState().value)
            .isEqualTo(SecureConnectionState.Verified)
    }

    @ParameterizedTest(name = "acknowledged {0}")
    @MethodSource("provideFailedStates")
    fun `test that monitorSecureConnectionState returns Verified when the user logs out`(
        acknowledged: Boolean,
    ) = runTest(UnconfinedTestDispatcher(TestCoroutineScheduler())) {
        val underTest = createRepository()
        failSecureConnection(underTest, acknowledged)

        logout.emit(true)

        assertThat(underTest.monitorSecureConnectionState().value)
            .isEqualTo(SecureConnectionState.Verified)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("provideNotVerifiedEvents")
    fun `test that monitorSecureConnectionState stays failed when the event is not a verified response`(
        event: Event,
    ) = runTest(UnconfinedTestDispatcher(TestCoroutineScheduler())) {
        val underTest = createRepository()
        sslVerificationFailed.emit(Unit)

        emitEvent(event)

        assertThat(underTest.monitorSecureConnectionState().value)
            .isEqualTo(SecureConnectionState.FailedUnacknowledged)
    }

    @Test
    fun `test that monitorSecureConnectionState stays failed when the SDK event is null`() =
        runTest(UnconfinedTestDispatcher(TestCoroutineScheduler())) {
            val underTest = createRepository()
            sslVerificationFailed.emit(Unit)

            globalUpdates.emit(GlobalUpdate.OnEvent(null))

            assertThat(underTest.monitorSecureConnectionState().value)
                .isEqualTo(SecureConnectionState.FailedUnacknowledged)
        }

    private fun TestScope.createRepository() = DefaultNetworkRepository(
        context = context,
        megaApi = megaApi,
        applicationScope = backgroundScope,
        ioDispatcher = StandardTestDispatcher(testScheduler),
        appEventGateway = appEventGateway,
        eventMapper = eventMapper,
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

    private suspend fun failSecureConnection(
        underTest: DefaultNetworkRepository,
        acknowledged: Boolean,
    ) {
        sslVerificationFailed.emit(Unit)
        if (acknowledged) underTest.acknowledgeSecureConnectionFailure()
    }

    private suspend fun emitEvent(event: Event) {
        whenever(eventMapper(megaEvent)).thenReturn(event)
        globalUpdates.emit(GlobalUpdate.OnEvent(megaEvent))
    }

    private fun provideFailedStates() = listOf(false, true)

    private fun provideNotVerifiedEvents() = listOf(
        verifiedResponse.copy(channel = NetworkActivityChannel.ClientToServer),
        verifiedResponse.copy(activityType = NetworkActivityType.RequestSent),
        verifiedResponse.copy(activityType = NetworkActivityType.RequestError),
        verifiedResponse.copy(isSuccess = false),
        UnknownEvent(handle = 1L),
    )

    private val verifiedResponse = NetworkActivityEvent(
        handle = 1L,
        channel = NetworkActivityChannel.ServerToClient,
        activityType = NetworkActivityType.RequestReceived,
        isSuccess = true,
    )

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
