package mega.privacy.android.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Message
import androidx.core.content.ContextCompat.getSystemService
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.privacy.android.data.gateway.AppEventGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.mapper.EventMapper
import mega.privacy.android.data.model.GlobalUpdate
import mega.privacy.android.domain.entity.ConnectivityState
import mega.privacy.android.domain.entity.NetworkActivityChannel
import mega.privacy.android.domain.entity.NetworkActivityEvent
import mega.privacy.android.domain.entity.NetworkActivityType
import mega.privacy.android.domain.entity.SecureConnectionState
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.NetworkRepository
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Default network repository implementation
 *
 * Don't migrate deprecated activeNetworkInfo to activeNetwork because it can detect VPN
 * it's reference to
 * https://github.com/androidx/androidx/blob/androidx-main/work/work-runtime/src/main/java/androidx/work/impl/constraints/trackers/NetworkStateTracker.kt
 *
 * @property context
 * @property megaApi
 */
@Singleton
internal class DefaultNetworkRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val megaApi: MegaApiGateway,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val appEventGateway: AppEventGateway,
    private val eventMapper: EventMapper,
) : NetworkRepository {

    private val connectivityManager = getSystemService(context, ConnectivityManager::class.java)

    @Suppress("DEPRECATION")
    override suspend fun getCurrentConnectivityState(): ConnectivityState =
        withContext(ioDispatcher) {
            getCurrentConnectivityStateInternal()
        }

    @Suppress("DEPRECATION")
    private fun getCurrentConnectivityStateInternal(): ConnectivityState =
        if (connectivityManager?.activeNetworkInfo?.isConnected == true) ConnectivityState.Connected(
            isOnWifiInternal()
        ) else ConnectivityState.Disconnected

    private fun ConnectivityManager?.getActiveNetworkCapabilities(): NetworkCapabilities? =
        this?.activeNetwork?.let { getNetworkCapabilitiesOrNull(it) }

    private fun ConnectivityManager?.getNetworkCapabilitiesOrNull(
        network: Network,
    ): NetworkCapabilities? =
        try {
            this?.getNetworkCapabilities(network)
        } catch (ignore: SecurityException) {
            Timber.w(ignore)
            null
        }

    override fun monitorConnectivityChanges(): Flow<ConnectivityState> = monitorConnectivity

    // https://developer.android.com/training/basics/network-ops/reading-network-state#listening-events
    // Note: There is a limit to the number of callbacks that can be registered concurrently, so unregister callbacks once they are no longer needed so that your app can register more.
    // we can create single callback and share state in our application
    @OptIn(FlowPreview::class)
    private val monitorConnectivity = callbackFlow {
        // emit current network state every time app resumes from background
        val job = ProcessLifecycleOwner.get().lifecycleScope.launch {
            ProcessLifecycleOwner.get().lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                trySend(getCurrentConnectivityStateInternal())
            }
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                super.onLost(network)
                Timber.d("onLost")
                trySend(getCurrentConnectivityStateInternal())
            }

            // `onAvailable` does not emit because `onCapabilitiesChanged` always follows it on
            // API 26 and higher. The state must come from the capabilities of the new default
            // network, because `activeNetwork` can still report the previous network during a
            // Wi-Fi to mobile handover, and the stale value is then dropped as a duplicate.
            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                super.onCapabilitiesChanged(network, networkCapabilities)
                Timber.d("onCapabilitiesChanged")
                trySend(connectivityStateOf(networkCapabilities))
            }

            // When the system unblocks the network for this app (power saving, OEM firewall,
            // Data Saver), the default network does not change, so Android calls only this
            // method. Without this override, a `Disconnected` state that was read while the app
            // was blocked stays until the app returns to the foreground or restarts.
            override fun onBlockedStatusChanged(network: Network, blocked: Boolean) {
                super.onBlockedStatusChanged(network, blocked)
                Timber.d("onBlockedStatusChanged blocked=$blocked")
                if (blocked) return
                connectivityManager.getNetworkCapabilitiesOrNull(network)?.let {
                    trySend(connectivityStateOf(it))
                }
            }
        }
        val handlerThread = HandlerThread("NetworkCallbackThread").apply {
            start()
            uncaughtExceptionHandler = Thread.UncaughtExceptionHandler { _, throwable ->
                Timber.e(
                    throwable,
                    "NetworkCallback handler thread crashed due to framework parcel error"
                )
            }
        }
        val safeHandler = object : Handler(handlerThread.looper) {
            override fun dispatchMessage(msg: Message) {
                try {
                    super.dispatchMessage(msg)
                } catch (t: Throwable) {
                    Timber.e(t, "Dropped malformed network callback message")
                }
            }
        }
        connectivityManager?.registerDefaultNetworkCallback(callback, safeHandler)

        awaitClose {
            connectivityManager?.unregisterNetworkCallback(callback)
            handlerThread.quitSafely()
            job.cancel()
        }
    }.flowOn(ioDispatcher)
        .debounce(300L)
        .distinctUntilChanged()
        .onEach { Timber.d("Current state $it") }
        .catch { Timber.e(it, "MonitorConnectivity Exception") }
        .stateIn(
            applicationScope,
            started = SharingStarted.Lazily,
            initialValue = getCurrentConnectivityStateInternal()
        )

    private fun connectivityStateOf(capabilities: NetworkCapabilities): ConnectivityState =
        if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_SUSPENDED)) {
            ConnectivityState.Connected(hasWifiTransport(capabilities))
        } else {
            ConnectivityState.Disconnected
        }

    override fun isConnectedToInternet() = monitorConnectivity.value.connected

    override suspend fun isMeteredConnection() = withContext(ioDispatcher) {
        connectivityManager?.isActiveNetworkMetered
    }

    override suspend fun isOnWifi(): Boolean = withContext(ioDispatcher) {
        isOnWifiInternal()
    }

    private fun isOnWifiInternal(): Boolean =
        connectivityManager.getActiveNetworkCapabilities()?.let { hasWifiTransport(it) } ?: false

    @Suppress("DEPRECATION")
    private fun hasWifiTransport(capabilities: NetworkCapabilities): Boolean =
        when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                true
            }

            /*
             * On newer devices even though the VPN is connected it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) returns true.
             * so it.hasTransport(NetworkCapabilities.TRANSPORT_VPN) will be invoked
             * only when it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) returns false
             * and then we will look for whether device is disconnected to WiFi
             * or not on older devices when it's connected to VPN
             *  otherwise it should return false immediately for newer devices.
             */

            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    connectivityManager?.allNetworks?.any { network ->
                        connectivityManager.getNetworkCapabilities(network)
                            ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
                    } == true
                } else {
                    false
                }
            }

            else -> false
        }

    override fun monitorChatSignalPresence(): Flow<Unit> =
        appEventGateway.monitorChatSignalPresence()

    override suspend fun broadcastChatSignalPresence() =
        appEventGateway.broadcastChatSignalPresence()

    override suspend fun broadcastSslVerificationFailed() {
        appEventGateway.broadcastSslVerificationFailed()
    }

    override fun monitorSecureConnectionState(): StateFlow<SecureConnectionState> =
        secureConnectionState

    override suspend fun acknowledgeSecureConnectionFailure() {
        secureConnectionFailureAcknowledged.emit(Unit)
    }

    private val secureConnectionFailureAcknowledged = MutableSharedFlow<Unit>()

    private val secureConnectionState: StateFlow<SecureConnectionState> = merge(
        appEventGateway.monitorSslVerificationFailed().map {
            { state: SecureConnectionState ->
                // The SDK retries a failed request while public-key pinning is on, so a failure
                // that is already known must not ask the user again.
                if (state == SecureConnectionState.Verified) {
                    SecureConnectionState.FailedUnacknowledged
                } else {
                    state
                }
            }
        },
        secureConnectionFailureAcknowledged.map {
            { state: SecureConnectionState ->
                if (state == SecureConnectionState.FailedUnacknowledged) {
                    SecureConnectionState.FailedAcknowledged
                } else {
                    state
                }
            }
        },
        appEventGateway.monitorLogout().map { { _: SecureConnectionState -> SecureConnectionState.Verified } },
        monitorVerifiedResponse().map { { _: SecureConnectionState -> SecureConnectionState.Verified } },
    ).scan<(SecureConnectionState) -> SecureConnectionState, SecureConnectionState>(
        SecureConnectionState.Verified
    ) { state, transition -> transition(state) }
        .catch { Timber.e(it, "MonitorSecureConnectionState Exception") }
        .stateIn(applicationScope, SharingStarted.Eagerly, SecureConnectionState.Verified)

    private fun monitorVerifiedResponse(): Flow<NetworkActivityEvent> = megaApi.globalUpdates
        .filterIsInstance<GlobalUpdate.OnEvent>()
        .mapNotNull { (event) -> event?.let { eventMapper(it) } as? NetworkActivityEvent }
        .filter {
            it.channel == NetworkActivityChannel.ServerToClient
                    && it.activityType == NetworkActivityType.RequestReceived
                    && it.isSuccess
        }
}
