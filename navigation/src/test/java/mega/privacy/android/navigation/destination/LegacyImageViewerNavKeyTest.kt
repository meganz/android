package mega.privacy.android.navigation.destination

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test

class LegacyImageViewerNavKeyTest {

    @Test
    fun `test that serialization does not write the node IDs`() {
        val navKey = LegacyImageViewerNavKey(
            nodeHandle = 1L,
            parentNodeHandle = 2L,
            nodeIds = listOf(1L, 3L, 4L),
            preserveNodeIdsOrder = true,
        )

        val json = Json.encodeToString(LegacyImageViewerNavKey.serializer(), navKey)

        assertThat(json).doesNotContain("nodeIds")
    }

    @Test
    fun `test that deserialization keeps the other fields when the node IDs are not written`() {
        val navKey = LegacyImageViewerNavKey(
            nodeHandle = 1L,
            parentNodeHandle = 2L,
            nodeSourceType = 3,
            nodeIds = listOf(1L, 3L, 4L),
            isInShare = true,
            bucketId = "bucket",
            preserveNodeIdsOrder = true,
        )

        val restored = Json.decodeFromString(
            LegacyImageViewerNavKey.serializer(),
            Json.encodeToString(LegacyImageViewerNavKey.serializer(), navKey),
        )

        assertThat(restored).isEqualTo(navKey.copy(nodeIds = null))
    }
}
