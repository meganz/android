package mega.privacy.android.domain.repository

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.entity.call.SystemCallAction
import mega.privacy.android.domain.entity.call.SystemCallDirection
import mega.privacy.android.domain.entity.call.SystemCallDisconnectReason

/**
 * Registers calls with the system call integration of the device, so that the system shows the
 * calls like other calls and Bluetooth and wearable devices can control them.
 *
 * A call is identified by its `chatId`. The functions that change a call do nothing when the call
 * of `chatId` is not registered.
 */
interface SystemCallRepository {

    /**
     * Returns true if the device supports the system call integration.
     */
    fun isSupported(): Boolean

    /**
     * Registers the call of [chatId] with the system. Does nothing if the call is registered.
     *
     * @param chatId The chat of the call.
     * @param direction The direction of the call.
     * @param isVideo True if the call starts with video, false if it is an audio call.
     */
    suspend fun register(chatId: Long, direction: SystemCallDirection, isVideo: Boolean)

    /**
     * Tells the system that the local user answered the incoming call of [chatId]. The system
     * cannot change the call type after this, so [isVideo] is the final type of the call.
     *
     * @param chatId The chat of the call.
     * @param isVideo True if the local user answered with video, false if with audio only.
     */
    suspend fun answer(chatId: Long, isVideo: Boolean)

    /**
     * Tells the system that the call of [chatId] is active.
     *
     * @param chatId The chat of the call.
     */
    suspend fun setActive(chatId: Long)

    /**
     * Tells the system that the call of [chatId] is on hold.
     *
     * @param chatId The chat of the call.
     */
    suspend fun setInactive(chatId: Long)

    /**
     * Tells the system that the call of [chatId] ended, and removes the registration.
     *
     * @param chatId The chat of the call.
     * @param reason The reason that the call ended.
     */
    suspend fun disconnect(chatId: Long, reason: SystemCallDisconnectReason)

    /**
     * Monitors the requests from the system to change the registered calls.
     *
     * @return A flow of [SystemCallAction].
     */
    fun monitorActions(): Flow<SystemCallAction>

    /**
     * Returns true if the call of [chatId] is registered with the system. The system puts a
     * registered call on hold itself when the user answers a cellular call.
     *
     * @param chatId The chat of the call.
     */
    fun isRegistered(chatId: Long): Boolean

    /**
     * Monitors whether a cellular call is in progress on the device. A ringing cellular call
     * that the user did not answer is not in progress.
     *
     * @return A flow that emits the current state when collected and then each change.
     */
    fun monitorIsCellularCallInProgress(): Flow<Boolean>
}
