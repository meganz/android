package mega.privacy.android.core.nodecomponents.action

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.navigation3.runtime.NavKey
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import mega.privacy.android.core.nodecomponents.mapper.FileNodeContentToNavKeyMapper
import mega.privacy.android.core.nodecomponents.mapper.NodeContentUriIntentMapper
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.ZipFileTypeInfo
import mega.privacy.android.domain.entity.node.FileNodeContent
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.zipbrowser.RemoteZipArchiveSource
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.node.GetFileNodeContentForFileNodeUseCase
import mega.privacy.android.domain.usecase.zipbrowser.PrepareRemoteZipArchiveUseCase
import timber.log.Timber
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds

/**
 * Simplified view model for handling node actions
 * Contains only the use cases needed for HandleNodeAction
 */
@HiltViewModel
class NodeActionHandlerViewModel @Inject constructor(
    private val getFileNodeContentForFileNodeUseCase: GetFileNodeContentForFileNodeUseCase,
    private val nodeContentUriIntentMapper: NodeContentUriIntentMapper,
    private val fileNodeContentToNavKeyMapper: FileNodeContentToNavKeyMapper,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val prepareRemoteZipArchiveUseCase: PrepareRemoteZipArchiveUseCase,
) : ViewModel() {

    private val _isPreparingRemoteZip = MutableStateFlow(false)

    /**
     * True while a cloud zip file is read before its browser opens
     */
    val isPreparingRemoteZip: StateFlow<Boolean> = _isPreparingRemoteZip.asStateFlow()

    /**
     * Handle file node clicked
     * Determines the type of content and returns appropriate FileNodeContent
     *
     * @param fileNode The file node to handle
     * @param isLinkNode Whether the node belongs to a public link (folder/file link).
     *                   When true, content URI is resolved using the folder link API.
     * @return [FileNodeContent] representing the type of content
     */
    suspend fun handleFileNodeClicked(
        fileNode: TypedFileNode,
        isLinkNode: Boolean = false,
    ): FileNodeContent = getFileNodeContentForFileNodeUseCase(fileNode, isLinkNode)

    /**
     * Prepare a cloud zip file so that the zip browser can read it without a download
     *
     * @param fileNode The file node that was tapped
     * @param nodeSourceData The source of the node
     * @return [RemoteZipPreparation.Ready] with the prepared zip file.
     * [RemoteZipPreparation.Download] when the file must download as before: a flag is off, the
     * file is not a zip file, the file belongs to a file link, or the cloud could not be read.
     * [RemoteZipPreparation.Failed] when a download cannot open the file either.
     */
    suspend fun prepareRemoteZip(
        fileNode: TypedFileNode,
        nodeSourceData: NodeSourceData,
    ): RemoteZipPreparation {
        // The streaming server finds a node only in the account or in the logged-in folder link,
        // so a file link node cannot stream.
        if (fileNode.type !is ZipFileTypeInfo || nodeSourceData is NodeSourceData.FileLink) {
            return RemoteZipPreparation.Download
        }
        val isEnabled = runCatching {
            getFeatureFlagValueUseCase(ApiFeatures.ZipBrowserRevamp) &&
                    getFeatureFlagValueUseCase(ApiFeatures.ZipBrowserStreaming)
        }.onFailure { if (it is CancellationException) throw it }
            .getOrDefault(false)
        if (!isEnabled) return RemoteZipPreparation.Download
        _isPreparingRemoteZip.value = true
        return try {
            runCatching {
                prepareRemoteZipArchiveUseCase(
                    RemoteZipArchiveSource(
                        nodeId = fileNode.id,
                        isFolderLinkNode = nodeSourceData is NodeSourceData.FolderLink,
                        name = fileNode.name,
                        size = fileNode.size,
                        modificationTime = fileNode.modificationTime.seconds.inWholeMilliseconds,
                    )
                )
            }.fold(
                onSuccess = {
                    RemoteZipPreparation.Ready(
                        FileNodeContent.RemoteZipFile(archivePath = it, archiveName = fileNode.name)
                    )
                },
                onFailure = {
                    if (it is CancellationException) throw it
                    Timber.e(it, "Could not prepare the zip file for streaming")
                    it.toRemoteZipPreparation()
                },
            )
        } finally {
            _isPreparingRemoteZip.value = false
        }
    }

    /**
     * A damaged zip file or too little free space also makes the full download fail, so the user
     * gets the error now instead of after a download of the whole file. A failed cloud read and an
     * unknown failure can succeed as a download, so the file downloads as before.
     */
    private fun Throwable.toRemoteZipPreparation(): RemoteZipPreparation = when (this) {
        is ZipArchiveException.Corrupted -> RemoteZipPreparation.Failed(this)
        is ZipArchiveException.InsufficientStorage -> RemoteZipPreparation.Failed(this)
        else -> RemoteZipPreparation.Download
    }

    /**
     * Apply node content uri to intent
     * Maps the NodeContentUri to the intent for opening files
     *
     * @param intent The intent to modify
     * @param content The node content URI
     * @param mimeType The MIME type of the file
     * @param isSupported Whether the file type is supported
     */
    fun applyNodeContentUri(
        intent: Intent,
        content: NodeContentUri,
        mimeType: String,
        isSupported: Boolean = true,
    ) {
        nodeContentUriIntentMapper(intent, content, mimeType, isSupported)
    }

    /**
     * Get the [NavKey] of the screen that opens the file content
     *
     * @param content The file node content to open
     * @param fileNode The file node that contains the content
     * @param nodeSourceData The node source data that describes the navigation context
     * @param sortOrder The sort order for the media player
     * @param isMediaQueueAvailable Whether the media player may build a play queue around the
     * opened item
     * @param imageNodeIds The IDs of the nodes that the image viewer pages through, in display
     * order. When null, the image viewer pages through the images in the parent folder
     * @return The [NavKey], or null if no screen opens this content
     */
    suspend fun getFileNodeContentNavKey(
        content: FileNodeContent,
        fileNode: TypedFileNode,
        nodeSourceData: NodeSourceData,
        sortOrder: SortOrder,
        isMediaQueueAvailable: Boolean,
        imageNodeIds: List<Long>?,
        resumeFromSavedPosition: Boolean = false,
    ): NavKey? = fileNodeContentToNavKeyMapper(
        content = content,
        fileNode = fileNode,
        nodeSourceData = nodeSourceData,
        sortOrder = sortOrder,
        isMediaQueueAvailable = isMediaQueueAvailable,
        imageNodeIds = imageNodeIds,
        resumeFromSavedPosition = resumeFromSavedPosition,
        isZipBrowserRevampEnabled = content is FileNodeContent.LocalZipFile &&
                isZipBrowserRevampEnabled(),
    )

    private suspend fun isZipBrowserRevampEnabled() =
        runCatching { getFeatureFlagValueUseCase(ApiFeatures.ZipBrowserRevamp) }
            .onFailure {
                if (it is CancellationException) throw it
                Timber.e(it, "Could not read the zip browser revamp flag")
            }
            .getOrDefault(false)
}
