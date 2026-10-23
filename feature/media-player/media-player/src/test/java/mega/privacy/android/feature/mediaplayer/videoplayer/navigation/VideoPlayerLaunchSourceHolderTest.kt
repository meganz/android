package mega.privacy.android.feature.mediaplayer.videoplayer.navigation

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSource
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSourceType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

/**
 * Covers the two reads the holder serves, which differ in whether they take the entry away.
 *
 * The distinction is load-bearing: the ViewModel looks at a launch to decide what to show, and
 * `VideoPlayerService` takes it to build the queue. A ViewModel that took it would leave the
 * service with nothing to play.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class VideoPlayerLaunchSourceHolderTest {

    private val underTest = VideoPlayerLaunchSourceHolder()

    @Test
    fun `test that peek leaves the source in place for the next reader`() {
        val source = launchSource()
        underTest.put(ID, source)

        underTest.peek(ID)

        assertThat(underTest.consume(ID)).isEqualTo(source)
    }

    @Test
    fun `test that peek returns null once the source has been consumed`() {
        underTest.put(ID, launchSource())
        underTest.consume(ID)

        assertThat(underTest.peek(ID)).isNull()
    }

    // A null content URI keeps this off android.net.Uri, which these tests have no need of.
    private fun launchSource(handle: Long = 7L) = VideoPlayerLaunchSource(
        contentUri = null,
        handle = handle,
        fileName = "video.mp4",
        sourceType = VideoPlayerLaunchSourceType.VideoBrowse,
    )

    private companion object {
        const val ID = "launch-id"
    }
}
