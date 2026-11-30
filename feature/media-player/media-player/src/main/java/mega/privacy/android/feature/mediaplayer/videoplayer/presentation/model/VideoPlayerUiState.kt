package mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model

import androidx.compose.runtime.Stable
import mega.privacy.android.feature.mediaplayer.data.model.VideoQueueItem

/**
 * UI state of the revamped video player.
 *
 * The player is being rebuilt feature by feature against `.ref/video-player-feature-inventory.md`,
 * so [Data] carries only what the features built so far have resolved. Fields arrive with the
 * feature that needs them and take no default values, so a field nobody wired up fails to compile
 * rather than reading as empty.
 */
@Stable
sealed interface VideoPlayerUiState {

    /**
     * Whether the screen shows a spinner of its own, which it does only while the launch is still
     * being resolved. Once [Data] is reached the play/pause button carries the spinner through
     * [Data.isLoading], so answering `true` here as well would put two on screen at once. A
     * rejected launch shows nothing — that screen is already closing.
     */
    val showsLoadingIndicator: Boolean
        get() = this is Loading

    /** The launch source has not been resolved yet. */
    data object Loading : VideoPlayerUiState

    /**
     * @property currentPlayingHandle MEGA node handle of the video to play.
     * @property currentPlayingItemName File name of the video. Never null: a launch without one is
 * rejected rather than resolved.
     * @property launchSourceType Where the player was launched from, which decides how the queue
     * around [currentPlayingHandle] is built.
     * @property videoWidth Width of the video as the player reports it, `0` until a frame has been
     * decoded. Together with [videoHeight] it is what the picture is laid out to.
     * @property videoHeight Height of the video as the player reports it, `0` until a frame has
     * been decoded.
     * @property isLoading Whether the player is working towards a picture, so the screen shows a
     * spinner rather than the black it would otherwise sit on.
     * @property playWhenReady Whether the user has playback running. Intent, not motion: it stays
     * `true` across a rebuffer, which is what the play/pause button has to show, because the
     * button says what the next tap does. Buffering is told apart by [isLoading].
     * @property currentPositionMs How far playback has reached, as the player last reported it.
     * Sampled on a timer while playback runs, and again on every position discontinuity, so a
     * seek lands here even when the timer is stopped because the player is paused.
     * @property durationMs Length of the item, `0` until the player knows it.
     * @property isPlaying Whether the picture is moving. Motion, not intent: unlike
     * [playWhenReady] it is `false` while the player buffers and once the item has ended, which is
     * what the controls countdown has to follow.
     * @property currentPlayingItemTitle What the top bar shows. The item's own title tag where it
     * has one, and [currentPlayingItemName] where it does not, which is how the live player picks
     * between them. A file carries a title tag only when it was authored with one, so most videos
     * fall back to the file name.
     * @property areControlsVisible Whether the control strip and its scrim are on screen. `true`
     * when the player opens; the countdown clears it once the picture has been moving for a while,
     * and a tap on the picture toggles it.
     * @property isPlaylist Whether the launch is one of a set, so the player can move to another
     * item. `false` for a single file, such as one that another app sent, so the screen shows no
     * previous and next buttons, because they have no item to move to.
     * @property hasNext Whether the player will accept a skip to the next item.
     * @property hasPrevious Whether the player will accept a skip to the previous item. True on
     * the first item too, where that command restarts it.
     * @property canRewind Whether the player will accept a rewind within the current item.
     * @property canFastForward Whether the player will accept a fast-forward within the item.
     * @property isShuffleEnabled Whether the player plays the queue in its shuffle order.
     * @property canShuffle Whether the queue is long enough for shuffle to change anything.
     * @property isFullScreen Whether the picture is zoomed to fill the screen, cropping its edges.
     * @property isZoomChipShown Whether the chip that names the zoom mode is on screen.
     * @property requestedOrientation The orientation the rotate button locked the screen to; null
     * until the button is pressed. Kept in the ViewModel, because the rotation recreates the
     * activity.
     * @property queueItems The play queue in the order the player will play it. The more options
     * sheet offers the queue only above [LARGEST_QUEUE_WITHOUT_PLAYLIST_ROW].
     * @property currentQueueIndex Where the playing item sits in [queueItems].
     * @property queueTitle Title of the play queue; null until it is known, and when it has none.
     * @property isMoreOptionsShown Whether the more options sheet is open.
     * @property isQueueShown Whether the queue covers the player. An overlay rather than a
     * destination of its own, so it shares this screen's player.
     * @property isQueueInSelectMode Whether a tap on a row of the queue selects it.
     * @property selectedQueueHandles Node handles of the selected rows of the queue.
     * @property queueSearchQuery What the user searches the queue for; null when the search is
     * closed.
     */
    data class Data(
        val currentPlayingHandle: Long,
        val currentPlayingItemName: String,
        val launchSourceType: VideoPlayerLaunchSourceType,
        val videoWidth: Int,
        val videoHeight: Int,
        val isLoading: Boolean,
        val playWhenReady: Boolean,
        val currentPositionMs: Long,
        val durationMs: Long,
        val isPlaying: Boolean,
        val currentPlayingItemTitle: String,
        val areControlsVisible: Boolean,
        val isPlaylist: Boolean,
        val hasNext: Boolean,
        val hasPrevious: Boolean,
        val canRewind: Boolean,
        val canFastForward: Boolean,
        val isShuffleEnabled: Boolean,
        val canShuffle: Boolean,
        val isFullScreen: Boolean,
        val isZoomChipShown: Boolean,
        val requestedOrientation: VideoPlayerOrientation?,
        val queueItems: List<VideoQueueItem>,
        val currentQueueIndex: Int,
        val queueTitle: VideoQueueTitle?,
        val isMoreOptionsShown: Boolean,
        val isQueueShown: Boolean,
        val isQueueInSelectMode: Boolean,
        val selectedQueueHandles: Set<Long>,
        val queueSearchQuery: String?,
    ) : VideoPlayerUiState

    /**
     * No usable launch source reached the route, so there is nothing to play and the player closes.
     *
     * A terminal state rather than a one-shot event: the player never recovers from it, and a
     * state the screen can see is simpler to reason about than an event it has to consume.
     */
    data object InvalidLaunchSource : VideoPlayerUiState
}

/** The live player offers the play queue only above this many items. */
internal const val LARGEST_QUEUE_WITHOUT_PLAYLIST_ROW = 2
