package mega.privacy.android.feature.clouddrive.presentation.search.model

import mega.privacy.android.domain.entity.search.DateFilterOption
import mega.privacy.android.domain.entity.search.TypeFilterOption

/**
 * Callback result after selecting a filter option
 */
sealed interface SearchFilterResult {
    data class Type(val option: TypeFilterOption?) : SearchFilterResult
    data class DateModified(val option: DateFilterOption?) : SearchFilterResult
    data class DateAdded(val option: DateFilterOption?) : SearchFilterResult

    companion object {
        /**
         * The filter change the search shell reported by id, or null when [filterId] is not a
         * known filter
         *
         * @param filterId one of [SearchFilterType]
         * @param optionId the chosen option, null when the filter was cleared
         */
        fun of(filterId: String, optionId: String?): SearchFilterResult? {
            val filterType =
                runCatching { SearchFilterType.valueOf(filterId) }.getOrNull() ?: return null
            return when (filterType) {
                SearchFilterType.TYPE -> Type(optionId?.let { TypeFilterOption.valueOf(it) })

                SearchFilterType.LAST_MODIFIED ->
                    DateModified(optionId?.let { DateFilterOption.valueOf(it) })

                SearchFilterType.DATE_ADDED ->
                    DateAdded(optionId?.let { DateFilterOption.valueOf(it) })
            }
        }
    }
}