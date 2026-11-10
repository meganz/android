package mega.privacy.android.feature.mediaplayer.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailData
import mega.privacy.android.feature.mediaplayer.data.model.EmbeddedArtwork
import mega.privacy.android.feature.mediaplayer.presentation.model.DoubleTapSeekFeedback
import mega.privacy.android.icon.pack.R as iconPackR

/**
 * Landscape layout for the audio player.
 *
 * When [artworkUri], [previewData], [embeddedArtwork] or [thumbnailData] is available the
 * image fills the entire screen as a backdrop with a dark gradient overlay so the controls
 * remain readable. The
 * thumbnail is drawn first because it is already cached, and the sharper image covers it once it
 * loads. When none is available the standard gradient background is used and the default audio
 * icon is centred above the controls.
 *
 * The landscape layout differs from portrait in that playback controls are vertically centred
 * in the available space while the seek bar and primary actions are pinned at the bottom.
 * This means it composes the playback controls and seek bar separately rather than using the
 * [AudioPlayerController] composite.
 */
@Composable
fun AudioPlayerLandscapeContent(
    isPlaying: Boolean,
    isLoading: Boolean,
    doubleTapSeekEnabled: Boolean,
    doubleTapSeekFeedback: DoubleTapSeekFeedback?,
    controlsEnabled: Boolean,
    nextEnabled: Boolean,
    currentPosition: Long,
    duration: Long,
    artworkUri: String?,
    thumbnailData: ThumbnailData?,
    previewData: ThumbnailData?,
    embeddedArtwork: EmbeddedArtwork?,
    repeatMode: Int,
    shuffleEnabled: Boolean,
    isPodcastMode: Boolean,
    currentPlaybackSpeed: Float,
    sleepTimerLabel: String?,
    sleepTimerActive: Boolean,
    sleepTimerContentDescription: String,
    onPlayPauseClicked: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onNextClicked: () -> Unit,
    onPreviousClicked: () -> Unit,
    onShuffleClicked: () -> Unit,
    onRepeatClicked: () -> Unit,
    onPlaylistClicked: () -> Unit,
    onToggleMode: () -> Unit,
    onSeekForward15: () -> Unit,
    onSeekBackward15: () -> Unit,
    onDoubleTapSeekForward: () -> Unit,
    onDoubleTapSeekBackward: () -> Unit,
    onSpeedClicked: () -> Unit,
    onSleepTimerClicked: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val topModel = artworkUri ?: previewData

    // Tracked per image so that a failure of one does not hide a backdrop the other has drawn.
    // Both start false so the default icon shows immediately.
    var thumbnailLoaded by remember(thumbnailData) { mutableStateOf(false) }
    var topLoaded by remember(topModel) { mutableStateOf(false) }
    var topSettled by remember(topModel) { mutableStateOf(topModel == null) }

    val embeddedModel = embeddedCoverToDraw(
        embeddedArtwork = embeddedArtwork,
        hasTopImage = topModel != null,
        topSettled = topSettled,
        topLoaded = topLoaded,
    )
    // Hashing the whole cover on every recomposition would run twice a second while playing.
    val embeddedCacheKey = remember(embeddedModel) { embeddedModel?.memoryCacheKey() }

    var embeddedLoaded by remember(embeddedModel) { mutableStateOf(false) }

    val backgroundLoaded = thumbnailLoaded || topLoaded || embeddedLoaded

    DoubleTapSeekArea(
        enabled = doubleTapSeekEnabled,
        onDoubleTapForward = onDoubleTapSeekForward,
        onDoubleTapBackward = onDoubleTapSeekBackward,
        modifier = modifier.fillMaxSize(),
        feedback = doubleTapSeekFeedback,
    ) {
        AudioPlayerGradientBackground(modifier = Modifier.fillMaxSize())

        if (thumbnailData != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(thumbnailData)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onSuccess = { thumbnailLoaded = true },
                onError = { thumbnailLoaded = false },
            )
        }

        if (topModel != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(topModel)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onSuccess = {
                    topLoaded = true
                    topSettled = true
                },
                onError = {
                    topLoaded = false
                    topSettled = true
                },
            )
        }

        if (embeddedModel != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(embeddedModel.bytes)
                    // Coil has no key for a ByteArray, so without this the cover is decoded
                    // again on every request.
                    .memoryCacheKey(embeddedCacheKey)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onSuccess = { embeddedLoaded = true },
                onError = { embeddedLoaded = false },
            )
        }

        if (backgroundLoaded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.35f),
                                Color.Black.copy(alpha = 0.75f),
                            )
                        )
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.7f))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = contentPadding.calculateTopPadding(),
                    start = 16.dp,
                    end = 16.dp,
                )
                .navigationBarsPadding(),
        ) {
            // The default audio icon lives here too so it shares the exact same center
            // as the controls, keeping both aligned regardless of navigation bar insets.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                if (!backgroundLoaded) {
                    Image(
                        painter = painterResource(iconPackR.drawable.ic_audio_medium_solid),
                        contentDescription = null,
                        modifier = Modifier.size(160.dp),
                        contentScale = ContentScale.Fit,
                    )
                }
                if (isPodcastMode) {
                    PodcastPlaybackControls(
                        isPlaying = isPlaying,
                        isLoading = isLoading,
                        controlsEnabled = controlsEnabled,
                        currentPlaybackSpeed = currentPlaybackSpeed,
                        sleepTimerActive = sleepTimerActive,
                        sleepTimerContentDescription = sleepTimerContentDescription,
                        onSpeedClicked = onSpeedClicked,
                        onSeekBackward15 = onSeekBackward15,
                        onPlayPauseClicked = onPlayPauseClicked,
                        onSeekForward15 = onSeekForward15,
                        onSleepTimerClicked = onSleepTimerClicked,
                    )
                } else {
                    MusicPlaybackControls(
                        isPlaying = isPlaying,
                        isLoading = isLoading,
                        controlsEnabled = controlsEnabled,
                        nextEnabled = nextEnabled,
                        shuffleEnabled = shuffleEnabled,
                        repeatMode = repeatMode,
                        onShuffleClicked = onShuffleClicked,
                        onPreviousClicked = onPreviousClicked,
                        onPlayPauseClicked = onPlayPauseClicked,
                        onNextClicked = onNextClicked,
                        onRepeatClicked = onRepeatClicked,
                    )
                }
            }

            AudioPlayerSeekBar(
                currentPosition = currentPosition,
                duration = duration,
                onSeekTo = onSeekTo,
                sleepTimerLabel = sleepTimerLabel,
            )

            Spacer(modifier = Modifier.height(5.dp))

            AudioPlayerPrimaryActions(
                isPodcastMode = isPodcastMode,
                onToggleMode = onToggleMode,
                onPlaylistClicked = onPlaylistClicked,
            )
        }
    }
}

@Preview(widthDp = 800, heightDp = 400, name = "Landscape – no artwork")
@Composable
private fun PreviewAudioPlayerLandscapeContent() {
    AndroidTheme(isDark = true) {
        AudioPlayerLandscapeContent(
            isPlaying = false,
            isLoading = false,
            doubleTapSeekEnabled = true,
            doubleTapSeekFeedback = null,
            controlsEnabled = true,
            nextEnabled = true,
            currentPosition = 45_000L,
            duration = 240_000L,
            artworkUri = null,
            thumbnailData = null,
            previewData = null,
            embeddedArtwork = null,
            repeatMode = Player.REPEAT_MODE_OFF,
            shuffleEnabled = false,
            isPodcastMode = false,
            currentPlaybackSpeed = 1f,
            sleepTimerLabel = null,
            sleepTimerActive = false,
            sleepTimerContentDescription = "Sleep timer",
            onPlayPauseClicked = {},
            onSeekTo = {},
            onNextClicked = {},
            onPreviousClicked = {},
            onShuffleClicked = {},
            onRepeatClicked = {},
            onPlaylistClicked = {},
            onToggleMode = {},
            onSeekForward15 = {},
            onSeekBackward15 = {},
            onDoubleTapSeekForward = {},
            onDoubleTapSeekBackward = {},
            onSpeedClicked = {},
            onSleepTimerClicked = {},
            contentPadding = PaddingValues(),
        )
    }
}
