package mega.privacy.android.core.nodecomponents.action

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.android.core.ui.model.LocalizedText
import mega.android.core.ui.model.menu.MenuAction
import mega.privacy.android.core.nodecomponents.action.clickhandler.MultiNodeAction
import mega.privacy.android.core.nodecomponents.action.clickhandler.SingleNodeAction
import mega.privacy.android.core.nodecomponents.action.eventhandler.NodeMenuActionSource
import mega.privacy.android.core.nodecomponents.action.eventhandler.NodeOptionsActionEventSender
import mega.privacy.android.core.nodecomponents.mapper.NodeContentUriIntentMapper
import mega.privacy.android.core.nodecomponents.mapper.NodeDestinationMapper
import mega.privacy.android.core.nodecomponents.mapper.NodeHandlesToJsonMapper
import mega.privacy.android.core.nodecomponents.mapper.NodeSelectionModeActionMapper
import mega.privacy.android.core.nodecomponents.mapper.RestoreNodeResultMapper
import mega.privacy.android.shared.nodes.mapper.message.NodeMoveRequestMessageMapper
import mega.privacy.android.core.nodecomponents.mapper.message.NodeSendToChatMessageMapper
import mega.privacy.android.core.nodecomponents.mapper.message.NodeVersionHistoryRemoveMessageMapper
import mega.privacy.android.core.nodecomponents.menu.registry.NodeMenuProviderRegistry
import mega.privacy.android.core.nodecomponents.model.NodeActionState
import mega.privacy.android.core.nodecomponents.model.NodeSelectionModeMenuItem
import mega.privacy.android.core.nodecomponents.model.RestoreData
import mega.privacy.android.core.nodecomponents.model.ZipFileTypedNode
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.UnMappedFileTypeInfo
import mega.privacy.android.domain.entity.UrlFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.account.business.BusinessAccountStatus
import mega.privacy.android.domain.entity.node.AddVideoToPlaylistResult
import mega.privacy.android.domain.entity.node.FileNodeContent
import mega.privacy.android.domain.entity.node.MoveRequestResult
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeNameCollisionType
import mega.privacy.android.domain.entity.node.NodeNameCollisionsResult
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.SensitiveNodeShareWarning
import mega.privacy.android.domain.entity.node.SingleNodeRestoreResult
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.node.UnTypedNode
import mega.privacy.android.domain.entity.node.backup.BackupNodeType
import mega.privacy.android.domain.entity.node.chat.ChatFile
import mega.privacy.android.domain.entity.node.publiclink.PublicCopyCollisionResult
import mega.privacy.android.domain.entity.node.publiclink.PublicLinkFile
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.shared.nodes.namecollision.NameCollisionOutcome
import mega.privacy.android.domain.exception.NotEnoughQuotaMegaException
import mega.privacy.android.domain.exception.QuotaExceededMegaException
import mega.privacy.android.domain.exception.node.ForeignNodeException
import mega.privacy.android.domain.node.NodeSourcePolicyRegistry
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.CheckNodeCanBeMovedToTargetNode
import mega.privacy.android.domain.usecase.GetBusinessStatusUseCase
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.domain.usecase.GetPathFromNodeContentUseCase
import mega.privacy.android.domain.usecase.GetRubbishNodeUseCase
import mega.privacy.android.domain.usecase.UpdateNodeSensitiveUseCase
import mega.privacy.android.domain.usecase.account.MonitorAccountDetailUseCase
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import mega.privacy.android.domain.usecase.account.MonitorUserCredentialsUseCase
import mega.privacy.android.domain.usecase.account.SetCopyLatestTargetPathUseCase
import mega.privacy.android.domain.usecase.account.SetMoveLatestTargetPathUseCase
import mega.privacy.android.domain.usecase.chat.AttachMultipleNodesUseCase
import mega.privacy.android.domain.usecase.chat.Get1On1ChatIdUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.filenode.DeleteNodeVersionsUseCase
import mega.privacy.android.domain.usecase.node.CheckChatNodesNameCollisionAndCopyUseCase
import mega.privacy.android.domain.usecase.node.CheckNodesNameCollisionUseCase
import mega.privacy.android.domain.usecase.node.CopyNodesUseCase
import mega.privacy.android.domain.usecase.node.GetFileTypeInfoByContentUseCase
import mega.privacy.android.domain.usecase.node.GetNodeContentUriUseCase
import mega.privacy.android.domain.usecase.node.GetNodeLocationUseCase
import mega.privacy.android.domain.usecase.node.GetNodePreviewFileUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInBackupsUseCase
import mega.privacy.android.domain.usecase.node.MoveNodesUseCase
import mega.privacy.android.domain.usecase.node.RestoreNodesUseCase
import mega.privacy.android.domain.usecase.node.backup.CheckBackupNodeTypeUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.GetShareFolderSensitiveWarningUseCase
import mega.privacy.android.domain.usecase.node.publiclink.CheckPublicNodesNameCollisionUseCase
import mega.privacy.android.domain.usecase.node.publiclink.CopyPublicNodeUseCase
import mega.privacy.android.domain.usecase.node.publiclink.MapTypedNodeToPublicLinkUseCase
import mega.privacy.android.domain.usecase.shares.CreateShareKeyUseCase
import mega.privacy.android.domain.usecase.shares.GetNodeAccessPermission
import mega.privacy.android.domain.usecase.videosection.RemoveRecentlyWatchedItemUseCase
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.feature_flags.AppFeatures
import mega.privacy.android.navigation.contract.menu.CommonMenuAction
import mega.privacy.android.navigation.contract.menu.CommonMenuAction.Companion.DEFAULT_MAX_VISIBLE_ITEMS
import mega.privacy.android.navigation.contract.queue.NavigationEventQueue
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.navigation.destination.OverDiskQuotaPaywallWarningNavKey
import mega.privacy.android.shared.nodes.R as NodesR
import mega.privacy.android.shared.resources.R as sharedResR
import timber.log.Timber
import java.io.File

/**
 * Node actions view model
 *
 * @property checkNodesNameCollisionUseCase
 * @property checkChatNodesNameCollisionAndCopyUseCase
 * @property moveNodesUseCase
 * @property copyNodesUseCase
 * @property setMoveLatestTargetPathUseCase
 * @property setCopyLatestTargetPathUseCase
 * @property deleteNodeVersionsUseCase
 * @property snackbarEventQueue
 * @property moveRequestMessageMapper
 * @property versionHistoryRemoveMessageMapper
 * @property checkBackupNodeTypeUseCase
 * @property attachMultipleNodesUseCase
 * @property nodeSendToChatMessageMapper
 * @property nodeHandlesToJsonMapper
 * @property getNodeContentUriUseCase
 * @property nodeContentUriIntentMapper
 * @property applicationScope
 */
@HiltViewModel(assistedFactory = NodeOptionsActionViewModel.Factory::class)
class NodeOptionsActionViewModel @AssistedInject constructor(
    private val checkNodesNameCollisionUseCase: CheckNodesNameCollisionUseCase,
    private val checkChatNodesNameCollisionAndCopyUseCase: CheckChatNodesNameCollisionAndCopyUseCase,
    private val moveNodesUseCase: MoveNodesUseCase,
    private val copyNodesUseCase: CopyNodesUseCase,
    private val restoreNodesUseCase: RestoreNodesUseCase,
    private val restoreNodeResultMapper: RestoreNodeResultMapper,
    private val setMoveLatestTargetPathUseCase: SetMoveLatestTargetPathUseCase,
    private val setCopyLatestTargetPathUseCase: SetCopyLatestTargetPathUseCase,
    private val deleteNodeVersionsUseCase: DeleteNodeVersionsUseCase,
    private val moveRequestMessageMapper: NodeMoveRequestMessageMapper,
    private val versionHistoryRemoveMessageMapper: NodeVersionHistoryRemoveMessageMapper,
    private val checkBackupNodeTypeUseCase: CheckBackupNodeTypeUseCase,
    private val attachMultipleNodesUseCase: AttachMultipleNodesUseCase,
    private val nodeSendToChatMessageMapper: NodeSendToChatMessageMapper,
    private val nodeHandlesToJsonMapper: NodeHandlesToJsonMapper,
    private val getNodeContentUriUseCase: GetNodeContentUriUseCase,
    private val nodeContentUriIntentMapper: NodeContentUriIntentMapper,
    private val getNodePreviewFileUseCase: GetNodePreviewFileUseCase,
    private val getFileTypeInfoByContentUseCase: GetFileTypeInfoByContentUseCase,
    private val singleNodeActionHandlers: Set<@JvmSuppressWildcards SingleNodeAction>,
    private val multipleNodesActionHandlers: Set<@JvmSuppressWildcards MultiNodeAction>,
    private val getPathFromNodeContentUseCase: GetPathFromNodeContentUseCase,
    private val updateNodeSensitiveUseCase: UpdateNodeSensitiveUseCase,
    private val monitorAccountDetailUseCase: MonitorAccountDetailUseCase,
    private val getBusinessStatusUseCase: GetBusinessStatusUseCase,
    private val get1On1ChatIdUseCase: Get1On1ChatIdUseCase,
    private val getFileTypeInfoByNameUseCase: GetFileTypeInfoByNameUseCase,
    private val createShareKeyUseCase: CreateShareKeyUseCase,
    private val getShareFolderSensitiveWarningUseCase: GetShareFolderSensitiveWarningUseCase,
    private val snackbarEventQueue: SnackbarEventQueue,
    @ApplicationScope private val applicationScope: CoroutineScope,
    private val nodeMenuProviderRegistry: NodeMenuProviderRegistry,
    private val nodeSelectionModeActionMapper: NodeSelectionModeActionMapper,
    private val getRubbishNodeUseCase: GetRubbishNodeUseCase,
    private val isNodeInBackupsUseCase: IsNodeInBackupsUseCase,
    private val getNodeAccessPermission: GetNodeAccessPermission,
    private val checkNodeCanBeMovedToTargetNode: CheckNodeCanBeMovedToTargetNode,
    private val nodeOptionsActionEventSender: NodeOptionsActionEventSender,
    private val getNodeLocationUseCase: GetNodeLocationUseCase,
    private val nodeDestinationMapper: NodeDestinationMapper,
    private val navigationEventQueue: NavigationEventQueue,
    private val removeRecentlyWatchedItemUseCase: RemoveRecentlyWatchedItemUseCase,
    private val mapTypedNodeToPublicLinkUseCase: MapTypedNodeToPublicLinkUseCase,
    private val copyPublicNodeUseCase: CopyPublicNodeUseCase,
    private val checkPublicNodesNameCollisionUseCase: CheckPublicNodesNameCollisionUseCase,
    private val monitorUserCredentialsUseCase: MonitorUserCredentialsUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    @ApplicationContext private val applicationContext: Context,
    private val monitorStorageStateEventUseCase: MonitorStorageStateEventUseCase,
    private val nodeSourcePolicyRegistry: NodeSourcePolicyRegistry,
    @Assisted private val nodeSourceType: NodeSourceType?,
) : ViewModel() {

    /**
     * Get the node source type for this view model
     */
    internal fun getNodeSourceType(): NodeSourceType? = nodeSourceType

    val uiState: StateFlow<NodeActionState>
        field: MutableStateFlow<NodeActionState> = MutableStateFlow(NodeActionState())

    private var rubbishBinNode: UnTypedNode? = null
    private var updateSelectionJob: Job? = null
    private var pendingSensitiveShareFolderNodes: List<TypedFolderNode> = emptyList()

    // Node handles for the share currently awaiting contact selection. The contact
    // picker only returns the selected emails, so the target handles are retained here.
    private var pendingShareFolderHandles: List<Long> = emptyList()

    // Whether the share awaiting contact selection targets backup (read-only) folders,
    // snapshotted when the share is triggered so it survives the contact-picker round-trip.
    private var pendingShareIsFromBackups: Boolean = false

    init {
        getRubbishBinNode()
        monitorIsLoggedIn()
        loadCloudExplorerFeatureFlag()
    }

    private fun loadCloudExplorerFeatureFlag() {
        viewModelScope.launch {
            val enabled = runCatching {
                getFeatureFlagValueUseCase(AppFeatures.CloudExplorer)
            }.onFailure { Timber.e(it) }.getOrDefault(false)
            uiState.update { it.copy(isCloudExplorerAvailable = enabled) }
        }
    }

    private fun monitorIsLoggedIn() {
        viewModelScope.launch {
            monitorUserCredentialsUseCase()
                .catch { Timber.e(it) }
                .collect { credentials ->
                    uiState.update {
                        it.copy(isLoggedIn = credentials != null)
                    }
                }
        }
    }

    private fun getRubbishBinNode() {
        viewModelScope.launch {
            runCatching {
                getRubbishNodeUseCase()
            }.onSuccess { rubbishBin ->
                rubbishBinNode = rubbishBin
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    /**
     * Check move nodes name collision
     *
     * @param nodes
     * @param targetNode
     */
    fun checkNodesNameCollision(
        nodes: List<Long>,
        targetNode: Long,
        type: NodeNameCollisionType,
    ) {
        val chatFile = selectedChatFile()
        if (type == NodeNameCollisionType.COPY && chatFile != null
            && nodes.singleOrNull() == chatFile.id.longValue
        ) {
            copyChatNode(chatFile, targetNode)
            return
        }
        viewModelScope.launch {
            runCatching {
                checkNodesNameCollisionUseCase(
                    nodes.associateWith { targetNode },
                    type
                )
            }.onSuccess {
                triggerCollisionsResult(it)
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    /**
     * Run a COPY collision check for [nodeIds] → [target]. No-op if empty.
     *
     * If the storage state is [StorageState.PayWall], this function emits
     * [OverDiskQuotaPaywallWarningNavKey] and does not run the collision check, because the SDK
     * rejects the copy.
     */
    fun checkCopyNameCollision(nodeIds: List<NodeId>, target: NodeId) {
        if (nodeIds.isEmpty() || showOverDiskQuotaPaywallIfNeeded()) return
        checkNodesNameCollision(
            nodeIds.map { it.longValue },
            target.longValue,
            NodeNameCollisionType.COPY,
        )
    }

    /** Move counterpart of [checkCopyNameCollision]. */
    fun checkMoveNameCollision(nodeIds: List<NodeId>, target: NodeId) {
        if (nodeIds.isEmpty() || showOverDiskQuotaPaywallIfNeeded()) return
        checkNodesNameCollision(
            nodeIds.map { it.longValue },
            target.longValue,
            NodeNameCollisionType.MOVE,
        )
    }

    private fun showOverDiskQuotaPaywallIfNeeded(): Boolean {
        val isPayWall = runCatching { monitorStorageStateEventUseCase().value.storageState }
            .onFailure { Timber.e(it, "Failed to get the storage state") }
            .getOrNull() == StorageState.PayWall
        if (isPayWall) {
            viewModelScope.launch {
                navigationEventQueue.emit(OverDiskQuotaPaywallWarningNavKey)
            }
        }
        return isPayWall
    }

    fun checkPublicCopyCollision(targetHandle: Long) {
        val publicNode = selectedPublicLinkFile() ?: return
        viewModelScope.launch {
            runCatching {
                checkPublicNodesNameCollisionUseCase(
                    listOf(publicNode),
                    targetHandle,
                    NodeNameCollisionType.COPY,
                )
            }.onSuccess { result ->
                uiState.update {
                    it.copy(
                        publicCopyCollisionsResult = triggered(
                            PublicCopyCollisionResult(
                                result = result,
                                targetHandle = targetHandle,
                            )
                        )
                    )
                }
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    /**
     * Copies the single [PublicLinkFile] in `selectedNodes` into the user's account
     * at [targetHandle] via [CopyPublicNodeUseCase]. SDK auto-renames on conflict.
     * No-op for empty, multi-node, or non-public selections.
     */
    fun copyPublicLinkFile(targetHandle: Long) {
        val publicNode = selectedPublicLinkFile() ?: return
        val target = NodeId(targetHandle)
        applicationScope.launch {
            runCatching { copyPublicNodeUseCase(publicNode, target, null) }
                .onSuccess {
                    setCopyTargetPath(targetHandle)
                    val message = moveRequestMessageMapper(
                        MoveRequestResult.Copy(count = 1, errorCount = 0)
                    )
                    uiState.update {
                        it.copy(infoToShowEvent = triggered(LocalizedText.Literal(message)))
                    }
                }
                .onFailure { error ->
                    Timber.e(error)
                    if (!manageCopyMoveError(error)) {
                        val message = moveRequestMessageMapper(
                            MoveRequestResult.Copy(count = 1, errorCount = 1)
                        )
                        uiState.update {
                            it.copy(infoToShowEvent = triggered(LocalizedText.Literal(message)))
                        }
                    }
                }
        }
    }

    fun markHandlePublicCopyCollisionResult() {
        uiState.update { it.copy(publicCopyCollisionsResult = consumed()) }
    }

    /**
     * Import counterpart of [checkCopyNameCollision]. A public link file is not in the
     * account, so it cannot be resolved by handle and is taken from the selection that
     * requested the import instead.
     */
    fun checkImportNameCollision(nodeIds: List<NodeId>, target: NodeId) {
        if (nodeIds.isEmpty()) return
        val publicNode = selectedPublicLinkFile()?.takeIf { it.id == nodeIds.singleOrNull() }
        if (publicNode != null) {
            checkPublicCopyCollision(target.longValue)
        } else {
            checkNodesNameCollision(
                nodeIds.map { it.longValue },
                target.longValue,
                NodeNameCollisionType.COPY,
            )
        }
    }

    private fun selectedPublicLinkFile(): PublicLinkFile? =
        uiState.value.selectedNodes.singleOrNull() as? PublicLinkFile

    private fun selectedChatFile(): ChatFile? =
        uiState.value.selectedNodes.singleOrNull() as? ChatFile

    /**
     * Copy a chat attachment to the account.
     *
     * Attachments received from others are not in the account, so the generic pipeline
     * ([checkNodesNameCollision] + [copyNodes]) cannot resolve them by handle.
     * [CheckChatNodesNameCollisionAndCopyUseCase] resolves the node from the chat message,
     * copies the non-conflicting nodes itself and reports conflicts as
     * [mega.privacy.android.domain.entity.node.NodeNameCollision.Chat], which the collision
     * screen resolves with a chat-aware copy.
     */
    private fun copyChatNode(chatFile: ChatFile, targetHandle: Long) {
        applicationScope.launch {
            runCatching {
                checkChatNodesNameCollisionAndCopyUseCase(
                    chatId = chatFile.chatId,
                    messageIds = listOf(chatFile.messageId),
                    newNodeParent = NodeId(targetHandle),
                )
            }.onSuccess { result ->
                if (result.collisionResult.conflictNodes.isNotEmpty()) {
                    // The use case has already copied the non-conflicting nodes, so only
                    // conflicts are forwarded; otherwise the collision handler would copy
                    // them a second time.
                    triggerCollisionsResult(
                        result.collisionResult.copy(noConflictNodes = emptyMap())
                    )
                }
                result.moveRequestResult?.let { copyResult ->
                    setCopyTargetPath(targetHandle)
                    uiState.update {
                        it.copy(
                            infoToShowEvent = triggered(
                                LocalizedText.Literal(moveRequestMessageMapper(copyResult))
                            )
                        )
                    }
                }
            }.onFailure {
                manageCopyMoveError(it)
                Timber.e(it)
            }
        }
    }

    /**
     * Move nodes
     *
     * @param nodes
     */
    fun moveNodes(nodes: Map<Long, Long>) {
        applicationScope.launch {
            runCatching {
                moveNodesUseCase(nodes)
            }.onSuccess { result ->
                setMoveTargetPath(nodes.values.first())
                uiState.update {
                    it.copy(
                        infoToShowEvent = triggered(
                            LocalizedText.Literal(moveRequestMessageMapper(result))
                        )
                    )
                }
            }.onFailure {
                manageCopyMoveError(it)
                Timber.e(it)
            }
        }
    }

    /**
     * Copy nodes
     *
     * @param nodes
     */
    fun copyNodes(nodes: Map<Long, Long>) {
        applicationScope.launch {
            runCatching {
                copyNodesUseCase(nodes)
            }.onSuccess { result ->
                setCopyTargetPath(nodes.values.first())
                uiState.update {
                    it.copy(
                        infoToShowEvent = triggered(
                            LocalizedText.Literal(moveRequestMessageMapper(result))
                        )
                    )
                }
            }.onFailure {
                manageCopyMoveError(it)
                Timber.e(it)
            }
        }
    }

    /**
     * Restore nodes (from rubbish bin or after resolving name collision).
     * Similar to copy and move: takes a map of node handle to destination parent handle.
     *
     * @param nodes Map of node handle to restore destination (parent) handle
     */
    fun restoreNodes(nodes: Map<Long, Long>) {
        applicationScope.launch {
            runCatching {
                restoreNodesUseCase(nodes)
            }.onSuccess { result ->
                val message = restoreNodeResultMapper(result)
                if (result is SingleNodeRestoreResult && result.destinationHandle != null && nodes.size == 1) {
                    onRestoreSuccess(
                        message = message,
                        parentHandle = result.destinationHandle ?: -1L,
                        restoredNodeHandle = nodes.keys.first()
                    )
                } else {
                    snackbarEventQueue.queueMessage(message)
                }
            }.onFailure {
                manageCopyMoveError(it)
                Timber.e(it)
            }
        }
    }

    /** Returns true when [error] was surfaced as a dialog, so callers can skip their own message. */
    private fun manageCopyMoveError(error: Throwable?): Boolean = when (error) {
        is ForeignNodeException -> {
            uiState.update { it.copy(showForeignNodeDialog = triggered) }
            true
        }

        is QuotaExceededMegaException -> {
            uiState.update { it.copy(showQuotaDialog = triggered(true)) }
            true
        }

        is NotEnoughQuotaMegaException -> {
            uiState.update { it.copy(showQuotaDialog = triggered(false)) }
            true
        }

        else -> {
            Timber.e("Error copying/moving nodes $error")
            false
        }
    }

    /**
     * Set last used path of move as target path for next move
     */
    private fun setMoveTargetPath(path: Long) {
        viewModelScope.launch {
            runCatching { setMoveLatestTargetPathUseCase(path) }
                .onFailure { Timber.e(it) }
        }
    }

    /**
     * Set last used path of copy as target path for next copy
     */
    private fun setCopyTargetPath(path: Long) {
        viewModelScope.launch {
            runCatching { setCopyLatestTargetPathUseCase(path) }
                .onFailure { Timber.e(it) }
        }
    }

    /**
     * Mark handle node name collision result
     */
    fun markHandleNodeNameCollisionResult() {
        uiState.update { it.copy(nodeNameCollisionsResult = consumed()) }
    }

    /**
     * Surfaces what the name-collision screen reported for the copy, move or restore this ViewModel
     * sent there, the same way [copyNodes] and [moveNodes] surface their own results.
     */
    fun onNameCollisionOutcome(outcome: NameCollisionOutcome) {
        when (outcome) {
            is NameCollisionOutcome.ActionCompleted -> if (outcome.result.isForeignNode) {
                uiState.update { it.copy(showForeignNodeDialog = triggered) }
            } else {
                outcome.result.message?.let { message ->
                    uiState.update {
                        it.copy(infoToShowEvent = triggered(LocalizedText.Literal(message)))
                    }
                }
            }

            is NameCollisionOutcome.Failed -> if (!manageCopyMoveError(outcome.throwable)) {
                (outcome.throwable as? MegaException)?.message?.let { message ->
                    uiState.update {
                        it.copy(infoToShowEvent = triggered(LocalizedText.Literal(message)))
                    }
                }
            }

            // Folder uploads never start from here, so a resolved batch has nothing to upload.
            is NameCollisionOutcome.Resolved -> Unit
        }
    }

    /**
     * Delete version history of selected node
     */
    fun deleteVersionHistory(nodeId: Long?) = applicationScope.launch {
        nodeId?.let { long ->
            val result = runCatching {
                deleteNodeVersionsUseCase(NodeId(long))
            }
            versionHistoryRemoveMessageMapper(result.exceptionOrNull()).let {
                snackbarEventQueue.queueMessage(it)
            }
        }

        dismiss()
    }

    /**
     * Mark foreign node dialog shown
     */
    fun markForeignNodeDialogShown() {
        uiState.update { it.copy(showForeignNodeDialog = consumed) }
    }

    /**
     * Mark quota dialog shown
     */
    fun markQuotaDialogShown() {
        uiState.update { it.copy(showQuotaDialog = consumed()) }
    }

    fun verifyShareFolderAction(node: TypedNode) {
        verifyShareFolderAction(listOf(node))
    }

    fun verifyShareFolderAction(nodes: List<TypedNode>) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                val filteredFolderNodes = nodes.filterIsInstance<TypedFolderNode>()

                val warning = getShareFolderSensitiveWarning(filteredFolderNodes)

                if (warning != SensitiveNodeShareWarning.None) {
                    pendingSensitiveShareFolderNodes = filteredFolderNodes
                    val nodeIds = filteredFolderNodes.map { it.id.longValue }
                    uiState.update { state ->
                        state.copy(
                            shareHiddenNodeWarningEvent = triggered(
                                nodeIds to (warning == SensitiveNodeShareWarning.Folders)
                            )
                        )
                    }
                } else {
                    proceedShareFolderAfterSensitiveCheck(filteredFolderNodes)
                }
            }
        }
    }

    /**
     * Resolves the hidden/sensitive-node share warning for [folderNodes].
     *
     * When [ApiFeatures.ContactComposeFeature] is off the legacy `AddContactActivity` runs its own
     * hidden-node check, so this warning is skipped to avoid showing it twice.
     */
    private suspend fun getShareFolderSensitiveWarning(
        folderNodes: List<TypedFolderNode>,
    ): SensitiveNodeShareWarning {
        val contactsComposeUIEnabled = runCatching {
            getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)
        }.getOrDefault(false)
        if (!contactsComposeUIEnabled) return SensitiveNodeShareWarning.None

        return runCatching {
            getShareFolderSensitiveWarningUseCase(folderNodes.map { it.id })
        }.getOrDefault(SensitiveNodeShareWarning.None)
    }

    /**
     * Continues the share once the sensitive-node warning (if any) has been resolved: creates the
     * share keys, then routes to the backup-share dialog or straight to the contact picker.
     */
    private suspend fun proceedShareFolderAfterSensitiveCheck(folderNodes: List<TypedFolderNode>) {
        folderNodes.forEach { folderNode ->
            runCatching { createShareKeyUseCase(folderNode) }
        }

        val hasBackUpNodes = folderNodes
            .any { folderNode ->
                runCatching {
                    checkBackupNodeTypeUseCase(folderNode) != BackupNodeType.NonBackupNode
                }.getOrDefault(false)
            }

        val nodeIds = folderNodes.map { it.id.longValue }
        pendingShareIsFromBackups = hasBackUpNodes

        if (hasBackUpNodes) {
            uiState.update { state ->
                state.copy(shareFolderDialogEvent = triggered(nodeIds))
            }
        } else {
            pendingShareFolderHandles = nodeIds
            uiState.update { state ->
                state.copy(shareFolderEvent = triggered(nodeIds))
            }
        }
    }

    /**
     * Continues the share after the user confirms the hidden/sensitive-node warning. The backup
     * check still runs afterwards, so the backup dialog may be shown next.
     */
    fun onShareHiddenNodeWarningConfirmed(nodeHandles: List<Long>) {
        val folderNodes = pendingSensitiveShareFolderNodes
            .filter { it.id.longValue in nodeHandles }
        pendingSensitiveShareFolderNodes = emptyList()
        viewModelScope.launch {
            withContext(NonCancellable) {
                resetShareHiddenNodeWarningEvent()
                proceedShareFolderAfterSensitiveCheck(folderNodes)
            }
        }
    }

    fun resetShareHiddenNodeWarningEvent() {
        uiState.update {
            it.copy(shareHiddenNodeWarningEvent = consumed())
        }
    }

    fun resetShareFolderDialogEvent() {
        uiState.update {
            it.copy(shareFolderDialogEvent = consumed())
        }
    }

    fun triggerShareFolderFromDialogResult(nodeHandles: List<Long>) {
        pendingShareFolderHandles = nodeHandles
        uiState.update { state ->
            state.copy(shareFolderEvent = triggered(nodeHandles))
        }
    }

    fun resetShareFolderEvent() {
        uiState.update {
            it.copy(shareFolderEvent = consumed())
        }
    }

    /**
     * Contacts selected in the add-contacts picker for the pending folder share.
     *
     * The picker returns only the selected emails; the target node handles are the
     * ones retained when the share was triggered.
     *
     * @param contactsData Emails of the contacts to share the folder with.
     */
    fun contactSelectedForShareFolder(contactsData: List<String>) {
        contactSelectedForShareFolder(contactsData, pendingShareFolderHandles)
        pendingShareFolderHandles = emptyList()
        pendingShareIsFromBackups = false
    }

    /**
     * Contact selected for folder share
     */
    fun contactSelectedForShareFolder(contactsData: List<String>, nodeHandle: List<Long>) {
        // No target handles (e.g. the picker result fires again after the handles were already used,
        // or the handles were lost when the app was killed): nothing to share.
        if (nodeHandle.isEmpty()) return
        val isFromBackups = pendingShareIsFromBackups
        viewModelScope.launch {
            runCatching {
                nodeHandlesToJsonMapper(nodeHandle)
            }.onSuccess { handles ->
                uiState.update {
                    it.copy(
                        contactsData = triggered(
                            Triple(
                                contactsData,
                                isFromBackups,
                                handles
                            )
                        )
                    )
                }
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    /**
     * attach node to chat
     *
     * @param nodeHandles [LongArray] on which node is attached
     * @param chatIds [LongArray] chat ids
     */
    fun attachNodeToChats(
        nodeHandles: LongArray?,
        chatIds: LongArray?,
        userHandles: LongArray,
    ) {
        if (nodeHandles != null && chatIds != null) {
            val nodeIds = nodeHandles.map {
                NodeId(it)
            }
            viewModelScope.launch {
                // ignore the user handles that create chat failed
                val chatIdsFromUserHandles = userHandles.map { userHandle ->
                    runCatching {
                        get1On1ChatIdUseCase(userHandle)
                    }.getOrNull()
                }.filterNotNull()
                val allChatIds = chatIdsFromUserHandles + chatIds.toList()
                val attachNodeRequest =
                    attachMultipleNodesUseCase(
                        nodeIds = nodeIds,
                        chatIds = allChatIds
                    )
                val message = nodeSendToChatMessageMapper(attachNodeRequest)
                message?.let {
                    snackbarEventQueue.queueMessage(it)
                    dismiss()
                }
            }
        }
    }

    /**
     * Contact selected for folder share
     */
    fun markShareFolderAccessDialogShown() {
        uiState.update {
            it.copy(contactsData = consumed())
        }
    }

    /**
     * Download node
     * Triggers TransferTriggerEvent.StartDownloadNode with parameter [mega.privacy.android.domain.entity.node.TypedNode]
     *
     * @param withStartMessage  Whether show start message or not.
     *                          It should be true only if the widget is not visible.
     */
    fun downloadNode(withStartMessage: Boolean) {
        val nodes = uiState.value.selectedNodes
        val downloadsAsPublicNodes =
            nodeSourceType?.let { nodeSourcePolicyRegistry[it].downloadsAsPublicNodes } ?: false
        val downloadNodes = if (downloadsAsPublicNodes) {
            runCatching {
                nodes.map { mapTypedNodeToPublicLinkUseCase(it) }
            }.getOrDefault(nodes)
        } else {
            nodes
        }
        uiState.update {
            it.copy(
                downloadEvent = triggered(
                    TransferTriggerEvent.StartDownloadNode(
                        nodes = downloadNodes,
                        withStartMessage = withStartMessage,
                    )
                )
            )
        }
    }

    /**
     * Exposes a file the archive browser has taken out of an archive, so the screens that read it
     * through the content resolver can open it.
     */
    fun localFileProviderUri(path: String): String? = runCatching {
        FileProvider.getUriForFile(
            applicationContext,
            "${applicationContext.packageName}$FILE_PROVIDER_SUFFIX",
            File(path),
        ).toString()
    }.onFailure { Timber.e(it, "Could not expose an extracted entry through the file provider") }
        .getOrNull()

    /**
     * Download a local zip file entry by sharing it via a content URI.
     * Triggers [mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent.CopyUri]
     * using a FileProvider URI for the local file.
     *
     * @param node The [ZipFileTypedNode] representing the local file inside the zip archive.
     * @param withStartMessage Whether to show a start message. Should be true only if the widget is not visible.
     */
    fun downloadZipFile(node: ZipFileTypedNode, withStartMessage: Boolean) {
        runCatching {
            val uri = FileProvider.getUriForFile(
                applicationContext,
                "${applicationContext.packageName}$FILE_PROVIDER_SUFFIX",
                node.file
            )
            UriPath(uri.toString())
        }.onFailure {
            Timber.e(it, "get file uri failed")
        }.onSuccess { uriPath ->
            uiState.update {
                it.copy(
                    downloadEvent = triggered(
                        TransferTriggerEvent.CopyUri(
                            name = node.name,
                            uriPath = uriPath,
                            withStartMessage = withStartMessage,
                        )
                    )
                )
            }
        }
    }

    /**
     * Download node for preview
     * Triggers TransferTriggerEvent.StartDownloadForPreview with parameter [mega.privacy.android.domain.entity.node.TypedFileNode]
     */
    fun downloadNodeForPreview(fileNode: TypedFileNode) {
        uiState.update {
            it.copy(
                downloadEvent = triggered(
                    TransferTriggerEvent.StartDownloadForPreview(
                        node = fileNode,
                        isOpenWith = false
                    )
                )
            )
        }
    }

    /**
     * Trigger download event
     */
    fun triggerDownloadEvent(
        event: TransferTriggerEvent,
    ) {
        uiState.update {
            it.copy(downloadEvent = triggered(event))
        }
    }

    /**
     * Download nodes for offline
     * Triggers TransferTriggerEvent.StartDownloadNode with parameter [mega.privacy.android.domain.entity.node.TypedNode]
     *
     * @param nodes list of TypedNode
     * @param withStartMessage  Whether show start message or not.
     *                          It should be true only if the widget is not visible.
     */
    fun downloadNodesForOffline(nodes: List<TypedNode>, withStartMessage: Boolean) {
        uiState.update {
            it.copy(
                downloadEvent = triggered(
                    TransferTriggerEvent.StartDownloadForOffline(
                        nodes = nodes,
                        withStartMessage = withStartMessage,
                    )
                )
            )
        }
    }

    /**
     * Download node for preview
     * Triggers TransferTriggerEvent.StartDownloadNode with parameter [mega.privacy.android.domain.entity.node.TypedNode]
     */
    fun downloadNodeForPreview(isOpenWith: Boolean) {
        uiState.value.selectedNodes.firstOrNull()?.let { node ->
            uiState.update {
                it.copy(
                    downloadEvent = triggered(
                        TransferTriggerEvent.StartDownloadForPreview(
                            node = node,
                            isOpenWith = isOpenWith
                        )
                    )
                )
            }
        }
    }

    /**
     * Mark download event consumed
     */
    fun markDownloadEventConsumed() {
        uiState.update {
            it.copy(downloadEvent = consumed())
        }
    }

    /**
     * Update selected nodes
     * @param selectedNodes
     */
    fun updateSelectedNodes(selectedNodes: List<TypedNode>) {
        uiState.update {
            it.copy(selectedNodes = selectedNodes)
        }
    }

    /**
     * Consumes the event of showing info.
     */
    fun onInfoToShowEventConsumed() {
        uiState.update { state -> state.copy(infoToShowEvent = consumed()) }
    }

    /**
     * Handle file node clicked
     *
     * @param fileNode
     */
    suspend fun handleFileNodeClicked(fileNode: TypedFileNode): FileNodeContent {
        val fileType = resolveFileType(fileNode)
        return when {
            fileType is PdfFileTypeInfo -> FileNodeContent.Pdf(
                uri = getNodeContentUriUseCase(fileNode)
            )

            fileType is ImageFileTypeInfo -> FileNodeContent.ImageForNode

            fileType is TextFileTypeInfo && fileNode.size <= TextFileTypeInfo.Companion.MAX_SIZE_OPENABLE_TEXT_FILE -> FileNodeContent.TextContent

            fileType is VideoFileTypeInfo || fileType is AudioFileTypeInfo -> {
                FileNodeContent.AudioOrVideo(
                    uri = getNodeContentUriUseCase(fileNode)
                )
            }

            fileType is UrlFileTypeInfo -> {
                val content = getNodeContentUriUseCase(fileNode)
                val path = getPathFromNodeContentUseCase(content)
                FileNodeContent.UrlContent(
                    uri = content,
                    path = path
                )
            }

            else -> FileNodeContent.Other(
                localFile = getNodePreviewFileUseCase(fileNode)
            )
        }
    }

    private suspend fun resolveFileType(fileNode: TypedFileNode) =
        if (fileNode.type is UnMappedFileTypeInfo) {
            getFileTypeInfoByContentUseCase(fileNode)
        } else {
            fileNode.type
        }

    /**
     * Apply node content uri
     *
     * @param intent
     * @param content
     * @param mimeType
     * @param isSupported
     */
    fun applyNodeContentUri(
        intent: Intent,
        content: NodeContentUri,
        mimeType: String,
        isSupported: Boolean = true,
    ) {
        nodeContentUriIntentMapper(intent, content, mimeType, isSupported)
    }

    fun handleHiddenNodesOnboardingResult(isOnboarded: Boolean, isHidden: Boolean) {
        viewModelScope.launch {
            runCatching {
                if (isOnboarded) {
                    val selectedNodes = uiState.value.selectedNodes

                    selectedNodes.forEach { node ->
                        runCatching {
                            updateNodeSensitiveUseCase(nodeId = node.id, isSensitive = isHidden)
                        }
                    }

                    val message = if (isHidden) {
                        LocalizedText.PluralsRes(
                            resId = NodesR.plurals.hidden_nodes_result_message,
                            quantity = selectedNodes.size,
                            formatArgs = listOf(selectedNodes.size)
                        )
                    } else {
                        LocalizedText.PluralsRes(
                            resId = sharedResR.plurals.unhidden_nodes_result_message,
                            quantity = selectedNodes.size,
                            formatArgs = listOf(selectedNodes.size)
                        )
                    }

                    snackbarEventQueue.queueMessage(message.get(applicationContext))
                    dismiss()
                }
            }.onFailure { Timber.e(it) }
        }
    }

    suspend fun isOnboarding(): Boolean {
        val accountType =
            monitorAccountDetailUseCase().first().levelDetail?.accountType
        val isPaid = accountType?.isPaid == true
        val businessStatus =
            if (isPaid && accountType.isBusinessAccount) {
                getBusinessStatusUseCase()
            } else null
        val isBusinessAccountExpired = businessStatus == BusinessAccountStatus.Expired
        return isPaid && !isBusinessAccountExpired
    }

    /**
     * return the file type of the given file
     */
    fun getTypeInfo(file: File) = getFileTypeInfoByNameUseCase(file.name)

    /**
     * Handle a single node action using injected action handlers.
     *
     * @param action The menu action to handle
     * @param block Lambda to execute with the handler if found
     * @throws IllegalArgumentException if the action is not supported
     */
    fun handleSingleNodeAction(
        action: MenuAction,
        block: (SingleNodeAction) -> Unit,
    ) {
        val handler = singleNodeActionHandlers.find { it.canHandle(action) }
        if (handler != null) {
            block(handler)
        } else {
            throw IllegalArgumentException("Action $action does not have a handler.")
        }
    }

    /**
     * Handle a multiple nodes action using injected action handlers.
     *
     * @param action The menu action to handle
     * @param block Lambda to execute with the handler if found
     * @throws IllegalArgumentException if the action is not supported or nodes list is empty
     */
    fun handleMultipleNodesAction(
        action: MenuAction,
        block: (MultiNodeAction) -> Unit,
    ) {
        val handler = multipleNodesActionHandlers.find { it.canHandle(action) }
        if (handler != null) {
            nodeOptionsActionEventSender(
                action,
                nodeSourceType,
                NodeMenuActionSource.SelectionToolbar
            )
            block(handler)
        } else {
            throw IllegalArgumentException("Action $action does not have a handler.")
        }
    }

    /**
     * Send the analytics event for an action that the user tapped in the node options bottom
     * sheet.
     *
     * [handleSingleNodeAction] does not send events, because screen toolbars (for example the PDF
     * viewer and the media players) also use it, and their taps must not be counted as bottom
     * sheet taps.
     *
     * @param action The menu action that the user tapped
     */
    fun trackBottomSheetAction(action: MenuAction) {
        nodeOptionsActionEventSender(action, nodeSourceType, NodeMenuActionSource.BottomSheet)
    }

    fun handleRenameNodeRequest(nodeId: NodeId) {
        uiState.update { it.copy(renameNodeRequestEvent = triggered(nodeId)) }
    }

    fun resetRenameNodeRequest() {
        uiState.update {
            it.copy(renameNodeRequestEvent = consumed())
        }
    }

    fun postMessage(message: String) {
        applicationScope.launch {
            snackbarEventQueue.queueMessage(message)
            dismiss()
        }
    }

    fun triggerLoginRequiredEvent() {
        uiState.update { it.copy(loginRequiredEvent = triggered) }
    }

    fun resetLoginRequiredEvent() {
        uiState.update { it.copy(loginRequiredEvent = consumed) }
    }

    private fun updateSelectionModeActions(
        selectedNodes: List<TypedNode>,
        nodeSourceType: NodeSourceType,
    ) {
        updateSelectionJob?.cancel()
        updateSelectionJob = viewModelScope.launch {
            updateSelectedNodes(selectedNodes)

            Timber.d("Update state called with ${selectedNodes.size} nodes")
            val options = nodeMenuProviderRegistry.getSelectionModeOptions(nodeSourceType)
            if (options.isEmpty()) {
                Timber.w("No options available for node source type: $nodeSourceType")
                uiState.update { it.copy(visibleActions = emptyList()) }
                return@launch
            }

            val (canBeMovedToTarget, anyNodeInBackups, hasAccessPermission) = when (nodeSourceType) {
                NodeSourceType.RUBBISH_BIN -> Triple(false, false, true)
                NodeSourceType.INCOMING_SHARES -> Triple(
                    canSelectedNodesBeMovedToRubbishBin(selectedNodes),
                    anyNodesInBackups(selectedNodes),
                    hasFullAccessPermission(selectedNodes)
                )

                else -> Triple(
                    canSelectedNodesBeMovedToRubbishBin(selectedNodes),
                    anyNodesInBackups(selectedNodes),
                    true
                )
            }

            val availableActions = nodeSelectionModeActionMapper(
                options = options,
                hasNodeAccessPermission = hasAccessPermission,
                selectedNodes = selectedNodes,
                allNodeCanBeMovedToTarget = canBeMovedToTarget,
                noNodeInBackups = !anyNodeInBackups,
                nodeSourceType = nodeSourceType
            ).orderAction(
                nodeSourceType, selectedNodes.size > 1
            ).map { it.action }

            val visibleActions = if (availableActions.size > DEFAULT_MAX_VISIBLE_ITEMS) {
                availableActions.take(DEFAULT_MAX_VISIBLE_ITEMS) + CommonMenuAction.More
            } else {
                availableActions
            }

            uiState.update {
                it.copy(
                    visibleActions = visibleActions,
                    availableActions = availableActions
                )
            }
        }
    }

    private fun List<NodeSelectionModeMenuItem>.orderAction(
        nodeSourceType: NodeSourceType, isMultipleSelected: Boolean,
    ): List<NodeSelectionModeMenuItem> {
        val baseList = sortedBy { it.action.orderInCategory }

        // When NodeSourceType is Links and multiple nodes are selected, sort the items by orderInCategory.
        if (nodeSourceType == NodeSourceType.LINKS && isMultipleSelected) return baseList

        val topActions = filter { it.showAsActionOrder != null }
            .sortedBy { it.showAsActionOrder }
            .take(DEFAULT_MAX_VISIBLE_ITEMS)

        val remaining = baseList.filterNot { it in topActions }

        return topActions + remaining
    }

    private suspend fun canSelectedNodesBeMovedToRubbishBin(
        selectedNodes: List<TypedNode>,
    ) = rubbishBinNode?.let { rubbishBinNode ->
        runCatching {
            selectedNodes.onePerAncestry().any { node ->
                checkNodeCanBeMovedToTargetNode(nodeId = node.id, targetNodeId = rubbishBinNode.id)
            }
        }.getOrDefault(true)
    } ?: true

    private suspend fun hasFullAccessPermission(selectedNodes: List<TypedNode>): Boolean {
        return runCatching {
            selectedNodes.onePerAncestry().all {
                getNodeAccessPermission(it.id) == AccessPermission.FULL
            }
        }.getOrDefault(false)
    }

    private suspend fun anyNodesInBackups(selectedNodes: List<TypedNode>): Boolean =
        selectedNodes.onePerAncestry().any {
            runCatching {
                isNodeInBackupsUseCase(handle = it.id.longValue)
            }.getOrDefault(false)
        }

    /**
     * Backups membership, access level and the move checks are inherited from the parent, so
     * siblings answer alike and one SDK call per parent is enough; a selection of a whole folder
     * is one call instead of one per row. An incoming share root carries its own access level, so
     * each one is kept.
     */
    private fun List<TypedNode>.onePerAncestry(): List<TypedNode> =
        distinctBy { if (it.isIncomingShare) it.id else it.parentId }

    private fun onRestoreSuccess(
        message: String,
        parentHandle: Long,
        restoredNodeHandle: Long,
    ) {
        viewModelScope.launch {
            uiState.update {
                it.copy(
                    restoreSuccessEvent = triggered(
                        RestoreData(
                            message = message,
                            parentHandle = parentHandle,
                            restoredNodeHandle = restoredNodeHandle
                        )
                    )
                )
            }
        }
    }

    fun resetRestoreSuccessEvent() {
        uiState.update {
            it.copy(restoreSuccessEvent = consumed())
        }
    }

    suspend fun onRemoveFromOfflineSuccess(size: Int) {
        if (size > 1) {
            snackbarEventQueue.queueMessage(
                sharedResR.string.offline_remove_multiple_item_success_message,
                size
            )
        } else {
            snackbarEventQueue.queueMessage(
                sharedResR.string.remove_from_offline_success_message
            )
        }

        dismiss()
    }

    fun viewFileInFolder(node: TypedNode) {
        viewModelScope.launch {
            runCatching {
                val nodeLocation = getNodeLocationUseCase(node)
                nodeDestinationMapper(nodeLocation)
            }.onSuccess { destinations ->
                navigationEventQueue.emit(destinations)
                uiState.update { it.copy(dismissEvent = triggered) }
            }
        }
    }

    fun navigateWithNavKey(navKey: NavKey) {
        uiState.update {
            it.copy(navigationEvent = triggered(navKey))
        }
    }

    fun resetNavigationEvent() {
        uiState.update {
            it.copy(navigationEvent = consumed())
        }
    }

    fun dismiss() {
        uiState.update {
            it.copy(dismissEvent = triggered)
        }
    }

    private fun consumeDismissEvent() {
        uiState.update {
            it.copy(dismissEvent = consumed)
        }
    }

    fun triggerAddVideoToPlaylistResultEvent(result: AddVideoToPlaylistResult) {
        uiState.update {
            it.copy(addVideoToPlaylistResultEvent = triggered(result))
        }
    }

    fun resetAddVideoToPlaylistResultEvent() {
        uiState.update {
            it.copy(addVideoToPlaylistResultEvent = consumed())
        }
    }

    fun onActionTriggered() {
        uiState.update {
            it.copy(actionTriggeredEvent = triggered)
        }
    }

    private fun consumeActionTriggeredEvent() {
        uiState.update {
            it.copy(actionTriggeredEvent = consumed)
        }
    }

    /**
     * Process a [NodeOptionsActionIntent] and call the relevant method.
     */
    fun processIntent(intent: NodeOptionsActionIntent) {
        when (intent) {
            is NodeOptionsActionIntent.SelectedNodesChanged ->
                updateSelectionModeActions(intent.nodes, intent.nodeSourceType)

            NodeOptionsActionIntent.ActionTriggeredConsumed -> consumeActionTriggeredEvent()
            NodeOptionsActionIntent.DismissConsumed -> consumeDismissEvent()
        }
    }

    @Deprecated(
        "Route through processIntent",
        ReplaceWith(
            "processIntent(NodeOptionsActionIntent.SelectedNodesChanged(selectedNodes, nodeSourceType))"
        ),
    )
    fun updateSelectionModeAvailableActions(
        selectedNodes: Set<TypedNode>,
        nodeSourceType: NodeSourceType,
    ) = processIntent(
        NodeOptionsActionIntent.SelectedNodesChanged(selectedNodes.toList(), nodeSourceType)
    )

    @Deprecated(
        "Route through processIntent",
        ReplaceWith("processIntent(NodeOptionsActionIntent.DismissConsumed)"),
    )
    fun resetDismiss() = processIntent(NodeOptionsActionIntent.DismissConsumed)

    @Deprecated(
        "Route through processIntent",
        ReplaceWith("processIntent(NodeOptionsActionIntent.ActionTriggeredConsumed)"),
    )
    fun resetActionTriggered() =
        processIntent(NodeOptionsActionIntent.ActionTriggeredConsumed)

    fun triggerCollisionsResult(result: NodeNameCollisionsResult) {
        uiState.update {
            it.copy(nodeNameCollisionsResult = triggered(result))
        }
    }

    internal fun removeRecentlyWatchedItem(handle: Long) {
        viewModelScope.launch {
            runCatching {
                removeRecentlyWatchedItemUseCase(handle)
            }.onSuccess {
                snackbarEventQueue.queueMessage(
                    sharedResR.string.video_section_message_remove_recently_watched_item
                )
            }.onFailure {
                Timber.e(it)
            }
            dismiss()
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(nodeSourceType: NodeSourceType?): NodeOptionsActionViewModel
    }

    companion object {
        private const val FILE_PROVIDER_SUFFIX = ".providers.fileprovider"
    }
}
