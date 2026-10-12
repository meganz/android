package mega.privacy.android.data.repository.call

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import mega.privacy.android.data.gateway.call.CallAudioDeviceGateway
import mega.privacy.android.data.gateway.call.CallAudioModeGateway
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.AudioRoute
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.CallAudioRouteRepository
import javax.inject.Inject

/**
 * [CallAudioRouteRepository] implementation that routes call audio with the platform audio
 * manager.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class CallAudioRouteRepositoryImpl @Inject constructor(
    private val callAudioDeviceGateway: CallAudioDeviceGateway,
    private val callAudioModeGateway: CallAudioModeGateway,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : CallAudioRouteRepository {

    private val mutex = Mutex()
    private val isSessionActive = MutableStateFlow(false)
    private var preferredDeviceJob: Job? = null

    private val audioRoute: Flow<AudioRoute> = isSessionActive
        .flatMapLatest { isActive ->
            if (isActive) {
                callAudioDeviceGateway.monitorAudioRoute().flowOn(ioDispatcher)
            } else {
                flowOf(noRoute)
            }
        }
        .distinctUntilChanged()
        .buffer(Channel.CONFLATED)
        .shareIn(
            scope = applicationScope,
            started = SharingStarted.WhileSubscribed(replayExpirationMillis = 0),
            replay = 1,
        )

    override fun monitorAudioRoute(): Flow<AudioRoute> = audioRoute

    override suspend fun startSession(preferredDevice: AudioDevice): Unit =
        withContext(ioDispatcher) {
            mutex.withLock {
                if (!isSessionActive.value) {
                    callAudioModeGateway.enterCommunicationMode()
                    isSessionActive.value = true
                }
                preferredDeviceJob?.cancel()
                preferredDeviceJob = applicationScope.launch(ioDispatcher) {
                    callAudioDeviceGateway.monitorAudioRoute().first { preferredDevice in it.available }
                    mutex.withLock {
                        callAudioDeviceGateway.setDevice(preferredDevice)
                        preferredDeviceJob = null
                    }
                }
            }
        }

    override suspend fun select(device: AudioDevice): Unit = withContext(ioDispatcher) {
        mutex.withLock {
            if (isSessionActive.value && callAudioDeviceGateway.setDevice(device)) {
                cancelPreferredDevice()
            }
        }
    }

    override suspend fun endSession(): Unit = withContext(ioDispatcher) {
        mutex.withLock {
            if (!isSessionActive.value) return@withLock
            cancelPreferredDevice()
            callAudioDeviceGateway.clearDevice()
            callAudioModeGateway.exitCommunicationMode()
            isSessionActive.value = false
        }
    }

    private fun cancelPreferredDevice() {
        preferredDeviceJob?.cancel()
        preferredDeviceJob = null
    }

    private companion object {
        val noRoute = AudioRoute(current = AudioDevice.None, available = emptySet())
    }
}
