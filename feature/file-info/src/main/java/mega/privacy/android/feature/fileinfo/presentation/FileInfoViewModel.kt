package mega.privacy.android.feature.fileinfo.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.formatter.mapper.DurationInSecondsTextMapper
import mega.privacy.android.core.nodecomponents.mapper.NodeDestinationMapper
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailData
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailRequest
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailUriRequest
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.entity.toDuration
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.GetAddressFromCoordinatesUseCase
import mega.privacy.android.domain.usecase.GetFolderTreeInfo
import mega.privacy.android.domain.usecase.GetImageNodeByIdUseCase
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.filenode.GetNodeVersionsByHandleUseCase
import mega.privacy.android.domain.usecase.GetNodePathByIdUseCase
import mega.privacy.android.domain.usecase.node.GetAudioMetadataUseCase
import mega.privacy.android.domain.usecase.node.GetNodeLocationByIdUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInBackupsUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInRubbishBinUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.node.SetNodeDescriptionUseCase
import mega.privacy.android.domain.usecase.shares.GetContactItemFromInShareFolder
import mega.privacy.android.domain.usecase.shares.GetNodeAccessPermission
import mega.privacy.android.domain.usecase.shares.GetNodeOutSharesUseCase
import mega.privacy.android.domain.usecase.thumbnailpreview.GetPreviewUseCase
import mega.privacy.android.feature.fileinfo.presentation.model.Coordinates
import mega.privacy.android.feature.fileinfo.presentation.model.FileInfoUiState
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.contact.extension.displayName
import mega.privacy.android.shared.nodes.extension.getIcon
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import mega.privacy.android.shared.nodes.mapper.FileTypeNameMapper
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.NodeInfoDescriptionAddedMessageDisplayedEvent
import mega.privacy.mobile.analytics.event.NodeInfoDescriptionUpdatedMessageDisplayedEvent
import timber.log.Timber

@HiltViewModel(assistedFactory = FileInfoViewModel.Factory::class)
internal class FileInfoViewModel @AssistedInject constructor(
    private val getNodeByIdUseCase: GetNodeByIdUseCase,
    private val monitorNodeUpdatesUseCase: MonitorNodeUpdatesUseCase,
    private val isNodeInRubbishBinUseCase: IsNodeInRubbishBinUseCase,
    private val isNodeInBackupsUseCase: IsNodeInBackupsUseCase,
    private val getNodeAccessPermission: GetNodeAccessPermission,
    private val fileTypeIconMapper: FileTypeIconMapper,
    private val fileTypeNameMapper: FileTypeNameMapper,
    private val getNodePathByIdUseCase: GetNodePathByIdUseCase,
    private val getNodeLocationByIdUseCase: GetNodeLocationByIdUseCase,
    private val getImageNodeByIdUseCase: GetImageNodeByIdUseCase,
    private val getAddressFromCoordinatesUseCase: GetAddressFromCoordinatesUseCase,
    private val setNodeDescriptionUseCase: SetNodeDescriptionUseCase,
    private val getNodeOutSharesUseCase: GetNodeOutSharesUseCase,
    private val getContactItemFromInShareFolder: GetContactItemFromInShareFolder,
    private val getFolderTreeInfo: GetFolderTreeInfo,
    private val getPreviewUseCase: GetPreviewUseCase,
    private val getAudioMetadataUseCase: GetAudioMetadataUseCase,
    private val durationInSecondsTextMapper: DurationInSecondsTextMapper,
    private val nodeDestinationMapper: NodeDestinationMapper,
    private val snackbarEventQueue: SnackbarEventQueue,
    private val getNodeVersionsByHandleUseCase: GetNodeVersionsByHandleUseCase,
    @Assisted private val nodeHandle: Long,
) : ViewModel() {

    private val nodeId = NodeId(nodeHandle)

    /**
     * The ids of the previous versions of the file, so that [monitorNodeUpdates] can reload the
     * version count when one of them is removed.
     */
    private var previousVersionIds: Set<NodeId> = emptySet()

    private val _uiState = MutableStateFlow(FileInfoUiState())
    val uiState: StateFlow<FileInfoUiState> = _uiState.asStateFlow()

    private var audioMetadataJob: Job? = null

    init {
        loadNodeInfo()
        loadLocation()
        loadMapLocation()
        loadSharedContacts()
        monitorNodeUpdates()
    }

    private fun loadNodeInfo() {
        viewModelScope.launch {
            val node = runCatching { getNodeByIdUseCase(nodeId) }
                .onFailure { Timber.e(it, "Failed to load node $nodeHandle") }
                .getOrNull()

            if (node == null) {
                // TODO handle error state
                _uiState.update { it.copy(isLoading = false) }
                return@launch
            }

            val accessPermissionDeferred = async {
                runCatching { getNodeAccessPermission(nodeId) }
                    .getOrNull() ?: AccessPermission.UNKNOWN
            }
            val isInRubbishDeferred = async {
                runCatching { isNodeInRubbishBinUseCase(nodeId) }.getOrDefault(false)
            }
            val isInBackupsDeferred = async {
                runCatching { isNodeInBackupsUseCase(nodeHandle) }.getOrDefault(false)
            }
            val ownerDeferred = async {
                (node as? TypedFolderNode)?.let { folder ->
                    runCatching { getContactItemFromInShareFolder(folder, skipCache = false) }
                        .onFailure { Timber.e(it, "Failed to load in-share owner for $nodeHandle") }
                        .getOrNull()
                }
            }

            val accessPermission = accessPermissionDeferred.await()
            val isInRubbish = isInRubbishDeferred.await()
            val isInBackups = isInBackupsDeferred.await()
            val owner = ownerDeferred.await()

            val isFile: Boolean
            val sizeInBytes: Long
            val modificationTime: Long?
            val fileTypeName: LocalizedText?
            val thumbnailData: ThumbnailData?
            val durationText: String?
            val isMediaFile: Boolean
            when (node) {
                is TypedFileNode -> {
                    isFile = true
                    sizeInBytes = node.size
                    modificationTime = node.modificationTime
                    fileTypeName = fileTypeNameMapper(node.type.extension)
                    thumbnailData = ThumbnailRequest(nodeId)
                    durationText = node.type.toDuration()
                        ?.let(durationInSecondsTextMapper::invoke)
                    isMediaFile = node.type is ImageFileTypeInfo || node.type is VideoFileTypeInfo
                }

                else -> {
                    isFile = false
                    sizeInBytes = 0L
                    modificationTime = null
                    fileTypeName = null
                    thumbnailData = null
                    durationText = null
                    isMediaFile = false
                }
            }

            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    title = node.name,
                    isFile = isFile,
                    iconRes = node.getIcon(fileTypeIconMapper),
                    thumbnailData = thumbnailData,
                    durationText = durationText?.takeIf { it.isNotBlank() },
                    fileTypeName = fileTypeName,
                    sizeInBytes = sizeInBytes,
                    creationTime = node.creationTime,
                    modificationTime = modificationTime,
                    descriptionText = node.description.orEmpty(),
                    tags = node.tags.orEmpty(),
                    isTakenDown = node.isTakenDown,
                    versionCount = node.versionCount,
                    accessPermission = accessPermission,
                    isNodeInRubbish = isInRubbish,
                    isNodeInBackups = isInBackups,
                    isMediaFile = isMediaFile,
                    ownerName = owner?.displayName(),
                    ownerEmail = owner?.email,
                )
            }

            loadFolderStats(node)
            loadPreview(node)
            loadAudioMetadata(node)
            loadPreviousVersionIds(node)
        }
    }

    private suspend fun loadPreviousVersionIds(node: TypedNode) {
        previousVersionIds = if (node is TypedFileNode) {
            runCatching { getNodeVersionsByHandleUseCase(nodeId) }
                .onFailure { Timber.e(it, "Failed to load the versions of $nodeHandle") }
                .getOrNull()
                .orEmpty()
                .map { it.id }
                .filterNot { it == nodeId }
                .toSet()
        } else {
            emptySet()
        }
    }

    /**
     * Upgrades the header image from the low-res thumbnail to the full-resolution preview for image
     * and video nodes. Runs as a separate launch (preview fetch can hit the server) so the header
     * shows the thumbnail/icon first and swaps to the preview when ready. Reuses the node from
     * [loadNodeInfo].
     */
    private fun loadPreview(node: TypedNode) {
        val type = (node as? TypedFileNode)?.type
        if (type !is ImageFileTypeInfo && type !is VideoFileTypeInfo) return
        viewModelScope.launch {
            runCatching { getPreviewUseCase(node) }
                .onSuccess { previewFile ->
                    if (previewFile != null) {
                        _uiState.update {
                            it.copy(thumbnailData = ThumbnailUriRequest(UriPath.fromFile(previewFile)))
                        }
                    }
                }
                .onFailure { Timber.e(it, "Failed to load preview for $nodeHandle") }
        }
    }

    // Read once: loadNodeInfo runs again on every node update, and a cloud file is read over the network.
    private fun loadAudioMetadata(node: TypedNode) {
        if ((node as? TypedFileNode)?.type !is AudioFileTypeInfo || audioMetadataJob != null) return
        audioMetadataJob = viewModelScope.launch {
            runCatching { getAudioMetadataUseCase(node) }
                .onSuccess { metadata -> _uiState.update { it.copy(audioMetadata = metadata) } }
                .onFailure { Timber.e(it, "Failed to load audio metadata for $nodeHandle") }
        }
    }

    private fun loadLocation() {
        viewModelScope.launch {
            val pathDeferred = async {
                runCatching { getNodePathByIdUseCase(nodeId) }
                    .onFailure { Timber.e(it, "Failed to load path for $nodeHandle") }
                    .getOrNull()
            }
            val nodeLocation = runCatching { getNodeLocationByIdUseCase(nodeId) }
                .onFailure { Timber.e(it, "Failed to load location for $nodeHandle") }
                .getOrNull()

            val sourceType = nodeLocation?.nodeSourceType
            val folders = pathDeferred.await()
                ?.trim('/')
                ?.split('/')
                ?.dropLast(1) // the node's own name
                .orEmpty()
                .let { segments ->
                    when (sourceType) {
                        // Incoming-share paths prefix the share root with the owner "email:".
                        NodeSourceType.INCOMING_SHARES -> segments.stripOwnerEmailPrefix()
                        // Rubbish-bin paths start with the SDK "//bin" root marker, which the
                        // localized "Rubbish bin" root label already represents.
                        NodeSourceType.RUBBISH_BIN -> segments.stripRubbishBinRoot()
                        else -> segments
                    }
                }
                .filter { it.isNotBlank() }
            val destinations = nodeLocation?.let {
                runCatching { nodeDestinationMapper(it) }.getOrNull()
            }

            _uiState.update {
                it.copy(
                    nodeSourceType = sourceType,
                    locationFolders = folders,
                    locationDestinations = destinations,
                )
            }
        }
    }

    private fun loadMapLocation() {
        viewModelScope.launch {
            val coordinates = runCatching { getImageNodeByIdUseCase(nodeId) }
                .onFailure { Timber.e(it, "Failed to load image node for $nodeHandle") }
                .getOrNull()
                ?.let { Coordinates.createOrNull(latitude = it.latitude, longitude = it.longitude) }
            _uiState.update { it.copy(coordinates = coordinates) }

            val caption = coordinates?.let {
                runCatching { getAddressFromCoordinatesUseCase(it.latitude, it.longitude) }
                    .onFailure { e -> Timber.e(e, "Failed to resolve address for $nodeHandle") }
                    .getOrNull()
            }

            _uiState.update { it.copy(locationCaption = caption) }
        }
    }

    private fun loadSharedContacts() {
        viewModelScope.launch {
            val count = runCatching { getNodeOutSharesUseCase(nodeId) }
                .onFailure { Timber.e(it, "Failed to load out-shares for $nodeHandle") }
                .getOrNull()
                ?.size ?: 0
            _uiState.update { it.copy(sharedContactCount = count) }
        }
    }

    /**
     * Loads the folder stats (total size, contained file/sub-folder counts, and versioned-file
     * count + current/previous version sizes). Runs separately from the main info emission because
     * the folder-tree traversal can be slow, so the rest of the screen shows first and the folder
     * size, content subtitle, and version rows populate when ready. Reuses the node from
     * [loadNodeInfo] to avoid an extra fetch.
     */
    private fun loadFolderStats(node: TypedNode) {
        val folder = node as? TypedFolderNode ?: return
        viewModelScope.launch {
            runCatching { getFolderTreeInfo(folder) }
                .onSuccess { info ->
                    _uiState.update {
                        it.copy(
                            sizeInBytes = info.totalCurrentSizeInBytes,
                            numberOfFiles = info.numberOfFiles,
                            numberOfFolders = info.numberOfFolders,
                            numberOfVersions = info.numberOfVersions,
                            currentVersionsSizeInBytes = info.totalCurrentSizeInBytes,
                            previousVersionsSizeInBytes = info.sizeOfPreviousVersionsInBytes,
                        )
                    }
                }
                .onFailure { Timber.e(it, "Failed to load folder tree info for $nodeHandle") }
        }
    }

    private fun monitorNodeUpdates() {
        monitorNodeUpdatesUseCase()
            .filter { it.affectsNode() }
            .catch { Timber.e(it, "Error monitoring node updates for $nodeHandle") }
            .onEach {
                loadNodeInfo()
                loadLocation()
                loadMapLocation()
                loadSharedContacts()
            }
            .launchIn(viewModelScope)
    }

    /**
     * True when the update changes the node, or removes a previous version of it. The SDK does
     * not always send an update for the current version when its previous versions are deleted,
     * so the version count must also be loaded again when a previous version is removed.
     */
    private fun NodeUpdate.affectsNode() = changes.any { (node, nodeChanges) ->
        node.id == nodeId ||
                (node.id in previousVersionIds && NodeChanges.Remove in nodeChanges)
    }

    private fun List<String>.stripOwnerEmailPrefix(): List<String> {
        val firstSegment = firstOrNull() ?: return this
        return listOf(firstSegment.substringAfter(':', missingDelimiterValue = firstSegment)) +
                drop(1)
    }

    private fun List<String>.stripRubbishBinRoot(): List<String> =
        if (firstOrNull() == RUBBISH_BIN_PATH_ROOT) drop(1) else this

    /**
     * Creates, updates, or clears (empty string) the node description. The change is reflected back
     * in state through [monitorNodeUpdates]; a confirmation snackbar is queued on success.
     */
    fun updateDescription(description: String) {
        viewModelScope.launch {
            val previousDescription = _uiState.value.descriptionText
            runCatching { setNodeDescriptionUseCase(nodeId, description) }
                .onSuccess {
                    when {
                        previousDescription.isEmpty() && description.isNotEmpty() -> {
                            Analytics.tracker.trackEvent(
                                NodeInfoDescriptionAddedMessageDisplayedEvent
                            )
                            snackbarEventQueue.queueMessage(
                                sharedR.string.file_info_information_snackbar_description_added
                            )
                        }

                        previousDescription.isNotEmpty() -> {
                            Analytics.tracker.trackEvent(
                                NodeInfoDescriptionUpdatedMessageDisplayedEvent
                            )
                            snackbarEventQueue.queueMessage(
                                sharedR.string.file_info_information_snackbar_description_updated
                            )
                        }
                    }
                }
                .onFailure { Timber.e(it, "Failed to update description for $nodeHandle") }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(nodeHandle: Long): FileInfoViewModel
    }
}

// The MEGA SDK reports rubbish-bin paths under the "//bin" root marker.
private const val RUBBISH_BIN_PATH_ROOT = "bin"
