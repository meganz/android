package mega.privacy.android.feature.cloudexplorer.presentation.explorer

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.node.NodeId
import org.junit.jupiter.api.Test

class SelectionLimitTest {

    private val selectable = setOf(NodeId(1L), NodeId(2L), NodeId(3L))

    @Test
    fun `test that selectionLimitRestrictedIds is empty when there is no limit`() {
        assertThat(selectionLimitRestrictedIds(selectable, setOf(NodeId(1L)), null)).isEmpty()
    }

    @Test
    fun `test that selectionLimitRestrictedIds is empty while the limit is not reached`() {
        assertThat(selectionLimitRestrictedIds(selectable, setOf(NodeId(1L)), 2)).isEmpty()
    }

    @Test
    fun `test that selectionLimitRestrictedIds holds the unselected ids when the limit is reached`() {
        val restricted = selectionLimitRestrictedIds(selectable, setOf(NodeId(1L), NodeId(2L)), 2)

        assertThat(restricted).containsExactly(NodeId(3L))
    }

    @Test
    fun `test that selectionLimitRestrictedIds holds every selectable id when the limit is zero`() {
        assertThat(selectionLimitRestrictedIds(selectable, emptySet(), 0))
            .containsExactlyElementsIn(selectable)
    }

    @Test
    fun `test that selectionLimitRestrictedIds ignores selected ids from another tab`() {
        val restricted = selectionLimitRestrictedIds(selectable, setOf(NodeId(99L), NodeId(98L)), 2)

        assertThat(restricted).containsExactlyElementsIn(selectable)
    }
}
