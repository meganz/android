package mega.privacy.android.feature.chat.room.info

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class ChatRoomInfoViewModelArgsTest {

    @Test
    fun `test that toString does not contain the chat link when the chat link is set`() {
        val chatLink = "https://mega.nz/chat/secretHandle#secretKey"

        val actual = ChatRoomInfoViewModel.Args(
            chatId = 123L,
            chatLink = chatLink,
            requireJoin = true,
        ).toString()

        assertThat(actual).doesNotContain(chatLink)
        assertThat(actual).doesNotContain("secretKey")
        assertThat(actual).contains("chatId=123")
        assertThat(actual).contains("hasChatLink=true")
        assertThat(actual).contains("requireJoin=true")
    }

    @Test
    fun `test that toString reports no chat link when the chat link is null`() {
        val actual = ChatRoomInfoViewModel.Args(
            chatId = 123L,
            chatLink = null,
            requireJoin = false,
        ).toString()

        assertThat(actual).contains("hasChatLink=false")
        assertThat(actual).contains("requireJoin=false")
    }
}
