package mega.privacy.android.domain.repository.security

import mega.privacy.android.domain.exception.login.RestoreSecretException

/**
 * Repository that wraps the restore secret with a client key, so that the server stores only the
 * wrapped secret and cannot read the secret without the key.
 *
 * The secret and the associated data are opaque bytes that the caller supplies.
 */
interface RestoreSecretRepository {

    /**
     * Generates a new 256-bit key from a cryptographically secure random source.
     *
     * @return the raw key bytes, 32 bytes long
     */
    suspend fun generateRestoreSecretKey(): ByteArray

    /**
     * Wraps [secret] with [key]. Each call uses a new random nonce, so two calls with the same
     * input return different wrapped secrets.
     *
     * @param secret The secret to wrap. It can be empty.
     * @param key A key from [generateRestoreSecretKey]
     * @param associatedData Context that is authenticated but not encrypted. [unwrapRestoreSecret]
     * must receive the same bytes.
     * @return the wrapped secret in a versioned format
     * @throws IllegalArgumentException if [key] is not 32 bytes long
     */
    suspend fun wrapRestoreSecret(
        secret: ByteArray,
        key: ByteArray,
        associatedData: ByteArray,
    ): ByteArray

    /**
     * Unwraps a secret that [wrapRestoreSecret] returned.
     *
     * @param wrappedSecret The wrapped secret
     * @param key The key that wrapped the secret
     * @param associatedData The associated data that was used to wrap the secret
     * @return the secret
     * @throws RestoreSecretException.UnsupportedVersion if [wrappedSecret] uses an unknown format
     * version
     * @throws RestoreSecretException.UnwrapFailed if [key] or [associatedData] is wrong, or if
     * [wrappedSecret] is truncated or was changed
     */
    suspend fun unwrapRestoreSecret(
        wrappedSecret: ByteArray,
        key: ByteArray,
        associatedData: ByteArray,
    ): ByteArray
}
