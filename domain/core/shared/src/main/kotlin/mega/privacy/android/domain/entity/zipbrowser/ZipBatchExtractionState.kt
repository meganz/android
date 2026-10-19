package mega.privacy.android.domain.entity.zipbrowser

/**
 * Progress of extracting several entries at once.
 */
sealed interface ZipBatchExtractionState {

    /**
     * @property filesCompleted how many files have been dealt with, whether they succeeded or not
     * @property filesTotal how many files the batch has
     * @property bytesDone uncompressed bytes dealt with so far, including the part of the current
     * file already written, so a progress bar keeps moving through a large file
     * @property bytesTotal uncompressed bytes of the whole batch
     */
    data class InProgress(
        val filesCompleted: Int,
        val filesTotal: Int,
        val currentEntryPath: String,
        val bytesDone: Long = 0L,
        val bytesTotal: Long = 0L,
    ) : ZipBatchExtractionState {
        val fraction: Float
            get() = when {
                bytesTotal > 0L -> (bytesDone.toFloat() / bytesTotal).coerceIn(0f, 1f)
                filesTotal > 0 -> filesCompleted.toFloat() / filesTotal
                else -> 0f
            }
    }

    /**
     * The batch ran to the end. A batch is reported as finished even when some entries failed, so
     * the caller can tell the user which ones rather than losing the ones that worked.
     *
     * Every count is in files: a selected folder stands for the files below it.
     *
     * @property extractedPaths where each file that came out ended up, one per file
     * @property failures the files that did not, by entry path
     * @property filesTotal how many files the batch had
     * @property rootPaths the top-level items written, each standing for everything below it, which
     * is what an upload hands over so the folder structure survives
     */
    data class Finished(
        val extractedPaths: List<String>,
        val failures: Map<String, ZipArchiveException>,
        val filesTotal: Int = extractedPaths.size + failures.size,
        val rootPaths: List<String> = emptyList(),
    ) : ZipBatchExtractionState {
        val hasFailures: Boolean get() = failures.isNotEmpty()
        val succeededCount: Int get() = extractedPaths.size
    }

    /**
     * The batch could not start at all, for instance because the device has no room for it.
     */
    data class Failed(val cause: ZipArchiveException) : ZipBatchExtractionState
}
