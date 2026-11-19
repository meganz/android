package mega.privacy.android.data.repository.zipbrowser

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import mega.privacy.android.data.gateway.CacheGateway
import mega.privacy.android.data.gateway.FileGateway
import mega.privacy.android.data.gateway.zipremote.RemoteZipArchiveStore
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.qualifier.IoDispatcher
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton
import kotlin.time.Duration

/**
 * Holds the entries extracted out of archives. The total size is capped by [maxBytes], and the
 * least recently used files are evicted first.
 */
@Singleton
internal class ZipExtractionCache @Inject constructor(
    private val cacheGateway: CacheGateway,
    private val fileGateway: FileGateway,
    @Named(ZIP_EXTRACTION_CACHE_MAX_BYTES) private val maxBytes: Long,
    private val remoteZipArchiveStore: RemoteZipArchiveStore,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    /**
     * The folder holding one archive's extracted entries. Entry paths are resolved inside it, so it
     * is also the containment boundary an entry must not escape.
     *
     * @param isProtected true for entries decrypted with a password, which are kept apart so
     * [clearProtected] can remove them without touching the rest of the cache
     */
    suspend fun archiveFolderFor(archivePath: String, isProtected: Boolean = false): File =
        withContext(ioDispatcher) {
            val root = root() ?: error("Could not create the zip extraction cache folder")
            val parent = if (isProtected) File(root, PROTECTED_FOLDER) else root
            File(parent, archiveIdentity(archivePath, root).digest())
        }

    /**
     * Where an entry is written when it is extracted. The file does not necessarily exist.
     *
     * @throws ZipArchiveException.UnsafeEntryPath when [entryPath] leaves the archive's folder,
     * because entry names come from the archive and can contain ".." segments
     */
    suspend fun cacheFileFor(
        archivePath: String,
        entryPath: String,
        isProtected: Boolean = false,
    ): File = withContext(ioDispatcher) {
        val folder = archiveFolderFor(archivePath, isProtected)
        val file = File(folder, entryPath)
        val canonicalFolder = folder.canonicalFile
        val canonicalFile = file.canonicalFile
        if (!canonicalFile.startsWith(canonicalFolder) || canonicalFile == canonicalFolder) {
            throw ZipArchiveException.UnsafeEntryPath(entryPath)
        }
        file
    }

    /**
     * The already extracted file for an entry, or null when it has never been extracted, has
     * since been evicted, or [entryPath] leaves the archive's folder.
     */
    suspend fun existing(
        archivePath: String,
        entryPath: String,
        isProtected: Boolean = false,
    ): File? = withContext(ioDispatcher) {
        try {
            cacheFileFor(archivePath, entryPath, isProtected).takeIf { it.isFile }
        } catch (e: ZipArchiveException.UnsafeEntryPath) {
            null
        }
    }

    /**
     * Records that a cached file was used, so eviction reaches it last.
     */
    suspend fun touch(file: File) {
        withContext(ioDispatcher) {
            // Access time is not reliable on Android, so the modified time doubles as the LRU
            // stamp; these files are only ever written once.
            file.setLastModified(System.currentTimeMillis())
        }
    }

    /**
     * Evicts least recently used files until the cache is back within its cap.
     *
     * @param exclude absolute paths that must survive even if the cache stays over its cap, for the
     * entry the user is looking at right now
     */
    suspend fun prune(exclude: Set<String> = emptySet()) {
        withContext(ioDispatcher) {
            val root = root() ?: return@withContext
            val files = root.walkTopDown().filter { it.isFile }.toMutableList()
            var total = files.sumOf { it.length() }
            if (total <= maxBytes) return@withContext

            files.sortBy { it.lastModified() }
            for (file in files) {
                if (total <= maxBytes) break
                if (file.absolutePath in exclude) continue
                val size = file.length()
                if (file.delete()) total -= size
            }
            deleteEmptyFolders(root)
        }
    }

    /**
     * A folder to extract into on the way to somewhere else, outside the bounded cache so a save
     * cannot evict the files it has already written.
     */
    suspend fun newStagingFolder(): File = withContext(ioDispatcher) {
        val root = cacheGateway.getOrCreateCacheFolder(STAGING_FOLDER)
            ?: error("Could not create the zip staging folder")
        File(root, UUID.randomUUID().toString()).apply {
            if (!mkdirs()) error("Could not create a zip staging folder")
        }
    }

    /**
     * Deletes the staging folders that nothing reads from any more.
     *
     * An upload from the cache gives its files to the SDK as temporary sources, so the SDK deletes
     * each file after it is uploaded, but not the folders that held the files. A folder that still
     * holds a file belongs to an upload that is queued, failed or was cancelled.
     *
     * @param pathsInUse the local paths of the uploads that are still queued, or null when they
     * are not known. Then only the folders that hold no file are deleted.
     * @param minAge a folder that holds files and changed less than this long ago is kept
     */
    suspend fun clearUnusedStaging(pathsInUse: Set<String>?, minAge: Duration) {
        withContext(ioDispatcher) {
            val root = cacheGateway.getCacheFolder(STAGING_FOLDER).takeIf { it.exists() }
                ?: return@withContext
            // A queued upload can name its file by another form of the same path, such as
            // /data/data/<package> for /data/user/0/<package>.
            val usedPaths = pathsInUse?.map { File(it).canonicalFile }
            val cutoff = System.currentTimeMillis() - minAge.inWholeMilliseconds
            root.listFiles { file -> file.isDirectory }.orEmpty().forEach { folder ->
                val holdsFiles = folder.walkTopDown().any { it.isFile }
                val isUnused = !holdsFiles || usedPaths != null &&
                        folder.lastModified() < cutoff &&
                        usedPaths.none { it.startsWith(folder.canonicalFile) }
                if (isUnused) folder.deleteRecursively()
            }
        }
    }

    /**
     * Removes every extracted file.
     */
    suspend fun clear() {
        withContext(ioDispatcher) {
            existingRoot()?.deleteRecursively()
        }
    }

    /**
     * Removes the entries that were decrypted with a password.
     */
    suspend fun clearProtected() {
        withContext(ioDispatcher) {
            existingRoot()?.let { File(it, PROTECTED_FOLDER) }?.deleteRecursively()
        }
    }

    /**
     * How many bytes are still free where extracted entries are written.
     */
    suspend fun freeBytes(): Long = withContext(ioDispatcher) {
        root()?.let { fileGateway.allocatableBytes(it) } ?: 0L
    }

    private suspend fun root(): File? = cacheGateway.getOrCreateCacheFolder(CACHE_FOLDER)

    /**
     * The cache folder only when it is already there, so that clearing it at every cold start does
     * not create it for users who never open an archive.
     */
    private suspend fun existingRoot(): File? =
        cacheGateway.getCacheFolder(CACHE_FOLDER).takeIf { it.exists() }

    /**
     * Previews are downloaded to a path made from the file name alone, so two archives of the same
     * name share one path and the later download replaces the earlier. The size and modification
     * time tell the replacement apart, so its entries never resolve to the ones left by the other.
     *
     * A nested archive extracted into this cache is written once and already sits under its outer
     * archive's folder, and [touch] rewrites its modification time, so its path alone identifies it.
     *
     * A cloud archive's stand-in changes its modification time while it fills, so its identity
     * comes from the cloud version instead.
     */
    private fun archiveIdentity(archivePath: String, root: File): String {
        val file = File(archivePath)
        if (file.startsWith(root)) return archivePath
        val (length, lastModified) = remoteZipArchiveStore.identityOf(archivePath)
            ?: (file.length() to file.lastModified())
        return "$archivePath\u0000$length\u0000$lastModified"
    }

    /**
     * Archives are kept apart by a digest rather than by their name, so two archives called the
     * same thing in different folders cannot overwrite each other's entries.
     */
    private fun String.digest(): String =
        MessageDigest.getInstance("SHA-256")
            .digest(toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(FOLDER_NAME_LENGTH)

    private fun deleteEmptyFolders(root: File) {
        root.walkBottomUp()
            .filter { it != root && it.isDirectory && it.listFiles()?.isEmpty() == true }
            .forEach { it.delete() }
    }

    companion object {
        const val ZIP_EXTRACTION_CACHE_MAX_BYTES = "zipExtractionCacheMaxBytes"
        const val DEFAULT_MAX_BYTES = 512L * 1024 * 1024
        private const val CACHE_FOLDER = "zip_browser"

        /**
         * Inside the cache so [prune] and [clear] still reach it; never mistaken for an archive's
         * folder because those are named by a hex digest.
         */
        private const val PROTECTED_FOLDER = "protected"

        /**
         * A sibling of the cache rather than a folder inside it: [prune] walks the cache root, so
         * staging there would let a save delete its own output.
         */
        private const val STAGING_FOLDER = "zip_browser_save"
        private const val FOLDER_NAME_LENGTH = 16
    }
}
