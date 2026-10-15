package mega.privacy.android.domain.exception.login

/**
 * Failure of the platform storage that moves the restore material to a new device.
 */
class RestoreMaterialException(cause: Throwable? = null) :
    RuntimeException("RestoreMaterialException", cause)
