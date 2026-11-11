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
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import mega.privacy.android.data.gateway.call.SystemCallControl
import mega.privacy.android.data.gateway.call.SystemCallGateway
import mega.privacy.android.data.gateway.call.SystemCallListener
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
) : SystemCallGateway {

    private val callsManager by lazy { CallsManager(context) }

    private val isRegistered: Boolean by lazy { registerWithTelecom() }

    private val setupMutex = Mutex()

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
        var muteJob: Job? = null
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
                onDisconnect = { listener.onDisconnect() },
                onSetActive = { listener.onSetActive() },
                onSetInactive = { listener.onSetInactive() },
            ) {
                unlockSetup()
                onAdded(CoreTelecomCallControl(this))
                muteJob = launch {
                    // The first value is the mute state of the device when the call starts. It is
                    // not a request of the user, so only the changes after it are sent.
                    isMuted.distinctUntilChanged().drop(1).collect { listener.onMuteChanged(it) }
                }
            }
        } finally {
            unlockSetup()
            // The mute collector is a child of the caller's coroutine, so it must be cancelled
            // when the call ends, otherwise the caller's coroutine does not complete.
            muteJob?.cancel()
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
