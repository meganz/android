package mega.privacy.android.app.presentation.imagepreview.slideshow.view

import android.view.TextureView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import coil3.compose.AsyncImage

/**
 * A video slide of the slideshow.
 *
 * The poster is drawn over the video surface until the first frame of the video is drawn, so the
 * slide looks like an image slide while it moves in and never shows an empty surface. A slide
 * that is no longer in front keeps the last frame and the aspect ratio of its video until it
 * leaves the screen, because the page transition still shows it.
 *
 * @param posterPath path of the image shown before the video draws its first frame
 * @param isInFront whether this video is the current video of the player. The slide gives its
 * surface to the player only when this is true, so that a slide that enters the screen does not
 * take the surface from the video that is still on screen.
 * @param isFirstFrameRendered whether this video has drawn a frame to the surface of this slide
 * @param aspectRatio width divided by height of the video, null while the size is unknown
 * @param onSurfaceAvailable called with the surface when the player can draw this video to it
 * @param onSurfaceReleased called with the surface when the slide no longer shows this video
 */
@Composable
internal fun SlideshowVideoContent(
    posterPath: String?,
    isInFront: Boolean,
    isFirstFrameRendered: Boolean,
    aspectRatio: Float?,
    onSurfaceAvailable: (TextureView) -> Unit,
    onSurfaceReleased: (TextureView) -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val textureView = remember { TextureView(context) }
    val currentOnSurfaceAvailable by rememberUpdatedState(onSurfaceAvailable)
    val currentOnSurfaceReleased by rememberUpdatedState(onSurfaceReleased)

    var shownAspectRatio by remember { mutableStateOf(aspectRatio) }
    var isVideoVisible by remember { mutableStateOf(false) }
    LaunchedEffect(aspectRatio) {
        if (aspectRatio != null) shownAspectRatio = aspectRatio
    }
    LaunchedEffect(isInFront, isFirstFrameRendered) {
        when {
            isFirstFrameRendered -> isVideoVisible = true
            // The surface of the video in front was replaced and is empty until the next frame.
            isInFront -> isVideoVisible = false
        }
    }

    DisposableEffect(isInFront, textureView) {
        if (isInFront) {
            // The player draws nothing to the surface until the first frame of this video.
            isVideoVisible = false
            currentOnSurfaceAvailable(textureView)
        }
        onDispose { currentOnSurfaceReleased(textureView) }
    }

    val posterAlpha by animateFloatAsState(
        targetValue = if (isVideoVisible) 0f else 1f,
        // The poster fades out over the video, but it must cover an empty surface at once.
        animationSpec = if (isVideoVisible) tween(POSTER_FADE_DURATION_MS) else snap(),
        label = "slideshow video poster",
    )
    val isPosterShown by remember { derivedStateOf { posterAlpha > 0f } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag(SLIDESHOW_VIDEO_SLIDE_TAG)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTap,
            ),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { textureView },
            modifier = Modifier
                .then(shownAspectRatio?.let { Modifier.aspectRatio(it) } ?: Modifier.fillMaxSize())
                .testTag(SLIDESHOW_VIDEO_SURFACE_TAG),
        )

        if (isPosterShown) {
            AsyncImage(
                model = posterPath,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = posterAlpha }
                    .testTag(SLIDESHOW_VIDEO_POSTER_TAG),
            )
        }
    }
}

internal const val SLIDESHOW_VIDEO_SLIDE_TAG = "slideshow_video:slide"
internal const val SLIDESHOW_VIDEO_SURFACE_TAG = "slideshow_video:surface"
internal const val SLIDESHOW_VIDEO_POSTER_TAG = "slideshow_video:poster"
private const val POSTER_FADE_DURATION_MS = 250
