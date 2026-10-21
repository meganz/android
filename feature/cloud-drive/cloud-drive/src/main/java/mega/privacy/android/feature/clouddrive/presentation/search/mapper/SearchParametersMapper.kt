package mega.privacy.android.feature.clouddrive.presentation.search.mapper

import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.search.DateFilterOption
import mega.privacy.android.domain.entity.search.SearchParameters
import mega.privacy.android.domain.entity.search.TypeFilterOption
import mega.privacy.android.shared.nodes.mapper.NodeSourceTypeToSearchTargetMapper
import javax.inject.Inject

/**
 * Maps what the user asked for on the search screen to the parameters of the search query.
 *
 * Both search view models use it while the paged search is behind a flag, so that the two
 * searches cannot ask the SDK different questions.
 */
class SearchParametersMapper @Inject constructor(
    private val typeFilterToSearchMapper: TypeFilterToSearchMapper,
    private val nodeSourceTypeToSearchTargetMapper: NodeSourceTypeToSearchTargetMapper,
) {
    /**
     * Invoke
     *
     * @param query the text the user searched for
     * @param tag the tag the user picked, null when no tag is picked
     * @param nodeSourceType the screen the search started from
     * @param typeFilterOption the type filter, null when it is not set
     * @param dateModifiedFilterOption the last modified filter, null when it is not set
     * @param dateAddedFilterOption the date added filter, null when it is not set
     */
    operator fun invoke(
        query: String,
        tag: String?,
        nodeSourceType: NodeSourceType,
        typeFilterOption: TypeFilterOption?,
        dateModifiedFilterOption: DateFilterOption?,
        dateAddedFilterOption: DateFilterOption?,
    ): SearchParameters {
        val base = SearchParameters(
            query = query,
            searchCategory = typeFilterToSearchMapper(
                typeFilterOption = typeFilterOption,
                nodeSourceType = nodeSourceType,
            ),
            searchTarget = nodeSourceTypeToSearchTargetMapper(nodeSourceType = nodeSourceType),
            modificationDate = dateModifiedFilterOption,
            creationDate = dateAddedFilterOption,
        )
        return if (tag != null) {
            // Match the tag exactly, AND the typed text against names
            base.copy(
                tag = tag,
                useAndForTextQuery = true,
            )
        } else {
            base.copy(
                description = query.takeIf { it.isNotEmpty() },
                tag = query.removePrefix("#").takeIf {
                    query.isNotEmpty() && nodeSourceType != NodeSourceType.RUBBISH_BIN
                },
            )
        }
    }
}
