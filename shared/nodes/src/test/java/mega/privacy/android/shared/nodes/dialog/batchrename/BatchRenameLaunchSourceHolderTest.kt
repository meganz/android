package mega.privacy.android.shared.nodes.dialog.batchrename

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class BatchRenameLaunchSourceHolderTest {

    private val underTest = BatchRenameLaunchSourceHolder()

    @Test
    fun `test that consume returns the handles stored under the launch id`() {
        underTest.put("a", listOf(1L, 2L))
        underTest.put("b", listOf(3L))

        assertThat(underTest.consume("a")).containsExactly(1L, 2L).inOrder()
    }

    @Test
    fun `test that consume returns null when the handles were already consumed`() {
        underTest.put("a", listOf(1L, 2L))
        underTest.consume("a")

        assertThat(underTest.consume("a")).isNull()
    }

    @Test
    fun `test that consume returns null when nothing is stored for the launch id`() {
        assertThat(underTest.consume("a")).isNull()
    }
}
