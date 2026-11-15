package mega.privacy.android.data.mapper.call

import androidx.core.telecom.CallEndpointCompat
import mega.privacy.android.domain.entity.call.AudioDevice
import javax.inject.Inject

/**
 * Maps a [CallEndpointCompat] type to the [AudioDevice] that call audio can use.
 */
internal class CallEndpointTypeMapper @Inject constructor() {

    /**
     * Returns the [AudioDevice] for [type], or null when the type has no [AudioDevice], for
     * example a streaming endpoint or an unknown endpoint.
     */
    operator fun invoke(type: Int): AudioDevice? = when (type) {
        CallEndpointCompat.TYPE_EARPIECE -> AudioDevice.Earpiece
        CallEndpointCompat.TYPE_SPEAKER -> AudioDevice.SpeakerPhone
        CallEndpointCompat.TYPE_WIRED_HEADSET -> AudioDevice.WiredHeadset
        CallEndpointCompat.TYPE_BLUETOOTH -> AudioDevice.Bluetooth
        else -> null
    }
}
