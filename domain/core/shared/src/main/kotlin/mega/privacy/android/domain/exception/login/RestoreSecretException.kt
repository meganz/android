package mega.privacy.android.domain.exception.login

/**
 * Failure to unwrap a restore secret.
 */
sealed class RestoreSecretException(message: String, cause: Throwable?) :
    RuntimeException(message, cause) {

    /**
     * The wrapped secret uses a format version that this app version cannot read.
     *
     * @property version The format version read from the wrapped secret
     */
    class UnsupportedVersion(val version: Int) :
        RestoreSecretException("Unsupported restore secret format version $version", null)

    /**
     * The wrapped secret cannot be opened with the given key and associated data. The cause is a
     * wrong key, wrong associated data, or a wrapped secret that is truncated or was changed.
     */
    class UnwrapFailed(cause: Throwable? = null) :
        RestoreSecretException("Restore secret cannot be unwrapped", cause)
}
