package mega.privacy.android.app.presentation.imagepreview.slideshow.video

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeId
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class SlideshowVideoPlaylistPlannerTest {

    private val image1 = node(1L, isVideo = false)
    private val image2 = node(2L, isVideo = false)
    private val image3 = node(3L, isVideo = false)
    private val image4 = node(4L, isVideo = false)
    private val video1 = node(11L, isVideo = true)
    private val video2 = node(12L, isVideo = true)
    private val video3 = node(13L, isVideo = true)

    @Test
    fun `test that upcomingVideos returns nothing when there is no video within the lookahead`() {
        val nodes = listOf(image1, image2, image3, image4, video1)

        assertThat(upcomingVideos(nodes, currentIndex = 0, lookahead = 3, wrapAround = false))
            .isEmpty()
    }

    @Test
    fun `test that upcomingVideos returns the next video when the current slide is an image`() {
        val nodes = listOf(image1, image2, video1, video2)

        assertThat(upcomingVideos(nodes, currentIndex = 0, lookahead = 3, wrapAround = false))
            .containsExactly(video1)
    }

    @Test
    fun `test that upcomingVideos returns the current video and the next one when the current slide is a video`() {
        val nodes = listOf(video1, image1, video2, video3)

        assertThat(upcomingVideos(nodes, currentIndex = 0, lookahead = 3, wrapAround = false))
            .containsExactly(video1, video2).inOrder()
    }

    @Test
    fun `test that upcomingVideos returns only the current video when the next one is beyond the lookahead`() {
        val nodes = listOf(video1, image1, image2, image3, image4, video2)

        assertThat(upcomingVideos(nodes, currentIndex = 0, lookahead = 3, wrapAround = false))
            .containsExactly(video1)
    }

    @Test
    fun `test that upcomingVideos returns only the current video when the lookahead is zero`() {
        val nodes = listOf(video1, video2)

        assertThat(upcomingVideos(nodes, currentIndex = 0, lookahead = 0, wrapAround = false))
            .containsExactly(video1)
    }

    @Test
    fun `test that upcomingVideos returns nothing for an image when the lookahead is zero`() {
        val nodes = listOf(image1, video1)

        assertThat(upcomingVideos(nodes, currentIndex = 0, lookahead = 0, wrapAround = false))
            .isEmpty()
    }

    @Test
    fun `test that upcomingVideos does not look past the last slide when it does not wrap around`() {
        val nodes = listOf(video1, image1, image2)

        assertThat(upcomingVideos(nodes, currentIndex = 2, lookahead = 3, wrapAround = false))
            .isEmpty()
    }

    @Test
    fun `test that upcomingVideos continues from the first slide when it wraps around`() {
        val nodes = listOf(video1, image1, image2)

        assertThat(upcomingVideos(nodes, currentIndex = 2, lookahead = 3, wrapAround = true))
            .containsExactly(video1)
    }

    @Test
    fun `test that upcomingVideos does not return the same video twice when it wraps around a short list`() {
        val nodes = listOf(video1, image1)

        assertThat(upcomingVideos(nodes, currentIndex = 0, lookahead = 3, wrapAround = true))
            .containsExactly(video1)
    }

    @Test
    fun `test that upcomingVideos returns nothing when the index is outside the list`() {
        assertThat(upcomingVideos(emptyList(), currentIndex = 0, lookahead = 3, wrapAround = true))
            .isEmpty()
    }

    private fun node(id: Long, isVideo: Boolean): ImageNode {
        val fileType = if (isVideo) mock<VideoFileTypeInfo>() else mock<StaticImageFileTypeInfo>()
        return mock {
            on { this.id } doReturn NodeId(id)
            on { type } doReturn fileType
        }
    }
}
