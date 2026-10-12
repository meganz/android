package mega.privacy.android.data.facade.call

import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import mega.privacy.android.data.gateway.call.CallAudioDeviceGateway
import mega.privacy.android.data.mapper.call.AudioDeviceTypeMapper
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.AudioRoute
import javax.inject.Inject

/**
 * [CallAudioDeviceGateway] implementation for API 28 to 30, which do not have the communication
 * device API.
 *
 * The speakerphone and Bluetooth SCO switches of [AudioManager] do the routing. A connected
 * hands-free Bluetooth device appears as a [AudioDeviceInfo.TYPE_BLUETOOTH_SCO] output, so the
 * Bluetooth headset profile proxy is not necessary.
 */
@Suppress("DEPRECATION")
internal class LegacyCallAudioDeviceFacade @Inject constructor(
    private val audioManager: AudioManager,
    private val audioDeviceTypeMapper: AudioDeviceTypeMapper,
) : CallAudioDeviceGateway {

    private val routeChanges = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    override fun monitorAudioRoute(): Flow<AudioRoute> = callbackFlow {
        val sendRoute = { trySend(getAudioRoute()) }
        val deviceCallback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                sendRoute()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                sendRoute()
            }
        }
        // These API levels have no listener for the routed device, so the facade reports its own
        // routing changes.
        launch(start = CoroutineStart.UNDISPATCHED) { routeChanges.collect { sendRoute() } }
        audioManager.registerAudioDeviceCallback(deviceCallback, null)
        sendRoute()
        awaitClose { audioManager.unregisterAudioDeviceCallback(deviceCallback) }
    }.distinctUntilChanged()

    override fun setDevice(device: AudioDevice): Boolean {
        if (device !in getAvailableDevices()) return false
        when (device) {
            AudioDevice.SpeakerPhone -> {
                stopBluetoothSco()
                audioManager.isSpeakerphoneOn = true
            }

            AudioDevice.Bluetooth -> {
                audioManager.isSpeakerphoneOn = false
                audioManager.startBluetoothSco()
                audioManager.isBluetoothScoOn = true
            }

            AudioDevice.Earpiece, AudioDevice.WiredHeadset -> {
                stopBluetoothSco()
                audioManager.isSpeakerphoneOn = false
            }

            AudioDevice.None -> return false
        }
        routeChanges.tryEmit(Unit)
        return true
    }

    override fun clearDevice() {
        stopBluetoothSco()
        audioManager.isSpeakerphoneOn = false
        routeChanges.tryEmit(Unit)
    }

    private fun stopBluetoothSco() {
        if (!audioManager.isBluetoothScoOn) return
        audioManager.isBluetoothScoOn = false
        audioManager.stopBluetoothSco()
    }

    private fun getAvailableDevices(): Set<AudioDevice> {
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .mapNotNull { audioDeviceTypeMapper(it.type) }
            .toSet()
        // A wired headset replaces the earpiece when the speakerphone and Bluetooth SCO are off,
        // so the earpiece cannot be selected while a wired headset is connected.
        return if (AudioDevice.WiredHeadset in devices) devices - AudioDevice.Earpiece else devices
    }

    private fun getAudioRoute(): AudioRoute {
        val available = getAvailableDevices()
        val current = when {
            audioManager.isSpeakerphoneOn -> AudioDevice.SpeakerPhone
            audioManager.isBluetoothScoOn && AudioDevice.Bluetooth in available -> AudioDevice.Bluetooth
            AudioDevice.WiredHeadset in available -> AudioDevice.WiredHeadset
            AudioDevice.Earpiece in available -> AudioDevice.Earpiece
            else -> AudioDevice.SpeakerPhone
        }.takeIf { it in available } ?: AudioDevice.None
        return AudioRoute(current = current, available = available)
    }
}
