package mega.privacy.android.feature.zipbrowser.presentation.search.model

import androidx.annotation.StringRes
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.entity.search.DateFilterOption
import mega.privacy.android.domain.entity.search.TypeFilterOption
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.android.shared.search.presentation.model.SearchFilterChipState
import mega.privacy.android.shared.search.presentation.model.SearchFilterOption
import mega.privacy.android.shared.search.presentation.model.SearchFilterOptions

/**
 * The filters that an archive search offers: the Cloud Drive filters except "Date added",
 * because a zip entry does not record when it was added.
 */
internal enum class ZipSearchFilterType(@StringRes val titleResId: Int) {
    Type(sharedR.string.search_dropdown_chip_filter_type_file_type),
    LastModified(sharedR.string.search_dropdown_chip_filter_type_last_modified),
}

@get:StringRes
internal val TypeFilterOption.labelResId: Int
    get() = when (this) {
        TypeFilterOption.Audio -> sharedR.string.search_dropdown_chip_filter_type_file_type_audio
        TypeFilterOption.Video -> sharedR.string.search_dropdown_chip_filter_type_file_type_video
        TypeFilterOption.Images -> sharedR.string.search_dropdown_chip_filter_type_file_type_images
        TypeFilterOption.Documents -> sharedR.string.search_dropdown_chip_filter_type_file_type_documents
        TypeFilterOption.Folder -> sharedR.string.search_dropdown_chip_filter_type_file_type_folders
        TypeFilterOption.Pdf -> sharedR.string.search_dropdown_chip_filter_type_file_type_pdf
        TypeFilterOption.Presentation -> sharedR.string.search_dropdown_chip_filter_type_file_type_presentations
        TypeFilterOption.Spreadsheet -> sharedR.string.search_dropdown_chip_filter_type_file_type_spreadsheets
        TypeFilterOption.Other -> sharedR.string.search_dropdown_chip_filter_type_file_type_others
    }

@get:StringRes
internal val DateFilterOption.labelResId: Int
    get() = when (this) {
        DateFilterOption.Today -> sharedR.string.search_dropdown_chip_filter_type_date_today
        DateFilterOption.Last7Days -> sharedR.string.search_dropdown_chip_filter_type_date_last_seven_days
        DateFilterOption.Last30Days -> sharedR.string.search_dropdown_chip_filter_type_date_last_thirty_days
        DateFilterOption.ThisYear -> sharedR.string.search_dropdown_chip_filter_type_date_this_year
        DateFilterOption.LastYear -> sharedR.string.search_dropdown_chip_filter_type_date_last_year
        DateFilterOption.Older -> sharedR.string.search_dropdown_chip_filter_type_date_older
    }

/**
 * The chip row; a chip with a selection shows the selected option instead of the filter name.
 */
internal fun ZipSearchUiState.toFilterChips(): List<SearchFilterChipState> = listOf(
    SearchFilterChipState(
        id = ZipSearchFilterType.Type.name,
        label = LocalizedText.StringRes(
            typeFilter?.labelResId ?: ZipSearchFilterType.Type.titleResId
        ),
        isSelected = typeFilter != null,
    ),
    SearchFilterChipState(
        id = ZipSearchFilterType.LastModified.name,
        label = LocalizedText.StringRes(
            dateModifiedFilter?.labelResId ?: ZipSearchFilterType.LastModified.titleResId
        ),
        isSelected = dateModifiedFilter != null,
    ),
)

/**
 * Returns the options that the filter sheet lists for [filterId], or null if this search does
 * not know [filterId].
 */
internal fun ZipSearchUiState.filterOptionsFor(filterId: String): SearchFilterOptions? =
    when (ZipSearchFilterType.entries.firstOrNull { it.name == filterId }) {
        ZipSearchFilterType.Type -> SearchFilterOptions(
            id = filterId,
            title = LocalizedText.StringRes(ZipSearchFilterType.Type.titleResId),
            options = TypeFilterOption.entries.map {
                SearchFilterOption(it.name, LocalizedText.StringRes(it.labelResId))
            },
            selectedOptionId = typeFilter?.name,
        )

        ZipSearchFilterType.LastModified -> SearchFilterOptions(
            id = filterId,
            title = LocalizedText.StringRes(ZipSearchFilterType.LastModified.titleResId),
            options = DateFilterOption.entries.map {
                SearchFilterOption(it.name, LocalizedText.StringRes(it.labelResId))
            },
            selectedOptionId = dateModifiedFilter?.name,
        )

        null -> null
    }
