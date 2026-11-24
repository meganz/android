package mega.privacy.android.feature.mediaplayer.data.gateway

import android.view.TextureView
import kotlinx.coroutines.flow.Flow
import mega.privacy.android.feature.mediaplayer.data.model.PlayerIndex
import mega.privacy.android.feature.mediaplayer.data.model.VideoControllerState

/**
 * Gateway that abstracts the player interactions of the revamped video player.
 *
 * Consumers depend only on this interface, so they can be unit tested against a mock and, once the
 * player moves into this module, need no `:app` types.
 *
 * Mirrors [AudioMediaControllerGateway] in shape: state flows out through [playerState] and nothing
 * is read back synchronously, so a caller can never mix values sampled at different instants.
 *
 * **Carries only what the player calls today.** Every member here has a consumer. A method without
 * one cannot be exercised on a device, and a test for it can do no more than restate it, so the
 * audio gateway's fuller shape is not a template to copy. Playback controls, the queue and
 * subtitles each add their own methods when the feature driving them arrives — written against
 * that caller and verified on a device.
 *
 * Unlike the SDK-facing gateways in `:data`, this one is a player-control seam and is meant to be
 * injected straight into the player ViewModel, exactly as [AudioMediaControllerGateway] is. It has
 * to be: [attachSurface] takes a `TextureView`, so only the UI layer can drive it, and `:domain`
 * is a pure JVM module that cannot host a Media3 type for a use case to wrap.
 */
interface VideoMediaControllerGateway {

    /**
     * Emits a new [VideoControllerState] on every meaningful player change, including periodic
     * position updates while playing. Replays the latest value to new collectors.
     */
    val playerState: Flow<VideoControllerState>

    /**
     * Asks the player's service to build and play the queue for [launchId].
     *
     * The queue is built where it is owned rather than by the caller: it outlives the screen, as
     * does the streaming server building it may start. The caller only names the launch; what is
     * made of it, and when it is torn down, belongs to the service.
     *
     * Asking again for a launch the service has already prepared does nothing, so a reconnect
     * does not restart the video. Asking again after a build failed rebuilds it — the caller is
     * free to ask on every surface it gets, and does not have to retry failures itself.
     */
    fun prepareLaunch(launchId: String)

    /** Starts playback. */
    fun play()

    /** Pauses playback, keeping the item and the position it reached. */
    fun pause()

    /**
     * Pauses the way [pause] does, but without recording it as something the user asked for.
     *
     * Media3 attributes every pause the app requests to the user, which is the right answer for
     * the pause button and the wrong one for a pause the user had no part in — leaving the screen,
     * an interruption. [VideoControllerState.pausedByUserRequest] is what later decides whether
     * playback may resume on its own, so a pause attributed to the user here would strand the
     * video paused once that decision has a consumer.
     */
    fun pauseWithoutUserIntent()

    /**
     * Moves playback to [positionMs] within the current item.
     *
     * The caller is responsible for keeping [positionMs] within the item: the player clamps out
     * of range values silently, which hides a caller that got the duration wrong.
     */
    fun seekTo(positionMs: Long)

    /**
     * Moves playback back by the increment the player was built with.
     *
     * The player's own command rather than arithmetic on the position the UI holds: that one is
     * sampled on a timer and can be half a second behind, which would make the landing point
     * drift from one press to the next. Clamping at the start of the item is the player's too.
     */
    fun seekBack()

    /** Moves playback forward by the increment the player was built with, clamped at the end. */
    fun seekForward()

    /** Skips to the next item in the queue. No-op when there is none. */
    fun skipToNext()

    /**
     * Plays the item at [index] from its start. Takes the position in the player, not the row in
     * the queue, because the two differ when the order is shuffled.
     */
    fun seekToItem(index: PlayerIndex)

    /**
     * Removes the items at [indices] from the queue. An index that the player does not hold is
     * ignored, and the item that is playing stays in the queue. The items that stay get new
     * indices, so an index from before the call must not be used again. A call before the
     * controller connects, or after [release], is ignored.
     */
    fun removeItems(indices: Set<PlayerIndex>)

    /**
     * Moves the item at [from] to [to]. The items between the two get new indices, so an index
     * from before the call must not be used again. A call with an index that the player does not
     * hold, before the controller connects, or after [release], is ignored.
     */
    fun moveItem(from: PlayerIndex, to: PlayerIndex)

    /**
     * Plays the queue in the player's own shuffle order, or back in its order. The queue in
     * [playerState] follows. Ignored before the controller connects and after [release].
     */
    fun setShuffleEnabled(enabled: Boolean)

    /**
     * Skips to the previous item in the queue, or restarts the current one when playback is past
     * its first few seconds — Media3 `seekToPrevious` semantics. Until the queue is built, every
     * press takes the second path.
     */
    fun skipToPrevious()

    /**
     * Binds the player's video output to [textureView].
     *
     * A `TextureView` rather than a `SurfaceView` because the player screen needs to read frames
     * back for screenshots, and because the Compose zoom gesture applies a `graphicsLayer`
     * transform that a `SurfaceView`'s independent surface would silently ignore.
     */
    fun attachSurface(textureView: TextureView)

    /** Detaches the video output, leaving playback running. */
    fun clearSurface()

    /**
     * Releases the player and all associated resources. The owner calls this from its own cleanup.
     *
     * Call on the main thread, as with [attachSurface] and [clearSurface]: the player is created
     * there and only accepts calls from the thread that owns it.
     */
    fun release()
}
