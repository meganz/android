package mega.privacy.android.feature.chat.room.actions

import androidx.compose.runtime.saveable.SaverScope
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class ChatMessageSelectionStateTest {

    @Test
    fun `test that enableSelectMode starts select mode with no selection when no id is given`() {
        val underTest = ChatMessageSelectionState()

        underTest.enableSelectMode()

        assertThat(underTest.isSelectMode).isTrue()
        assertThat(underTest.selectedIds).isEmpty()
    }

    @Test
    fun `test that enableSelectMode selects the message when an id is given`() {
        val underTest = ChatMessageSelectionState()

        underTest.enableSelectMode(messageId = 1L)

        assertThat(underTest.isSelectMode).isTrue()
        assertThat(underTest.selectedIds).containsExactly(1L)
    }

    @Test
    fun `test that toggleSelection selects a message that is not selected`() {
        val underTest = ChatMessageSelectionState(
            initialIsSelectMode = true,
            initialSelectedIds = setOf(1L),
        )

        underTest.toggleSelection(2L)

        assertThat(underTest.selectedIds).containsExactly(1L, 2L)
    }

    @Test
    fun `test that toggleSelection keeps select mode when the last selected message is cleared`() {
        val underTest = ChatMessageSelectionState(
            initialIsSelectMode = true,
            initialSelectedIds = setOf(1L),
        )

        underTest.toggleSelection(1L)

        assertThat(underTest.selectedIds).isEmpty()
        assertThat(underTest.isSelectMode).isTrue()
    }

    @Test
    fun `test that exitSelectMode stops select mode and clears the selection`() {
        val underTest = ChatMessageSelectionState(
            initialIsSelectMode = true,
            initialSelectedIds = setOf(1L, 2L),
        )

        underTest.exitSelectMode()

        assertThat(underTest.isSelectMode).isFalse()
        assertThat(underTest.selectedIds).isEmpty()
    }

    @Test
    fun `test that Saver restores the select mode and the selected ids`() {
        val state = ChatMessageSelectionState(
            initialIsSelectMode = true,
            initialSelectedIds = setOf(1L, 2L),
        )
        val saver = ChatMessageSelectionState.Saver

        val saved = with(saver) { AlwaysSaveableScope.save(state) }
        val restored = saver.restore(requireNotNull(saved))

        assertThat(restored?.isSelectMode).isTrue()
        assertThat(restored?.selectedIds).containsExactly(1L, 2L)
    }

    private object AlwaysSaveableScope : SaverScope {
        override fun canBeSaved(value: Any): Boolean = true
    }
}
