package mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The rows of the video player's more options sheet, in the order the sheet shows them.
 *
 * None of them does anything yet. They are drawn now so the sheet is laid out once, and each one
 * is wired up with the feature it belongs to.
 *
 * Picture-in-picture is deliberately absent: the live player draws that row only when its feature
 * flag is on, and the flag has never been enabled, so no user has seen it.
 */
internal enum class VideoPlayerMoreOption(
    val icon: ImageVector,
    @StringRes val labelRes: Int,
    val testTag: String,
) {
    Snapshot(
        icon = IconPack.Medium.Thin.Outline.Screenshot,
        labelRes = sharedR.string.video_player_more_options_snapshot_option,
        testTag = VIDEO_PLAYER_MORE_OPTIONS_SNAPSHOT_TEST_TAG,
    ),
    Subtitle(
        icon = IconPack.Medium.Thin.Outline.Subtitles02,
        labelRes = sharedR.string.video_player_more_options_subtitle_option,
        testTag = VIDEO_PLAYER_MORE_OPTIONS_SUBTITLE_TEST_TAG,
    ),
    Playlist(
        icon = IconPack.Medium.Thin.Outline.Playlist,
        labelRes = sharedR.string.video_player_more_options_playlist_option,
        testTag = VIDEO_PLAYER_MORE_OPTIONS_PLAYLIST_TEST_TAG,
    ),
    Lock(
        icon = IconPack.Medium.Thin.Outline.Lock,
        labelRes = sharedR.string.video_player_more_options_lock_option,
        testTag = VIDEO_PLAYER_MORE_OPTIONS_LOCK_TEST_TAG,
    ),
}

/** Saves the current frame as an image. */
const val VIDEO_PLAYER_MORE_OPTIONS_SNAPSHOT_TEST_TAG = "video_player_more_options:snapshot"

/** Opens the subtitle track list. */
const val VIDEO_PLAYER_MORE_OPTIONS_SUBTITLE_TEST_TAG = "video_player_more_options:subtitle"

/** Opens the play queue. */
const val VIDEO_PLAYER_MORE_OPTIONS_PLAYLIST_TEST_TAG = "video_player_more_options:playlist"

/** Locks the player controls. */
const val VIDEO_PLAYER_MORE_OPTIONS_LOCK_TEST_TAG = "video_player_more_options:lock"
