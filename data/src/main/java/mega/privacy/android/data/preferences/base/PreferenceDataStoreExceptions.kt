package mega.privacy.android.data.preferences.base

import com.google.crypto.tink.StreamingAead

/**
 * Reported when a preference file could not be parsed and was replaced with an empty one,
 * discarding every preference it held.
 */
internal class PreferenceDataStoreCorruptionException(fileName: String, cause: Throwable) :
    RuntimeException("Preference datastore $fileName was corrupt and has been reset", cause)

/**
 * Thrown when the [StreamingAead] required to encrypt a preference store is unavailable.
 */
internal class StreamingAeadUnavailableException(fileName: String) :
    IllegalStateException("No StreamingAead available to encrypt $fileName")
