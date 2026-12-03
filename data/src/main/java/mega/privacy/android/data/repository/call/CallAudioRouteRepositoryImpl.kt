package mega.privacy.android.data.repository.call

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import mega.privacy.android.data.gateway.call.CallAudioDeviceGateway
import mega.privacy.android.data.gateway.call.CallAudioModeGateway
import mega.privacy.android.data.gateway.call.SystemCallAudioControl
import mega.privacy.android.data.gateway.call.SystemCallGateway
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.AudioRoute
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.CallAudioRouteRepository
import timber.log.Timber
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * [CallAudioRouteRepository] implementation that routes call audio with the system call
 * integration while the system manages a call, and with the platform audio manager otherwise.
 *
 * When the system starts or stops to manage a call during a session, the session moves to the
 * other backend. The device that plays the call audio at that moment, or the device that the
 * session still waits for, is selected again on the new backend as soon as it is available.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class CallAudioRouteRepositoryImpl @Inject constructor(
    private val callAudioDeviceGateway: CallAudioDeviceGateway,
    private val callAudioModeGateway: CallAudioModeGateway,
    private val systemCallGateway: SystemCallGateway,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : CallAudioRouteRepository {

    private val mutex = Mutex()
    private val backend = MutableStateFlow<RouteBackend?>(null)
    private var backendJob: Job? = null
    private var pendingDevice: AudioDevice? = null
    private var pendingDeviceJob: Job? = null
    private var isCommunicationModeEntered = false

    @Volatile
    private var currentRoute: AudioRoute = noRoute

    private val platformBackend = PlatformBackend(callAudioDeviceGateway)

    private val audioRoute: SharedFlow<AudioRoute> = backend
        .flatMapLatest { it?.monitorAudioRoute()?.flowOn(ioDispatcher) ?: flowOf(noRoute) }
        .distinctUntilChanged()
        .buffer(Channel.CONFLATED)
        .shareIn(
            scope = applicationScope,
            started = SharingStarted.WhileSubscribed(replayExpirationMillis = 0),
            replay = 1,
        )

    override fun monitorAudioRoute(): Flow<AudioRoute> = audioRoute

    override suspend fun startSession(
        preferredDevice: AudioDevice,
        isSystemCallExpected: Boolean,
    ): Unit =
        withContext(ioDispatcher) {
            if (isSystemCallExpected && backend.value == null) awaitSystemCall()
            mutex.withLock {
                if (backend.value == null) {
                    val systemCallAudioControl = systemCallGateway.monitorCallAudioControl()
                    val initialBackend = backendFor(systemCallAudioControl.value)
                    updateCommunicationMode(initialBackend)
                    currentRoute = noRoute
                    backend.value = initialBackend
                    backendJob = applicationScope.launch(ioDispatcher) {
                        // The shared route has no replay value while nothing else collects it,
                        // so the session keeps its own copy for the move to another backend.
                        launch { audioRoute.collect { currentRoute = it } }
                        systemCallAudioControl.collect { control ->
                            try {
                                mutex.withLock { moveTo(backendFor(control)) }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Timber.e(e, "Failed to move the call audio to another backend")
                            }
                        }
                    }
                }
                routeWhenAvailable(preferredDevice)
            }
        }

    override suspend fun select(device: AudioDevice): Unit = withContext(ioDispatcher) {
        mutex.withLock {
            if (backend.value?.setDevice(device) == true) {
                cancelPendingDevice()
            }
        }
    }

    override suspend fun endSession(): Unit = withContext(ioDispatcher) {
        mutex.withLock {
            val activeBackend = backend.value ?: return@withLock
            cancelPendingDevice()
            backendJob?.cancel()
            backendJob = null
            currentRoute = noRoute
            activeBackend.clearDevice()
            exitCommunicationMode()
            backend.value = null
        }
    }

    /**
     * Waits until the system adds the call, for at most [SYSTEM_CALL_TIMEOUT], so that the session
     * starts on the [SystemCallBackend]. A session that starts on the [PlatformBackend] enters the
     * communication mode, and the move to the [SystemCallBackend] exits that mode a short time
     * later. On some devices, for example Samsung devices with API 35, the audio service then keeps
     * the app as the owner of the audio mode, and the audio service ignores the routes that the
     * system sets for the call.
     */
    private suspend fun awaitSystemCall() {
        val systemCallAudioControl = systemCallGateway.monitorCallAudioControl()
        if (systemCallAudioControl.value != null) return
        withTimeoutOrNull(SYSTEM_CALL_TIMEOUT) {
            systemCallAudioControl.first { it != null }
        } ?: Timber.w("The system did not add the call in time, the session starts without it")
    }

    private fun moveTo(newBackend: RouteBackend) {
        val oldBackend = backend.value ?: return
        if (oldBackend == newBackend) return
        val device = pendingDevice ?: currentRoute.current.takeIf { it != AudioDevice.None }
        oldBackend.clearDevice()
        updateCommunicationMode(newBackend)
        backend.value = newBackend
        if (device != null) {
            routeWhenAvailable(device)
        } else {
            cancelPendingDevice()
        }
    }

    private fun updateCommunicationMode(target: RouteBackend) {
        if (target.usesCommunicationMode) enterCommunicationMode() else exitCommunicationMode()
    }

    private fun enterCommunicationMode() {
        if (isCommunicationModeEntered) return
        callAudioModeGateway.enterCommunicationMode()
        isCommunicationModeEntered = true
    }

    private fun exitCommunicationMode() {
        if (!isCommunicationModeEntered) return
        callAudioModeGateway.exitCommunicationMode()
        isCommunicationModeEntered = false
    }

    private fun routeWhenAvailable(device: AudioDevice) {
        cancelPendingDevice()
        val targetBackend = backend.value ?: return
        pendingDevice = device
        pendingDeviceJob = applicationScope.launch(ioDispatcher) {
            try {
                // When the backend rejects the device, the session keeps waiting until the device
                // is available again, the same as after a rejected select().
                targetBackend.monitorAudioRoute()
                    .map { device in it.available }
                    .distinctUntilChanged()
                    .first { isAvailable ->
                        isAvailable && mutex.withLock {
                            targetBackend.setDevice(device).also { isRouted ->
                                if (isRouted) {
                                    pendingDevice = null
                                    pendingDeviceJob = null
                                }
                            }
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to route the call audio to the preferred device")
                mutex.withLock {
                    pendingDevice = null
                    pendingDeviceJob = null
                }
            }
        }
    }

    private fun cancelPendingDevice() {
        pendingDeviceJob?.cancel()
        pendingDeviceJob = null
        pendingDevice = null
    }

    private fun backendFor(control: SystemCallAudioControl?): RouteBackend =
        control?.let { SystemCallBackend(it) } ?: platformBackend

    private interface RouteBackend {
        val usesCommunicationMode: Boolean
        fun monitorAudioRoute(): Flow<AudioRoute>
        suspend fun setDevice(device: AudioDevice): Boolean
        fun clearDevice()
    }

    private class PlatformBackend(
        private val callAudioDeviceGateway: CallAudioDeviceGateway,
    ) : RouteBackend {
        override val usesCommunicationMode = true
        override fun monitorAudioRoute() = callAudioDeviceGateway.monitorAudioRoute()
        override suspend fun setDevice(device: AudioDevice) =
            callAudioDeviceGateway.setDevice(device)

        override fun clearDevice() = callAudioDeviceGateway.clearDevice()
    }

    /**
     * The system owns the audio route, the audio focus and the audio mode of the call, so the
     * backend has no device request to clear and does not use the communication mode.
     */
    private data class SystemCallBackend(
        private val control: SystemCallAudioControl,
    ) : RouteBackend {
        override val usesCommunicationMode = false
        override fun monitorAudioRoute() = control.monitorAudioRoute()
        override suspend fun setDevice(device: AudioDevice) = control.setDevice(device)
        override fun clearDevice() = Unit
    }

    private companion object {
        val noRoute = AudioRoute(current = AudioDevice.None, available = emptySet())

        /**
         * The time that core-telecom waits for the system to add a call before adding the call fails.
         */
        val SYSTEM_CALL_TIMEOUT = 5.seconds
    }
}
