package mega.privacy.android.data.gateway

/**
 * Gateway to Block Store, which keeps small byte entries for the app and moves them to a new
 * device during a device-to-device transfer or a restore from the cloud backup.
 *
 * The entries are kept when the app is uninstalled. Failures are reported with
 * `com.google.android.gms.common.api.ApiException`.
 */
internal interface BlockStoreGateway {

    /**
     * Checks if end-to-end encryption is available for the cloud backup. It is false when Android
     * Backup is off, even if the device has a screen lock.
     */
    suspend fun isEndToEndEncryptionAvailable(): Boolean

    /**
     * Stores [bytes] under [key], replacing any existing entry for [key].
     *
     * @param shouldBackupToCloud Whether the entry is included in the cloud backup
     * @return the number of bytes stored
     */
    suspend fun storeBytes(key: String, bytes: ByteArray, shouldBackupToCloud: Boolean): Int

    /**
     * Retrieves the entry stored under [key].
     *
     * @return the bytes, or null if no entry exists for [key]
     */
    suspend fun retrieveBytes(key: String): ByteArray?

    /**
     * Deletes the entry stored under [key].
     *
     * @return true if an entry was deleted
     */
    suspend fun deleteBytes(key: String): Boolean
}
