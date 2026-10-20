package mega.privacy.android.feature.chat.room.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.chat.messages.reactions.Reaction
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

class UiReactionMapperTest {

    private lateinit var underTest: UiReactionMapper

    private val emojiShortCodeMapper = mock<EmojiShortCodeMapper>()

    @BeforeEach
    fun setUp() {
        whenever(emojiShortCodeMapper(any())).thenReturn(SHORT_CODE)
        underTest = UiReactionMapper(emojiShortCodeMapper = emojiShortCodeMapper)
    }

    @AfterEach
    fun tearDown() {
        reset(emojiShortCodeMapper)
    }

    @Test
    fun `test that invoke maps the reaction fields`() {
        val reaction = reaction(emoji = "emoji", count = 2, hasMe = true)

        val actual = underTest(reaction)

        assertThat(actual.reaction).isEqualTo("emoji")
        assertThat(actual.count).isEqualTo(2)
        assertThat(actual.hasMe).isTrue()
    }

    @Test
    fun `test that invoke sets the short code from the emoji short code mapper`() {
        whenever(emojiShortCodeMapper("emoji")).thenReturn(":smile:")

        val actual = underTest(reaction(emoji = "emoji"))

        assertThat(actual.shortCode).isEqualTo(":smile:")
    }

    @Test
    fun `test that invoke maps each user handle to a reaction user`() {
        val actual = underTest(reaction(userHandles = listOf(1L, 2L, 3L)))

        assertThat(actual.userList.map { it.userHandle }).containsExactly(1L, 2L, 3L).inOrder()
    }

    @Test
    fun `test that invoke returns an empty list when there are no reactions`() {
        assertThat(underTest(emptyList())).isEmpty()
    }

    @Test
    fun `test that invoke maps every reaction of the list in order`() {
        val reactions = listOf(reaction(emoji = "first"), reaction(emoji = "second"))

        val actual = underTest(reactions)

        assertThat(actual.map { it.reaction }).containsExactly("first", "second").inOrder()
    }

    @Test
    fun `test that invoke leaves out a reaction when its short code cannot be found`() {
        whenever(emojiShortCodeMapper("broken")).thenThrow(IllegalStateException())
        val reactions = listOf(reaction(emoji = "broken"), reaction(emoji = "valid"))

        val actual = underTest(reactions)

        assertThat(actual.map { it.reaction }).containsExactly("valid")
    }

    private fun reaction(
        emoji: String = "emoji",
        count: Int = 1,
        userHandles: List<Long> = listOf(1L),
        hasMe: Boolean = false,
    ) = Reaction(
        reaction = emoji,
        count = count,
        userHandles = userHandles,
        hasMe = hasMe,
    )

    private companion object {
        const val SHORT_CODE = ":short_code:"
    }
}
