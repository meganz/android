package mega.privacy.android.feature.pdfviewer.presentation.components

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class PendingHandleMoveTest {

    private val sent = mutableListOf<String>()
    private var isPageOpen = true
    private val underTest = PendingHandleMove<String> { move ->
        isPageOpen.also { if (it) sent += move }
    }

    @Test
    fun `test that offer sends the move when its page is open`() {
        underTest.offer("a")

        assertThat(sent).containsExactly("a")
        assertThat(underTest.isPending).isFalse()
    }

    @Test
    fun `test that offer keeps the move when its page is not open`() {
        isPageOpen = false

        underTest.offer("a")

        assertThat(sent).isEmpty()
        assertThat(underTest.isPending).isTrue()
    }

    @Test
    fun `test that retry sends the kept move once when the page opens`() {
        isPageOpen = false
        underTest.offer("a")

        isPageOpen = true
        underTest.retry()
        underTest.retry()

        assertThat(sent).containsExactly("a")
        assertThat(underTest.isPending).isFalse()
    }

    @Test
    fun `test that retry sends only the latest move when a newer move replaces the kept one`() {
        isPageOpen = false
        underTest.offer("a")
        underTest.offer("b")

        isPageOpen = true
        underTest.retry()

        assertThat(sent).containsExactly("b")
    }

    @Test
    fun `test that offer drops the kept move when a newer move is sent`() {
        isPageOpen = false
        underTest.offer("a")

        isPageOpen = true
        underTest.offer("b")
        underTest.retry()

        assertThat(sent).containsExactly("b")
        assertThat(underTest.isPending).isFalse()
    }

    @Test
    fun `test that clear drops the kept move`() {
        isPageOpen = false
        underTest.offer("a")

        underTest.clear()
        isPageOpen = true
        underTest.retry()

        assertThat(sent).isEmpty()
        assertThat(underTest.isPending).isFalse()
    }
}
