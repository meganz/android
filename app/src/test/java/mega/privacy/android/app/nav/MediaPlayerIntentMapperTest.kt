package mega.privacy.android.app.nav

import android.app.Application
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_ORDER_GET_CHILDREN
import mega.privacy.android.core.nodecomponents.mapper.NodeContentUriIntentMapper
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.navigation.ExtraConstant.INTENT_EXTRA_KEY_RESUME_FROM_SAVED_POSITION
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import kotlin.time.Duration.Companion.seconds

/**
 * Covers the launch extras [MediaPlayerIntentMapper] writes. `AudioPlayQueueParams` reads them
 * back, so a key only one side knows would be caught end to end and nowhere earlier.
 *
 * Robolectric, because the mapper builds a real [android.content.Intent]. JUnit4 rather than the
 * project's usual JUnit5 follows from that: Robolectric ships a runner, not a Jupiter extension.
 */
@RunWith(RobolectricTestRunner::class)
class MediaPlayerIntentMapperTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()

    private val underTest = MediaPlayerIntentMapper(
        nodeContentUriIntentMapper = mock<NodeContentUriIntentMapper>(),
    )

    private suspend fun buildIntent(resumeFromSavedPosition: Boolean = false) = underTest(
        context = application,
        contentUri = NodeContentUri.RemoteContentUri("http://127.0.0.1:4443/abc/song.mp3", true),
        fileTypeInfo = AudioFileTypeInfo("audio/mpeg", "mp3", 180.seconds),
        sortOrder = SortOrder.ORDER_NONE,
        name = "song.mp3",
        handle = 123L,
        parentHandle = 456L,
        isFolderLink = false,
        resumeFromSavedPosition = resumeFromSavedPosition,
    )

    @Test
    fun `test that invoke sets the resume extra when the launch asks to resume`() = runTest {
        val intent = buildIntent(resumeFromSavedPosition = true)

        assertThat(intent.getBooleanExtra(INTENT_EXTRA_KEY_RESUME_FROM_SAVED_POSITION, false))
            .isTrue()
    }

    @Test
    fun `test that invoke leaves the resume extra out when the launch does not ask to resume`() =
        runTest {
            val intent = buildIntent(resumeFromSavedPosition = false)

            assertThat(intent.hasExtra(INTENT_EXTRA_KEY_RESUME_FROM_SAVED_POSITION)).isFalse()
        }

    @Test
    fun `test that invoke leaves the resume extra out by default`() = runTest {
        val intent = buildIntent()

        assertThat(intent.hasExtra(INTENT_EXTRA_KEY_RESUME_FROM_SAVED_POSITION)).isFalse()
    }

    @Test
    fun `test that invoke sets the sort order extra when the type opens in the MEGA player`() =
        runTest {
            val intent = buildIntent()

            assertThat(intent.hasExtra(INTENT_EXTRA_KEY_ORDER_GET_CHILDREN)).isTrue()
        }

    @Test
    fun `test that invoke adds no extras when an unsupported type opens in an external app`() =
        runTest {
            val intent = underTest(
                context = application,
                contentUri = NodeContentUri.RemoteContentUri("http://127.0.0.1:4443/abc/clip.wmv", true),
                fileTypeInfo = VideoFileTypeInfo("video/x-ms-wmv", "wmv", 60.seconds),
                sortOrder = SortOrder.ORDER_DEFAULT_ASC,
                name = "clip.wmv",
                handle = 123L,
                parentHandle = 456L,
                isFolderLink = false,
                searchedItems = listOf(1L, 2L),
                resumeFromSavedPosition = true,
            )

            assertThat(intent.action).isEqualTo(Intent.ACTION_VIEW)
            assertThat(intent.extras).isNull()
            assertThat(intent.flags and Intent.FLAG_ACTIVITY_SINGLE_TOP).isEqualTo(0)
        }
}
