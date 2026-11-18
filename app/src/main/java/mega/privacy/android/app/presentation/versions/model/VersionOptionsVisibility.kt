package mega.privacy.android.app.presentation.versions.model

import mega.privacy.android.domain.entity.shares.AccessPermission

/**
 * The options that the version options bottom sheet shows
 *
 * @property showDownload True when the Download option is shown
 * @property showRevert True when the Revert option is shown
 * @property showDelete True when the Delete option is shown
 */
data class VersionOptionsVisibility(
    val showDownload: Boolean,
    val showRevert: Boolean,
    val showDelete: Boolean,
)

/**
 * Gets the options that the version options bottom sheet shows for one version.
 * The rules are the same as in the legacy `VersionsBottomSheetDialogViewModel`.
 *
 * @param isCurrentVersion True when the version is the current version
 * @param versionsCount Number of versions of the file, the current version included
 * @param accessPermission Access permission of the user on the file, or null when it is unknown
 * @param isInBackups True when the file is in Backups
 * @param isInRubbishBin True when the file is in the Rubbish Bin
 */
fun versionOptionsVisibility(
    isCurrentVersion: Boolean,
    versionsCount: Int,
    accessPermission: AccessPermission?,
    isInBackups: Boolean,
    isInRubbishBin: Boolean,
): VersionOptionsVisibility {
    val canDelete = accessPermission in DELETE_PERMISSIONS
    val showDelete = if (isInBackups) {
        !isCurrentVersion && canDelete
    } else {
        versionsCount > 1 && canDelete
    }
    val showRevert = !isInBackups && !isInRubbishBin && !isCurrentVersion &&
            accessPermission in REVERT_PERMISSIONS
    return VersionOptionsVisibility(
        showDownload = true,
        showRevert = showRevert,
        showDelete = showDelete,
    )
}

private val DELETE_PERMISSIONS = setOf(AccessPermission.FULL, AccessPermission.OWNER)

private val REVERT_PERMISSIONS = setOf(
    AccessPermission.READWRITE,
    AccessPermission.FULL,
    AccessPermission.OWNER,
)
