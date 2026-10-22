package mega.privacy.android.feature.chat.components.video

import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.SurfaceTexture
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.createBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer

/**
 * One frame of a video stream.
 *
 * @property width Width of the frame in pixels.
 * @property height Height of the frame in pixels.
 * @property pixels The pixels of the frame in ARGB_8888 format, 4 bytes for each pixel.
 */
class VideoFrame(
    val width: Int,
    val height: Int,
    val pixels: ByteArray,
)

/**
 * Shows the frames of a video stream, scaled to fill the view and centred, so that the edges of a
 * frame with a different aspect ratio are cropped.
 *
 * The view collects [frames] only while the lifecycle is at least started, so that a stream does
 * not render while the screen is not visible.
 *
 * @param frames The frames to show.
 * @param modifier [Modifier] for the view.
 * @param isMirrored True to flip each frame horizontally, as for the preview of a front camera.
 */
@Composable
fun VideoTextureView(
    frames: Flow<VideoFrame>,
    modifier: Modifier = Modifier,
    isMirrored: Boolean = false,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var textureView by remember { mutableStateOf<TextureView?>(null) }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            TextureView(context).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surface: SurfaceTexture,
                        width: Int,
                        height: Int,
                    ) {
                        textureView = this@apply
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surface: SurfaceTexture,
                        width: Int,
                        height: Int,
                    ) = Unit

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        textureView = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }
        },
    )

    val view = textureView ?: return
    LaunchedEffect(view, frames, isMirrored) {
        val renderer = VideoFrameRenderer(view, isMirrored)
        try {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                frames.collectLatest { renderer.draw(it) }
            }
        } finally {
            renderer.release()
        }
    }
}

/**
 * Draws frames on a [TextureView] and reuses one bitmap while the frame size does not change.
 */
private class VideoFrameRenderer(
    private val view: TextureView,
    private val isMirrored: Boolean,
) {
    private var bitmap: Bitmap? = null

    suspend fun draw(frame: VideoFrame) {
        if (!frame.isComplete() || view.width == 0 || view.height == 0) return
        val frameBitmap = withContext(Dispatchers.Default) {
            bitmapFor(frame).apply { copyPixelsFromBuffer(ByteBuffer.wrap(frame.pixels)) }
        }
        val canvas = view.lockCanvas() ?: return
        try {
            canvas.save()
            if (isMirrored) {
                canvas.scale(-1f, 1f, canvas.width / 2f, canvas.height / 2f)
            }
            canvas.drawBitmap(
                frameBitmap,
                null,
                centerCrop(frame.width, frame.height, canvas.width, canvas.height),
                null,
            )
            canvas.restore()
        } finally {
            view.unlockCanvasAndPost(canvas)
        }
    }

    fun release() {
        bitmap?.recycle()
        bitmap = null
    }

    private fun bitmapFor(frame: VideoFrame): Bitmap {
        val current = bitmap
        if (current != null && current.width == frame.width && current.height == frame.height) {
            return current
        }
        current?.recycle()
        return createBitmap(frame.width, frame.height).also { bitmap = it }
    }

    private fun VideoFrame.isComplete() =
        width > 0 && height > 0 && pixels.size >= width * height * BYTES_PER_PIXEL

    private fun centerCrop(frameWidth: Int, frameHeight: Int, viewWidth: Int, viewHeight: Int): Rect {
        val scale = maxOf(
            viewWidth.toFloat() / frameWidth,
            viewHeight.toFloat() / frameHeight,
        )
        val width = (frameWidth * scale).toInt()
        val height = (frameHeight * scale).toInt()
        val left = (viewWidth - width) / 2
        val top = (viewHeight - height) / 2
        return Rect(left, top, left + width, top + height)
    }

    private companion object {
        const val BYTES_PER_PIXEL = 4
    }
}
