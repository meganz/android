package mega.privacy.android.data.gateway.call

import kotlinx.coroutines.flow.Flow

/**
 * Reports whether the device is in a cellular call, without the phone state permission.
 */
internal interface CellularCallStateGateway {

    /**
     * Monitors whether a cellular call is in progress. A ringing call that the user did not
     * answer is not in progress.
     *
     * @return A flow that emits the current state when collected and then each change.
     */
    fun monitorIsCellularCallInProgress(): Flow<Boolean>
}
