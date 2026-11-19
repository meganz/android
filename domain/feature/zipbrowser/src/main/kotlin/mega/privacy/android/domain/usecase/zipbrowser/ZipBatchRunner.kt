package mega.privacy.android.domain.usecase.zipbrowser

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveEntry
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveIndex
import mega.privacy.android.domain.entity.zipbrowser.ZipBatchExtractionState
import mega.privacy.android.domain.entity.zipbrowser.ZipBatchPasswordRequest
import mega.privacy.android.domain.entity.zipbrowser.ZipExtractionState
import mega.privacy.android.domain.repository.ZipArchiveRepository

/**
 * What a batch produced when it ran to the end.
 *
 * @property delivered where each file that came out ended up, in batch order
 * @property failures the files that did not, by entry path
 */
internal data class ZipBatchOutcome(
    val delivered: List<String>,
    val failures: Map<String, ZipArchiveException>,
)

/**
 * The index of the archive and the files a selection stands for, or null once a
 * [ZipBatchExtractionState.Failed] has been emitted because the batch cannot start.
 *
 * The free space needed is checked once before anything is written, so a batch that cannot fit
 * fails immediately instead of part way through with files already on disk.
 *
 * @param destination where the files are copied to after they are extracted, null when the batch
 * keeps all the files where they are extracted. A batch with a destination extracts one file at a
 * time and deletes it after the copy, so the extraction space must hold only the largest file,
 * and the destination must hold all of them. The destination can be on another volume, such as
 * an SD card.
 */
internal suspend fun FlowCollector<ZipBatchExtractionState>.prepareZipBatch(
    zipArchiveRepository: ZipArchiveRepository,
    archivePath: String,
    entryPaths: List<String>,
    destination: UriPath? = null,
): Pair<ZipArchiveIndex, List<ZipArchiveEntry>>? {
    val index = runCatching { zipArchiveRepository.getArchiveIndex(archivePath) }
        .getOrElse { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(ZipBatchExtractionState.Failed(throwable.asArchiveException()))
            return null
        }

    val files = index.filesUnder(entryPaths)
    if (files.isEmpty()) return index to files

    val totalBytes = files.sumOf { it.size }
    val extractionBytes = if (destination == null) totalBytes else files.maxOf { it.size }
    val extractionFreeBytes = zipArchiveRepository.getExtractionFreeBytes()
    if (extractionFreeBytes in 0 until extractionBytes) {
        emit(
            ZipBatchExtractionState.Failed(
                ZipArchiveException.InsufficientStorage(extractionBytes, extractionFreeBytes)
            )
        )
        return null
    }
    val destinationFreeBytes = destination?.let {
        runCatching { zipArchiveRepository.getDestinationFreeBytes(it) }
            .onFailure { throwable -> if (throwable is CancellationException) throw throwable }
            .getOrNull()
    }
    if (destinationFreeBytes != null && destinationFreeBytes in 0 until totalBytes) {
        emit(
            ZipBatchExtractionState.Failed(
                ZipArchiveException.InsufficientStorage(totalBytes, destinationFreeBytes)
            )
        )
        return null
    }
    return index to files
}

/**
 * Takes files out one at a time, handing each to [deliver] as soon as it is out, so progress moves
 * file by file and a failure is pinned on the file it happened to.
 *
 * One file failing must not lose the ones that worked, so the batch carries on and reports what did
 * not come out at the end. Losing the connection to a cloud archive is different: every file left
 * would fail the same way, so the batch stops there and reports the connection instead.
 *
 * A file that fails because of the password is extracted again with the password that
 * [passwordRequest] returns, and the files after it use that password too.
 *
 * @param password the password to start with, null when the batch has none
 * @param passwordRequest asks for a password when a file needs one, null to record such a file as
 * failed
 * @param extract the progress of taking one file out with a password, ending in Completed or Failed
 * @param deliver takes an extracted file to where it is going and returns where it ended up;
 * throwing records the file as failed
 * @return null when the batch was stopped, after emitting why
 */
internal suspend fun FlowCollector<ZipBatchExtractionState>.runZipBatch(
    files: List<ZipArchiveEntry>,
    password: CharArray?,
    passwordRequest: ZipBatchPasswordRequest?,
    extract: (entry: ZipArchiveEntry, password: CharArray?) -> Flow<ZipExtractionState>,
    deliver: suspend (entry: ZipArchiveEntry, extractedPath: String) -> String,
): ZipBatchOutcome? {
    val bytesTotal = files.sumOf { it.size }
    val delivered = mutableListOf<String>()
    val failures = linkedMapOf<String, ZipArchiveException>()
    var bytesDone = 0L
    var lastEmittedBytes = 0L
    var currentPassword = password
    var isPasswordDeclined = false

    files.forEachIndexed { position, entry ->
        emit(
            ZipBatchExtractionState.InProgress(position, files.size, entry.path, bytesDone, bytesTotal)
        )
        lastEmittedBytes = bytesDone

        var extractedPath: String? = null
        var failure: ZipArchiveException? = null
        var shouldExtract = true
        while (shouldExtract) {
            extractedPath = null
            failure = null
            try {
                extract(entry, currentPassword).collect { state ->
                    when (state) {
                        is ZipExtractionState.InProgress -> {
                            val current = bytesDone + state.bytesExtracted.coerceIn(0L, entry.size)
                            // Per-file progress can arrive for every buffer written; one step of the
                            // whole batch is all a progress bar can show anyway.
                            if ((current - lastEmittedBytes) * PROGRESS_STEPS >= bytesTotal) {
                                emit(
                                    ZipBatchExtractionState.InProgress(
                                        position, files.size, entry.path, current, bytesTotal,
                                    )
                                )
                                lastEmittedBytes = current
                            }
                        }

                        is ZipExtractionState.Completed -> extractedPath = state.absolutePath
                        is ZipExtractionState.Failed -> failure = state.cause
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                failure = throwable.asArchiveException(entry.path)
            }

            val cause = failure
            shouldExtract = false
            if (cause != null && cause.isAboutThePassword && passwordRequest != null &&
                !isPasswordDeclined
            ) {
                val newPassword = passwordRequest.requestPassword(entry.path, cause)
                if (newPassword == null) {
                    isPasswordDeclined = true
                } else {
                    currentPassword = newPassword
                    shouldExtract = true
                }
            }
        }

        val cause = failure
        if (cause is ZipArchiveException.RemoteReadFailed) {
            emit(ZipBatchExtractionState.Failed(cause))
            return null
        }
        val path = extractedPath
        when {
            cause != null -> failures[entry.path] = cause
            path == null -> failures[entry.path] = ZipArchiveException.EntryExtractionFailed(entry.path)
            else -> try {
                delivered += deliver(entry, path)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                failures[entry.path] = throwable as? ZipArchiveException
                    ?: ZipArchiveException.EntryCopyFailed(entry.path, throwable)
            }
        }

        bytesDone += entry.size
        emit(
            ZipBatchExtractionState.InProgress(
                position + 1, files.size, entry.path, bytesDone, bytesTotal,
            )
        )
    }
    return ZipBatchOutcome(delivered, failures)
}

private val ZipArchiveException.isAboutThePassword: Boolean
    get() = this == ZipArchiveException.PasswordRequired || this == ZipArchiveException.WrongPassword

internal fun Throwable.asArchiveException(entryPath: String? = null): ZipArchiveException =
    this as? ZipArchiveException
        ?: entryPath?.let { ZipArchiveException.EntryExtractionFailed(it, this) }
        ?: ZipArchiveException.Corrupted(this)

/**
 * The files a selection stands for, each once: a selected folder stands for every file below it.
 */
internal fun ZipArchiveIndex.filesUnder(entryPaths: List<String>): List<ZipArchiveEntry> =
    entryPaths.flatMap { filesUnder(it) }.distinctBy { it.path }

private fun ZipArchiveIndex.filesUnder(path: String): List<ZipArchiveEntry> {
    val entry = entries[path] ?: return emptyList()
    if (!entry.isDirectory) return listOf(entry)
    return childrenOf(path).flatMap { filesUnder(it.path) }
}

private const val PROGRESS_STEPS = 100
