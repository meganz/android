package mega.privacy.android.app.presentation.imagepreview

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewFetcherSource
import mega.privacy.android.app.utils.FileUtil
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.TypedImageNode
import mega.privacy.android.domain.entity.node.chat.ChatImageFile
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.usecase.file.GetFingerprintUseCase
import mega.privacy.android.domain.usecase.node.AddImageTypeUseCase
import mega.privacy.android.domain.usecase.node.GetAlbumLinkNodeContentUriUseCase
import mega.privacy.android.domain.usecase.node.GetFolderLinkNodeContentUriUseCase
import mega.privacy.android.domain.usecase.node.GetNodeContentUriUseCase
import mega.privacy.android.domain.usecase.transfers.downloads.GetDownloadLocationOrDefaultUseCase
import nz.mega.sdk.MegaNode
import java.io.File
import javax.inject.Inject

/**
 * Resolves the playable content of an [ImageNode] shown by the image preview or the slideshow,
 * taking the [ImagePreviewFetcherSource] into account because each source serves its videos
 * differently (zip entries, chat attachments, shared albums, folder links, cloud drive).
 *
 * A file the device already holds is preferred to streaming, which also keeps the SDK's HTTP
 * server from being started when it is not needed.
 */
class ImageNodeContentUriResolver @Inject constructor(
    private val getFingerprintUseCase: GetFingerprintUseCase,
    private val addImageTypeUseCase: AddImageTypeUseCase,
    private val getFolderLinkNodeContentUriUseCase: GetFolderLinkNodeContentUriUseCase,
    private val getAlbumLinkNodeContentUriUseCase: GetAlbumLinkNodeContentUriUseCase,
    private val getNodeContentUriUseCase: GetNodeContentUriUseCase,
    private val getDownloadLocationOrDefaultUseCase: GetDownloadLocationOrDefaultUseCase,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    /**
     * Returns the local file of [imageNode] when the device holds one, otherwise the content URI
     * that the use case of [source] provides.
     */
    suspend operator fun invoke(
        imageNode: ImageNode,
        source: ImagePreviewFetcherSource,
    ): NodeContentUri = getLocalFile(imageNode, source)?.let { NodeContentUri.LocalContentUri(it) }
        ?: getRemoteContentUri(imageNode, source)

    /**
     * Returns the file already on the device for [imageNode], or null when it has to be streamed.
     * A [FileNode.fullSizePath] can name a cache location that was never written, so the file is
     * only returned when it exists.
     */
    suspend fun getLocalFile(imageNode: ImageNode, source: ImagePreviewFetcherSource): File? =
        withContext(ioDispatcher) {
            when (source) {
                ImagePreviewFetcherSource.CHAT -> MegaNode.unserialize(imageNode.serializedData)
                    ?.let { node -> getVerifiedLocalPath(node) }

                ImagePreviewFetcherSource.ALBUM_SHARING -> null

                else -> imageNode.fullSizePath
            }?.let { File(it) }?.takeIf { it.exists() }
        }

    /**
     * Returns the content URI that the use case of [source] provides. It may itself be local when
     * the use case finds a cached copy.
     *
     * @param typedFileNode the typed form of [imageNode] when the caller already has it, so it is
     * not computed twice
     */
    suspend fun getRemoteContentUri(
        imageNode: ImageNode,
        source: ImagePreviewFetcherSource,
        typedFileNode: TypedImageNode? = null,
    ): NodeContentUri = when (source) {
        ImagePreviewFetcherSource.CHAT -> getNodeContentUriUseCase(
            imageNode as? ChatImageFile ?: error("A chat source needs a ChatImageFile")
        )

        ImagePreviewFetcherSource.ALBUM_SHARING -> getAlbumLinkNodeContentUriUseCase(imageNode.id)

        // Only these sources hold nodes of the folder link session. For any other node the folder
        // link use case starts the HTTP server, finds no node, and falls back to
        // getNodeContentUriUseCase, which then returns shouldStopHttpSever = false, so the caller
        // never stops the server.
        ImagePreviewFetcherSource.FOLDER_LINK,
        ImagePreviewFetcherSource.FOLDER_LINK_MEDIA_DISCOVERY,
            -> getFolderLinkNodeContentUriUseCase(typedFileNode ?: addImageTypeUseCase(imageNode))

        // A zip entry exists only as a file. Asking for its stream would start the HTTP server
        // for a node the cloud does not have.
        ImagePreviewFetcherSource.ZIP -> error("A zip entry has no remote content")

        else -> getNodeContentUriUseCase(typedFileNode ?: addImageTypeUseCase(imageNode))
    }

    private suspend fun getVerifiedLocalPath(node: MegaNode): String? {
        val localPath = FileUtil.getLocalFile(node) ?: return null
        val downloadedFile = File(getDownloadLocationOrDefaultUseCase(), node.name)
        val isDownloadedCopy =
            FileUtil.isFileAvailable(downloadedFile) && downloadedFile.length() == node.size
        return localPath.takeIf {
            isDownloadedCopy || node.fingerprint == getFingerprintUseCase(localPath)
        }
    }
}
