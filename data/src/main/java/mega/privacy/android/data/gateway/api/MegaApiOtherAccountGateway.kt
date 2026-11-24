package mega.privacy.android.data.gateway.api

import mega.privacy.android.domain.entity.account.AccountSession

/**
 * Signs in to and out of accounts that are not the signed-in account. All calls use a separate SDK
 * instance, so that the signed-in account is never affected, and they run one at a time. The
 * signed-in account never uses this gateway; it uses the existing login and logout.
 */
interface MegaApiOtherAccountGateway {

    /**
     * Signs in to an account to get a new session. The session stays valid on the server.
     *
     * @param email Email of the account.
     * @param password Password of the account.
     * @param pin Two-factor authentication code, or null when the account does not need one.
     * @return The session of the account.
     * @throws mega.privacy.android.domain.exception.LoginException When the login fails.
     * @throws java.util.concurrent.TimeoutException When the request does not finish in 30 s.
     * @throws IllegalStateException When the instance cannot log out locally.
     */
    suspend fun login(email: String, password: String, pin: String?): AccountSession

    /**
     * Checks that the server still accepts a session. The session stays valid on the server.
     *
     * @param session The session to check.
     * @throws mega.privacy.android.domain.exception.LoginLoggedOutFromOtherLocation When the
     * server rejects the session.
     * @throws java.util.concurrent.TimeoutException When the request does not finish in 30 s.
     * @throws IllegalStateException When the instance cannot log out locally.
     */
    suspend fun validateSession(session: String)

    /**
     * Invalidates a session on the server and removes its SDK cache from this device, and its chat
     * cache when the chat logout succeeds. A session that is already invalid counts as removed.
     * When this fails, the session stays valid, so that the call can be done again.
     *
     * @param session The session to remove. It must not be the session of the signed-in account.
     * @throws java.util.concurrent.TimeoutException When a request does not finish in 30 s.
     */
    suspend fun logout(session: String)
}
