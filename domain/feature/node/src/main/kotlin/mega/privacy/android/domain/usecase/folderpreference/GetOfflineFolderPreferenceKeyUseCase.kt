package mega.privacy.android.domain.usecase.folderpreference

import mega.privacy.android.domain.entity.offline.BackupsOfflineNodeInformation
import mega.privacy.android.domain.entity.offline.IncomingShareOfflineNodeInformation
import mega.privacy.android.domain.entity.offline.OfflineFileInformation
import mega.privacy.android.domain.entity.offline.OfflineNodeInformation
import mega.privacy.android.domain.entity.offline.OtherOfflineNodeInformation
import mega.privacy.android.domain.entity.preference.FolderPreferenceKeys
import mega.privacy.android.domain.entity.preference.FolderPreferenceKeys.OfflineArea
import mega.privacy.android.domain.usecase.offline.GetOfflineNodeInformationByIdUseCase
import java.io.File
import javax.inject.Inject

/**
 * Get the folder preference key of an Offline folder, built from the folder's area and path so
 * that [MonitorFolderSortOrderUseCase] and [SetFolderSortOrderUseCase] can store its sort order.
 */
class GetOfflineFolderPreferenceKeyUseCase @Inject constructor(
    private val getOfflineNodeInformationByIdUseCase: GetOfflineNodeInformationByIdUseCase,
) {
    /**
     * Invoke
     *
     * @param nodeId database row id of the Offline folder, or the Offline root id
     * @return [FolderPreferenceKeys.OFFLINE_ROOT] for the Offline root id, the key from
     * [FolderPreferenceKeys.offlineFolder] for a folder, or null when no row exists for [nodeId],
     * so that the caller uses the global sort order and does not change the root's sort order
     */
    suspend operator fun invoke(nodeId: Int): String? {
        if (nodeId == OFFLINE_ROOT_ID) return FolderPreferenceKeys.OFFLINE_ROOT
        val folder = getOfflineNodeInformationByIdUseCase(nodeId) ?: return null
        return FolderPreferenceKeys.offlineFolder(
            area = folder.area(),
            path = "${folder.path.withTrailingSeparator()}${folder.name}$SEPARATOR",
        )
    }

    private fun OfflineNodeInformation.area(): OfflineArea = when (this) {
        is BackupsOfflineNodeInformation -> OfflineArea.Backups
        is IncomingShareOfflineNodeInformation -> OfflineArea.IncomingShare(incomingHandle)
        is OtherOfflineNodeInformation -> OfflineArea.CloudDrive
        is OfflineFileInformation -> nodeInfo.area()
    }

    private fun String.withTrailingSeparator() =
        if (endsWith(SEPARATOR)) this else "$this$SEPARATOR"

    private companion object {
        const val OFFLINE_ROOT_ID = -1
        val SEPARATOR: String = File.separator
    }
}
