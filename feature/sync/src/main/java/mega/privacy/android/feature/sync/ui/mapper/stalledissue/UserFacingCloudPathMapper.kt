package mega.privacy.android.feature.sync.ui.mapper.stalledissue

import javax.inject.Inject

/**
 * Maps a cloud path from the SDK to the path that is shown to the user.
 *
 * The cloud path of a backup starts with the vault, the My backups folder and a device folder that
 * has the device id as its name, for example "//in/Backups/<device id>/Photos/2024". These parts
 * mean nothing to the user, so the path starts at the backup folder instead: "/Photos/2024".
 * Other paths do not change.
 */
internal class UserFacingCloudPathMapper @Inject constructor() {

    operator fun invoke(cloudPath: String): String {
        if (!cloudPath.startsWith(VAULT_PREFIX)) return cloudPath
        val backupSegments = cloudPath.removePrefix(VAULT_PREFIX).split('/').drop(BACKUP_PARENTS)
        return "/" + backupSegments.joinToString("/")
    }

    private companion object {
        const val VAULT_PREFIX = "//in/"

        // The My backups folder and the device folder.
        const val BACKUP_PARENTS = 2
    }
}
