package mega.privacy.android.data.gateway.call

/**
 * Lets the platform turn off the screen while an object is near it.
 */
internal interface ProximityScreenOffGateway {

    /**
     * Holds the proximity screen-off wake lock until the calling coroutine is cancelled. When the
     * coroutine is cancelled while an object is near, the screen stays off until the object moves
     * away. Only suspends when the device does not support the wake lock.
     */
    suspend fun keepScreenOffWhileNear()
}
