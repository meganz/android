package mega.privacy.android.shared.nodes.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import coil3.ImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePainter
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import coil3.compose.asPainter
import coil3.decode.DataSource
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.request.ErrorResult
import coil3.request.SuccessResult
import com.android.tools.screenshot.PreviewTest
import kotlinx.coroutines.Dispatchers
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailData
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailRequest
import mega.privacy.android.icon.pack.R as iconPackR

/**
 * Goldens for the blur of a sensitive node thumbnail below API 31.
 *
 * They render at API 30 only, because layoutlib does not draw `Modifier.blur`. They cover the
 * image, not the layout: layoutlib captures before the thumbnail's loaded state recomposes.
 */
class NodeThumbnailViewScreenshotTest {

    @PreviewTest
    @Preview(apiLevel = 30)
    @Composable
    fun SensitiveNodeThumbnail() {
        SampleThumbnailNodeThumbnailView(blurImage = true)
    }

    @PreviewTest
    @Preview(apiLevel = 30)
    @Composable
    fun NodeThumbnail() {
        SampleThumbnailNodeThumbnailView(blurImage = false)
    }
}

@OptIn(ExperimentalCoilApi::class)
@Composable
private fun SampleThumbnailNodeThumbnailView(blurImage: Boolean) {
    val context = LocalContext.current
    val imageLoader = remember(context) {
        ImageLoader.Builder(context)
            .coroutineContext(Dispatchers.Unconfined)
            .components { add(SampleThumbnailFetcherFactory) }
            .build()
    }
    val previewHandler = remember(imageLoader) {
        AsyncImagePreviewHandler { _, request ->
            when (val result = imageLoader.execute(request)) {
                is SuccessResult -> AsyncImagePainter.State.Success(
                    result.image.asPainter(request.context),
                    result,
                )

                is ErrorResult -> AsyncImagePainter.State.Error(
                    result.image?.asPainter(request.context),
                    result,
                )
            }
        }
    }
    CompositionLocalProvider(LocalAsyncImagePreviewHandler provides previewHandler) {
        NodeThumbnailView(
            data = ThumbnailRequest(NodeId(1L)),
            contentDescription = null,
            defaultImage = iconPackR.drawable.ic_image_medium_solid,
            modifier = Modifier.size(120.dp),
            blurImage = blurImage,
        )
    }
}

// A memory cache hit skips the crossfade, whose first frame is empty in the capture.
private val SampleThumbnailFetcherFactory = Fetcher.Factory<ThumbnailData> { _, _, _ ->
    Fetcher {
        ImageFetchResult(
            image = sampleBitmap().asImage(),
            isSampled = false,
            dataSource = DataSource.MEMORY_CACHE,
        )
    }
}

private fun sampleBitmap(): Bitmap = createBitmap(200, 200).apply {
    val canvas = Canvas(this)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    repeat(10) { stripe ->
        paint.color = if (stripe % 2 == 0) 0xFF1565C0.toInt() else 0xFFFFC107.toInt()
        canvas.drawRect(stripe * 20f, 0f, stripe * 20f + 20f, 200f, paint)
    }
    paint.color = 0xFFFFFFFF.toInt()
    canvas.drawCircle(100f, 100f, 50f, paint)
}
