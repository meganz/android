package mega.privacy.android.domain.usecase.logout

/**
 * Logout task
 *
 * Any logic that needs to be performed on logout should implement this interface and
 * injected into the set of similar tasks.
 */
interface LogoutTask {
    /**
     * True when the task also runs on an account switch, which clears the local data like a
     * logout but keeps the session of the outgoing account valid.
     */
    val runsOnAccountSwitch: Boolean get() = true

    /**
     * Called before logout
     */
    suspend fun onPreLogout() {}

    /**
     * Called when logout is successful
     */
    suspend fun onLogoutSuccess() {}

    /**
     * Called when logout fails
     */
    suspend fun onLogoutFailed(throwable: Throwable) {}
}