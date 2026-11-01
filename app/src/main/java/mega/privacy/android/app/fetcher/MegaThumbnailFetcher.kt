package mega.privacy.android.app.fetcher

import android.webkit.MimeTypeMap
import androidx.core.net.toFile
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import mega.privacy.android.data.extensions.isFile
import mega.privacy.android.data.extensions.toUri
import mega.privacy.android.domain.entity.node.thumbnail.ChatThumbnailRequest
import mega.privacy.android.domain.entity.node.thumbnail.PreviewRequest
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailData
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailRequest
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailUriRequest
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.thumbnailpreview.GetChatThumbnailUseCase
import mega.privacy.android.domain.usecase.thumbnailpreview.GetPreviewUseCase
import mega.privacy.android.domain.usecase.thumbnailpreview.GetPublicNodePreviewUseCase
import mega.privacy.android.domain.usecase.thumbnailpreview.GetPublicNodeThumbnailUseCase
import mega.privacy.android.domain.usecase.thumbnailpreview.GetThumbnailUseCase
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import javax.inject.Inject

/**
 * Mega thumbnail fetcher to load thumbnails from normal MegaNode
 */
internal class MegaThumbnailFetcher(
    private val request: ThumbnailData,
    private val getThumbnailUseCase: dagger.Lazy<GetThumbnailUseCase>,
    private val getPublicNodeThumbnailUseCase: dagger.Lazy<GetPublicNodeThumbnailUseCase>,
    private val getChatThumbnailUseCase: dagger.Lazy<GetChatThumbnailUseCase>,
    private val getPreviewUseCase: dagger.Lazy<GetPreviewUseCase>,
    private val getPublicNodePreviewUseCase: dagger.Lazy<GetPublicNodePreviewUseCase>,
    private val getNodeByIdUseCase: dagger.Lazy<GetNodeByIdUseCase>,
) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val file = when (request) {
            is ChatThumbnailRequest -> getChatThumbnailUseCase.get()(
                chatId = request.chatId,
                messageId = request.messageId
            )

            is ThumbnailRequest -> if (request.isPublicNode) {
                getPublicNodeThumbnailUseCase.get()(request.id.longValue, true)
            } else {
                getThumbnailUseCase.get()(request.id.longValue, true)
            }

            is PreviewRequest -> if (request.isPublicNode) {
                getPublicNodePreviewUseCase.get()(request.id.longValue, true)
            } else {
                getNodeByIdUseCase.get()(request.id)?.let { getPreviewUseCase.get()(it) }
            }

            is ThumbnailUriRequest -> request.uri.toUri().toFile()
        } ?: throw NullPointerException("Image file is null")
        return SourceFetchResult(
            source = ImageSource(file = file.toOkioPath(), fileSystem = FileSystem.SYSTEM),
            mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension),
            dataSource = DataSource.DISK
        )
    }

    /**
     * Factory
     */
    class Factory @Inject constructor(
        private val getThumbnailUseCase: dagger.Lazy<GetThumbnailUseCase>,
        private val getPublicNodeThumbnailUseCase: dagger.Lazy<GetPublicNodeThumbnailUseCase>,
        private val getChatThumbnailUseCase: dagger.Lazy<GetChatThumbnailUseCase>,
        private val getPreviewUseCase: dagger.Lazy<GetPreviewUseCase>,
        private val getPublicNodePreviewUseCase: dagger.Lazy<GetPublicNodePreviewUseCase>,
        private val getNodeByIdUseCase: dagger.Lazy<GetNodeByIdUseCase>,
    ) : Fetcher.Factory<ThumbnailData> {

        override fun create(
            data: ThumbnailData,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher? {
            if (!isApplicable(data)) return null
            return MegaThumbnailFetcher(
                request = data,
                getThumbnailUseCase = getThumbnailUseCase,
                getPublicNodeThumbnailUseCase = getPublicNodeThumbnailUseCase,
                getChatThumbnailUseCase = getChatThumbnailUseCase,
                getPreviewUseCase = getPreviewUseCase,
                getPublicNodePreviewUseCase = getPublicNodePreviewUseCase,
                getNodeByIdUseCase = getNodeByIdUseCase,
            )
        }

        private fun isApplicable(data: ThumbnailData): Boolean {
            return (data is ThumbnailRequest && data.id.longValue != -1L)
                    || (data is ChatThumbnailRequest && data.chatId != -1L && data.messageId != -1L)
                    || (data is ThumbnailUriRequest && data.uri.isFile())
                    || (data is PreviewRequest && data.id.longValue != -1L)
        }
    }
}
