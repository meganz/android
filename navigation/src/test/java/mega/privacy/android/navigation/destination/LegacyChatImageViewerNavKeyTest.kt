package mega.privacy.android.navigation.destination

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test

class LegacyChatImageViewerNavKeyTest {

    private val navKey = LegacyChatImageViewerNavKey(
        chatId = 1L,
        nodeHandle = 2L,
        messageIds = listOf(3L, 4L, 5L),
    )

    @Test
    fun `test that serialization does not write the message IDs`() {
        val json = Json.encodeToString(LegacyChatImageViewerNavKey.serializer(), navKey)

        assertThat(json).doesNotContain("messageIds")
    }

    @Test
    fun `test that deserialization keeps the other fields when the message IDs are not written`() {
        val restored = Json.decodeFromString(
            LegacyChatImageViewerNavKey.serializer(),
            Json.encodeToString(LegacyChatImageViewerNavKey.serializer(), navKey),
        )

        assertThat(restored).isEqualTo(navKey.copy(messageIds = emptyList()))
    }
}
