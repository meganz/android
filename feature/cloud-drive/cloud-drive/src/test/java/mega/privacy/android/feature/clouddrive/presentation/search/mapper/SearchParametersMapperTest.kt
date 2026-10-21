package mega.privacy.android.feature.clouddrive.presentation.search.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.search.DateFilterOption
import mega.privacy.android.domain.entity.search.SearchCategory
import mega.privacy.android.domain.entity.search.SearchTarget
import mega.privacy.android.domain.entity.search.TypeFilterOption
import mega.privacy.android.shared.nodes.mapper.NodeSourceTypeToSearchTargetMapper
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class SearchParametersMapperTest {

    private val typeFilterToSearchMapper: TypeFilterToSearchMapper = mock {
        on { invoke(anyOrNull(), any()) } doReturn SearchCategory.IMAGES
    }
    private val nodeSourceTypeToSearchTargetMapper: NodeSourceTypeToSearchTargetMapper = mock {
        on { invoke(any()) } doReturn SearchTarget.INCOMING_SHARE
    }

    private val underTest = SearchParametersMapper(
        typeFilterToSearchMapper = typeFilterToSearchMapper,
        nodeSourceTypeToSearchTargetMapper = nodeSourceTypeToSearchTargetMapper,
    )

    @Test
    fun `test that invoke matches the text against names, descriptions and tags`() {
        val actual = underTest(
            query = "#report",
            tag = null,
            nodeSourceType = NodeSourceType.CLOUD_DRIVE,
            typeFilterOption = null,
            dateModifiedFilterOption = null,
            dateAddedFilterOption = null,
        )

        assertThat(actual.query).isEqualTo("#report")
        assertThat(actual.description).isEqualTo("#report")
        assertThat(actual.tag).isEqualTo("report")
        assertThat(actual.useAndForTextQuery).isNull()
    }

    @Test
    fun `test that invoke does not match tags in a rubbish bin search`() {
        val actual = underTest(
            query = "report",
            tag = null,
            nodeSourceType = NodeSourceType.RUBBISH_BIN,
            typeFilterOption = null,
            dateModifiedFilterOption = null,
            dateAddedFilterOption = null,
        )

        assertThat(actual.description).isEqualTo("report")
        assertThat(actual.tag).isNull()
    }

    @Test
    fun `test that invoke matches the picked tag exactly and the text against names`() {
        val actual = underTest(
            query = "report",
            tag = "work",
            nodeSourceType = NodeSourceType.CLOUD_DRIVE,
            typeFilterOption = null,
            dateModifiedFilterOption = null,
            dateAddedFilterOption = null,
        )

        assertThat(actual.tag).isEqualTo("work")
        assertThat(actual.useAndForTextQuery).isTrue()
        assertThat(actual.description).isNull()
    }

    @Test
    fun `test that invoke matches no description or tag when the text is empty`() {
        val actual = underTest(
            query = "",
            tag = null,
            nodeSourceType = NodeSourceType.CLOUD_DRIVE,
            typeFilterOption = TypeFilterOption.Images,
            dateModifiedFilterOption = null,
            dateAddedFilterOption = null,
        )

        assertThat(actual.description).isNull()
        assertThat(actual.tag).isNull()
    }

    @Test
    fun `test that invoke passes the filters with the mapped category and target`() {
        val actual = underTest(
            query = "report",
            tag = null,
            nodeSourceType = NodeSourceType.INCOMING_SHARES,
            typeFilterOption = TypeFilterOption.Images,
            dateModifiedFilterOption = DateFilterOption.Today,
            dateAddedFilterOption = DateFilterOption.Last7Days,
        )

        assertThat(actual.searchCategory).isEqualTo(SearchCategory.IMAGES)
        assertThat(actual.searchTarget).isEqualTo(SearchTarget.INCOMING_SHARE)
        assertThat(actual.modificationDate).isEqualTo(DateFilterOption.Today)
        assertThat(actual.creationDate).isEqualTo(DateFilterOption.Last7Days)
    }
}
