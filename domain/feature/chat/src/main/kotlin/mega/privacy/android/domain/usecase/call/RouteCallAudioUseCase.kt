package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.AudioRoute
import javax.inject.Inject

/**
 * Routes call audio for as long as the calling coroutine runs.
 *
 * The device that plays the call audio is the selection. The use case changes it only when the
 * available devices change:
 * - When a wired headset or a Bluetooth device connects, the call audio moves to the headset, even
 *   if the user selected the speaker before. A headset that is already connected when the session
 *   starts counts as a new connection, so a headset wins over the default device.
 * - When the device that plays the call audio disconnects, the call audio moves to a connected
 *   headset, or else to the default device of the call, not to the earpiece.
 *
 * [ResolveCallAudioDeviceUseCase] chooses the device in both cases.
 */
class RouteCallAudioUseCase @Inject constructor(
    private val startCallAudioSessionUseCase: StartCallAudioSessionUseCase,
    private val endCallAudioSessionUseCase: EndCallAudioSessionUseCase,
    private val monitorCallAudioRouteUseCase: MonitorCallAudioRouteUseCase,
    private val selectCallAudioDeviceUseCase: SelectCallAudioDeviceUseCase,
    private val resolveCallAudioDeviceUseCase: ResolveCallAudioDeviceUseCase,
) {

    /**
     * Starts a call audio session on [defaultDevice] and applies the routing rules until the
     * calling coroutine is cancelled. Then ends the session, also when the cancellation interrupts
     * the start.
     *
     * The function does not return normally. To stop the routing, cancel the coroutine. A new
     * session must not start before the coroutine of the previous session completes, because the
     * end of the previous session ends the new session too.
     *
     * @param defaultDevice The device from [GetDefaultCallAudioDeviceUseCase].
     * @param isSystemCallExpected True if the system call integration adds the call of this
     * session.
     * @throws IllegalArgumentException if [defaultDevice] is [AudioDevice.None].
     */
    suspend operator fun invoke(defaultDevice: AudioDevice, isSystemCallExpected: Boolean = false) {
        try {
            startCallAudioSessionUseCase(defaultDevice, isSystemCallExpected)
            var previousRoute: AudioRoute? = null
            monitorCallAudioRouteUseCase().collect { route ->
                if (needsNewDevice(previousRoute, route)) {
                    val device = resolveCallAudioDeviceUseCase(
                        available = route.available,
                        userSelection = null,
                        defaultDevice = defaultDevice,
                    )
                    if (device != AudioDevice.None && device != route.current) {
                        selectCallAudioDeviceUseCase(device)
                    }
                }
                previousRoute = route
            }
        } finally {
            withContext(NonCancellable) { endCallAudioSessionUseCase() }
        }
    }

    private fun needsNewDevice(previousRoute: AudioRoute?, route: AudioRoute): Boolean {
        if (route.available.isEmpty()) return false
        val previousAvailable = previousRoute?.available.orEmpty()
        val isHeadsetConnected = (route.available - previousAvailable).any { it in headsets }
        val isRoutedDeviceLost = previousRoute != null &&
                previousRoute.current != AudioDevice.None &&
                previousRoute.current !in route.available
        return isHeadsetConnected || isRoutedDeviceLost
    }

    private companion object {
        val headsets = setOf(AudioDevice.WiredHeadset, AudioDevice.Bluetooth)
    }
}
