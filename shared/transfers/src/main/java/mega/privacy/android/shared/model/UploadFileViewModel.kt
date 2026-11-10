package mega.privacy.android.shared.transfers.model

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.document.DocumentEntity
import mega.privacy.android.domain.entity.document.toDocumentEntity
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.usecase.GetRootNodeUseCase
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import mega.privacy.android.domain.usecase.file.CheckFileNameCollisionsUseCase
import mega.privacy.android.domain.usecase.file.FilePrepareUseCase
import mega.privacy.android.domain.usecase.transfers.overquota.MonitorStorageOverQuotaUseCase
import timber.log.Timber
import java.io.File
import javax.inject.Inject

@HiltViewModel
class UploadFileViewModel @Inject constructor(
    private val filePrepareUseCase: FilePrepareUseCase,
    private val monitorStorageStateEventUseCase: MonitorStorageStateEventUseCase,
    private val checkFileNameCollisionsUseCase: CheckFileNameCollisionsUseCase,
    private val getRootNodeUseCase: GetRootNodeUseCase,
    private val monitorStorageOverQuotaUseCase: MonitorStorageOverQuotaUseCase,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {
    private val _uiState = MutableStateFlow(UploadFileUiState())
    val uiState = _uiState.asStateFlow()

    /**
     * Proceed the given list of URIs for upload under the specified parent node,
     * handling storage quotas and file name collisions, and triggering appropriate UI events.
     *
     * @param uris List of [Uri] files to be uploaded.
     * @param parentNodeId [NodeId] for the parent folder node where files will be uploaded. If invalid, falls back to root node.
     * @param pitagTrigger [PitagTrigger] to indicate whether to trigger PiTAG for this upload.
     */
    fun proceedUris(uris: List<Uri>, parentNodeId: NodeId, pitagTrigger: PitagTrigger) {
        viewModelScope.launch {
            if (isInPayWall()) return@launch
            _uiState.update { it.copy(isProcessing = true) }
            runCatching {
                val entities = prepareUris(uris) ?: return@launch
                uploadDocuments(entities, parentNodeId, pitagTrigger)
            }.onFailure(::onUploadFailure)
        }
    }

    /**
     * Resolves shared [uris] into uploadable documents. File preparation drops uris that cannot
     * be read and uris pointing into the app's private storage, so every upload of shared uris
     * must go through here.
     *
     * @return the prepared documents, or null after surfacing an error when none could be prepared
     */
    private suspend fun prepareUris(uris: List<Uri>): List<DocumentEntity>? {
        val entities = filePrepareUseCase(uris.map { UriPath(it.toString()) })
        // Uris can become unreadable between selection and upload confirmation
        // (deleted files, expired permission grants); surface an error instead
        // of finishing silently with the UI locked in the processing state.
        if (entities.isEmpty()) {
            _uiState.update {
                it.copy(
                    isProcessing = false,
                    uploadErrorEvent = triggered(
                        IllegalStateException("None of the uris could be prepared for upload")
                    ),
                )
            }
            return null
        }
        return entities
    }

    /**
     * Proceed documents the app created itself for upload under the specified parent node,
     * handling storage quotas and file name collisions like [proceedUris]. Unlike shared uris,
     * these do not go through file preparation, which rejects files inside the app's private
     * storage.
     *
     * @param documents [DocumentEntity] list describing the files to be uploaded.
     * @param parentNodeId [NodeId] for the parent folder node where files will be uploaded. If invalid, falls back to root node.
     * @param pitagTrigger [PitagTrigger] to indicate whether to trigger PiTAG for this upload.
     */
    fun proceedDocuments(
        documents: List<DocumentEntity>,
        parentNodeId: NodeId,
        pitagTrigger: PitagTrigger,
    ) {
        viewModelScope.launch {
            if (isInPayWall()) return@launch
            _uiState.update { it.copy(isProcessing = true) }
            runCatching { uploadDocuments(documents, parentNodeId, pitagTrigger) }
                .onFailure(::onUploadFailure)
        }
    }

    /**
     * Proceed files and folders that the app created itself, given by absolute path, like
     * [proceedDocuments]. A folder uploads with its content, so it keeps its structure. The paths
     * do not go through file preparation, which rejects files inside the app's private storage, so
     * callers must pass only paths that the app created.
     *
     * @param localPaths Absolute paths of the files and folders to upload. Paths that do not exist
     * are left out, and the upload fails when none exists.
     * @param parentNodeId [NodeId] for the parent folder node where files will be uploaded. If invalid, falls back to root node.
     * @param pitagTrigger [PitagTrigger] to indicate whether to trigger PiTAG for this upload.
     */
    fun proceedLocalPaths(
        localPaths: List<String>,
        parentNodeId: NodeId,
        pitagTrigger: PitagTrigger,
    ) {
        viewModelScope.launch {
            if (isInPayWall()) return@launch
            _uiState.update { it.copy(isProcessing = true) }
            runCatching {
                val documents = withContext(ioDispatcher) {
                    localPaths.map(::File).filter(File::exists).map { it.toDocumentEntity() }
                }
                check(documents.isNotEmpty()) { "None of the local paths exist" }
                uploadDocuments(documents, parentNodeId, pitagTrigger)
            }.onFailure(::onUploadFailure)
        }
    }

    private suspend fun uploadDocuments(
        entities: List<DocumentEntity>,
        parentNodeId: NodeId,
        pitagTrigger: PitagTrigger,
    ) {
        val parentOrRootNodeId = if (parentNodeId.longValue != -1L) parentNodeId
        else getRootNodeUseCase()?.id ?: NodeId(-1L)
        val collisions = checkFileNameCollisionsUseCase(
            files = entities,
            parentNodeId = parentOrRootNodeId,
            pitagTrigger = pitagTrigger,
        )
        // resolve name collisions and keep uploading files without collisions
        if (collisions.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    nameCollisionEvent = triggered(collisions)
                )
            }
        }
        val collidedPaths = collisions.mapTo(mutableSetOf()) { it.path.value }
        val noCollisionPaths = entities.filter {
            collidedPaths.contains(it.uri.value).not()
        }
        if (noCollisionPaths.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    startUploadEvent = triggered(
                        TransferTriggerEvent.StartUpload.Files(
                            pathsAndNames = noCollisionPaths.associate { entity -> entity.uri.value to null },
                            destinationId = parentOrRootNodeId,
                            pitagTrigger = pitagTrigger,
                        )
                    )
                )
            }
        }
    }

    private fun onUploadFailure(e: Throwable) {
        _uiState.update {
            it.copy(
                isProcessing = false,
                uploadErrorEvent = triggered(e)
            )
        }
        Timber.e(e)
    }

    /**
     * Emits a single [TransferTriggerEvent.StartChatUpload.Files] addressed at every chat in
     * [chatIds] for the upstream transfer handler, carrying only the uris that file preparation
     * accepts. Short-circuits with [overQuotaEvent] when the account is in [StorageState.PayWall],
     * and with [storageOverQuotaEvent] when the storage is over quota.
     */
    fun attachFilesToChat(uris: List<Uri>, chatIds: List<Long>, pitagTrigger: PitagTrigger) {
        viewModelScope.launch {
            if (isInPayWall()) return@launch
            if (isStorageOverQuota()) {
                _uiState.update { it.copy(storageOverQuotaEvent = triggered) }
                return@launch
            }
            _uiState.update { it.copy(isProcessing = true) }
            runCatching {
                val entities = prepareUris(uris) ?: return@launch
                _uiState.update {
                    it.copy(
                        startUploadEvent = triggered(
                            TransferTriggerEvent.StartChatUpload.Files(
                                chatIds = chatIds,
                                uris = entities.map { entity -> entity.uri },
                                pitagTrigger = pitagTrigger,
                            )
                        )
                    )
                }
            }.onFailure(::onUploadFailure)
        }
    }

    private fun isInPayWall(): Boolean {
        val state = runCatching {
            monitorStorageStateEventUseCase().value.storageState
        }.getOrNull()

        return if (state == StorageState.PayWall) {
            _uiState.update { it.copy(overQuotaEvent = triggered) }
            true
        } else {
            false
        }
    }

    private suspend fun isStorageOverQuota(): Boolean =
        runCatching { monitorStorageOverQuotaUseCase().first() }
            .onFailure { Timber.e(it) }
            .getOrDefault(false)

    fun onConsumeOverQuotaEvent() {
        _uiState.update { it.copy(overQuotaEvent = consumed) }
    }

    fun onConsumeStorageOverQuotaEvent() {
        _uiState.update { it.copy(storageOverQuotaEvent = consumed) }
    }

    fun onConsumeNameCollisionEvent() {
        _uiState.update { it.copy(nameCollisionEvent = consumed()) }
    }

    fun onConsumeStartUploadEvent() {
        _uiState.update { it.copy(startUploadEvent = consumed()) }
    }

    fun onConsumeUploadErrorEvent() {
        _uiState.update { it.copy(uploadErrorEvent = consumed()) }
    }
}

