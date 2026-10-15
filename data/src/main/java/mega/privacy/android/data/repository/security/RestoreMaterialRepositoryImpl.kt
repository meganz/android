package mega.privacy.android.data.repository.security

import com.google.android.gms.common.api.ApiException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import mega.privacy.android.data.gateway.BlockStoreGateway
import mega.privacy.android.data.mapper.login.RestoreMaterialBytesMapper
import mega.privacy.android.data.mapper.login.RestoreMaterialMapper
import mega.privacy.android.domain.entity.login.RestoreMaterial
import mega.privacy.android.domain.exception.login.RestoreMaterialException
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.security.RestoreMaterialRepository
import javax.inject.Inject

/**
 * Implementation of [RestoreMaterialRepository] that keeps the material in one Block Store entry.
 *
 * Google does not document whether an entry flagged for cloud backup is uploaded without
 * end-to-end encryption when end-to-end encryption is unavailable. The cloud backup flag is
 * therefore set only when end-to-end encryption is available, so that the key material is never
 * uploaded without it.
 */
internal class RestoreMaterialRepositoryImpl @Inject constructor(
    private val blockStoreGateway: BlockStoreGateway,
    private val restoreMaterialBytesMapper: RestoreMaterialBytesMapper,
    private val restoreMaterialMapper: RestoreMaterialMapper,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : RestoreMaterialRepository {

    override suspend fun saveRestoreMaterial(material: RestoreMaterial) {
        withContext(ioDispatcher) {
            mapBlockStoreErrors {
                blockStoreGateway.storeBytes(
                    key = RESTORE_MATERIAL_KEY,
                    bytes = restoreMaterialBytesMapper(material),
                    shouldBackupToCloud = blockStoreGateway.isEndToEndEncryptionAvailable(),
                )
            }
        }
    }

    override suspend fun getRestoreMaterial(): RestoreMaterial? =
        withContext(ioDispatcher) {
            mapBlockStoreErrors {
                blockStoreGateway.retrieveBytes(RESTORE_MATERIAL_KEY)
                    ?.let { restoreMaterialMapper(it) }
            }
        }

    override suspend fun deleteRestoreMaterial() {
        withContext(ioDispatcher) {
            mapBlockStoreErrors {
                blockStoreGateway.deleteBytes(RESTORE_MATERIAL_KEY)
            }
        }
    }

    // Block Store does not report whether an entry is in the cloud backup, so the entry is stored
    // again every time end-to-end encryption is unavailable. The raw bytes are stored again
    // without parsing, so that an entry in an unknown format also leaves the cloud backup.
    override suspend fun refreshRestoreMaterialCloudBackupPolicy() {
        withContext(ioDispatcher) {
            mapBlockStoreErrors {
                if (!blockStoreGateway.isEndToEndEncryptionAvailable()) {
                    blockStoreGateway.retrieveBytes(RESTORE_MATERIAL_KEY)?.let { bytes ->
                        blockStoreGateway.storeBytes(
                            key = RESTORE_MATERIAL_KEY,
                            bytes = bytes,
                            shouldBackupToCloud = false,
                        )
                    }
                }
            }
        }
    }

    private inline fun <T> mapBlockStoreErrors(block: () -> T): T =
        try {
            block()
        } catch (e: ApiException) {
            throw RestoreMaterialException(e)
        }

    companion object {
        private const val RESTORE_MATERIAL_KEY = "mega_restore_material"
    }
}
