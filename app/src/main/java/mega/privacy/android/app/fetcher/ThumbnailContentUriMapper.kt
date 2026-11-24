package mega.privacy.android.app.fetcher

import coil3.Uri
import coil3.map.Mapper
import coil3.request.Options
import coil3.toUri
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailUriRequest

/**
 * Maps a [ThumbnailUriRequest] with a `content` Uri to a Coil [Uri], so that the content Uri
 * fetcher of Coil loads the Uri. [MegaThumbnailFetcher] cannot load it because it reads only
 * `file` Uris. The content Uri fetcher also gives [coil3.video.VideoFrameDecoder] the metadata
 * that it needs to decode a frame of a video.
 */
internal object ThumbnailContentUriMapper : Mapper<ThumbnailUriRequest, Uri> {
    override fun map(data: ThumbnailUriRequest, options: Options): Uri? =
        data.uri.value.toUri().takeIf { it.scheme == CONTENT_SCHEME }

    private const val CONTENT_SCHEME = "content"
}
