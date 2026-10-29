package mega.privacy.mobile.home.presentation.pinned.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.home.PinnedHomeItemsSortField
import mega.privacy.android.domain.entity.node.SortDirection
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

class PinnedItemsSortMapperTest {
    private lateinit var underTest: PinnedItemsSortMapper

    @BeforeEach
    fun setUp() {
        underTest = PinnedItemsSortMapper()
    }

    @Test
    fun `test that Name maps to the Name sort field`() {
        assertThat(underTest(NodeSortOption.Name)).isEqualTo(PinnedHomeItemsSortField.Name)
    }

    @Test
    fun `test that Created maps to the DateAdded sort field`() {
        assertThat(underTest(NodeSortOption.Created)).isEqualTo(PinnedHomeItemsSortField.DateAdded)
    }

    @Test
    fun `test that Custom maps to the Custom sort field`() {
        assertThat(underTest(NodeSortOption.Custom)).isEqualTo(PinnedHomeItemsSortField.Custom)
    }

    @Test
    fun `test that an option the pinned list does not offer maps to the Custom sort field`() {
        assertThat(underTest(NodeSortOption.Size)).isEqualTo(PinnedHomeItemsSortField.Custom)
    }

    @ParameterizedTest
    @EnumSource(PinnedHomeItemsSortField::class)
    fun `test that a sort field round trips through the UI option`(
        field: PinnedHomeItemsSortField,
    ) {
        val configuration = underTest(field, SortDirection.Descending)

        assertThat(underTest(configuration.sortOption)).isEqualTo(field)
        assertThat(configuration.sortDirection).isEqualTo(SortDirection.Descending)
    }

    @Test
    fun `test that DateAdded maps to the Created option`() {
        assertThat(underTest(PinnedHomeItemsSortField.DateAdded, SortDirection.Ascending))
            .isEqualTo(NodeSortConfiguration(NodeSortOption.Created, SortDirection.Ascending))
    }
}
