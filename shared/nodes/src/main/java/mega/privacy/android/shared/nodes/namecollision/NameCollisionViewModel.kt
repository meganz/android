package mega.privacy.android.shared.nodes.namecollision

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.node.FileNameCollision
import mega.privacy.android.domain.entity.node.MoveRequestResult
import mega.privacy.android.domain.entity.node.NameCollision
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeNameCollision
import mega.privacy.android.domain.entity.node.NodeNameCollisionType
import mega.privacy.android.domain.entity.node.namecollision.NameCollisionChoice
import mega.privacy.android.domain.entity.node.namecollision.NodeNameCollisionResult
import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.shares.hasFullAccessPermission
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.entity.user.UserChanges
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.MonitorUserUpdates
import mega.privacy.android.domain.usecase.account.SetCopyLatestTargetPathUseCase
import mega.privacy.android.domain.usecase.account.SetMoveLatestTargetPathUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.file.GetFileVersionsOption
import mega.privacy.android.domain.usecase.node.CopyCollidedNodesUseCase
import mega.privacy.android.domain.usecase.node.MoveCollidedNodesUseCase
import mega.privacy.android.domain.usecase.node.namecollision.GetFolderMergePlanUseCase
import mega.privacy.android.domain.usecase.node.namecollision.GetNodeNameCollisionResultUseCase
import mega.privacy.android.domain.usecase.node.namecollision.GetNodeNameCollisionsResultUseCase
import mega.privacy.android.domain.usecase.node.namecollision.IsCopyToOriginUseCase
import mega.privacy.android.domain.usecase.node.namecollision.IsFolderMergeBlockedUseCase
import mega.privacy.android.domain.usecase.node.namecollision.MergeCollidedFolderUseCase
import mega.privacy.android.domain.usecase.node.namecollision.RemoveEmptyMergedFoldersUseCase
import mega.privacy.android.domain.usecase.node.namecollision.ReorderNodeNameCollisionsUseCase
import mega.privacy.android.domain.usecase.node.namecollision.UpdateNodeNameCollisionsResultUseCase
import mega.privacy.android.domain.usecase.shares.GetNodeAccessPermission
import mega.privacy.android.domain.usecase.transfers.DeleteCacheFilesUseCase
import mega.privacy.android.shared.nodes.mapper.message.CopyRequestMessageMapper
import mega.privacy.android.shared.nodes.mapper.message.CopyRequestResult
import mega.privacy.android.shared.nodes.mapper.message.FolderMergeBlockedMessageMapper
import mega.privacy.android.shared.nodes.mapper.message.NodeMoveRequestMessageMapper
import mega.privacy.android.shared.nodes.mapper.message.toCopyRequestResult
import mega.privacy.android.shared.nodes.namecollision.mapper.DuplicateFileDetailsMapper
import timber.log.Timber

/**
 * Compose-ready ViewModel that resolves name collisions on a [StateFlow] surface.
 *
 * It orchestrates the same copy, movement and upload use cases as the legacy name-collision screen
 * but exposes a single [NameCollisionUiState] via [uiState], modelling one-shot outcomes as
 * `StateEventWithContent`. The collision(s) to resolve and the launch context arrive through
 * [NameCollisionArgs] via the assisted [Factory].
 *
 * [uiState] is lazy, so nothing is loaded until the screen starts collecting it.
 */
@HiltViewModel(assistedFactory = NameCollisionViewModel.Factory::class)
class NameCollisionViewModel @AssistedInject constructor(
    private val getFileVersionsOption: GetFileVersionsOption,
    private val getNodeNameCollisionResultUseCase: GetNodeNameCollisionResultUseCase,
    private val getNodeNameCollisionsResultUseCase: GetNodeNameCollisionsResultUseCase,
    private val reorderNodeNameCollisionsUseCase: ReorderNodeNameCollisionsUseCase,
    private val updateNodeNameCollisionsResultUseCase: UpdateNodeNameCollisionsResultUseCase,
    private val copyCollidedNodesUseCase: CopyCollidedNodesUseCase,
    private val monitorUserUpdates: MonitorUserUpdates,
    private val setCopyLatestTargetPathUseCase: SetCopyLatestTargetPathUseCase,
    private val setMoveLatestTargetPathUseCase: SetMoveLatestTargetPathUseCase,
    private val copyRequestMessageMapper: CopyRequestMessageMapper,
    private val nodeMoveRequestMessageMapper: NodeMoveRequestMessageMapper,
    private val isCopyToOriginUseCase: IsCopyToOriginUseCase,
    private val moveCollidedNodesUseCase: MoveCollidedNodesUseCase,
    private val deleteCacheFilesUseCase: DeleteCacheFilesUseCase,
    private val getNodeAccessPermission: GetNodeAccessPermission,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val getFolderMergePlanUseCase: GetFolderMergePlanUseCase,
    private val isFolderMergeBlockedUseCase: IsFolderMergeBlockedUseCase,
    private val mergeCollidedFolderUseCase: MergeCollidedFolderUseCase,
    private val removeEmptyMergedFoldersUseCase: RemoveEmptyMergedFoldersUseCase,
    private val folderMergeBlockedMessageMapper: FolderMergeBlockedMessageMapper,
    private val duplicateFileDetailsMapper: DuplicateFileDetailsMapper,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @Assisted private val args: NameCollisionArgs,
) : ViewModel() {

    private val collisions: List<NameCollision> = when (args) {
        is NameCollisionArgs.Single -> listOf(args.collision)
        is NameCollisionArgs.Multiple -> args.collisions
        NameCollisionArgs.MissingLaunch -> emptyList()
    }
    private val isFolderUploadContext = args.isFolderUploadContext
    private val pitagTrigger =
        collisions.firstOrNull()?.pitagTrigger ?: PitagTrigger.NotApplicable

    /**
     * Where the user is in resolving the collisions: the one being presented, what is left after it
     * and the one-shot outcomes. What can be derived from it, such as the file versioning info, is
     * combined into [uiState] instead of being kept here.
     */
    private val progress = MutableStateFlow(
        CollisionProgress(
            currentCollision = null,
            isCopyToOrigin = false,
            fileCollisionCount = collisions.count { it.isFile },
            folderCollisionCount = collisions.count { !it.isFile },
            pendingFileCollisions = 0,
            pendingFolderCollisions = 0,
            pendingCollisions = emptyList(),
            resolvedCollisions = emptyList(),
            renameNames = emptyList(),
            uploadedFilesCount = 0,
            uploadEvent = consumed(),
            outcome = consumed(),
            dismissEvent = consumed,
            isFolderMergeEnabled = false,
            fileApplyToAllChoice = null,
            sessionResult = null,
            folderMerge = null,
        )
    )

    private val isCopyToOrigin: Boolean get() = progress.value.isCopyToOrigin
    private val pendingCollisions: List<NodeNameCollisionResult>
        get() = progress.value.pendingCollisions
    private val resolvedCollisions: List<NodeNameCollisionResult>
        get() = progress.value.resolvedCollisions
    private val renameNames: List<String> get() = progress.value.renameNames

    /**
     * True once every collision has been taken off the queue: nothing is presented and nothing waits
     * behind it. The batch paths clear the current collision as they take it, so a collision that is
     * still current is always one awaiting the user's choice.
     */
    private val isQueueDrained: Boolean
        get() = progress.value.currentCollision == null && pendingCollisions.isEmpty()

    /**
     * True when the current collision is a file and a folder collision waits in the queue. "Apply to
     * all" on a file then covers only the files, so that each folder gets a choice of its own. The
     * queue is read instead of the pending counts, because the counts leave out the first folder.
     */
    private val hasFoldersBehindCurrentFile: Boolean
        get() = currentCollision()?.nameCollision?.isFile == true &&
                pendingCollisions.any { !it.nameCollision.isFile }

    /**
     * Immutable UI state.
     *
     * Lazy so the collisions are only loaded, and the file versions option only watched, once the
     * screen starts collecting. The load is started here rather than inside the flow because it must
     * run once per ViewModel: re-running it when the screen resubscribes after the sharing timeout
     * would reset the user's progress through the collisions.
     */
    val uiState: StateFlow<NameCollisionUiState> by lazy {
        loadCollisions()
        combine(progress, fileVersioningInfoFlow()) { resolution, fileVersioningInfo ->
            val isCurrentFile = resolution.currentCollision?.nameCollision?.isFile
            val currentTypeCollisionCount = when (isCurrentFile) {
                true -> resolution.fileCollisionCount
                false -> resolution.folderCollisionCount
                null -> 0
            }
            val pendingForType = when (isCurrentFile) {
                true -> resolution.pendingFileCollisions
                false -> resolution.pendingFolderCollisions
                null -> 0
            }
            NameCollisionUiState(
                currentCollision = resolution.currentCollision,
                fileDetails = fileDetails(resolution.currentCollision),
                fileVersioningInfo = fileVersioningInfo,
                isCopyToOrigin = resolution.isCopyToOrigin,
                pendingFileCollisions = resolution.pendingFileCollisions,
                pendingFolderCollisions = resolution.pendingFolderCollisions,
                currentCollisionIndex = currentTypeCollisionCount - pendingForType,
                currentTypeCollisionCount = currentTypeCollisionCount,
                hasPendingCollisions = resolution.pendingCollisions.isNotEmpty(),
                uploadedFilesCount = resolution.uploadedFilesCount,
                uploadEvent = resolution.uploadEvent,
                outcome = resolution.outcome,
                dismissEvent = resolution.dismissEvent,
            )
        }.catch { Timber.e(it) }
            .asUiStateFlow(
                scope = viewModelScope,
                initialValue = NameCollisionUiState(
                    currentCollision = null,
                    fileDetails = null,
                    fileVersioningInfo = null,
                    isCopyToOrigin = false,
                    pendingFileCollisions = 0,
                    pendingFolderCollisions = 0,
                    currentCollisionIndex = 0,
                    currentTypeCollisionCount = 0,
                    hasPendingCollisions = false,
                    uploadedFilesCount = 0,
                    uploadEvent = consumed(),
                    outcome = consumed(),
                    dismissEvent = consumed,
                ),
            )
    }

    /**
     * File versioning info of the current collision, recomputed whenever that collision or the file
     * versions option changes. Null while there is no current collision.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun fileVersioningInfoFlow(): Flow<FileVersioningInfo?> = combine(
        progress.map { it.currentCollision?.nameCollision }.distinctUntilChanged(),
        fileVersionsOptionRefreshes(),
    ) { collision, _ -> collision }
        .mapLatest { collision -> collision?.let { fileVersioningInfo(it) } }

    /**
     * Returns the details of the existing and the new file of [collision]. The details are built
     * from the same progress snapshot as the rest of the state, so that the details card never
     * shows the details of the previous collision. If the mapping fails, only the details card is
     * hidden, so that the user can still resolve the collision.
     */
    private fun fileDetails(collision: NodeNameCollisionResult?): DuplicateFileDetails? =
        collision?.let {
            runCatching { duplicateFileDetailsMapper(it) }
                .onFailure { error -> Timber.e(error, "Error getting the file details") }
                .getOrNull()
        }

    /**
     * Emits once up front and again each time the user disables file versioning, after refreshing
     * the cached file versions option from the server so [fileVersioningInfo] reads the current one.
     */
    private fun fileVersionsOptionRefreshes(): Flow<Unit> = monitorUserUpdates()
        .catch { Timber.w("Exception monitoring user updates: $it") }
        .filter { it == UserChanges.DisableVersions }
        .map { }
        .onStart { emit(Unit) }
        .onEach {
            runCatching { getFileVersionsOption(true) }
                .onFailure { Timber.e(it, "Error refreshing the file versions option") }
        }

    private fun currentCollision(): NodeNameCollisionResult? = progress.value.currentCollision

    private fun updateCurrentCollisionState(collision: NodeNameCollisionResult?) {
        progress.update { it.copy(currentCollision = collision) }
    }

    private fun updateIsCopyToOrigin(isCopyToOrigin: Boolean) {
        progress.update { it.copy(isCopyToOrigin = isCopyToOrigin) }
    }

    /**
     * A node copied into the folder it already lives in is duplicated under a new name without
     * asking, so the check has to complete before the first collision is presented.
     */
    private suspend fun checkCopyToOrigin(collision: NodeNameCollision) {
        val isCopyToOrigin = runCatching { isCopyToOriginUseCase(collision) }
            .onFailure { Timber.w(it, "Error checking whether the copy targets the origin") }
            .getOrDefault(false)
        updateIsCopyToOrigin(isCopyToOrigin)
    }

    /**
     * Loads the collisions to resolve described by the [args].
     *
     * The list is reordered to present files first, then folders. The first one becomes the current
     * collision and the rest are loaded as pending ones. Every action reads the pending counts and
     * the pending list together, so the current collision, the counts and the list are published in
     * one update only after both loads complete. If the pending list cannot be loaded, the counts are
     * published as zero so that no action is offered for collisions that are not in the list.
     * A collision that is copied to its origin is renamed as soon as the queue is published.
     */
    private fun loadCollisions() {
        if (collisions.isEmpty()) {
            setDismissEvent()
            return
        }
        viewModelScope.launch {
            loadIsFolderMergeEnabled()
            runCatching {
                (collisions.first() as? NodeNameCollision)?.let { checkCopyToOrigin(it) }
                reorderNodeNameCollisionsUseCase(collisions)
            }.onSuccess { (reorderedCollisions, pendingFiles, pendingFolders) ->
                val (current, pending) = coroutineScope {
                    val current = async { loadCollisionResult(reorderedCollisions.first()) }
                    val pending = async { loadPendingCollisions(reorderedCollisions.drop(1)) }
                    current.await() to pending.await()
                }
                progress.update {
                    it.copy(
                        currentCollision = current,
                        pendingCollisions = pending.orEmpty(),
                        pendingFileCollisions = if (pending != null) pendingFiles else 0,
                        pendingFolderCollisions = if (pending != null) pendingFolders else 0,
                    )
                }
                if (current != null && isCopyToOrigin) rename(true)
            }.onFailure {
                Timber.e(it, "Exception setting data")
                updateCurrentCollisionState(null)
            }
        }
    }

    private suspend fun loadIsFolderMergeEnabled() {
        val isEnabled = runCatching {
            getFeatureFlagValueUseCase(ApiFeatures.NameCollisionFolderMerge)
        }.onFailure { Timber.e(it, "Error getting the folder merge feature flag") }
            .getOrDefault(false)
        progress.update { it.copy(isFolderMergeEnabled = isEnabled) }
    }

    private suspend fun loadCollisionResult(collision: NameCollision): NodeNameCollisionResult? =
        runCatching { getNodeNameCollisionResultUseCase(collision) }
            .onFailure { Timber.e(it, "Error getting collisionResult") }
            .getOrNull()

    /**
     * Gets the complete data of the pending [collisions], or null if it cannot be loaded.
     */
    private suspend fun loadPendingCollisions(
        collisions: List<NameCollision>,
    ): List<NodeNameCollisionResult>? {
        if (collisions.isEmpty()) return emptyList()
        return runCatching { getNodeNameCollisionsResultUseCase(collisions) }
            .onFailure { Timber.e(it, "No pending collisions") }
            .getOrNull()
    }

    /**
     * Builds the file versioning info of [collision] from the cached file versions option, treating
     * a failure to read it as versioning being disabled.
     */
    private suspend fun fileVersioningInfo(collision: NameCollision): FileVersioningInfo {
        val collisionType = getCollisionType(collision)
        val isFileVersioningDisabled = runCatching { getFileVersionsOption(false) }
            .onFailure { Timber.e(it, "Error getting the file versions option") }
            .getOrNull() ?: true
        return FileVersioningInfo(
            isFileVersioningEnabled = isFileVersioningDisabled.not(),
            nameCollisionType = collisionType,
            isFile = collision.isFile,
            canReplaceOrUpdate = canReplaceOrUpdate(collision, collisionType),
        )
    }

    /**
     * Checks whether the existing node can be replaced or updated. Uploading a file with an existing
     * name only replaces or versions the existing node if the user has full access to it, otherwise
     * the SDK silently creates a duplicated node with the same name.
     *
     * @param collision     [NameCollision] to resolve.
     * @param collisionType [NameCollisionType] of the collision.
     * @return True if the existing node can be replaced or updated, false otherwise.
     */
    private suspend fun canReplaceOrUpdate(
        collision: NameCollision,
        collisionType: NameCollisionType,
    ): Boolean {
        if (collisionType != NameCollisionType.UPLOAD || !collision.isFile) return true

        return runCatching { getNodeAccessPermission(NodeId(collision.collisionHandle)) }
            .onFailure { Timber.e(it, "Error getting the access permission") }
            .getOrNull()
            ?.hasFullAccessPermission() ?: true
    }

    /**
     * Gets the [NameCollisionType] of a collision.
     *
     * @param collision [NameCollision] to check, the current one by default.
     * @return The type of the collision.
     */
    private fun getCollisionType(
        collision: NameCollision? = currentCollision()?.nameCollision,
    ): NameCollisionType =
        when (collision) {
            is NodeNameCollision.Chat, is NodeNameCollision.FileLink -> {
                NameCollisionType.COPY
            }

            is NodeNameCollision.Default -> {
                when (collision.type) {
                    NodeNameCollisionType.MOVE -> NameCollisionType.MOVE
                    else -> NameCollisionType.COPY
                }
            }

            is FileNameCollision -> NameCollisionType.UPLOAD
            else -> NameCollisionType.COPY
        }

    /**
     * After having the option "Apply on the next conflicts" checked with both files and folders
     * pending, takes the current collision and every file behind it off the queue so the caller can
     * apply the same choice to all of them. The queue is left on the first folder, which is then
     * presented for a choice of its own.
     *
     * @return The file collisions taken off the queue, the current one first.
     */
    private fun proceedWithAllFiles(): List<NodeNameCollisionResult> = buildList {
        var current = currentCollision()
        while (current != null && current.nameCollision.isFile) {
            add(current)
            presentNextCollision()
            current = currentCollision()
        }
    }

    /**
     * After having the option "Apply on the next conflicts" checked, manages data to apply
     * the cancel action for all the pending collisions.
     */
    private fun cancelAll() {
        when {
            isFolderUploadContext -> {
                val resolved = resolvedCollisions + getAllPendingCollisions().map {
                    it.copy(choice = NameCollisionChoice.CANCEL)
                }
                progress.update { it.copy(resolvedCollisions = resolved) }
                setOutcome(NameCollisionOutcome.Resolved(resolved))
            }

            else -> {
                progress.update {
                    it.copy(pendingCollisions = emptyList(), currentCollision = null)
                }
                finishSkippedQueue()
            }
        }
    }

    /**
     * Records the user's [choice] for the current collision and moves the queue on to the next one.
     * Callers decide what a drained queue means for them, since a skip or an upload leaves the screen
     * with a dismiss while a copy or a movement raises a terminal outcome.
     *
     *  @param choice    Resolution type as [NameCollisionChoice].
     */
    private fun continueWithNext(choice: NameCollisionChoice) {
        if (isFolderUploadContext) {
            val resolved = (currentCollision() ?: return).copy(choice = choice)
            progress.update { it.copy(resolvedCollisions = it.resolvedCollisions + resolved) }

            if (pendingCollisions.isEmpty()) {
                setOutcome(NameCollisionOutcome.Resolved(resolvedCollisions))
                return
            }
        }
        presentNextCollision()
    }

    /**
     * Makes the first pending collision the current one, or clears the current one when nothing is
     * pending, leaving the queue drained for the caller to act on. The pending counts exclude the
     * first collision of each type, so the first folder to follow the files takes nothing off the
     * folder count.
     */
    private fun presentNextCollision() {
        val nextCollision = pendingCollisions.firstOrNull() ?: run {
            updateCurrentCollisionState(null)
            return
        }
        val isFile = nextCollision.nameCollision.isFile
        val isFirstFolder = !isFile && currentCollision()?.nameCollision?.isFile == true
        progress.update {
            it.copy(
                currentCollision = nextCollision,
                pendingCollisions = it.pendingCollisions.drop(1),
                pendingFileCollisions = if (isFile) it.pendingFileCollisions - 1 else it.pendingFileCollisions,
                pendingFolderCollisions = if (isFile || isFirstFolder) it.pendingFolderCollisions else it.pendingFolderCollisions - 1,
            )
        }
    }

    /**
     * Replaces, updates or merges an existing node depending on if the collision
     * is related to a file (replaces if file versioning disabled, updates if enabled)
     * or to a folder (merges) with which the current item has the collision. Applies the same
     * for the next ones if [applyOnNext].
     *
     * @param applyOnNext   True if should apply for the next file or folder collisions if any,
     *                      false otherwise.
     */
    fun replaceUpdateOrMerge(applyOnNext: Boolean) {
        if (currentCollision() == null) return
        proceedWithAction(applyOnNext = applyOnNext, rename = false)
    }

    /**
     * Dismisses the current collision and the next ones if [applyOnNext].
     *
     * @param applyOnNext   True if should dismiss the next file or folder collisions.
     */
    fun cancel(applyOnNext: Boolean) {
        if (currentCollision() == null) return
        deleteCacheFilesForPendingFileCollisions(applyOnNext)
        if (applyOnNext) rememberFileApplyToAllChoice(NameCollisionChoice.CANCEL)
        when {
            applyOnNext && hasFoldersBehindCurrentFile -> skipAllFiles()

            applyOnNext -> cancelAll()
            else -> {
                continueWithNext(NameCollisionChoice.CANCEL)
                if (isQueueDrained) finishSkippedQueue()
            }
        }
    }

    /**
     * A skip that drains the queue closes the screen without a result, unless a folder merge has
     * already copied or moved nodes in this session: those must still be reported.
     */
    private fun finishSkippedQueue() {
        if (progress.value.folderMerge == null) {
            setDismissEvent()
        } else {
            viewModelScope.launch { finishFolderMergeSession() }
        }
    }

    /**
     * Skips the current file and the pending ones, leaving the folders to be presented. In the folder
     * upload context the skipped files still have to be reported back to the caller with their choice.
     * If no folder is left to present, the screen is closed here, because no other path closes it.
     */
    private fun skipAllFiles() {
        val skipped = proceedWithAllFiles().map { it.copy(choice = NameCollisionChoice.CANCEL) }
        if (isFolderUploadContext) {
            progress.update { it.copy(resolvedCollisions = it.resolvedCollisions + skipped) }
        }
        if (isQueueDrained) {
            if (isFolderUploadContext) {
                setOutcome(NameCollisionOutcome.Resolved(resolvedCollisions))
            } else {
                setDismissEvent()
            }
        }
    }

    private fun deleteCacheFilesForPendingFileCollisions(applyOnNext: Boolean) {
        val pathsToDelete = buildList {
            add(currentCollision())
            if (applyOnNext) {
                addAll(pendingCollisions)
            }
        }.mapNotNull { (it?.nameCollision as? FileNameCollision)?.path }
        // Cache files must go even if the screen is left before this completes.
        applicationScope.launch {
            runCatching {
                deleteCacheFilesUseCase(pathsToDelete)
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    /**
     * Renames the current item and the next ones if [applyOnNext].
     *
     * @param applyOnNext   True if should rename the next collisions.
     */
    fun rename(applyOnNext: Boolean) {
        val renameName = currentCollision()?.nameCollision?.renameName ?: return
        progress.update { it.copy(renameNames = it.renameNames + renameName) }
        viewModelScope.launch {
            runCatching {
                updateNodeNameCollisionsResultUseCase(
                    pendingCollisions,
                    renameNames,
                    applyOnNext
                )
            }.onSuccess { (updatedCollisions, updatedRenameNames) ->
                progress.update {
                    it.copy(
                        pendingCollisions = updatedCollisions,
                        renameNames = updatedRenameNames,
                    )
                }
                proceedWithAction(applyOnNext = applyOnNext, rename = true)
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    /**
     * Proceeds with the user's choice for the current collision and, if [applyOnNext], for the
     * pending ones too. With both files and folders pending, "apply on next" only covers the files:
     * the folders are left for a choice of their own.
     */
    private fun proceedWithAction(applyOnNext: Boolean, rename: Boolean) {
        val collisionType = getCollisionType()
        if (applyOnNext) rememberFileApplyToAllChoice(choiceFor(rename))
        when {
            applyOnNext && hasFoldersBehindCurrentFile ->
                proceedWithAll(collisionType, proceedWithAllFiles(), rename)

            applyOnNext -> proceedWithAll(collisionType, getAllPendingCollisions(), rename)
            else -> proceedWithCurrent(collisionType, rename)
        }
    }

    private fun proceedWithCurrent(collisionType: NameCollisionType, rename: Boolean) {
        val current = listOfNotNull(currentCollision())
        if (collisionType != NameCollisionType.UPLOAD && current.any { isFolderMerge(it, rename) }) {
            mergeFolders(
                merges = current,
                others = emptyList(),
                collisionType = collisionType,
                rename = rename,
            )
            return
        }
        when (collisionType) {
            NameCollisionType.UPLOAD -> singleUpload(rename)
            NameCollisionType.MOVE -> move(current, rename, thenContinue = true)
            NameCollisionType.COPY -> copy(current, rename, thenContinue = true)
        }
    }

    private fun proceedWithAll(
        collisionType: NameCollisionType,
        collisions: List<NodeNameCollisionResult>,
        rename: Boolean,
    ) {
        if (collisionType != NameCollisionType.UPLOAD) {
            val (merges, others) = collisions.partition { isFolderMerge(it, rename) }
            if (merges.isNotEmpty()) {
                mergeFolders(
                    merges = merges,
                    others = others,
                    collisionType = collisionType,
                    rename = rename,
                )
                return
            }
        }
        when (collisionType) {
            NameCollisionType.UPLOAD -> upload(collisions, rename)
            NameCollisionType.MOVE -> move(collisions, rename, thenContinue = false)
            NameCollisionType.COPY -> copy(collisions, rename, thenContinue = false)
        }
    }

    private fun choiceFor(rename: Boolean) =
        if (rename) NameCollisionChoice.RENAME else NameCollisionChoice.REPLACE_UPDATE_MERGE

    /**
     * Takes every collision off the queue, the current one included, and returns them. Nothing is
     * left to present, so the queue is drained once the caller's action completes.
     */
    private fun getAllPendingCollisions(): List<NodeNameCollisionResult> {
        val allPendingCollisions = listOfNotNull(currentCollision()) + pendingCollisions
        progress.update { it.copy(currentCollision = null, pendingCollisions = emptyList()) }
        return allPendingCollisions
    }

    /**
     * Proceeds with the upload of the current collision.
     *
     * @param rename    True if should rename the file, false otherwise.
     */
    private fun singleUpload(rename: Boolean) {
        val choice = choiceFor(rename)

        if (currentCollision()?.nameCollision?.isFile == true) {
            progress.update { it.copy(uploadedFilesCount = it.uploadedFilesCount + 1) }
        }

        if (isFolderUploadContext) {
            continueWithNext(choice)
            return
        }

        val currentCollision = currentCollision() ?: return

        viewModelScope.launch {
            val parentId = currentCollision.nameCollision.parentHandle
            val path = (currentCollision.nameCollision as FileNameCollision).path.value
            val name = if (rename)
                currentCollision.nameCollision.renameName
            else
                currentCollision.nameCollision.name
            uploadFiles(
                mapOf(path to name),
                NodeId(parentId),
                choice
            )
        }
    }

    /**
     * Proceeds with the upload of the collisions list.
     *
     * @param list      List of collisions to upload.
     * @param rename    True if should rename the file, false otherwise.
     */
    private fun upload(
        list: List<NodeNameCollisionResult>,
        rename: Boolean,
    ) {
        val fileCount = list.count { it.nameCollision.isFile }
        progress.update { it.copy(uploadedFilesCount = it.uploadedFilesCount + fileCount) }

        if (isFolderUploadContext) {
            val choice = choiceFor(rename)
            val resolved = resolvedCollisions + list.map { it.copy(choice = choice) }
            progress.update { it.copy(resolvedCollisions = resolved) }

            if (isQueueDrained) {
                setOutcome(NameCollisionOutcome.Resolved(resolved))
            }
            return
        }

        viewModelScope.launch {
            val parentId = list.first().nameCollision.parentHandle
            val pathsAndNames = list
                .filter { it.nameCollision is FileNameCollision }
                .associate {
                    (it.nameCollision as FileNameCollision).path.value to
                            if (rename) it.nameCollision.renameName else it.nameCollision.name
                }
            uploadFiles(
                pathsAndNames = pathsAndNames,
                destinationId = NodeId(parentId),
                choice = null,
            )
        }
    }

    /**
     * Moves the nodes of [collisions]. After the current collision alone the next one is presented;
     * after a batch the queue is already positioned, so [thenContinue] is false.
     */
    private fun move(
        collisions: List<NodeNameCollisionResult>,
        rename: Boolean,
        thenContinue: Boolean,
    ) {
        val nodeCollisions = collisions.nodeCollisions()
        if (nodeCollisions.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                moveCollidedNodesUseCase(nodeCollisions, rename)
            }.onSuccess {
                recordSessionResult(it)
                if (thenContinue) continueWithNext(choiceFor(rename))
                setMovementResult(it, latestTargetHandle(nodeCollisions))
            }.onFailure {
                setOutcome(NameCollisionOutcome.Failed(it))
                Timber.w(it)
            }
        }
    }

    /**
     * Sets the movement result.
     *
     * @param movementResult    [MoveRequestResult.GeneralMovement] containing all the required info
     *                          about the movement.
     */
    private suspend fun setMovementResult(
        movementResult: MoveRequestResult.GeneralMovement,
        moveToHandle: Long,
    ) {
        if (moveToHandle != -1L)
            setMoveLatestPath(moveToHandle)
        // The outcome is only raised once the whole queue is resolved; the intermediate movements of a
        // sequential resolution simply advance to the next collision.
        if (!isQueueDrained) return
        if (progress.value.folderMerge != null) {
            finishFolderMergeSession()
            return
        }
        setOutcome(
            NameCollisionOutcome.ActionCompleted(
                NameCollisionActionResult(
                    message = nodeMoveRequestMessageMapper(movementResult),
                )
            )
        )
    }

    /**
     * Copies the nodes of [collisions]. After the current collision alone the next one is presented;
     * after a batch the queue is already positioned, so [thenContinue] is false.
     */
    private fun copy(
        collisions: List<NodeNameCollisionResult>,
        rename: Boolean,
        thenContinue: Boolean,
    ) {
        val nodeCollisions = collisions.nodeCollisions()
        if (nodeCollisions.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                copyCollidedNodesUseCase(nameCollisions = nodeCollisions, rename = rename)
            }.onSuccess {
                recordSessionResult(it)
                if (thenContinue) continueWithNext(choiceFor(rename))
                setCopyResult(
                    copyResult = it.toCopyRequestResult(),
                    copyToHandle = latestTargetHandle(nodeCollisions),
                )
            }.onFailure {
                setOutcome(NameCollisionOutcome.Failed(it))
                Timber.w(it)
            }
        }
    }

    private fun List<NodeNameCollisionResult>.nodeCollisions() =
        map { it.nameCollision }.filterIsInstance<NodeNameCollision>()

    /**
     * The folder to remember as the latest copy or move target. A nested collision of a folder merge
     * is in a folder below the destination that the user selected, so it is not used.
     */
    private fun latestTargetHandle(nodeCollisions: List<NodeNameCollision>): Long {
        val nestedHandles = progress.value.folderMerge?.nestedNodeHandles.orEmpty()
        return nodeCollisions.firstOrNull { it.nodeHandle !in nestedHandles }?.parentHandle ?: -1L
    }

    private fun recordSessionResult(result: MoveRequestResult) {
        progress.update { it.copy(sessionResult = it.sessionResult.plus(result)) }
    }

    /**
     * Remembers the choice that the user applied to all files, so that the file collisions found
     * later inside merged folders are resolved with it without a prompt.
     */
    private fun rememberFileApplyToAllChoice(choice: NameCollisionChoice) {
        if (currentCollision()?.nameCollision?.isFile != true) return
        progress.update { it.copy(fileApplyToAllChoice = choice) }
    }

    /**
     * True when [collision] is resolved by a folder merge in client code: a folder in the account
     * tree that is copied or moved without a new name onto a folder with the same name. A copy to the
     * origin is excluded, because the folder would merge with itself.
     */
    private fun isFolderMerge(collision: NodeNameCollisionResult, rename: Boolean): Boolean {
        val nameCollision = collision.nameCollision as? NodeNameCollision.Default ?: return false
        return progress.value.isFolderMergeEnabled
                && !rename
                && !isFolderUploadContext
                && !isCopyToOrigin
                && !nameCollision.isFile
                && collision.collisionFolderContent != null
                && nameCollision.nodeHandle != nameCollision.collisionHandle
                && nameCollision.type != NodeNameCollisionType.RESTORE
    }

    /**
     * Merges the folders of [merges] and copies or moves the other collisions of the same batch, then
     * presents the collisions found inside the merged folders before the rest of the queue.
     */
    private fun mergeFolders(
        merges: List<NodeNameCollisionResult>,
        others: List<NodeNameCollisionResult>,
        collisionType: NameCollisionType,
        rename: Boolean,
    ) {
        viewModelScope.launch {
            runCatching {
                transferCollisions(others.nodeCollisions(), collisionType, rename)
                val nestedCollisions = merges
                    .mapNotNull { it.nameCollision as? NodeNameCollision.Default }
                    .flatMap { mergeFolder(it) }
                queueNestedCollisions(nestedCollisions, collisionType)
                if (isQueueDrained) finishFolderMergeSession()
            }.onFailure {
                setOutcome(NameCollisionOutcome.Failed(it))
                Timber.w(it)
            }
        }
    }

    /**
     * Merges one source folder into the folder with the same name. A move is not done when a shared
     * folder is involved, because the merge would change who has access to the merged nodes.
     *
     * @return The name collisions inside the two folders that the user must resolve.
     */
    private suspend fun mergeFolder(
        collision: NodeNameCollision.Default,
    ): List<NodeNameCollision.Default> {
        val sourceId = NodeId(collision.nodeHandle)
        val destinationId = NodeId(collision.collisionHandle)
        val isMove = collision.type == NodeNameCollisionType.MOVE
        progress.update { it.copy(folderMerge = it.folderMerge ?: FolderMergeSession.Empty) }
        if (isMove && isFolderMergeBlockedUseCase(sourceId, destinationId)) {
            updateFolderMerge { it.copy(blockedFolderNames = it.blockedFolderNames + collision.name) }
            return emptyList()
        }
        val plan = getFolderMergePlanUseCase(sourceId, destinationId, collision.type)
        recordSessionResult(mergeCollidedFolderUseCase(plan, collision.type))
        updateFolderMerge {
            it.copy(
                mergedSourceFolders = if (isMove) {
                    it.mergedSourceFolders + plan.mergedSourceFolders
                } else {
                    it.mergedSourceFolders
                },
                nestedNodeHandles = it.nestedNodeHandles + plan.collisions.map { nested ->
                    nested.nodeHandle
                },
            )
        }
        if (isMove) {
            setMoveLatestPath(collision.parentHandle)
        } else {
            setCopyLatestPath(collision.parentHandle)
        }
        return plan.collisions
    }

    /**
     * Puts the nested collisions of a folder merge at the front of the queue, files first, and
     * presents the first one. The file collisions are resolved without a prompt when the user has
     * applied a file choice to all.
     */
    private suspend fun queueNestedCollisions(
        nestedCollisions: List<NodeNameCollision.Default>,
        collisionType: NameCollisionType,
    ) {
        val results = if (nestedCollisions.isEmpty()) {
            emptyList()
        } else {
            getNodeNameCollisionsResultUseCase(nestedCollisions.sortedBy { !it.isFile })
        }
        val (files, folders) = results.partition { it.nameCollision.isFile }
        val toPresent = when (val choice = progress.value.fileApplyToAllChoice) {
            null -> files + folders
            else -> {
                resolveWithChoice(files, choice, collisionType)
                folders
            }
        }
        val presentedFiles = toPresent.count { it.nameCollision.isFile }
        progress.update { state ->
            val queue = toPresent + state.pendingCollisions
            state.copy(
                currentCollision = queue.firstOrNull(),
                pendingCollisions = queue.drop(1),
                fileCollisionCount = state.fileCollisionCount + presentedFiles,
                folderCollisionCount = state.folderCollisionCount + toPresent.size - presentedFiles,
            ).withRecountedPendingCollisions()
        }
    }

    private suspend fun resolveWithChoice(
        files: List<NodeNameCollisionResult>,
        choice: NameCollisionChoice,
        collisionType: NameCollisionType,
    ) {
        when (choice) {
            NameCollisionChoice.CANCEL -> Unit
            NameCollisionChoice.REPLACE_UPDATE_MERGE ->
                transferCollisions(files.nodeCollisions(), collisionType, rename = false)

            NameCollisionChoice.RENAME -> {
                val (renamedFiles, updatedRenameNames) =
                    updateNodeNameCollisionsResultUseCase(files, renameNames, true)
                progress.update { it.copy(renameNames = updatedRenameNames) }
                transferCollisions(renamedFiles.nodeCollisions(), collisionType, rename = true)
            }
        }
    }

    private suspend fun transferCollisions(
        nodeCollisions: List<NodeNameCollision>,
        collisionType: NameCollisionType,
        rename: Boolean,
    ) {
        if (nodeCollisions.isEmpty()) return
        val result = if (collisionType == NameCollisionType.MOVE) {
            moveCollidedNodesUseCase(nodeCollisions, rename)
        } else {
            copyCollidedNodesUseCase(nameCollisions = nodeCollisions, rename = rename)
        }
        recordSessionResult(result)
    }

    /**
     * Raises the outcome of a session that merged folders. The merged source folders of a move that
     * are now empty go to the rubbish bin first. The message counts every node that the session
     * copied or moved, because a merged folder itself is not copied or moved.
     */
    private suspend fun finishFolderMergeSession() {
        val folderMerge = progress.value.folderMerge ?: return
        if (folderMerge.mergedSourceFolders.isNotEmpty()) {
            // The merge has already moved the nodes, so the clean-up must complete even if the
            // screen is closed.
            withContext(NonCancellable) {
                removeEmptyMergedFoldersUseCase(folderMerge.mergedSourceFolders)
            }
        }
        val sessionResult = progress.value.sessionResult?.takeIf { it.count > 0 }
        val resultMessage = when (sessionResult) {
            null -> null
            is MoveRequestResult.Copy -> copyRequestMessageMapper(sessionResult.toCopyRequestResult())
            else -> nodeMoveRequestMessageMapper(sessionResult)
        }
        val message = listOfNotNull(
            resultMessage,
            folderMergeBlockedMessageMapper(folderMerge.blockedFolderNames),
        ).joinToString(separator = "\n").ifEmpty { null }
        setOutcome(NameCollisionOutcome.ActionCompleted(NameCollisionActionResult(message = message)))
    }

    private fun updateFolderMerge(transform: (FolderMergeSession) -> FolderMergeSession) {
        progress.update {
            it.copy(folderMerge = transform(it.folderMerge ?: FolderMergeSession.Empty))
        }
    }

    /**
     * Sets the copy result.
     *
     * @param copyResult    [CopyRequestResult] containing all the required info about the copy.
     */
    private suspend fun setCopyResult(copyResult: CopyRequestResult, copyToHandle: Long) {
        if (copyToHandle != -1L)
            setCopyLatestPath(copyToHandle)
        // The outcome is only raised once the whole queue is resolved; the intermediate copies of a
        // sequential resolution simply advance to the next collision.
        if (!isQueueDrained) return
        if (progress.value.folderMerge != null) {
            finishFolderMergeSession()
            return
        }
        setOutcome(
            NameCollisionOutcome.ActionCompleted(
                NameCollisionActionResult(
                    message = copyRequestMessageMapper(copyResult),
                )
            )
        )
    }

    /**
     * Set last used path of copy as target path for next copy
     */
    private fun setCopyLatestPath(path: Long) {
        viewModelScope.launch {
            runCatching { setCopyLatestTargetPathUseCase(path) }
                .onFailure { Timber.e(it) }
        }
    }

    /**
     * Set last used path of move as target path for next move
     */
    private fun setMoveLatestPath(path: Long) {
        viewModelScope.launch {
            runCatching { setMoveLatestTargetPathUseCase(path) }
                .onFailure { Timber.e(it) }
        }
    }

    private fun uploadFiles(
        pathsAndNames: Map<String, String?>,
        destinationId: NodeId,
        choice: NameCollisionChoice?,
    ) {
        progress.update { state ->
            state.copy(
                uploadEvent = triggered(
                    TransferTriggerEvent.StartUpload.CollidedFiles(
                        pathsAndNames = pathsAndNames,
                        destinationId = destinationId,
                        collisionChoice = choice,
                        pitagTrigger = pitagTrigger,
                    )
                )
            )
        }
    }

    /**
     * Consumes the upload event.
     */
    fun consumeUploadEvent() {
        with(progress.value.uploadEvent) {
            if (this is StateEventWithContentTriggered) {
                // A batch upload carries no choice to advance by: it already took its files off the
                // queue, leaving any folders behind them to be presented for a choice of their own.
                content.collisionChoice?.let { continueWithNext(it) }
                if (isQueueDrained) setDismissEvent()
                progress.update { state -> state.copy(uploadEvent = consumed()) }
            }
        }
    }

    private fun setOutcome(outcome: NameCollisionOutcome) {
        progress.update { it.copy(outcome = triggered(outcome)) }
    }

    /**
     * Consumes the outcome event.
     */
    fun consumeOutcome() {
        progress.update { it.copy(outcome = consumed()) }
    }

    private fun setDismissEvent() {
        progress.update { it.copy(dismissEvent = triggered) }
    }

    /**
     * Consumes the dismiss event.
     */
    fun consumeDismissEvent() {
        progress.update { it.copy(dismissEvent = consumed) }
    }

    /**
     * @property fileCollisionCount Number of file collisions in the session. It grows when the
     *                              collisions inside merged folders are queued.
     * @property folderCollisionCount Number of folder collisions in the session.
     * @property fileApplyToAllChoice The choice that the user applied to all files, if any.
     * @property sessionResult What every copy, move and folder merge of the session transferred.
     * @property folderMerge Data of the folder merges of the session, null until the first one.
     */
    private data class CollisionProgress(
        val currentCollision: NodeNameCollisionResult?,
        val isCopyToOrigin: Boolean,
        val fileCollisionCount: Int,
        val folderCollisionCount: Int,
        val pendingFileCollisions: Int,
        val pendingFolderCollisions: Int,
        val pendingCollisions: List<NodeNameCollisionResult>,
        val resolvedCollisions: List<NodeNameCollisionResult>,
        val renameNames: List<String>,
        val uploadedFilesCount: Int,
        val uploadEvent: StateEventWithContent<TransferTriggerEvent.StartUpload.CollidedFiles>,
        val outcome: StateEventWithContent<NameCollisionOutcome>,
        val dismissEvent: StateEvent,
        val isFolderMergeEnabled: Boolean,
        val fileApplyToAllChoice: NameCollisionChoice?,
        val sessionResult: MoveRequestResult?,
        val folderMerge: FolderMergeSession?,
    ) {
        /**
         * Counts the pending collisions of each type with the rule of the initial load: while a file
         * is presented, the first pending folder is not counted, because presenting it does not
         * decrement the folder count.
         */
        fun withRecountedPendingCollisions(): CollisionProgress {
            val files = pendingCollisions.count { it.nameCollision.isFile }
            val folders = pendingCollisions.size - files
            val isCurrentFile = currentCollision?.nameCollision?.isFile == true
            return copy(
                pendingFileCollisions = files,
                pendingFolderCollisions = if (isCurrentFile && folders > 0) folders - 1 else folders,
            )
        }
    }

    /**
     * @property mergedSourceFolders Source folders that a move merged, to remove when they are empty.
     * @property blockedFolderNames Folders that were not moved, because a shared folder is involved.
     * @property nestedNodeHandles Nodes of the collisions found inside the merged folders.
     */
    private data class FolderMergeSession(
        val mergedSourceFolders: List<NodeId>,
        val blockedFolderNames: List<String>,
        val nestedNodeHandles: Set<Long>,
    ) {
        companion object {
            val Empty = FolderMergeSession(emptyList(), emptyList(), emptySet())
        }
    }

    /**
     * Adds [other] to this total. The total keeps the type of [other], so that the message mapper
     * matches the operation.
     */
    private fun MoveRequestResult?.plus(other: MoveRequestResult): MoveRequestResult {
        val count = (this?.count ?: 0) + other.count
        val errorCount = (this?.errorCount ?: 0) + other.errorCount
        return when (other) {
            is MoveRequestResult.Copy -> MoveRequestResult.Copy(count, errorCount)
            else -> MoveRequestResult.GeneralMovement(count, errorCount)
        }
    }

    /**
     * Factory to create a [NameCollisionViewModel] with the collision(s) to resolve.
     */
    @AssistedFactory
    interface Factory {
        /**
         * @param args The [NameCollisionArgs] describing the collision(s) and launch context.
         */
        fun create(args: NameCollisionArgs): NameCollisionViewModel
    }
}
