package mega.privacy.android.feature.zipbrowser.presentation.extractall.model

import mega.privacy.android.domain.entity.node.NodeId

/**
 * Where a whole archive is extracted to.
 */
sealed interface ZipExtractAllDestination {

    /**
     * @property uri the folder the user picked: a document tree uri or a folder path
     */
    data class Device(val uri: String) : ZipExtractAllDestination

    /**
     * @property folderId the Cloud drive folder the files are uploaded into
     */
    data class CloudDrive(val folderId: NodeId) : ZipExtractAllDestination
}

/**
 * @property archiveName the name the user knows the archive by, which also names the folder the
 * files are put in
 */
data class ZipExtractAllRequest(
    val archivePath: String,
    val archiveName: String,
    val destination: ZipExtractAllDestination,
)

/**
 * Why files were left out of an otherwise finished extraction, worded for the user by kind rather
 * than by the exact error.
 */
enum class ZipExtractAllFailureReason {
    Damaged,
    PasswordProtected,
    Unsafe,
    NotSaved,
    Mixed,
}

/**
 * Why an extraction stopped before it extracted every entry of the archive.
 */
enum class ZipExtractAllStopReason {
    NoConnection,
    NotEnoughSpace,
    UploadNotStarted,
    Unreadable,
}

sealed interface ZipExtractAllOutcome {

    /**
     * @property failedNames the names of the files left out, in archive order
     */
    data class Finished(
        val totalCount: Int,
        val succeededCount: Int,
        val failedNames: List<String>,
        val failureReason: ZipExtractAllFailureReason?,
    ) : ZipExtractAllOutcome {
        val failedCount: Int get() = totalCount - succeededCount
        val hasFailures: Boolean get() = failedCount > 0
    }

    data class Stopped(val reason: ZipExtractAllStopReason) : ZipExtractAllOutcome
}

data class ZipExtractAllResult(
    val request: ZipExtractAllRequest,
    val outcome: ZipExtractAllOutcome,
)
