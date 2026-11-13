package mega.privacy.android.app.mediaplayer.facade

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.SimpleCache
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import javax.inject.Inject

/**
 * Builds a [DataSource.Factory] that reads media over HTTP through a [CacheDataSource] on the
 * shared [SimpleCache], with the same cache, flags and timeouts as [MediaPlayerFacade]. A player
 * that uses it therefore reads the cache entries that the other players wrote.
 */
@OptIn(UnstableApi::class)
class MediaDataSourceFactoryProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val simpleCache: SimpleCache?,
) {

    private val cacheEventListener = object : CacheDataSource.EventListener {
        override fun onCachedBytesRead(cacheSizeBytes: Long, cachedBytesRead: Long) {
            Timber.d("[Cache] HIT: read ${cachedBytesRead / 1024} KB from disk (cache total: ${cacheSizeBytes / 1024 / 1024} MB)")
        }

        override fun onCacheIgnored(reason: Int) {
            val reasonText = when (reason) {
                CacheDataSource.CACHE_IGNORED_REASON_ERROR -> "cache read/write error, falling back to upstream"
                CacheDataSource.CACHE_IGNORED_REASON_UNSET_LENGTH -> "unset length, cache bypassed"
                else -> "unknown reason ($reason)"
            }
            Timber.d("[Cache] IGNORED: $reasonText")
        }
    }

    /**
     * @param transferListener receives the upstream transfer events, or null when nothing needs them
     * @return a caching factory when the shared cache is available, otherwise the upstream factory
     */
    fun create(transferListener: TransferListener? = null): DataSource.Factory {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(CONNECT_TIMEOUT_MS)
            .setReadTimeoutMs(READ_TIMEOUT_MS)
        val upstreamFactory = DefaultDataSource.Factory(context, httpFactory)
            .setTransferListener(transferListener)
        val cache = simpleCache ?: return upstreamFactory
        return CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
            .setEventListener(cacheEventListener)
    }
}

private const val CONNECT_TIMEOUT_MS = 5_000
private const val READ_TIMEOUT_MS = 5_000
