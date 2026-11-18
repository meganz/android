package mega.privacy.android.app.presentation.imagepreview.slideshow.view

import android.view.TextureView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class SlideshowVideoContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val onSurfaceAvailable = mock<(TextureView) -> Unit>()
    private val onSurfaceReleased = mock<(TextureView) -> Unit>()
    private val onTap = mock<() -> Unit>()

    private var isInFront by mutableStateOf(false)
    private var isFirstFrameRendered by mutableStateOf(false)
    private var isShown by mutableStateOf(true)

    @Test
    fun `test that the poster is shown when the video has not drawn its first frame`() {
        setContent(isInFront = true, isFirstFrameRendered = false)

        composeRule.onNodeWithTag(SLIDESHOW_VIDEO_POSTER_TAG, useUnmergedTree = true).assertExists()
    }

    @Test
    fun `test that the poster is removed when the video has drawn its first frame`() {
        setContent(isInFront = true, isFirstFrameRendered = false)

        showFirstFrame()
    }

    @Test
    fun `test that the surface is given to the player when the video is in front`() {
        setContent(isInFront = true, isFirstFrameRendered = false)

        verify(onSurfaceAvailable).invoke(any())
    }

    @Test
    fun `test that the surface is not given to the player when the video is not in front`() {
        setContent(isInFront = false, isFirstFrameRendered = false)

        verify(onSurfaceAvailable, never()).invoke(any())
    }

    @Test
    fun `test that the surface is given to the player when the video comes to the front`() {
        setContent(isInFront = false, isFirstFrameRendered = false)

        isInFront = true
        composeRule.waitForIdle()

        verify(onSurfaceAvailable).invoke(any())
    }

    @Test
    fun `test that the surface is released when the video leaves the front`() {
        setContent(isInFront = true, isFirstFrameRendered = false)

        isInFront = false
        composeRule.waitForIdle()

        verify(onSurfaceReleased).invoke(any())
    }

    @Test
    fun `test that the same surface is released when the slide leaves the composition`() {
        setContent(isInFront = true, isFirstFrameRendered = false)
        val surface = argumentCaptor<TextureView>()
        verify(onSurfaceAvailable).invoke(surface.capture())

        isShown = false
        composeRule.waitForIdle()

        verify(onSurfaceReleased).invoke(surface.firstValue)
    }

    @Test
    fun `test that the poster stays removed when the video leaves the front after it drew a frame`() {
        setContent(isInFront = true, isFirstFrameRendered = false)
        showFirstFrame()

        isInFront = false
        isFirstFrameRendered = false
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1_000)

        composeRule.onNodeWithTag(SLIDESHOW_VIDEO_POSTER_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the poster is shown again when the video comes back to the front`() {
        setContent(isInFront = true, isFirstFrameRendered = false)
        showFirstFrame()
        isInFront = false
        isFirstFrameRendered = false
        composeRule.waitForIdle()

        isInFront = true
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1_000)

        composeRule.onNodeWithTag(SLIDESHOW_VIDEO_POSTER_TAG, useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun `test that the poster is shown again when the video in front loses its first frame`() {
        setContent(isInFront = true, isFirstFrameRendered = false)
        showFirstFrame()

        isFirstFrameRendered = false
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(SLIDESHOW_VIDEO_POSTER_TAG, useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun `test that the poster stays when the video leaves the front before it drew a frame`() {
        setContent(isInFront = true, isFirstFrameRendered = false)

        isInFront = false
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1_000)

        composeRule.onNodeWithTag(SLIDESHOW_VIDEO_POSTER_TAG, useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun `test that tapping the slide calls onTap`() {
        setContent(isInFront = true, isFirstFrameRendered = false)

        composeRule.onNodeWithTag(SLIDESHOW_VIDEO_SLIDE_TAG).performClick()

        verify(onTap).invoke()
    }

    /**
     * Reports the first frame and waits for the poster to fade out. The wait for idle comes
     * first, because a state that is set and changed back before the UI recomposes is never seen
     * by the composable.
     */
    private fun showFirstFrame() {
        isFirstFrameRendered = true
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.onNodeWithTag(SLIDESHOW_VIDEO_POSTER_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    private fun setContent(isInFront: Boolean, isFirstFrameRendered: Boolean) {
        this.isInFront = isInFront
        this.isFirstFrameRendered = isFirstFrameRendered
        composeRule.setContent {
            if (isShown) {
                SlideshowVideoContent(
                    posterPath = null,
                    isInFront = this.isInFront,
                    isFirstFrameRendered = this.isFirstFrameRendered,
                    aspectRatio = null,
                    onSurfaceAvailable = onSurfaceAvailable,
                    onSurfaceReleased = onSurfaceReleased,
                    onTap = onTap,
                )
            }
        }
    }
}
