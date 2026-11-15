package mega.privacy.android.data.facade.call

import androidx.core.telecom.CallControlResult
import androidx.core.telecom.CallControlScope
import androidx.core.telecom.CallEndpointCompat
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import mega.privacy.android.data.gateway.call.SystemCallAudioControl
import mega.privacy.android.data.mapper.call.CallEndpointTypeMapper
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.AudioRoute

/**
 * [SystemCallAudioControl] for a call in a core-telecom [CallControlScope].
 *
 * The endpoint flows of [CallControlScope] are channels, so each value goes to one collector only.
 * [monitorEndpoints] is the only collector, and it keeps the latest values for all the other
 * readers.
 */
internal class CoreTelecomCallAudioControl(
    private val scope: CallControlScope,
    private val callEndpointTypeMapper: CallEndpointTypeMapper,
) : SystemCallAudioControl {

    private val currentEndpoint = MutableStateFlow<CallEndpointCompat?>(null)
    private val availableEndpoints = MutableStateFlow<List<CallEndpointCompat>?>(null)

    /**
     * Collects the endpoints of the call until the calling coroutine is cancelled.
     */
    suspend fun monitorEndpoints() = coroutineScope {
        launch { scope.currentCallEndpoint.collect { currentEndpoint.value = it } }
        launch { scope.availableEndpoints.collect { availableEndpoints.value = it } }
    }

    override fun monitorAudioRoute(): Flow<AudioRoute> = combine(
        currentEndpoint.filterNotNull(),
        availableEndpoints.filterNotNull(),
    ) { current, available ->
        val devices = available.mapNotNull { callEndpointTypeMapper(it.type) }.toSet()
        AudioRoute(
            current = callEndpointTypeMapper(current.type)?.takeIf { it in devices }
                ?: AudioDevice.None,
            available = devices,
        )
    }.distinctUntilChanged()

    override suspend fun setDevice(device: AudioDevice): Boolean {
        // A device type can have more than one endpoint, for example two Bluetooth headsets, so
        // the current endpoint stays when it already has the requested type.
        if (currentEndpoint.value?.let { callEndpointTypeMapper(it.type) } == device) return true
        val endpoint = availableEndpoints.value
            ?.firstOrNull { callEndpointTypeMapper(it.type) == device }
            ?: return false
        return scope.requestEndpointChange(endpoint) is CallControlResult.Success
    }
}
