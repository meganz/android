package mega.privacy.android.app.presentation.imagepreview

import android.content.Context
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewFetcherSource
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.app.utils.Constants.VIEWER_FROM_ZIP_BROWSER
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.usecase.file.GetFileTypeInfoUseCase
import mega.privacy.android.domain.usecase.node.AddImageTypeUseCase
import mega.privacy.android.navigation.MegaNavigator
import timber.log.Timber
import javax.inject.Inject

/**
 * AlbumImport Preview help class
 */
class ImagePreviewVideoLauncher @Inject constructor(
    private val contentUriResolver: ImageNodeContentUriResolver,
    private val addImageTypeUseCase: AddImageTypeUseCase,
    private val getFileTypeInfoUseCase: GetFileTypeInfoUseCase,
    private val megaNavigator: MegaNavigator,
) {

    suspend fun launchVideoScreen(
        context: Context,
        imageNode: ImageNode,
        source: ImagePreviewFetcherSource = ImagePreviewFetcherSource.DEFAULT,
        adapterType: Int = Constants.FROM_IMAGE_VIEWER,
        albumTitle: String? = null,
        albumId: Long? = null,
        publicLinkUrl: String? = null,
        orderedVideoHandles: List<Long>? = null,
        mediaQueueTitle: String? = null,
    ) {
        runCatching {
            val viewType = when (source) {
                ImagePreviewFetcherSource.ZIP -> VIEWER_FROM_ZIP_BROWSER
                ImagePreviewFetcherSource.ALBUM_SHARING -> Constants.FROM_ALBUM_SHARING
                // A folder link node must use this view type, because only then does the player
                // read the node through the folder link API and play without a logged-in session.
                ImagePreviewFetcherSource.FOLDER_LINK,
                ImagePreviewFetcherSource.FOLDER_LINK_MEDIA_DISCOVERY,
                    -> Constants.FOLDER_LINK_ADAPTER

                else -> adapterType
            }
            val isFolderLink = viewType == Constants.FOLDER_LINK_ADAPTER
            val isMediaQueueAvailable = source != ImagePreviewFetcherSource.ALBUM_SHARING
            contentUriResolver.getLocalFile(imageNode, source)?.let { file ->
                val fileTypeInfo = getFileTypeInfoUseCase(file)
                megaNavigator.openMediaPlayerActivityByLocalFile(
                    context = context,
                    localFile = file,
                    fileTypeInfo = fileTypeInfo,
                    viewType = viewType,
                    handle = imageNode.id.longValue,
                    parentId = imageNode.parentId.longValue,
                    isFolderLink = isFolderLink,
                    isMediaQueueAvailable = isMediaQueueAvailable,
                    collectionTitle = albumTitle,
                    collectionId = albumId,
                    // Reuses the searchedItems intent slot to pass an explicitly ordered play queue.
                    searchedItems = orderedVideoHandles,
                    mediaQueueTitle = mediaQueueTitle,
                )
            } ?: run {
                val typedFileNode = addImageTypeUseCase(imageNode)
                val contentUri = contentUriResolver.getRemoteContentUri(
                    imageNode = imageNode,
                    source = source,
                    typedFileNode = typedFileNode,
                )
                megaNavigator.openMediaPlayerActivityByFileNode(
                    context = context,
                    contentUri = contentUri,
                    fileNode = typedFileNode,
                    viewType = viewType,
                    isFolderLink = isFolderLink,
                    isMediaQueueAvailable = isMediaQueueAvailable,
                    collectionTitle = albumTitle,
                    collectionId = albumId,
                    serializedData = typedFileNode.serializedData,
                    publicLinkUrl = publicLinkUrl,
                    // Reuses the searchedItems intent slot to pass an explicitly ordered play queue.
                    searchedItems = orderedVideoHandles,
                    mediaQueueTitle = mediaQueueTitle,
                )
            }
        }.onFailure { Timber.e(it) }
    }
}
