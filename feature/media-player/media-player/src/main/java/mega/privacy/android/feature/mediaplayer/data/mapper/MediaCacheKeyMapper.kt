package mega.privacy.android.feature.mediaplayer.data.mapper

import android.net.Uri
import androidx.media3.common.MediaItem
import javax.inject.Inject

/**
 * Maps a node handle and the [Uri] that plays it to the key of the shared media cache, for
 * [MediaItem.Builder.setCustomCacheKey].
 *
 * The key must not be the streaming URL. The SDK can change the path of the streaming URL
 * between SDK versions, and each start of the local server can give a new streaming URL for the
 * same node, so a key that contains the URL does not find the bytes that were cached in an
 * earlier player session.
 *
 * The key contains only the handle, so that a node that streams through `megaApi` and through
 * `megaApiFolder` uses the same cache entries. A handle-only key is safe because the content of
 * the node with a given handle does not change.
 */
class MediaCacheKeyMapper @Inject constructor() {

    /**
     * @return the cache key when [uri] streams the node, or null when [uri] is a local file,
     * because a local file does not go through the local server
     */
    operator fun invoke(handle: Long, uri: Uri): String? =
        if (uri.scheme == SCHEME_HTTP || uri.scheme == SCHEME_HTTPS) "$KEY_PREFIX$handle" else null
}

private const val SCHEME_HTTP = "http"
private const val SCHEME_HTTPS = "https"
private const val KEY_PREFIX = "node-"
