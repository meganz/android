package mega.privacy.android.data.facade.call

import android.content.Context
import android.telephony.PhoneStateListener
import android.telephony.TelephonyManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import mega.privacy.android.data.gateway.call.CellularCallStateGateway
import mega.privacy.android.domain.qualifier.MainDispatcher
import javax.inject.Inject

/**
 * [CellularCallStateGateway] implementation for API 30 and lower, which uses the call state of
 * [TelephonyManager]. Below API 31 the call state needs no permission.
 *
 * [TelephonyManager.CALL_STATE_OFFHOOK] means that a cellular call is dialling, active or on hold.
 */
@Suppress("DEPRECATION")
internal class LegacyCellularCallStateFacade @Inject constructor(
    @ApplicationContext private val context: Context,
    @MainDispatcher private val mainDispatcher: CoroutineDispatcher,
) : CellularCallStateGateway {

    override fun monitorIsCellularCallInProgress(): Flow<Boolean> {
        val telephonyManager = context.getSystemService(TelephonyManager::class.java)
            ?: return flowOf(false)
        return callbackFlow {
            val listener = object : PhoneStateListener() {
                override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                    trySend(state == TelephonyManager.CALL_STATE_OFFHOOK)
                }
            }
            // The listener sends the current state when it is registered.
            telephonyManager.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
            awaitClose { telephonyManager.listen(listener, PhoneStateListener.LISTEN_NONE) }
        }
            // The listener must be created on a thread that has a Looper, because it receives
            // the call states on the Looper of the thread that created it.
            .flowOn(mainDispatcher)
            .distinctUntilChanged()
    }
}
