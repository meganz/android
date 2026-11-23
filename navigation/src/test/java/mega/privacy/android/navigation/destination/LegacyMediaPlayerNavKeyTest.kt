package mega.privacy.android.navigation.destination

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeContentUri
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds

class LegacyMediaPlayerNavKeyTest {

    @Test
    fun `test that serialization does not write the searched items`() {
        val json = Json.encodeToString(LegacyMediaPlayerNavKey.serializer(), navKey())

        assertThat(json).doesNotContain("searchedItems")
    }

    @Test
    fun `test that deserialization keeps the other fields when the searched items are not written`() {
        val navKey = navKey()

        val restored = Json.decodeFromString(
            LegacyMediaPlayerNavKey.serializer(),
            Json.encodeToString(LegacyMediaPlayerNavKey.serializer(), navKey),
        )

        assertThat(restored).isEqualTo(navKey.copy(searchedItems = null))
    }

    private fun navKey() = LegacyMediaPlayerNavKey(
        nodeHandle = 1L,
        nodeContentUri = NodeContentUri.RemoteContentUri(
            url = "http://127.0.0.1/file",
            shouldStopHttpSever = false,
        ),
        nodeSourceType = 2018,
        fileName = "track.mp3",
        parentHandle = 2L,
        fileHandle = 1L,
        fileTypeInfo = AudioFileTypeInfo(
            mimeType = "audio/mpeg",
            extension = "mp3",
            duration = 3.seconds,
        ),
        searchedItems = listOf(3L, 4L, 5L),
        nodeHandles = listOf(6L, 7L),
    )
}
