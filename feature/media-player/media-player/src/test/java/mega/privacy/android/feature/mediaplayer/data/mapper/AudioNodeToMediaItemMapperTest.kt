package mega.privacy.android.feature.mediaplayer.data.mapper

import android.net.Uri
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedAudioNode
import mega.privacy.android.feature.mediaplayer.data.MediaHandleStore
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import kotlin.time.Duration.Companion.seconds

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class AudioNodeToMediaItemMapperTest {

    private lateinit var underTest: AudioNodeToMediaItemMapper
    private lateinit var mediaHandleStore: MediaHandleStore
    private val mediaCacheKeyMapper = mock<MediaCacheKeyMapper>()

    private val uri: Uri = mock()

    @BeforeEach
    fun setUp() {
        mediaHandleStore = MediaHandleStore()
        reset(mediaCacheKeyMapper)
        underTest = AudioNodeToMediaItemMapper(mediaHandleStore, mediaCacheKeyMapper)
    }

    @Test
    fun `test that invoke with node assigns a UUID media id mapped to the node handle`() {
        val handle = 123L
        val node = mock<TypedAudioNode>().also {
            whenever(it.id).thenReturn(NodeId(handle))
            whenever(it.name).thenReturn(null)
            whenever(it.duration).thenReturn(0.seconds)
        }

        val result = underTest(node, uri)

        assertThat(mediaHandleStore.getHandle(result.mediaId)).isEqualTo(handle)
        assertThat(result.mediaId).matches(
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"
        )
    }

    @Test
    fun `test that invoke with node sets uri correctly`() {
        val node = mock<TypedAudioNode>().also {
            whenever(it.id).thenReturn(NodeId(1L))
            whenever(it.duration).thenReturn(0.seconds)
        }

        val result = underTest(node, uri)

        assertThat(result.localConfiguration?.uri).isEqualTo(uri)
    }

    @Test
    fun `test that invoke with raw fields assigns a UUID media id mapped to the handle`() {
        val handle = 456L

        val result = underTest(handle = handle, uri = uri)

        assertThat(mediaHandleStore.getHandle(result.mediaId)).isEqualTo(handle)
        assertThat(result.mediaId).matches(
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"
        )
    }

    @Test
    fun `test that invoke with raw fields does not map the media id when the handle is null`() {
        val result = underTest(handle = null, uri = uri)

        assertThat(mediaHandleStore.getHandle(result.mediaId)).isNull()
        assertThat(result.localConfiguration?.uri).isEqualTo(uri)
    }

    @Test
    fun `test that invoke with raw fields sets uri correctly`() {
        val result = underTest(handle = 1L, uri = uri)

        assertThat(result.localConfiguration?.uri).isEqualTo(uri)
    }

    @Test
    fun `test that invoke with node sets node name as display title and leaves title unset`() {
        val node = mock<TypedAudioNode>().also {
            whenever(it.id).thenReturn(NodeId(1L))
            whenever(it.name).thenReturn("my song.mp3")
            whenever(it.duration).thenReturn(0.seconds)
        }

        val result = underTest(node, uri)

        assertThat(result.mediaMetadata.displayTitle?.toString()).isEqualTo("my song.mp3")
        assertThat(result.mediaMetadata.title).isNull()
    }

    @Test
    fun `test that invoke with raw fields sets displayName as display title and leaves title unset`() {
        val result = underTest(handle = 1L, uri = uri, displayName = "track.mp3")

        assertThat(result.mediaMetadata.displayTitle?.toString()).isEqualTo("track.mp3")
        assertThat(result.mediaMetadata.title).isNull()
    }

    @Test
    fun `test that invoke with raw fields does not set media metadata when displayName is null`() {
        val result = underTest(handle = 1L, uri = uri)

        assertThat(result.mediaMetadata.title).isNull()
        assertThat(result.mediaMetadata.displayTitle).isNull()
    }

    @Test
    fun `test that invoke with node sets the node duration on the media item`() {
        val node = mock<TypedAudioNode>().also {
            whenever(it.id).thenReturn(NodeId(1L))
            whenever(it.name).thenReturn("my song.mp3")
            whenever(it.duration).thenReturn(295.seconds)
        }

        val result = underTest(node, uri)

        assertThat(result.mediaMetadata.durationMs).isEqualTo(295_000L)
    }

    @Test
    fun `test that invoke with raw fields sets the given duration on the media item`() {
        val result = underTest(handle = 1L, uri = uri, durationMs = 184_000L)

        assertThat(result.mediaMetadata.durationMs).isEqualTo(184_000L)
    }

    @Test
    fun `test that invoke with raw fields leaves the duration unset when none is given`() {
        val result = underTest(handle = 1L, uri = uri, displayName = "track.mp3")

        assertThat(result.mediaMetadata.durationMs).isNull()
    }

    @Test
    fun `test that invoke with node sets the cache key of the node handle`() {
        val node = mock<TypedAudioNode>().also {
            whenever(it.id).thenReturn(NodeId(789L))
            whenever(it.duration).thenReturn(0.seconds)
        }
        whenever(mediaCacheKeyMapper(789L, uri)).thenReturn("key-789")

        val result = underTest(node, uri)

        assertThat(result.localConfiguration?.customCacheKey).isEqualTo("key-789")
    }

    @Test
    fun `test that invoke with raw fields leaves the cache key unset when the mapper returns null`() {
        whenever(mediaCacheKeyMapper(1L, uri)).thenReturn(null)

        val result = underTest(handle = 1L, uri = uri)

        assertThat(result.localConfiguration?.customCacheKey).isNull()
    }

    @Test
    fun `test that invoke with raw fields leaves the cache key unset when the handle is null`() {
        val result = underTest(handle = null, uri = uri)

        assertThat(result.localConfiguration?.customCacheKey).isNull()
    }
}
