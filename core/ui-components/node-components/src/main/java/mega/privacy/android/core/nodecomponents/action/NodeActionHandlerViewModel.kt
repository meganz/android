package mega.privacy.android.core.nodecomponents.action

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.navigation3.runtime.NavKey
import dagger.hilt.android.lifecycle.HiltViewModel
import mega.privacy.android.core.nodecomponents.mapper.FileNodeContentToNavKeyMapper
import mega.privacy.android.core.nodecomponents.mapper.NodeContentUriIntentMapper
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.FileNodeContent
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.node.GetFileNodeContentForFileNodeUseCase
import timber.log.Timber
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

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
) : ViewModel() {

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
