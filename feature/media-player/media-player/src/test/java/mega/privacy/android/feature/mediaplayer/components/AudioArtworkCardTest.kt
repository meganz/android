package mega.privacy.android.feature.mediaplayer.components

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.SuccessResult
import coil3.test.FakeImageLoaderEngine
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.thumbnail.PreviewRequest
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailRequest
import mega.privacy.android.feature.mediaplayer.data.model.EmbeddedArtwork
import mega.privacy.android.feature.mediaplayer.presentation.model.TrackArtwork
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The card reports the topmost image it drew, so each source gets a bitmap of its own size and
 * the reported bitmap names the layer the card settled on.
 */
@OptIn(DelicateCoilApi::class)
@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class AudioArtworkCardTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val thumbnailData = ThumbnailRequest(NodeId(1L))
    private val previewData = PreviewRequest(NodeId(1L))
    private val artworkUri = "file:///tags.jpg"

    private val thumbnailBitmap = bitmap(10)
    private val previewBitmap = bitmap(20)
    private val embeddedBitmap = bitmap(30)

    private val embeddedBytes = byteArrayOf(1, 2, 3)
    private val embeddedArtwork = EmbeddedArtwork(mediaId = "1", bytes = embeddedBytes)

    private val reported = mutableListOf<Bitmap?>()
    private var artworkUriRequested = false
    private var embeddedRequested = false
    private var embeddedCacheKey: String? = null

    @After
    fun resetImageLoader() {
        SingletonImageLoader.reset()
    }

    @Test
    fun `test that the card reports the preview when both images load`() {
        installImageLoader()

        setContent(mutableStateOf(artwork(artworkUri = null)))

        composeTestRule.waitUntil(WAIT_MS) { reported.lastOrNull() === previewBitmap }
    }

    @Test
    fun `test that the card reports the thumbnail when the preview fails`() {
        installImageLoader(previewLoads = false)

        setContent(mutableStateOf(artwork(artworkUri = null)))

        composeTestRule.waitUntil(WAIT_MS) { reported.lastOrNull() === thumbnailBitmap }
    }

    @Test
    fun `test that the card reports no bitmap when the track has no artwork`() {
        installImageLoader()

        setContent(mutableStateOf(null))

        composeTestRule.waitUntil(WAIT_MS) { reported.isNotEmpty() }
        assertThat(reported.last()).isNull()
    }

    /**
     * The thumbnail does not reload when another of the track's images changes, so a card that
     * discarded its result would have nothing left to report.
     */
    @Test
    fun `test that the card keeps the thumbnail result when the track artwork changes`() {
        installImageLoader()
        val state = mutableStateOf<TrackArtwork?>(artwork(artworkUri = null))
        setContent(state)
        composeTestRule.waitUntil(WAIT_MS) { reported.lastOrNull() === previewBitmap }

        // Verified by removing it: without this call the card never sees the new artwork.
        composeTestRule.runOnIdle {
            state.value = artwork(artworkUri = artworkUri)
            Snapshot.sendApplyNotifications()
        }
        composeTestRule.waitUntil(WAIT_MS) { reported.lastOrNull() === thumbnailBitmap }

        // Again once the artwork has been requested, so the fallback is not read too early.
        composeTestRule.waitUntil(WAIT_MS) { artworkUriRequested }
        composeTestRule.waitForIdle()
        assertThat(reported.last()).isSameInstanceAs(thumbnailBitmap)
    }

    /**
     * The other side of the keying. A track with no images composes no loader, so nothing would
     * overwrite a bitmap held from the previous track and its colour would carry over.
     */
    @Test
    fun `test that the card reports no bitmap once a track with no artwork follows one with it`() {
        installImageLoader()
        val state = mutableStateOf<TrackArtwork?>(artwork(artworkUri = null))
        setContent(state)
        composeTestRule.waitUntil(WAIT_MS) { reported.lastOrNull() === previewBitmap }
        val reportsBefore = reported.size

        composeTestRule.runOnIdle {
            state.value = TrackArtwork(
                artworkUri = null,
                thumbnailData = null,
                previewData = null,
                embeddedArtwork = null,
            )
            Snapshot.sendApplyNotifications()
        }

        composeTestRule.waitUntil(WAIT_MS) {
            reported.size > reportsBefore && reported.last() == null
        }
    }

    /**
     * The embedded cover is the same size as the preview, so loading it when the preview is
     * going to arrive would fetch a second image for no gain.
     */
    @Test
    fun `test that the card does not request the embedded cover when the preview loads`() {
        installImageLoader()

        setContent(mutableStateOf(artwork(embeddedArtwork = embeddedArtwork)))

        composeTestRule.waitUntil(WAIT_MS) { reported.lastOrNull() === previewBitmap }
        composeTestRule.waitForIdle()
        assertThat(embeddedRequested).isFalse()
    }

    @Test
    fun `test that the card draws the embedded cover when the preview fails`() {
        installImageLoader(previewLoads = false)

        setContent(mutableStateOf(artwork(embeddedArtwork = embeddedArtwork)))

        composeTestRule.waitUntil(WAIT_MS) { reported.lastOrNull() === embeddedBitmap }
    }

    /**
     * The next track has no tag cover, so the one this card drew must not stay up as its colour.
     */
    @Test
    fun `test that the card drops the embedded cover when the next track has none`() {
        installImageLoader(previewLoads = false)
        val state = mutableStateOf<TrackArtwork?>(artwork(embeddedArtwork = embeddedArtwork))
        setContent(state)
        composeTestRule.waitUntil(WAIT_MS) { reported.lastOrNull() === embeddedBitmap }

        composeTestRule.runOnIdle {
            state.value = artwork(embeddedArtwork = null)
            Snapshot.sendApplyNotifications()
        }

        composeTestRule.waitUntil(WAIT_MS) { reported.lastOrNull() === thumbnailBitmap }
    }

    /**
     * Coil has no key for a ByteArray, so a request without an explicit one never reaches the
     * memory cache and the cover is decoded again every time.
     */
    @Test
    fun `test that the embedded cover request carries a memory cache key`() {
        installImageLoader(previewLoads = false)

        setContent(mutableStateOf(artwork(embeddedArtwork = embeddedArtwork)))

        composeTestRule.waitUntil(WAIT_MS) { reported.lastOrNull() === embeddedBitmap }
        assertThat(embeddedCacheKey).isEqualTo(embeddedArtwork.memoryCacheKey())
    }

    /**
     * A track with no MEGA node has neither thumbnail nor preview, so the colour has to wait for
     * the tag cover rather than report none and change again once it lands.
     */
    @Test
    fun `test that the card waits for the embedded cover when it is the only image`() {
        installImageLoader(previewLoads = false)

        setContent(
            mutableStateOf(
                artwork(
                    thumbnailData = null,
                    previewData = null,
                    embeddedArtwork = embeddedArtwork,
                )
            )
        )

        composeTestRule.waitUntil(WAIT_MS) { reported.isNotEmpty() }
        assertThat(reported.first()).isSameInstanceAs(embeddedBitmap)
    }

    private fun artwork(
        artworkUri: String? = null,
        thumbnailData: ThumbnailRequest? = this.thumbnailData,
        previewData: PreviewRequest? = this.previewData,
        embeddedArtwork: EmbeddedArtwork? = null,
    ) = TrackArtwork(
        artworkUri = artworkUri,
        thumbnailData = thumbnailData,
        previewData = previewData,
        embeddedArtwork = embeddedArtwork,
    )

    private fun setContent(artwork: MutableState<TrackArtwork?>) {
        composeTestRule.setContent {
            AndroidTheme(isDark = true) {
                AudioArtworkCard(
                    artwork = artwork.value,
                    isPhaseTwoEnabled = true,
                    onArtworkLoaded = { reported += it },
                    modifier = Modifier.size(240.dp),
                )
            }
        }
    }

    private fun installImageLoader(previewLoads: Boolean = true) {
        val engine = FakeImageLoaderEngine.Builder()
            .intercept({ it == thumbnailData }, thumbnailBitmap.asImage())
            .apply {
                if (previewLoads) {
                    intercept({ it == previewData }, previewBitmap.asImage())
                } else {
                    intercept(predicate = { it == previewData }, interceptor = ::failure)
                }
            }
            // The tag artwork is the one image that can arrive late, and it is given a failure so
            // the card has to fall back to what it loaded before.
            .intercept(
                predicate = { it == artworkUri },
                interceptor = { chain ->
                    artworkUriRequested = true
                    failure(chain)
                },
            )
            .intercept(
                predicate = { it == embeddedBytes },
                interceptor = { chain ->
                    embeddedRequested = true
                    embeddedCacheKey = chain.request.memoryCacheKey
                    SuccessResult(
                        image = embeddedBitmap.asImage(),
                        request = chain.request,
                        dataSource = DataSource.MEMORY,
                    )
                },
            )
            .build()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(ApplicationProvider.getApplicationContext<Context>())
                .components { add(engine) }
                .build()
        )
    }

    private fun failure(chain: Interceptor.Chain) = ErrorResult(
        image = null,
        request = chain.request,
        throwable = IllegalStateException("Image file is null"),
    )

    private fun bitmap(size: Int) = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)

    private companion object {
        // The rule's own default of one second is tight on a loaded machine.
        const val WAIT_MS = 5_000L
    }
}
