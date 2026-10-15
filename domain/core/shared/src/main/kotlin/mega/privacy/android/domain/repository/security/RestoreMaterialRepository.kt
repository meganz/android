package mega.privacy.android.domain.repository.security

import mega.privacy.android.domain.entity.login.RestoreMaterial
import mega.privacy.android.domain.exception.login.RestoreMaterialException

/**
 * Repository for the [RestoreMaterial], which the platform moves to a new device together with
 * the restore credential.
 *
 * The material is kept when the app is uninstalled and when the restore credential is cleared,
 * so it must be deleted explicitly.
 */
interface RestoreMaterialRepository {

    /**
     * Saves the material, replacing any existing material. It is included in the cloud backup
     * only if end-to-end encryption is available, otherwise it moves only by device-to-device
     * transfer.
     *
     * @throws RestoreMaterialException if the platform fails to store it
     */
    suspend fun saveRestoreMaterial(material: RestoreMaterial)

    /**
     * Gets the material.
     *
     * @return the material, or null if none is stored or the stored data cannot be read
     * @throws RestoreMaterialException if the platform fails to read it
     */
    suspend fun getRestoreMaterial(): RestoreMaterial?

    /**
     * Deletes the material. It does nothing if none is stored.
     *
     * @throws RestoreMaterialException if the platform fails to delete it
     */
    suspend fun deleteRestoreMaterial()

    /**
     * Stores the existing material again without cloud backup if end-to-end encryption is no
     * longer available. It does nothing if no material is stored.
     *
     * @throws RestoreMaterialException if the platform fails to read or store it
     */
    suspend fun refreshRestoreMaterialCloudBackupPolicy()
}
