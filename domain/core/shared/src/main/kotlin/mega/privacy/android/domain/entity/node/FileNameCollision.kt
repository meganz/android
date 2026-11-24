package mega.privacy.android.domain.entity.node

import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.uri.UriPath

/**
 * File name collision
 *
 * @property lastModified Last modified time of the local file, in milliseconds since the epoch.
 * @property path
 */
data class FileNameCollision(
    override val collisionHandle: Long,
    override val name: String,
    override val size: Long,
    override val childFolderCount: Int = 0,
    override val childFileCount: Int = 0,
    override val lastModified: Long,
    override val parentHandle: Long,
    override val isFile: Boolean = true,
    override val renameName: String? = null,
    override val pitagTrigger: PitagTrigger,
    val path: UriPath,
) : NameCollision