package mega.privacy.android.feature.mediaplayer.components

import android.graphics.Bitmap
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil3.BitmapImage
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.crossfade
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailData
import mega.privacy.android.icon.pack.R as iconPackR

@Composable
internal fun AudioArtworkSection(
    artworkUri: String?,
    thumbnailData: ThumbnailData?,
    isPlaying: Boolean,
    isPhaseTwoEnabled: Boolean,
    onArtworkLoaded: (Bitmap?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var imageLoaded by remember(artworkUri, thumbnailData) { mutableStateOf(false) }

    var loadedArtwork by remember(artworkUri, thumbnailData) { mutableStateOf<Bitmap?>(null) }

    // A track with no artwork is settled before anything loads; one with artwork is settled only
    // once the load succeeds or fails. Until then nothing is reported, so the colour of the
    // previous track stays up rather than dropping to the plain gradient and coming back — on a
    // track change, and on the recomposition that follows a configuration change.
    var artworkSettled by remember(artworkUri, thumbnailData) {
        mutableStateOf(artworkUri == null && thumbnailData == null)
    }

    // Both sources below load the same artwork into the same state, so they share one pair of
    // callbacks rather than repeating it and letting the two copies drift apart.
    val onArtworkSuccess: (AsyncImagePainter.State.Success) -> Unit = { state ->
        imageLoaded = true
        // Anything the loader did not decode into a bitmap reads as "no artwork", which falls
        // back to the plain gradient rather than guessing a colour.
        loadedArtwork = (state.result.image as? BitmapImage)?.bitmap
        artworkSettled = true
    }
    val onArtworkError: (AsyncImagePainter.State.Error) -> Unit = {
        imageLoaded = false
        loadedArtwork = null
        artworkSettled = true
    }

    // Reporting from an effect rather than from onSuccess covers the track whose artwork loads
    // before the phase two flag has been read: the effect runs again once the flag arrives, and
    // that track gets its colour instead of staying on the plain gradient until the next track.
    LaunchedEffect(loadedArtwork, artworkSettled, isPhaseTwoEnabled) {
        if (!artworkSettled) return@LaunchedEffect
        onArtworkLoaded(loadedArtwork.takeIf { isPhaseTwoEnabled })
    }
    val scale by animateFloatAsState(
        targetValue = if (!isPhaseTwoEnabled || isPlaying) {
            ARTWORK_SCALE_PLAYING
        } else {
            ARTWORK_SCALE_PAUSED
        },
        animationSpec = tween(
            durationMillis = ARTWORK_SCALE_DURATION_MS,
            easing = ArtworkScaleEasing,
        ),
        label = "artworkScale",
    )

    Box(
        contentAlignment = Alignment.Center,
        // Scaling in a graphicsLayer draws the artwork smaller without changing its measured
        // size, so the metadata below it does not move when playback pauses. The lambda form
        // reads `scale` in the draw phase, so an animation frame repaints without recomposing.
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
    ) {
        if (artworkUri != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(artworkUri)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = onArtworkSuccess,
                onError = onArtworkError,
                modifier = Modifier
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp)),
            )
        } else if (thumbnailData != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(thumbnailData)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = onArtworkSuccess,
                onError = onArtworkError,
                modifier = Modifier
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp)),
            )
        }

        if (!imageLoaded) {
            Image(
                painter = painterResource(iconPackR.drawable.ic_audio_medium_solid),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
        }
    }
}

private const val ARTWORK_SCALE_PLAYING = 1f

// Design asks for a smaller artwork while paused but gives no value; 0.85 keeps the change
// readable without pushing the artwork away from the metadata below it.
private const val ARTWORK_SCALE_PAUSED = 0.85f

private const val ARTWORK_SCALE_DURATION_MS = 400

// Material 3 emphasized easing.
private val ArtworkScaleEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
