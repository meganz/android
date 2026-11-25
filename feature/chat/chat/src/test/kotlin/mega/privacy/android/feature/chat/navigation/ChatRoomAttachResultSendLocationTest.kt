package mega.privacy.android.feature.chat.navigation

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ChatRoomAttachResultSendLocationTest {

    private val sendLocation = sendLocation()

    @Test
    fun `test that equals returns true and hashCode matches when the content is equal`() {
        val other = sendLocation(snapshot = byteArrayOf(1, 2, 3))

        assertThat(sendLocation).isEqualTo(other)
        assertThat(sendLocation.hashCode()).isEqualTo(other.hashCode())
    }

    @ParameterizedTest(name = "when {0} differs")
    @MethodSource("differentSendLocations")
    fun `test that equals returns false when a property differs`(
        @Suppress("UNUSED_PARAMETER") property: String,
        other: ChatRoomAttachResult.SendLocation,
    ) {
        assertThat(sendLocation).isNotEqualTo(other)
    }

    private fun differentSendLocations() = listOf(
        Arguments.of("chatId", sendLocation(chatId = 2L)),
        Arguments.of("latitude", sendLocation(latitude = 1.0)),
        Arguments.of("longitude", sendLocation(longitude = 1.0)),
        Arguments.of("snapshot", sendLocation(snapshot = byteArrayOf(1, 2, 4))),
        Arguments.of("editingMessageId", sendLocation(editingMessageId = null)),
    )

    private fun sendLocation(
        chatId: Long = 1L,
        latitude: Double = -36.8485,
        longitude: Double = 174.7633,
        snapshot: ByteArray = byteArrayOf(1, 2, 3),
        editingMessageId: Long? = 10L,
    ) = ChatRoomAttachResult.SendLocation(
        chatId = chatId,
        latitude = latitude,
        longitude = longitude,
        snapshot = snapshot,
        editingMessageId = editingMessageId,
    )
}
