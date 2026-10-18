package mega.privacy.android.domain.entity.node

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

/**
 * The expected strings are the names of the former enum entries. They must not change, because
 * saved state and navigation keys that were written by older app versions contain them.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NodeSourceTypeSerializationTest {

    @Serializable
    private data class Holder(val sourceType: NodeSourceType, val id: Long)

    @ParameterizedTest
    @MethodSource("serializedNames")
    fun `test that encodeToString writes the former enum name`(serializedName: String) {
        val nodeSourceType = constantsBySerializedName.getValue(serializedName)

        assertThat(Json.encodeToString(nodeSourceType)).isEqualTo("\"$serializedName\"")
    }

    @ParameterizedTest
    @MethodSource("serializedNames")
    fun `test that decodeFromString returns the constant when the input is the former enum name`(
        serializedName: String,
    ) {
        val expected = constantsBySerializedName.getValue(serializedName)

        assertThat(Json.decodeFromString<NodeSourceType>("\"$serializedName\""))
            .isEqualTo(expected)
    }

    @Test
    fun `test that a serializable class that contains a NodeSourceType round trips`() {
        val holder = Holder(sourceType = NodeSourceType.INCOMING_SHARES, id = 42L)

        val encoded = Json.encodeToString(holder)

        assertThat(encoded).isEqualTo("""{"sourceType":"INCOMING_SHARES","id":42}""")
        assertThat(Json.decodeFromString<Holder>(encoded)).isEqualTo(holder)
    }

    @Test
    fun `test that every constant has a unique value`() {
        val values = constantsBySerializedName.values.map { it.value }

        assertThat(values).containsNoDuplicates()
    }

    private fun serializedNames() = constantsBySerializedName.keys.toList()

    private val constantsBySerializedName = mapOf(
        "HOME" to NodeSourceType.HOME,
        "CLOUD_DRIVE" to NodeSourceType.CLOUD_DRIVE,
        "LINKS" to NodeSourceType.LINKS,
        "RUBBISH_BIN" to NodeSourceType.RUBBISH_BIN,
        "BACKUPS" to NodeSourceType.BACKUPS,
        "OUTGOING_SHARES" to NodeSourceType.OUTGOING_SHARES,
        "INCOMING_SHARES" to NodeSourceType.INCOMING_SHARES,
        "FAVOURITES" to NodeSourceType.FAVOURITES,
        "DOCUMENTS" to NodeSourceType.DOCUMENTS,
        "AUDIO" to NodeSourceType.AUDIO,
        "OTHER" to NodeSourceType.OTHER,
        "OFFLINE" to NodeSourceType.OFFLINE,
        "VIDEOS" to NodeSourceType.VIDEOS,
        "SEARCH" to NodeSourceType.SEARCH,
        "VIDEO_PLAYLISTS" to NodeSourceType.VIDEO_PLAYLISTS,
        "RECENTS_BUCKET" to NodeSourceType.RECENTS_BUCKET,
        "TIMELINE" to NodeSourceType.TIMELINE,
        "VIDEO_RECENTLY_WATCHED" to NodeSourceType.VIDEO_RECENTLY_WATCHED,
        "FOLDER_LINK" to NodeSourceType.FOLDER_LINK,
        "FILE_LINK" to NodeSourceType.FILE_LINK,
        "CHAT" to NodeSourceType.CHAT,
        "MEDIA_PLAYER_DEFAULT" to NodeSourceType.MEDIA_PLAYER_DEFAULT,
        "MEDIA_PLAYER_VERSIONS" to NodeSourceType.MEDIA_PLAYER_VERSIONS,
        "VERSIONS" to NodeSourceType.VERSIONS,
        "MEDIA_PLAYER_IMAGE_VIEWER" to NodeSourceType.MEDIA_PLAYER_IMAGE_VIEWER,
        "MEDIA_PLAYER_ZIP_FILE" to NodeSourceType.MEDIA_PLAYER_ZIP_FILE,
        "CONTINUE_WHERE_LEFT_OFF" to NodeSourceType.CONTINUE_WHERE_LEFT_OFF,
        "ZIP_BROWSER" to NodeSourceType.ZIP_BROWSER,
    )
}
