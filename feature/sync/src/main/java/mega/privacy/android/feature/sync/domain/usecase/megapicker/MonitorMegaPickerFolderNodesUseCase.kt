package mega.privacy.android.feature.sync.domain.usecase.megapicker

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.GetTypedNodesFromFolderUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetPrimarySyncHandleUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetSecondaryFolderNodeUseCase
import mega.privacy.android.domain.usecase.camerauploads.IsCameraUploadsEnabledUseCase
import mega.privacy.android.domain.usecase.camerauploads.IsMediaUploadsEnabledUseCase
import mega.privacy.android.domain.usecase.chat.GetMyChatsFilesFolderIdUseCase
import mega.privacy.android.domain.usecase.node.GetFullNodePathByIdUseCase
import mega.privacy.android.domain.usecase.node.NodeExistsInCurrentLocationUseCase
import mega.privacy.android.feature.sync.domain.entity.megapicker.MegaPickerFolderResult
import mega.privacy.android.feature.sync.domain.entity.megapicker.MegaPickerNodeInfo
import mega.privacy.android.feature.sync.domain.usecase.sync.GetSyncedNodeIdsUseCase
import timber.log.Timber
import javax.inject.Inject

/**
 * Use case that loads folder nodes for the Mega Picker with exclude/disabled info.
 */
internal class MonitorMegaPickerFolderNodesUseCase @Inject constructor(
    private val getTypedNodesFromFolder: GetTypedNodesFromFolderUseCase,
    private val getCameraUploadsFolderHandleUseCase: GetPrimarySyncHandleUseCase,
    private val getMediaUploadsFolderHandleUseCase: GetSecondaryFolderNodeUseCase,
    private val getMyChatsFilesFolderIdUseCase: GetMyChatsFilesFolderIdUseCase,
    private val getSyncedNodeIdsUseCase: GetSyncedNodeIdsUseCase,
    private val getFullNodePathByIdUseCase: GetFullNodePathByIdUseCase,
    private val nodeExistsInCurrentLocationUseCase: NodeExistsInCurrentLocationUseCase,
    private val isCameraUploadsEnabledUseCase: IsCameraUploadsEnabledUseCase,
    private val isMediaUploadsEnabledUseCase: IsMediaUploadsEnabledUseCase,
) {

    /**
     * Returns a Flow of [MegaPickerFolderResult] for the given folder and options.
     * Emits whenever the list of child nodes changes.
     *
     * @param currentFolder The folder to load children for
     * @param rootFolderId The root folder id (null if not at root), used for exclude list and isSelectEnabled
     * @param isStopBackup True when picker is used for stop-backup flow
     * @param folderName Optional folder name for isFolderExists check when isStopBackup
     */
    operator fun invoke(
        currentFolder: Node,
        rootFolderId: NodeId?,
        isStopBackup: Boolean,
        folderName: String?,
    ): Flow<MegaPickerFolderResult> = flow {
        // Fast path for stop backup flow - no need to check sync/backup usage
        // User is just picking a destination to move the backup folder to
        if (isStopBackup) {
            val isSelectEnabled = runCatching {
                folderName?.let {
                    !nodeExistsInCurrentLocationUseCase(currentFolder.id, it)
                } ?: true
            }.getOrElse { true }

            getTypedNodesFromFolder(currentFolder.id)
                .catch { Timber.d(it, "Error getting child folders") }
                .collect { childFolders ->
                    emit(
                        MegaPickerFolderResult(
                            currentFolder = currentFolder,
                            nodes = childFolders.map { node ->
                                MegaPickerNodeInfo(
                                    node = node,
                                    isDisabled = false,
                                    isUsedBySyncOrBackup = false,
                                )
                            },
                            isSelectEnabled = isSelectEnabled,
                        )
                    )
                }
            return@flow
        }

        val syncedNodeIds = runCatching {
            getSyncedNodeIdsUseCase()
        }.getOrElse {
            Timber.e(it, "Error getting synced node ids")
            emptyList()
        }
        val reservedFolderIds = runCatching {
            getReservedFolderIds()
        }.onFailure {
            Timber.e(it, "Error getting handles of CU and MyChat files")
        }.getOrDefault(emptyList())
        val excludeFolders = (reservedFolderIds + syncedNodeIds).ifEmpty { null }

        // Used to detect if the current folder is an ancestor of an existing sync/backup below
        val (currentFolderPath, usedNodePaths) = getCurrentFolderAndUsedNodePaths(
            currentFolder = currentFolder,
            syncedNodeIds = syncedNodeIds,
            reservedFolderIds = reservedFolderIds,
        )
        getTypedNodesFromFolder(currentFolder.id)
            .catch {
                Timber.d(it, "Error getting child folders of current folder ${currentFolder.name}")
            }
            .collect { childFolders ->
                val nodes = childFolders.map { node ->
                    MegaPickerNodeInfo(
                        node = node,
                        isDisabled = excludeFolders?.contains(node.id) == true,
                        isUsedBySyncOrBackup = node.id in syncedNodeIds,
                    )
                }

                val notAtRoot = currentFolder.id != rootFolderId
                val noChildUsedBySyncOrBackup = !nodes.any { it.isUsedBySyncOrBackup }
                // The current folder is an ancestor of an existing sync/backup when one of the used
                // node paths is the current folder itself or sits below it.
                val noSyncOrBackupAtOrBelow =
                    currentFolderPath == null || usedNodePaths.none { used ->
                        used == currentFolderPath ||
                                UriPath(used).isSubPathOf(UriPath(currentFolderPath))
                    }
                val isSelectEnabled =
                    notAtRoot && noChildUsedBySyncOrBackup && noSyncOrBackupAtOrBelow

                emit(
                    MegaPickerFolderResult(
                        currentFolder = currentFolder,
                        nodes = nodes,
                        isSelectEnabled = isSelectEnabled,
                    )
                )
            }
    }

    /**
     * Resolves the reserved folders that cannot be synced: Camera Uploads and Media Uploads
     * (when enabled) and My Chat files.
     */
    private suspend fun getReservedFolderIds(): List<NodeId> = coroutineScope {
        val cameraUploadsId = async {
            if (isCameraUploadsEnabledUseCase()) {
                getCameraUploadsFolderHandleUseCase().let(::NodeId)
            } else null
        }
        val mediaUploadsId = async {
            if (isMediaUploadsEnabledUseCase()) {
                getMediaUploadsFolderHandleUseCase()?.id
            } else null
        }
        val myChatsFolderId = async { getMyChatsFilesFolderIdUseCase() }

        listOfNotNull(
            cameraUploadsId.await(),
            mediaUploadsId.await(),
            myChatsFolderId.await(),
        ).filterNot { it == NodeId(-1L) }
    }

    /**
     * Resolves the current folder's path and the paths of every node already used by a
     * sync/backup or reserved folder, so an ancestor-of-existing-usage check can be done by
     * comparing paths instead of node ids.
     */
    private suspend fun getCurrentFolderAndUsedNodePaths(
        currentFolder: Node,
        syncedNodeIds: List<NodeId>,
        reservedFolderIds: List<NodeId>,
    ): Pair<String?, List<String>> {
        val currentFolderPath = runCatching { getFullNodePathByIdUseCase(currentFolder.id) }
            .onFailure { Timber.d(it, "Error getting current folder path") }
            .getOrNull()
            ?.trimEnd('/')
        val usedNodePaths = (syncedNodeIds + reservedFolderIds).mapNotNull { usedNodeId ->
            runCatching { getFullNodePathByIdUseCase(usedNodeId) }.getOrNull()?.trimEnd('/')
        }
        return currentFolderPath to usedNodePaths
    }
}
