package mega.privacy.android.feature.photos.presentation.playlists

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.photos.components.VideoPlaylistDetailHeaderView
import mega.privacy.android.feature.photos.components.VideoPlaylistItemView
import mega.privacy.android.icon.pack.R as iconPackR

/**
 * Screenshot tests for the video playlist cover when one of its videos is hidden. The second
 * thumbnail is in sensitiveIndices, so it must be blurred and faded, and the other thumbnails
 * must stay sharp.
 */
class VideoPlaylistCoverScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VideoPlaylistItemWithHiddenVideo() {
        AndroidThemeForPreviews {
            VideoPlaylistItemView(
                emptyPlaylistIcon = iconPackR.drawable.ic_video_playlist_default_thumbnail,
                noThumbnailIcon = iconPackR.drawable.ic_video_playlist_no_thumbnail,
                title = "Playlist with a hidden video",
                numberOfVideos = 3,
                totalDuration = "00:44",
                isSelected = false,
                onClick = {},
                thumbnailList = thumbnails,
                sensitiveIndices = setOf(1),
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VideoPlaylistDetailHeaderWithHiddenVideo() {
        AndroidThemeForPreviews {
            VideoPlaylistDetailHeaderView(
                thumbnailList = thumbnails,
                title = "Playlist with a hidden video",
                totalDuration = "00:44",
                numberOfVideos = 3,
                enabled = true,
                onPlayAllClicked = {},
                sensitiveIndices = setOf(1),
            )
        }
    }

    private val thumbnails = listOf(
        iconPackR.drawable.ic_playlist_item_empty,
        iconPackR.drawable.ic_playlist_item_empty,
        iconPackR.drawable.ic_playlist_item_empty,
    )
}
