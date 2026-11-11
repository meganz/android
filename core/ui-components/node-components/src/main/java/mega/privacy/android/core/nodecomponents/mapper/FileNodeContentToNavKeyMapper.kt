package mega.privacy.android.core.nodecomponents.mapper

import androidx.navigation3.runtime.NavKey
import mega.privacy.android.core.nodecomponents.action.NodeSourceData
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.FileNodeContent
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.texteditor.TextEditorMode
import mega.privacy.android.navigation.destination.LegacyImageViewerNavKey
import mega.privacy.android.navigation.destination.LegacyMediaPlayerNavKey
import mega.privacy.android.navigation.destination.LegacyTextEditorNavKey
import mega.privacy.android.navigation.destination.LegacyZipBrowserNavKey
import mega.privacy.android.navigation.destination.PdfViewerNavKey
import mega.privacy.android.navigation.destination.ZipBrowserNavKey
import javax.inject.Inject

/**
 * Mapper to convert [FileNodeContent] to [NavKey]
 */
class FileNodeContentToNavKeyMapper @Inject constructor(
    private val nodeSourceTypeToViewTypeMapper: NodeSourceTypeToViewTypeMapper,
) {

    /**
     * Convert [FileNodeContent] to [NavKey]
     *
     * @param content The file node content to convert
     * @param fileNode The file node containing metadata
     * @param nodeSourceData The node source data describing the navigation context
     * @param sortOrder The sort order for media player (default: ORDER_NONE)
     * @param textEditorMode The text editor mode (default: View)
     * @param searchedItems The searched items for media player (default: null)
     * @param isMediaQueueAvailable Whether the media player may build a play queue around the
     * opened item; false plays it as a single track (default: true)
     * @param imageNodeIds The IDs of the nodes that the image viewer pages through, in display
     * order. When null, the image viewer pages through the images in the parent folder
     * (default: null)
     * @param resumeFromSavedPosition Whether an opened audio item resumes from its saved
     * position whatever its length and however close to the end it was left, as long as a
     * position was kept (default: false)
     * @param isZipBrowserRevampEnabled Whether a local zip file opens in the revamped zip browser
     * @return The corresponding NavKey or null if no navigation is found for this content
     */
    operator fun invoke(
        content: FileNodeContent,
        fileNode: TypedFileNode,
        nodeSourceData: NodeSourceData,
        sortOrder: SortOrder = SortOrder.ORDER_NONE,
        textEditorMode: TextEditorMode = TextEditorMode.View,
        searchedItems: List<Long>? = null,
        isMediaQueueAvailable: Boolean = true,
        imageNodeIds: List<Long>? = null,
        resumeFromSavedPosition: Boolean = false,
        isZipBrowserRevampEnabled: Boolean = false,
    ): NavKey? {
        val viewType = nodeSourceTypeToViewTypeMapper(nodeSourceData.nodeSourceType)
        val recentsBucket = nodeSourceData as? NodeSourceData.RecentsBucket
        val nodeIds = recentsBucket?.nodeIds
        val isInShare = recentsBucket?.isInShare ?: false
        val publicUrl = (nodeSourceData as? NodeSourceData.FileLink)?.url
            ?: (nodeSourceData as? NodeSourceData.FolderLink)?.url

        return when (content) {
            is FileNodeContent.Pdf -> {
                val (contentUri, isLocal, shouldStop) = when (val uri = content.uri) {
                    is NodeContentUri.LocalContentUri -> Triple(uri.file.path, true, false)
                    is NodeContentUri.RemoteContentUri -> Triple(
                        uri.url,
                        false,
                        uri.shouldStopHttpSever
                    )
                }
                PdfViewerNavKey(
                    nodeHandle = fileNode.id.longValue,
                    contentUri = contentUri,
                    isLocalContent = isLocal,
                    shouldStopHttpServer = shouldStop,
                    nodeSourceType = nodeSourceData.nodeSourceType,
                    mimeType = fileNode.type.mimeType,
                    title = fileNode.name,
                    publicLinkUrl = publicUrl,
                )
            }

            is FileNodeContent.ImageForNode -> LegacyImageViewerNavKey(
                nodeHandle = fileNode.id.longValue,
                parentNodeHandle = if (nodeSourceData is NodeSourceData.FileLink) {
                    -1L
                } else {
                    fileNode.parentId.longValue
                },
                nodeSourceType = viewType,
                nodeIds = imageNodeIds,
                isInShare = isInShare,
                url = publicUrl,
                bucketId = recentsBucket?.bucketId,
            )

            is FileNodeContent.TextContent -> LegacyTextEditorNavKey(
                nodeHandle = fileNode.id.longValue,
                mode = textEditorMode.value,
                nodeSourceType = viewType,
                // Only a file-link URL may be forwarded as publicUrl: the text editor treats a
                // non-null publicUrl as a public *file* link and resolves it via getPublicNode().
                // A folder link's URL is a folder link, so it must be resolved through the
                // FOLDER_LINK_ADAPTER path instead; passing it here throws PublicNodeException.
                publicUrl = (nodeSourceData as? NodeSourceData.FileLink)?.url,
                serializedNode = fileNode.serializedData,
                // Separate from publicUrl: only reopens the link after authentication.
                folderLinkUrl = (nodeSourceData as? NodeSourceData.FolderLink)?.url,
            )

            is FileNodeContent.AudioOrVideo -> LegacyMediaPlayerNavKey(
                nodeHandle = fileNode.id.longValue,
                nodeContentUri = content.uri,
                nodeSourceType = viewType,
                sortOrder = sortOrder,
                isFolderLink = nodeSourceData is NodeSourceData.FolderLink,
                fileName = fileNode.name,
                parentHandle = if (nodeSourceData is NodeSourceData.FileLink) {
                    -1L
                } else {
                    fileNode.parentId.longValue
                },
                fileHandle = fileNode.id.longValue,
                fileTypeInfo = fileNode.type,
                isMediaQueueAvailable = isMediaQueueAvailable,
                searchedItems = searchedItems,
                nodeHandles = nodeIds,
                publicLinkUrl = publicUrl,
                resumeFromSavedPosition = resumeFromSavedPosition,
            )

            is FileNodeContent.LocalZipFile -> if (isZipBrowserRevampEnabled) {
                ZipBrowserNavKey(
                    zipFilePath = content.localFile.absolutePath,
                    archiveName = content.localFile.name,
                )
            } else {
                LegacyZipBrowserNavKey(zipFilePath = content.localFile.absolutePath)
            }

            is FileNodeContent.RemoteZipFile -> ZipBrowserNavKey(
                zipFilePath = content.archivePath,
                archiveName = content.archiveName,
            )

            is FileNodeContent.ImageForChat, is FileNodeContent.Other, is FileNodeContent.UrlContent -> {
                null
            }
        }
    }
}
