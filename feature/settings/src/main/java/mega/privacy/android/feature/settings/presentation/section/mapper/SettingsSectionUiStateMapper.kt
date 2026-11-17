package mega.privacy.android.feature.settings.presentation.section.mapper

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import mega.privacy.android.feature.settings.presentation.section.model.SettingsSectionUiState
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.contract.settings.SettingsSection
import timber.log.Timber
import javax.inject.Inject

/**
 * Groups the [SettingsItem] set of a settings screen into the sections of that screen.
 */
class SettingsSectionUiStateMapper @Inject constructor(
    private val settingsSectionTitleMapper: SettingsSectionTitleMapper,
) {

    /**
     * @param items Items that features contribute to the screen
     * @param sections Sections of the screen, in the order to show them
     * @return One state for each section that has items, in the order of [sections]. The items of
     * each section are sorted by [SettingsItem.preferredOrdinal]. An item whose section is not in
     * [sections] is not in the result, because it is bound to the wrong screen.
     */
    operator fun invoke(
        items: Set<SettingsItem>,
        sections: List<SettingsSection>,
    ): ImmutableList<SettingsSectionUiState> {
        val itemsBySection = items.groupBy { it.section }
        itemsBySection.keys.filterNot { it in sections }.forEach { section ->
            Timber.e(
                "Settings items %s have the section %s, which is not on this screen",
                itemsBySection.getValue(section).map { it.key },
                section,
            )
        }
        return sections.mapNotNull { section ->
            itemsBySection[section]?.let { sectionItems ->
                SettingsSectionUiState(
                    section = section,
                    titleId = settingsSectionTitleMapper(section),
                    items = sectionItems.sortedBy { it.preferredOrdinal }.toImmutableList(),
                )
            }
        }.toImmutableList()
    }
}
