package mega.privacy.android.data.repository.files

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import mega.privacy.android.data.gateway.FileGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.domain.qualifier.IoDispatcher
import java.io.File
import javax.inject.Inject

/**
 * Finds the local copy of a file node on the device
 *
 * The uploader sets the name, size and modification date of a node, so a different local file can
 * have the same values. A local file is the copy of the node only when its fingerprint is equal to
 * the node fingerprint.
 */
internal class LocalNodeFileFinder @Inject constructor(
    private val fileGateway: FileGateway,
    private val megaApiGateway: MegaApiGateway,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    /**
     * Find the local copy of a node
     *
     * @param name node name
     * @param size node size in bytes
     * @param modificationTime node modification time in seconds
     * @param fingerprint node fingerprint
     * @return the first local file whose fingerprint is equal to [fingerprint], or null
     */
    suspend operator fun invoke(
        name: String,
        size: Long,
        modificationTime: Long,
        fingerprint: String?,
    ): File? = withContext(ioDispatcher) {
        if (fingerprint.isNullOrBlank()) return@withContext null
        fileGateway.getLocalFiles(
            fileName = name,
            fileSize = size,
            lastModifiedDate = modificationTime,
        ).firstOrNull { megaApiGateway.getFingerprint(it.absolutePath) == fingerprint }
    }
}
