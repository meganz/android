package mega.privacy.android.navigation.destination

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable
import mega.privacy.android.navigation.contract.navkey.NoSessionNavKey

/**
 * Browses a folder of an archive.
 *
 * @property zipFilePath absolute path of the archive on disk, or of the local copy of a cloud
 * archive
 * @property entryPath folder inside the archive to open at, null for the archive root
 * @property archiveName name shown as the title at the archive root
 */
@Serializable
@Parcelize
data class ZipBrowserNavKey(
    val zipFilePath: String,
    val entryPath: String? = null,
    val archiveName: String? = null,
) : NoSessionNavKey.Optional, Parcelable {
    override fun toString() = "ZipBrowserNavKey(hasEntryPath=${entryPath != null})"
}

/**
 * Previews one entry of an archive, paging over its siblings.
 *
 * The siblings are not part of the key, because an archive folder can hold thousands of entries
 * and the key crosses a Binder transaction when the back stack is saved. The caller registers them
 * in memory before it navigates.
 *
 * @property entryPath the entry the pager opens on
 */
@Serializable
@Parcelize
data class ZipEntryPreviewNavKey(
    val zipFilePath: String,
    val entryPath: String,
) : NoSessionNavKey.Optional, Parcelable {
    override fun toString() = "ZipEntryPreviewNavKey"
}

/**
 * Searches entry names recursively from a folder of an archive.
 *
 * @property entryPath folder the search is rooted at, null for the whole archive
 * @property archiveName name the search names the archive by, defaults to the file name
 */
@Serializable
@Parcelize
data class ZipSearchNavKey(
    val zipFilePath: String,
    val entryPath: String? = null,
    val archiveName: String? = null,
) : NoSessionNavKey.Optional, Parcelable {
    override fun toString() = "ZipSearchNavKey(hasEntryPath=${entryPath != null})"
}

/**
 * Identifies the content of an archive destination: its view model store and its saved state.
 *
 * Navigation 3 falls back to the key's `toString()` for this, and the archive keys redact their
 * paths from it so they never reach a log. Without an explicit key every folder below the archive
 * root would share one entry, and opening a sub-folder would leave the folder opened first on
 * screen.
 */
fun ZipBrowserNavKey.contentKey(): String =
    "ZipBrowserNavKey|$zipFilePath|${entryPath.orEmpty()}"

/**
 * @see ZipBrowserNavKey.contentKey
 */
fun ZipEntryPreviewNavKey.contentKey(): String =
    "ZipEntryPreviewNavKey|$zipFilePath|$entryPath"

/**
 * @see ZipBrowserNavKey.contentKey
 */
fun ZipSearchNavKey.contentKey(): String =
    "ZipSearchNavKey|$zipFilePath|${entryPath.orEmpty()}"
