package mega.privacy.android.feature.mediaplayer.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.BitmapImage
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.feature.mediaplayer.presentation.model.TrackArtwork
import mega.privacy.android.icon.pack.R as iconPackR

/**
 * One square artwork card.
 *
 * Draws the node preview over the node thumbnail and the audio placeholder icon, and the cover
 * from the track's own tags in the preview's place when the preview does not arrive. The
 * thumbnail is already in the image cache from the screen the player was opened from, so it
 * fills the card while the preview is still being fetched; the preview then covers it at the
 * resolution the card is actually drawn at. The placeholder shows through while neither image
 * has loaded, and alone when the track has none.
 *
 * @param artwork What to draw, or `null` to draw the placeholder icon alone.
 * @param isPhaseTwoEnabled Whether the second phase of the revamped player is on. The card
 * reports no bitmap while it is off, so the background stays on the plain gradient.
 * @param onArtworkLoaded Called with the bitmap this card drew, or `null` when it has none, for
 * the background colour. `null` for a card whose artwork must not set that colour, which is every
 * card but the playing track's.
 * @param modifier Modifier.
 */
@Composable
internal fun AudioArtworkCard(
    artwork: TrackArtwork?,
    isPhaseTwoEnabled: Boolean,
    onArtworkLoaded: ((Bitmap?) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val topModel = artwork?.artworkUri ?: artwork?.previewData
    val thumbnailModel = artwork?.thumbnailData

    // Keyed per image, not per track: an image whose own model is unchanged never reloads, so a
    // track-wide key would clear a result that nothing will report again.
    var topBitmap by remember(topModel) { mutableStateOf<Bitmap?>(null) }
    var topSettled by remember(topModel) { mutableStateOf(topModel == null) }
    // Separate from topBitmap, which is null for anything the loader did not decode into a
    // bitmap. That is still a loaded image, and the tag cover must not be drawn over it.
    var topLoaded by remember(topModel) { mutableStateOf(false) }

    var thumbnailBitmap by remember(thumbnailModel) { mutableStateOf<Bitmap?>(null) }
    var thumbnailSettled by remember(thumbnailModel) { mutableStateOf(thumbnailModel == null) }

    val embeddedModel = embeddedCoverToDraw(
        embeddedArtwork = artwork?.embeddedArtwork,
        hasTopImage = topModel != null,
        topSettled = topSettled,
        topLoaded = topLoaded,
    )

    // Hashing the whole cover on every recomposition would run twice a second while playing.
    val embeddedCacheKey = remember(embeddedModel) { embeddedModel?.memoryCacheKey() }

    var embeddedBitmap by remember(embeddedModel) { mutableStateOf<Bitmap?>(null) }
    var embeddedSettled by remember(embeddedModel) { mutableStateOf(embeddedModel == null) }

    // The sharper image wins once it arrives. A preview and a thumbnail are the same picture at
    // different sizes, so the colour taken from the thumbnail holds when the preview replaces it;
    // embedded artwork is a different image, and the colour can change with it.
    val loadedArtwork = embeddedBitmap ?: topBitmap ?: thumbnailBitmap

    // A track reports as soon as either image lands, so the colour does not wait for the preview
    // fetch. A track that reports no bitmap waits for both to finish, so the colour of the
    // previous track stays up rather than dropping to the plain gradient and coming back.
    val artworkSettled =
        loadedArtwork != null || (topSettled && thumbnailSettled && embeddedSettled)

    if (onArtworkLoaded != null) {
        // Reporting from an effect rather than from onSuccess covers the track whose artwork
        // loads before the phase two flag has been read: the effect runs again once the flag
        // arrives, and that track gets its colour instead of staying on the plain gradient
        // until the next track.
        LaunchedEffect(loadedArtwork, artworkSettled, isPhaseTwoEnabled) {
            if (!artworkSettled) return@LaunchedEffect
            onArtworkLoaded(loadedArtwork.takeIf { isPhaseTwoEnabled })
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        // The placeholder is always composed, underneath, rather than swapped in while no image
        // is loaded. Swapping showed the icon for a frame on every track change, because the card
        // that had already loaded the next artwork still had to re-report it once it became the
        // card in the centre. The cost is that artwork with an alpha channel lets the icon show
        // through, which is rare enough to be worth the steadier track change.
        Image(
            painter = painterResource(iconPackR.drawable.ic_audio_medium_solid),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
        )

        if (thumbnailModel != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(thumbnailModel)
                    // No crossfade: a card that changes track is almost always showing an image
                    // the strip has already loaded, and fading it in from nothing shows the
                    // placeholder underneath for the length of the fade.
                    .crossfade(false)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = { state ->
                    // Anything the loader did not decode into a bitmap reads as "no artwork",
                    // which falls back to the plain gradient rather than guessing a colour.
                    thumbnailBitmap = (state.result.image as? BitmapImage)?.bitmap
                    thumbnailSettled = true
                },
                onError = {
                    thumbnailBitmap = null
                    thumbnailSettled = true
                },
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp)),
            )
        }

        if (topModel != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(topModel)
                    .crossfade(false)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = { state ->
                    topBitmap = (state.result.image as? BitmapImage)?.bitmap
                    topLoaded = true
                    topSettled = true
                },
                onError = {
                    topBitmap = null
                    topLoaded = false
                    topSettled = true
                },
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp)),
            )
        }

        if (embeddedModel != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(embeddedModel.bytes)
                    // Coil has no key for a ByteArray, so without this the cover is decoded
                    // again on every request.
                    .memoryCacheKey(embeddedCacheKey)
                    .crossfade(false)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = { state ->
                    embeddedBitmap = (state.result.image as? BitmapImage)?.bitmap
                    embeddedSettled = true
                },
                onError = {
                    embeddedBitmap = null
                    embeddedSettled = true
                },
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp)),
            )
        }
    }
}

@Preview(name = "Card – placeholder only")
@Composable
private fun PreviewAudioArtworkCardPlaceholder() {
    AndroidTheme(isDark = true) {
        AudioArtworkCard(
            artwork = null,
            isPhaseTwoEnabled = true,
            onArtworkLoaded = null,
            modifier = Modifier.size(240.dp),
        )
    }
}
