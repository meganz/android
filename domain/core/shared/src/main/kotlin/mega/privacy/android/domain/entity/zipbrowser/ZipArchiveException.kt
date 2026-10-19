package mega.privacy.android.domain.entity.zipbrowser

/**
 * Every failure the zip browser can report, so a message can name what actually went wrong instead
 * of blaming the file format for an encryption or storage problem.
 *
 * A message must not contain an entry path, because a logged exception goes into the log file
 * that users send to support, and entry names can be private. Keep the path in a property.
 */
sealed class ZipArchiveException(message: String? = null, cause: Throwable? = null) :
    Exception(message, cause) {

    /**
     * The archive cannot be read: truncated, not an archive, or gone from disk.
     */
    class Corrupted(cause: Throwable? = null) : ZipArchiveException(cause = cause)

    class UnsupportedFormat(val extension: String) :
        ZipArchiveException(message = "Unsupported archive format: $extension")

    /**
     * The entry is encrypted and no password has been supplied yet.
     */
    data object PasswordRequired : ZipArchiveException()

    data object WrongPassword : ZipArchiveException()

    class InsufficientStorage(val requiredBytes: Long, val availableBytes: Long) :
        ZipArchiveException(
            message = "Needs $requiredBytes bytes, $availableBytes available"
        )

    class EntryNameUndecodable(val rawName: String) : ZipArchiveException()

    /**
     * One entry failed while the rest of the archive is fine, so the failure can be reported
     * against that entry rather than against the archive.
     */
    class EntryExtractionFailed(val entryPath: String, cause: Throwable? = null) :
        ZipArchiveException(cause = cause)

    /**
     * The entry's path climbs out of the folder it is extracted into, so it was skipped rather than
     * allowed to write somewhere else on the device.
     */
    class UnsafeEntryPath(val entryPath: String) :
        ZipArchiveException()

    /**
     * The entry came out of the archive but could not be written where the user asked for it.
     */
    class EntryCopyFailed(val entryPath: String, cause: Throwable? = null) :
        ZipArchiveException(cause = cause)

    /**
     * Part of a cloud archive could not be read, usually because the connection dropped. Unlike
     * [Corrupted] it is worth retrying.
     */
    class RemoteReadFailed(cause: Throwable? = null) : ZipArchiveException(cause = cause)
}
