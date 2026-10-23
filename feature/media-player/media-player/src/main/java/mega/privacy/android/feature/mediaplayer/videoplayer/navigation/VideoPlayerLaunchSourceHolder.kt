package mega.privacy.android.feature.mediaplayer.videoplayer.navigation

import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSource
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Process-local handoff for [VideoPlayerLaunchSource] payloads that are too rich to carry inside a
 * navigation key (a content URI plus serialized node data and handle arrays would risk
 * `TransactionTooLargeException` on back-stack save).
 *
 * The launcher [put]s a source keyed by a short id, which the revamped video player's navigation
 * key carries.
 *
 * Two readers take it, in a fixed order. The ViewModel [peek]s to decide whether the launch is
 * playable and what to show while the player starts; `VideoPlayerService` then [consume]s it to
 * build the queue. The service is the one that takes it away, because the queue and the streaming
 * server it may start outlive the screen, and the read that clears the entry must belong to
 * whoever owns what is built from it.
 *
 * The order holds because the ViewModel peeks while resolving its own state, which happens before
 * it asks the player to prepare anything; a peek after the service has consumed returns null, and
 * a ViewModel reaching that point has nothing left to show anyway.
 *
 * The launcher always [put]s the source BEFORE emitting the nav key, so the route is never reached
 * through a raw parcelable deep link with no entry here. The holder is in-memory only: on process
 * death it is empty, and the route entry falls back to the primitive subset persisted in its
 * `rememberSaveable` state.
 */
@Singleton
class VideoPlayerLaunchSourceHolder @Inject constructor() {
    private val sources = ConcurrentHashMap<String, VideoPlayerLaunchSource>()

    /**
     * Store [source] under [id]. Overwrites any existing entry for the same id.
     */
    fun put(id: String, source: VideoPlayerLaunchSource) {
        sources[id] = source
    }

    /**
     * Return the source for [id] without removing it, or null if none was stored (e.g. after
     * process death). For readers that only need to look at the launch, leaving it in place for
     * the one that owns what is built from it.
     */
    fun peek(id: String): VideoPlayerLaunchSource? = sources[id]

    /**
     * Remove and return the source for [id], or null if none was stored (e.g. after process death).
     */
    fun consume(id: String): VideoPlayerLaunchSource? = sources.remove(id)
}
