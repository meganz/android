package mega.privacy.android.data.facade.call

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telecom.DisconnectCause
import androidx.core.net.toUri
import androidx.core.telecom.CallAttributesCompat
import androidx.core.telecom.CallControlResult
import androidx.core.telecom.CallControlScope
import androidx.core.telecom.CallsManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import mega.privacy.android.data.gateway.call.SystemCallAudioControl
import mega.privacy.android.data.gateway.call.SystemCallControl
import mega.privacy.android.data.gateway.call.SystemCallGateway
import mega.privacy.android.data.gateway.call.SystemCallListener
import mega.privacy.android.data.mapper.call.CallEndpointTypeMapper
import timber.log.Timber
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import mega.privacy.android.shared.resources.R as sharedR

/**
 * [SystemCallGateway] implementation that uses the core-telecom library. Only API 34 and later
 * are supported, because older API levels need the self-managed `ConnectionService` path of the
 * library.
 */
@Singleton
internal class CoreTelecomCallFacade @Inject constructor(
    @ApplicationContext private val context: Context,
    private val callEndpointTypeMapper: CallEndpointTypeMapper,
) : SystemCallGateway {

    private val callsManager by lazy { CallsManager(context) }

    private val isRegistered: Boolean by lazy { registerWithTelecom() }

    private val setupMutex = Mutex()

    private val callAudioControls = mutableListOf<CoreTelecomCallAudioControl>()

    private val callAudioControl = MutableStateFlow<SystemCallAudioControl?>(null)

    override fun isSupported(): Boolean = isRegistered

    override suspend fun addCall(
        isIncoming: Boolean,
        isVideo: Boolean,
        listener: SystemCallListener,
        onAdded: (SystemCallControl) -> Unit,
    ) {
        check(isRegistered) { "The app is not registered with the system call integration" }
        val attributes = CallAttributesCompat(
            displayName = context.getString(sharedR.string.system_call_display_name),
            address = CALL_ADDRESS,
            direction = if (isIncoming) {
                CallAttributesCompat.DIRECTION_INCOMING
            } else {
                CallAttributesCompat.DIRECTION_OUTGOING
            },
            callType = callType(isVideo),
            callCapabilities = CallAttributesCompat.SUPPORTS_SET_INACTIVE,
            preferredStartingCallEndpoint = null,
            isLogExcluded = true,
        )
        val session = CoreTelecomCallSession(
            listener = listener,
            callEndpointTypeMapper = callEndpointTypeMapper,
            addAudioControl = { control -> updateCallAudioControls { it.add(control) } },
            removeAudioControl = { control -> updateCallAudioControls { it.remove(control) } },
        )
        // core-telecom rejects a new call while the setup of another call is in progress, so the
        // setups run one after the other.
        setupMutex.lock()
        val isSetupLocked = AtomicBoolean(true)
        fun unlockSetup() {
            if (isSetupLocked.compareAndSet(true, false)) setupMutex.unlock()
        }
        try {
            callsManager.addCall(
                callAttributes = attributes,
                onAnswer = { callType ->
                    listener.onAnswer(
                        isVideo = callType == CallAttributesCompat.CALL_TYPE_VIDEO_CALL,
                    )
                },
                onDisconnect = {
                    // addCall waits for the collectors of the session, so they must stop here
                    // when the system disconnects the call, otherwise addCall does not return.
                    session.end()
                    listener.onDisconnect()
                },
                onSetActive = { listener.onSetActive() },
                onSetInactive = { listener.onSetInactive() },
            ) {
                unlockSetup()
                onAdded(CoreTelecomCallControl(this))
                session.start(this)
            }
        } finally {
            unlockSetup()
            // The session must also end when the call ends without onDisconnect, for example when
            // the caller cancels the call or the setup of the call fails.
            session.end()
        }
    }

    override fun monitorCallAudioControl(): StateFlow<SystemCallAudioControl?> =
        callAudioControl.asStateFlow()

    private fun updateCallAudioControls(change: (MutableList<CoreTelecomCallAudioControl>) -> Unit) {
        synchronized(callAudioControls) {
            change(callAudioControls)
            callAudioControl.value = callAudioControls.lastOrNull()
        }
    }

    private fun registerWithTelecom(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELECOM)) return false
        return runCatching {
            callsManager.registerAppWithTelecom(
                CallsManager.CAPABILITY_BASELINE or CallsManager.CAPABILITY_SUPPORTS_VIDEO_CALLING
            )
        }.onFailure {
            Timber.e(it, "Failed to register the app with the system call integration")
        }.isSuccess
    }

    private class CoreTelecomCallControl(
        private val scope: CallControlScope,
    ) : SystemCallControl {

        override suspend fun answer(isVideo: Boolean): Boolean =
            scope.answer(callType(isVideo)).isSuccess()

        override suspend fun setActive(): Boolean = scope.setActive().isSuccess()

        override suspend fun setInactive(): Boolean = scope.setInactive().isSuccess()

        override suspend fun disconnect(disconnectCause: Int): Boolean =
            scope.disconnect(DisconnectCause(disconnectCause)).isSuccess()

        private fun CallControlResult.isSuccess() = this is CallControlResult.Success
    }

    private companion object {
        // The system shows the display name and not the address, because the address does not
        // identify a phone number or a contact.
        val CALL_ADDRESS: Uri = "sip:call@mega.nz".toUri()

        fun callType(isVideo: Boolean) = if (isVideo) {
            CallAttributesCompat.CALL_TYPE_VIDEO_CALL
        } else {
            CallAttributesCompat.CALL_TYPE_AUDIO_CALL
        }
    }
}
