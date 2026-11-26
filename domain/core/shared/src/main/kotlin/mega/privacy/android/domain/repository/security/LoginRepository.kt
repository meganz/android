package mega.privacy.android.domain.repository.security

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.entity.login.FetchNodesUpdate
import mega.privacy.android.domain.entity.login.LoginStatus

/**
 * Login repository.
 */
interface LoginRepository {

    /**
     * Initializes megaChat API for fast login.
     *
     * @param session Required account session.
     */
    suspend fun initMegaChat(session: String)

    /**
     * Performs a fast login given a session.
     *
     * @param session Required account session.
     */
    suspend fun fastLogin(session: String)

    /**
     * Performs a fetch nodes.
     */
    suspend fun fetchNodes()

    /**
     * Monitors logout.
     *
     * @return Flow of Boolean.
     */
    fun monitorLogout(): Flow<Boolean>

    /**
     * Broadcast logout.
     *
     */
    suspend fun broadcastLogout()

    /**
     * Logouts of the MEGA account without invalidating the session.
     */
    suspend fun localLogout()

    /**
     * Logs out.
     */
    suspend fun logout()

    /**
     * Records whether the local data of a logged out account must still be cleared. The record
     * is kept on the device and is not cleared by the logout clean-up, so that a clean-up that
     * did not finish can run again at the next start.
     *
     * @param pending True when the clean-up must still run.
     */
    suspend fun setLogoutCleanupPending(pending: Boolean)

    /**
     * Checks whether the local data of a logged out account must still be cleared.
     *
     * @return True when a logout clean-up did not finish.
     */
    suspend fun isLogoutCleanupPending(): Boolean

    /**
     * Chat log out.
     */
    suspend fun chatLogout()

    /**
     * Chat local log out.
     */
    suspend fun chatLocalLogout()

    /**
     * Monitor Finish Activity
     *
     * @return Flow of Boolean.
     */
    fun monitorFinishActivity(): Flow<Boolean>

    /**
     * Broadcast Finish Activity
     *
     */
    suspend fun broadcastFinishActivity()

    /**
     * Initializes megaChat API for login.
     *
     */
    suspend fun initMegaChat()

    /**
     * Logs in.
     *
     * @param email Account email.
     * @param email Account password.
     * @return [LoginStatus].
     */
    fun login(email: String, password: String): Flow<LoginStatus>

    /**
     * Logs in with 2FA.
     *
     * @param email Account email.
     * @param email Account password.
     * @param pin   2FA pin.
     * @return [LoginStatus].
     */
    fun multiFactorAuthLogin(
        email: String,
        password: String,
        pin: String,
    ): Flow<LoginStatus>

    /**
     * Refreshes URLs and establish fresh connections.
     */
    suspend fun refreshMegaChatUrl()

    /**
     * Performs a fast login given a session.
     *
     * @param session Required account session.
     * @return Flow of [LoginStatus].
     */
    fun fastLoginFlow(session: String): Flow<LoginStatus>

    /**
     * Performs a fetch nodes.
     *
     * @return Flow of [FetchNodesUpdate].
     */
    fun fetchNodesFlow(): Flow<FetchNodesUpdate>

    /**
     * Monitors fetch nodes finish.
     *
     * @return Flow of Boolean.
     */
    fun monitorFetchNodesFinish(): Flow<Boolean>

    /**
     * Broadcast fetch nodes finish.
     *
     */
    suspend fun broadcastFetchNodesFinish()

    /**
     * Should show password reminder dialog
     *
     */
    suspend fun shouldShowPasswordReminderDialog(atLogin: Boolean): Boolean

    /**
     * Set logout in progress flag
     *
     * @param inProgress
     */
    fun setLogoutInProgressFlag(inProgress: Boolean)

    /**
     * Get the link to open on webclient with transferred session
     */
    suspend fun getSessionTransferURL(path: String): String?

    /**
     * Sends the confirmation email for a new account
     *
     * @param email    Email for the account
     * @param fullName Full name of the user
     *
     * @return The corresponding email
     */
    suspend fun resendSignupLink(email: String, fullName: String?): String
}