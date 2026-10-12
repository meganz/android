package mega.privacy.android.data.mapper.call

import android.annotation.SuppressLint
import android.media.AudioDeviceInfo
import mega.privacy.android.domain.entity.call.AudioDevice
import javax.inject.Inject

/**
 * Maps an [AudioDeviceInfo] type to the [AudioDevice] that call audio can use.
 */
internal class AudioDeviceTypeMapper @Inject constructor() {

    /**
     * Returns the [AudioDevice] for [type], or null when call audio cannot use a device of that
     * type, for example a Bluetooth A2DP device or an HDMI output.
     *
     * The BLE types are API 31 constants. The compiler copies their values, and an older platform
     * never reports them, so the mapping is safe on every API level.
     */
    @SuppressLint("InlinedApi")
    operator fun invoke(type: Int): AudioDevice? = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> AudioDevice.Earpiece
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> AudioDevice.SpeakerPhone
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_USB_HEADSET,
            -> AudioDevice.WiredHeadset

        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_HEARING_AID,
            -> AudioDevice.Bluetooth

        else -> null
    }
}
