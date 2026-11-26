package mega.privacy.android.data.repository

import android.system.ErrnoException
import android.system.OsConstants
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import mega.privacy.android.data.gateway.FileGateway
import mega.privacy.android.data.gateway.ZipArchiveGateway
import mega.privacy.android.data.gateway.ZipArchiveReader
import mega.privacy.android.data.gateway.zipremote.DiskFullException
import mega.privacy.android.data.gateway.zipremote.RemoteZipArchiveStore
import mega.privacy.android.data.mapper.zipbrowser.ZipArchiveIndexMapper
import mega.privacy.android.data.mapper.zipbrowser.ZipEntryNameDecoder
import mega.privacy.android.data.repository.zipbrowser.ZipDestinationWriter
import mega.privacy.android.data.repository.zipbrowser.ZipExtractionCache
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.entity.zipbrowser.RemoteZipArchiveSource
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveIndex
import mega.privacy.android.domain.entity.zipbrowser.ZipExtractionState
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.ZipArchiveRepository
import net.lingala.zip4j.exception.ZipException
import net.lingala.zip4j.model.FileHeader
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.CharBuffer
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration

@Singleton
internal class ZipArchiveRepositoryImpl @Inject constructor(
    private val zipArchiveGateway: ZipArchiveGateway,
    private val zipEntryNameDecoder: ZipEntryNameDecoder,
    private val zipArchiveIndexMapper: ZipArchiveIndexMapper,
    private val fileGateway: FileGateway,
    private val zipExtractionCache: ZipExtractionCache,
    private val remoteZipArchiveStore: RemoteZipArchiveStore,
    private val zipDestinationWriter: ZipDestinationWriter,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ZipArchiveRepository {

    private data class CachedIndex(
        val lastModified: Long,
        val length: Long,
        val index: ZipArchiveIndex,
    )

    private val indexes = ConcurrentHashMap<String, CachedIndex>()

    /**
     * A digest of the password each archive was last unlocked with in this process, so reopening a
     * decrypted entry does not have to read the archive again. Held in memory only, and keyed by
     * [unlockKey] so a different archive later downloaded to the same path is not taken as unlocked.
     */
    private val unlockedWith = ConcurrentHashMap<String, String>()

    private val localHeaderOffsets = ConcurrentHashMap<String, LongArray>()

    /**
     * An archive whose central directory has been read and whose names have been decoded.
     */
    private class OpenedArchive(
        val length: Long,
        val lastModified: Long,
        val reader: ZipArchiveReader,
        val headersByName: Map<String, FileHeader>,
    ) {
        val headers: List<FileHeader> get() = reader.fileHeaders
    }

    /**
     * A batch takes its entries out one at a time, so reading and decoding the central directory
     * for every entry would make a batch take time in proportion to the square of its size. The
     * archives read last are kept instead, for as long as they do not change.
     */
    private val openedArchives = ConcurrentHashMap<String, OpenedArchive>()

    /**
     * One lock for each entry that is extracted into the cache, so that a second caller of the
     * same entry, for example a download started while the preview extracts it, waits for the
     * running extraction and then gets the cached file instead of extracting the entry again.
     */
    private val entryLocks = ConcurrentHashMap<String, Mutex>()

    override suspend fun getArchiveIndex(archivePath: String): ZipArchiveIndex =
        withContext(ioDispatcher) {
            val (length, lastModified) = identityOf(archivePath)
            indexes[archivePath]
                ?.takeIf { it.lastModified == lastModified && it.length == length }
                ?.index
                ?: readIndex(archivePath).also { index ->
                    indexes[archivePath] = CachedIndex(lastModified, length, index)
                }
        }

    override fun extractEntry(
        archivePath: String,
        entryPath: String,
        password: CharArray?,
    ): Flow<ZipExtractionState> = flow {
        val isProtected = isEntryEncrypted(archivePath, entryPath)
        val lockKey = "$archivePath\u0000$entryPath\u0000$isProtected"
        entryLocks.getOrPut(lockKey) { Mutex() }.withLock {
            extractEntryToCache(archivePath, entryPath, password, isProtected)
        }
    }.endingInFailed(entryPath).flowOn(ioDispatcher)

    private suspend fun FlowCollector<ZipExtractionState>.extractEntryToCache(
        archivePath: String,
        entryPath: String,
        password: CharArray?,
        isProtected: Boolean,
    ) {
        zipExtractionCache.existing(archivePath, entryPath, isProtected)?.let { cached ->
            // A decrypted copy on disk must not stand in for the password: the caller has to
            // hold the right one before it is handed out again.
            val refusal = if (isProtected) checkPassword(archivePath, password) else null
            if (refusal != null) {
                emit(ZipExtractionState.Failed(refusal))
            } else {
                zipExtractionCache.touch(cached)
                emit(ZipExtractionState.Completed(cached.absolutePath))
            }
            return
        }

        var completed: ZipExtractionState.Completed? = null
        extract(
            archivePath = archivePath,
            entryPath = entryPath,
            destinationRoot = zipExtractionCache.archiveFolderFor(archivePath, isProtected),
            password = password,
        ).collect { state ->
            if (state is ZipExtractionState.Completed) completed = state
            emit(state)
        }

        completed?.let { state ->
            if (isProtected && password != null) {
                unlockedWith[unlockKey(archivePath)] = password.digest()
            }
            val file = File(state.absolutePath)
            zipExtractionCache.touch(file)
            // The entry just extracted is what the user is waiting for, so it survives this pass
            // even if it alone puts the cache over its cap. An archive that was listed in this
            // process also survives, because a nested archive is a file in the cache, and the
            // screens that browse it must still be able to read it.
            zipExtractionCache.prune(exclude = setOf(file.absolutePath) + indexes.keys)
        }
    }

    override fun extractEntryToFolder(
        archivePath: String,
        entryPath: String,
        destinationFolderPath: String,
        password: CharArray?,
    ): Flow<ZipExtractionState> = extract(
        archivePath = archivePath,
        entryPath = entryPath,
        destinationRoot = File(destinationFolderPath),
        password = password,
    ).endingInFailed(entryPath).flowOn(ioDispatcher)

    /**
     * Turns a failure that escapes the extraction, for example a cache folder that was removed
     * while the entry was read, into a Failed state, because callers expect the flow to end in
     * one rather than throw.
     */
    private fun Flow<ZipExtractionState>.endingInFailed(entryPath: String) = catch { cause ->
        if (cause is CancellationException) throw cause
        emit(
            ZipExtractionState.Failed(
                cause as? ZipArchiveException
                    ?: ZipArchiveException.EntryExtractionFailed(entryPath, cause)
            )
        )
    }

    override suspend fun newStagingFolderPath(): String =
        zipExtractionCache.newStagingFolder().absolutePath

    override suspend fun clearUnusedStagingFolders(pathsInUse: Set<String>?, minAge: Duration) =
        zipExtractionCache.clearUnusedStaging(pathsInUse, minAge)

    override suspend fun copyExtractedFile(
        sourcePath: String,
        destination: UriPath,
        relativePath: String,
    ): String = zipDestinationWriter.copyFile(File(sourcePath), destination.value, relativePath)

    override suspend fun getUniqueChildName(destination: UriPath, name: String): String =
        zipDestinationWriter.freeChildName(destination.value, name)

    override suspend fun getCachedEntryPath(archivePath: String, entryPath: String): String? =
        zipExtractionCache.existing(archivePath, entryPath)?.absolutePath

    override suspend fun isPasswordValid(archivePath: String, password: CharArray): Boolean =
        withContext(ioDispatcher) {
            val remote = remoteZipArchiveStore.isRemote(archivePath)
            if (remote) remoteZipArchiveStore.ensureDirectory(archivePath)
            val archive = runCatching { openedArchive(archivePath) }
                .getOrElse { throw it.toHeaderReadFailure(archivePath) }
            val headers = archive.headers
            // The ZipCrypto header check compares one byte, which a wrong password passes about
            // once in 128 tries. Only the CRC or the AES MAC at the end of an entry is a reliable
            // check, so the smallest encrypted entry is read to its end.
            val probe = headers.filter { it.isEncrypted && !it.isDirectory }
                .minByOrNull { it.compressedSize }
                ?: return@withContext true
            if (remote) {
                val (start, end) = entryRange(archivePath, headers, probe)
                remoteZipArchiveStore.ensure(archivePath, start, end)
            }

            runCatching {
                archive.reader.getInputStream(probe, password).use { input ->
                    val buffer = ByteArray(BUFFER_BYTES)
                    while (input.read(buffer) != -1) currentCoroutineContext().ensureActive()
                }
                true
            }.getOrElse {
                if (it is CancellationException) throw it
                false
            }
        }

    override suspend fun clearExtractionCache() = zipExtractionCache.clear()

    override suspend fun clearProtectedExtractions() = zipExtractionCache.clearProtected()

    override suspend fun getExtractionFreeBytes(): Long = zipExtractionCache.freeBytes()

    override suspend fun getDestinationFreeBytes(destination: UriPath): Long? =
        withContext(ioDispatcher) {
            val path = fileGateway.getExternalPathByUri(destination.value) ?: return@withContext null
            var directory = File(path)
            while (!directory.exists()) {
                directory = directory.parentFile ?: return@withContext null
            }
            fileGateway.allocatableBytes(directory)
        }

    /**
     * A failure to read the index ends the extraction rather than counting the entry as not
     * encrypted, which would put decrypted bytes where [clearProtectedExtractions] does not reach.
     */
    private suspend fun isEntryEncrypted(archivePath: String, entryPath: String): Boolean =
        getArchiveIndex(archivePath).entries[entryPath]?.isEncrypted == true

    override suspend fun prepareRemoteArchive(source: RemoteZipArchiveSource): String =
        withContext(ioDispatcher) { remoteZipArchiveStore.prepare(source) }

    override suspend fun clearRemoteArchives() =
        withContext(ioDispatcher) { remoteZipArchiveStore.clear() }

    private suspend fun checkPassword(archivePath: String, password: CharArray?) = when {
        password == null -> ZipArchiveException.PasswordRequired
        unlockedWith[unlockKey(archivePath)] == password.digest() -> null
        isPasswordValid(archivePath, password) -> {
            unlockedWith[unlockKey(archivePath)] = password.digest()
            null
        }

        else -> ZipArchiveException.WrongPassword
    }

    private fun unlockKey(archivePath: String): String {
        val (length, lastModified) = identityOf(archivePath)
        return "$archivePath\u0000$length\u0000$lastModified"
    }

    /**
     * A cloud archive's stand-in changes its modification time while it fills, so its identity
     * comes from the cloud version; any other archive is told apart by the file itself.
     */
    private fun identityOf(archivePath: String): Pair<Long, Long> =
        remoteZipArchiveStore.identityOf(archivePath)
            ?: File(archivePath).let { it.length() to it.lastModified() }

    private fun CharArray.digest(): String {
        val bytes = Charsets.UTF_8.encode(CharBuffer.wrap(this))
        return MessageDigest.getInstance("SHA-256")
            .apply { update(bytes) }
            .digest()
            .joinToString("") { "%02x".format(it) }
    }

    private suspend fun readIndex(archivePath: String): ZipArchiveIndex {
        if (isOrphanedStandIn(archivePath)) throw ZipArchiveException.RemoteReadFailed()
        if (remoteZipArchiveStore.isRemote(archivePath)) {
            remoteZipArchiveStore.ensureDirectory(archivePath)
        }
        // zip4j reads an empty file as an archive without entries, but even an archive without
        // entries has an end of central directory record, so an empty file is not an archive.
        if (identityOf(archivePath).first == 0L) throw ZipArchiveException.Corrupted()
        val archive = runCatching { openedArchive(archivePath, redetect = true) }
            .getOrElse { throw it.toHeaderReadFailure(archivePath) }
        return zipArchiveIndexMapper(archivePath, archive.headers)
    }

    private fun extract(
        archivePath: String,
        entryPath: String,
        destinationRoot: File,
        password: CharArray?,
    ): Flow<ZipExtractionState> = flow {
        if (isOrphanedStandIn(archivePath)) {
            emit(ZipExtractionState.Failed(ZipArchiveException.RemoteReadFailed()))
            return@flow
        }
        if (remoteZipArchiveStore.isRemote(archivePath)) {
            try {
                remoteZipArchiveStore.ensureDirectory(archivePath)
            } catch (cause: ZipArchiveException) {
                emit(ZipExtractionState.Failed(cause))
                return@flow
            }
        }
        val archive = runCatching { openedArchive(archivePath) }
            .getOrElse {
                emit(ZipExtractionState.Failed(it.toHeaderReadFailure(archivePath)))
                return@flow
            }
        val headers = archive.headers
        val header = archive.headerFor(entryPath)
        if (header == null || header.isDirectory) {
            emit(ZipExtractionState.Failed(ZipArchiveException.EntryExtractionFailed(entryPath)))
            return@flow
        }
        if (header.isEncrypted && password == null) {
            emit(ZipExtractionState.Failed(ZipArchiveException.PasswordRequired))
            return@flow
        }

        val target = resolveWithinDestination(destinationRoot, entryPath)
        if (target == null) {
            Timber.w("Refused an entry escaping the extraction destination")
            emit(ZipExtractionState.Failed(ZipArchiveException.UnsafeEntryPath(entryPath)))
            return@flow
        }

        val available = allocateBytesFor(destinationRoot, header.uncompressedSize)
        if (available in 0 until header.uncompressedSize) {
            emit(
                ZipExtractionState.Failed(
                    ZipArchiveException.InsufficientStorage(header.uncompressedSize, available)
                )
            )
            return@flow
        }

        val remote = remoteZipArchiveStore.isRemote(archivePath)
        if (remote) {
            val (start, end) = entryRange(archivePath, headers, header)
            try {
                remoteZipArchiveStore.ensureWithProgress(archivePath, start, end)
                    .collect { fraction ->
                        emit(
                            ZipExtractionState.InProgress(
                                (fraction * REMOTE_READ_SHARE * header.uncompressedSize).toLong(),
                                header.uncompressedSize,
                            )
                        )
                    }
            } catch (cause: ZipArchiveException) {
                emit(ZipExtractionState.Failed(cause))
                return@flow
            }
        }

        target.parentFile?.mkdirs()
        var isOpened = false
        // The entry is written to a temporary file and renamed only when it is complete, so that
        // a file at the target path is always a finished extraction, also when the copy is still
        // running or the process died during the copy.
        var partial: File? = null
        val failure = try {
            val input = readingEntry { archive.reader.getInputStream(header, password) }
            isOpened = true
            try {
                val temporary = readingEntry {
                    File.createTempFile(PARTIAL_PREFIX, PARTIAL_SUFFIX, target.absoluteFile.parentFile)
                }
                partial = temporary
                copyWithProgress(
                    input = input,
                    target = temporary,
                    header = header,
                    progressFrom = if (remote) REMOTE_READ_SHARE else 0f,
                )
                readingEntry {
                    if (!temporary.renameTo(target)) {
                        throw IOException("Could not move the extracted entry to its target path")
                    }
                }
            } finally {
                runCatching { input.close() }
            }
            null
        } catch (failure: EntryIoFailure) {
            partial?.delete()
            if (failure.cause is DiskFullException) {
                ZipArchiveException.InsufficientStorage(
                    requiredBytes = header.uncompressedSize,
                    availableBytes = allocateBytesFor(destinationRoot, header.uncompressedSize),
                )
            } else {
                failure.cause.toArchiveFailure(archivePath, entryPath, header, password, isOpened)
            }
        } catch (throwable: Throwable) {
            // Cancellation, or a failure thrown by the collector of a progress state. The file is
            // incomplete either way, and the failure is not this flow's to report.
            partial?.delete()
            throw throwable
        }
        // Emitted after the copy so that a collector that stops at Completed keeps the file.
        emit(
            failure?.let { ZipExtractionState.Failed(it) }
                ?: ZipExtractionState.Completed(target.absolutePath)
        )
    }

    /**
     * Marks a failure of reading the archive or writing the extracted file, so it can be told apart
     * from a failure that the collector throws back into the flow from an emit.
     */
    private class EntryIoFailure(override val cause: Throwable) : Exception(cause)

    private inline fun <T> readingEntry(block: () -> T): T = try {
        block()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (throwable: Throwable) {
        throw EntryIoFailure(throwable)
    }

    /**
     * @param redetect reads the archive again and picks the charset of its names again, see
     * [ZipEntryNameDecoder.decode]
     */
    private fun openedArchive(archivePath: String, redetect: Boolean = false): OpenedArchive {
        val (length, lastModified) = identityOf(archivePath)
        if (!redetect) {
            openedArchives[archivePath]
                ?.takeIf { it.length == length && it.lastModified == lastModified }
                ?.let { return it }
        }
        val reader = zipArchiveGateway.openArchive(archivePath)
        zipEntryNameDecoder.decode(archivePath, reader.fileHeaders, redetect)
        // The first header wins for a duplicated name, as in the lookup zip4j makes.
        val headersByName = HashMap<String, FileHeader>(reader.fileHeaders.size * 2)
        reader.fileHeaders.forEach { headersByName.putIfAbsent(it.fileName, it) }
        val archive = OpenedArchive(length, lastModified, reader, headersByName)
        if (openedArchives.size >= MAX_OPENED_ARCHIVES) {
            openedArchives.keys.retainAll(setOf(archivePath))
        }
        openedArchives[archivePath] = archive
        return archive
    }

    /**
     * Matches the lookup zip4j makes, which also accepts the other path separator.
     */
    private fun OpenedArchive.headerFor(entryPath: String): FileHeader? =
        headersByName[entryPath]
            ?: headersByName[entryPath.replace('\\', '/')]
            ?: headersByName[entryPath.replace('/', '\\')]

    /**
     * A stand-in outlives the store's registry when the process dies with the browser on screen:
     * the path comes back with the restored screen, but nothing is left to fill the file, so zip4j
     * would read zeros and call the archive corrupt. Reporting a failed read instead keeps the
     * message about loading, which opening the archive again from the cloud fixes.
     */
    private suspend fun isOrphanedStandIn(archivePath: String): Boolean =
        !remoteZipArchiveStore.isRemote(archivePath) &&
            remoteZipArchiveStore.isUnderRemoteRoot(archivePath)

    private suspend fun FlowCollector<ZipExtractionState>.copyWithProgress(
        input: InputStream,
        target: File,
        header: FileHeader,
        progressFrom: Float = 0f,
    ) {
        val buffer = ByteArray(BUFFER_BYTES)
        var written = 0L
        val output = readingEntry { FileOutputStream(target) }
        try {
            while (true) {
                currentCoroutineContext().ensureActive()
                val read = readingEntry { input.read(buffer) }
                if (read == -1) break
                readingEntry { reportingDiskFull { output.write(buffer, 0, read) } }
                written += read
                val reported = if (progressFrom == 0f) {
                    written
                } else {
                    val fraction = written.toFloat() / header.uncompressedSize
                    ((progressFrom + (1 - progressFrom) * fraction) * header.uncompressedSize)
                        .toLong()
                }
                emit(ZipExtractionState.InProgress(reported, header.uncompressedSize))
            }
        } finally {
            runCatching { output.close() }
        }
    }

    /**
     * Where an entry's bytes sit: from its local header to the next entry's, or to the central
     * directory for the last one, which also covers a data descriptor after the data.
     */
    private fun entryRange(
        archivePath: String,
        headers: List<FileHeader>,
        header: FileHeader,
    ): Pair<Long, Long> {
        // Kept only for stand-ins still in the store, so the archives it evicts do not pile up
        // here for the life of the process.
        localHeaderOffsets.keys.removeAll { !remoteZipArchiveStore.isRemote(it) }
        val offsets = localHeaderOffsets.getOrPut(archivePath) {
            headers.map { it.offsetLocalHeader }.sorted().toLongArray()
        }
        val start = header.offsetLocalHeader
        val end = offsets.firstAfter(start)
            ?: remoteZipArchiveStore.centralDirectoryOffset(archivePath)
            ?: File(archivePath).length()
        return start to end
    }

    /**
     * The first value greater than [value] in this sorted array, found by binary search because
     * the array has one value for every entry of the archive.
     */
    private fun LongArray.firstAfter(value: Long): Long? {
        var low = 0
        var high = size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (this[middle] <= value) low = middle + 1 else high = middle
        }
        return getOrNull(low)
    }

    /**
     * zip4j checks the password when it opens an entry. The check compares 1 byte for ZipCrypto and
     * 2 bytes for AES, so a wrong password can still open the entry and fail later, as a CRC or MAC
     * mismatch or as data that does not inflate. A failure after the entry opened is therefore
     * blamed on the password only when [isPasswordValid] also rejects it; otherwise the entry
     * itself cannot be read, for example because its data is damaged.
     *
     * @param isOpened whether zip4j opened the entry before the failure
     */
    private suspend fun Throwable.toArchiveFailure(
        archivePath: String,
        entryPath: String,
        header: FileHeader,
        password: CharArray?,
        isOpened: Boolean,
    ): ZipArchiveException = when {
        this is ZipException && type in UNSUPPORTED_ENTRY_TYPES ->
            ZipArchiveException.EntryExtractionFailed(entryPath, this)

        !header.isEncrypted -> ZipArchiveException.EntryExtractionFailed(entryPath, this)

        !isOpened || password == null -> ZipArchiveException.WrongPassword

        isPasswordValid(archivePath, password) ->
            ZipArchiveException.EntryExtractionFailed(entryPath, this)

        else -> ZipArchiveException.WrongPassword
    }

    /**
     * zip4j reads the compression method of every entry when it reads the central directory, so
     * one entry compressed with a method it does not know, such as Deflate64 or BZip2, makes the
     * whole archive unreadable.
     */
    private fun Throwable.toHeaderReadFailure(archivePath: String): ZipArchiveException =
        if (this is ZipException && type == ZipException.Type.UNKNOWN_COMPRESSION_METHOD) {
            ZipArchiveException.UnsupportedFormat(File(archivePath).extension)
        } else {
            ZipArchiveException.Corrupted(this)
        }

    /**
     * Guards against an entry path that climbs out of the destination, which would otherwise let an
     * archive write anywhere the app can write.
     *
     * The target is returned below [destinationRoot] as the caller gave it, not in canonical form,
     * because callers match the extracted path against the destination path. On Android the cache
     * folder is `/data/user/0/<package>` and its canonical form is `/data/data/<package>`.
     */
    private fun resolveWithinDestination(destinationRoot: File, entryPath: String): File? {
        val root = destinationRoot.canonicalFile
        val target = File(root, entryPath).canonicalFile
        if (!target.path.startsWith(root.path + File.separator)) return null
        return File(destinationRoot.absoluteFile, target.relativeTo(root).path)
    }

    private fun allocateBytesFor(destinationRoot: File, bytes: Long): Long {
        var directory = destinationRoot
        while (!directory.exists()) {
            directory = directory.parentFile ?: return -1L
        }
        return fileGateway.allocateBytes(directory, bytes)
    }

    private inline fun reportingDiskFull(write: () -> Unit) = try {
        write()
    } catch (e: IOException) {
        if ((e.cause as? ErrnoException)?.errno == OsConstants.ENOSPC) throw DiskFullException(e)
        throw e
    }

    private companion object {
        const val BUFFER_BYTES = 64 * 1024
        const val REMOTE_READ_SHARE = 0.9f
        const val MAX_OPENED_ARCHIVES = 2
        const val PARTIAL_PREFIX = ".extracting"
        const val PARTIAL_SUFFIX = ".part"

        /**
         * Failures that come from how the entry is stored, which no password changes.
         */
        val UNSUPPORTED_ENTRY_TYPES = setOf(
            ZipException.Type.UNKNOWN_COMPRESSION_METHOD,
            ZipException.Type.UNSUPPORTED_ENCRYPTION,
        )
    }
}
