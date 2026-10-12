package mega.privacy.android.data.facade.call

import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.annotation.RequiresApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import mega.privacy.android.data.gateway.call.CallAudioDeviceGateway
import mega.privacy.android.data.mapper.call.AudioDeviceTypeMapper
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.AudioRoute
import java.util.concurrent.Executor
import javax.inject.Inject

/**
 * [CallAudioDeviceGateway] implementation for API 31 and higher, which uses the communication
 * device API of [AudioManager].
 */
@RequiresApi(Build.VERSION_CODES.S)
internal class CommunicationDeviceFacade @Inject constructor(
    private val audioManager: AudioManager,
    private val audioDeviceTypeMapper: AudioDeviceTypeMapper,
) : CallAudioDeviceGateway {

    override fun monitorAudioRoute(): Flow<AudioRoute> = callbackFlow {
        val sendRoute = { trySend(getAudioRoute()) }
        // The communication device listener does not report connections and disconnections, so
        // the device callback is also necessary.
        val deviceCallback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                sendRoute()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                sendRoute()
            }
        }
        val communicationDeviceListener =
            AudioManager.OnCommunicationDeviceChangedListener { sendRoute() }
        audioManager.registerAudioDeviceCallback(deviceCallback, null)
        audioManager.addOnCommunicationDeviceChangedListener(
            Executor(Runnable::run),
            communicationDeviceListener,
        )
        sendRoute()
        awaitClose {
            audioManager.unregisterAudioDeviceCallback(deviceCallback)
            audioManager.removeOnCommunicationDeviceChangedListener(communicationDeviceListener)
        }
    }.distinctUntilChanged()

    override fun setDevice(device: AudioDevice): Boolean {
        val deviceInfo = audioManager.availableCommunicationDevices
            .firstOrNull { audioDeviceTypeMapper(it.type) == device }
            ?: return false
        return audioManager.setCommunicationDevice(deviceInfo)
    }

    override fun clearDevice() {
        audioManager.clearCommunicationDevice()
    }

    private fun getAudioRoute(): AudioRoute {
        val available = audioManager.availableCommunicationDevices
            .mapNotNull { audioDeviceTypeMapper(it.type) }
            .toSet()
        val current = audioManager.communicationDevice
            ?.let { audioDeviceTypeMapper(it.type) }
            ?.takeIf { it in available }
            ?: AudioDevice.None
        return AudioRoute(current = current, available = available)
    }
}
