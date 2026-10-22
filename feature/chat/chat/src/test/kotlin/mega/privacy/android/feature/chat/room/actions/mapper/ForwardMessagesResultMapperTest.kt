package mega.privacy.android.feature.chat.room.actions.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.chat.messages.ForwardResult
import mega.privacy.android.feature.chat.room.actions.model.ForwardMessagesResult
import org.junit.jupiter.api.Test

class ForwardMessagesResultMapperTest {

    private val underTest = ForwardMessagesResultMapper()

    @Test
    fun `test that invoke returns all succeeded with the chat when all messages went to one chat`() {
        val results = listOf(ForwardResult.Success(1L), ForwardResult.Success(1L))

        assertThat(underTest(results, messagesCount = 2))
            .isEqualTo(ForwardMessagesResult.AllSucceeded(chatId = 1L, messagesCount = 2))
    }

    @Test
    fun `test that invoke returns all succeeded with no chat when the messages went to several chats`() {
        val results = listOf(ForwardResult.Success(1L), ForwardResult.Success(2L))

        assertThat(underTest(results, messagesCount = 1))
            .isEqualTo(ForwardMessagesResult.AllSucceeded(chatId = null, messagesCount = 1))
    }

    @Test
    fun `test that invoke returns all not available when no content is available`() {
        val results = listOf(ForwardResult.ErrorNotAvailable, ForwardResult.ErrorNotAvailable)

        assertThat(underTest(results, messagesCount = 2))
            .isEqualTo(ForwardMessagesResult.AllNotAvailable(messagesCount = 2))
    }

    @Test
    fun `test that invoke returns all failed when every message failed`() {
        val results = listOf(ForwardResult.GeneralError, ForwardResult.ErrorNotAvailable)

        assertThat(underTest(results, messagesCount = 2))
            .isEqualTo(ForwardMessagesResult.AllFailed(messagesCount = 2))
    }

    @Test
    fun `test that invoke returns some not available when the other messages succeeded`() {
        val results = listOf(ForwardResult.Success(1L), ForwardResult.ErrorNotAvailable)

        assertThat(underTest(results, messagesCount = 2))
            .isEqualTo(ForwardMessagesResult.SomeNotAvailable(chatId = 1L, failuresCount = 1))
    }

    @Test
    fun `test that invoke returns some failed with all the errors when a general error occurred`() {
        val results = listOf(
            ForwardResult.Success(1L),
            ForwardResult.GeneralError,
            ForwardResult.ErrorNotAvailable,
        )

        assertThat(underTest(results, messagesCount = 3))
            .isEqualTo(ForwardMessagesResult.SomeFailed(chatId = 1L, failuresCount = 2))
    }
}
