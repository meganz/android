package mega.privacy.android.feature.settings.presentation.list.view

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import mega.android.core.ui.components.MegaScaffold
import mega.android.core.ui.components.settings.SettingsCardHeader
import mega.android.core.ui.components.settings.SettingsCardItem
import mega.android.core.ui.components.settings.SettingsCardItemPosition
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.settings.presentation.home.view.previewItemContent
import mega.privacy.android.feature.settings.presentation.home.view.previewSecuritySections
import mega.privacy.android.feature.settings.presentation.section.model.SettingsSectionUiState
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.contract.settings.SettingsSection

/**
 * Settings screen that shows a title and the [SettingsItem] rows of each section, for example the
 * Security settings screen.
 *
 * The screen does not render the rows itself, because each [SettingsItem] owns its row and its
 * navigation. The screen gives each item to [itemContent] in the order of [sections]. See
 * [SettingsItem.Content] for the reason that an item receives a NavigationHandler.
 *
 * @param title Title of the top app bar
 * @param sections Sections of the screen, in the order to show them
 * @param onBack Closes the screen
 * @param itemContent Renders one [SettingsItem] with the given modifier
 * @param modifier Modifier of the screen
 */
@Composable
fun SettingsItemListScreen(
    title: String,
    sections: ImmutableList<SettingsSectionUiState>,
    onBack: () -> Unit,
    itemContent: @Composable (item: SettingsItem, modifier: Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    val visibleSections = visibleSettingsSections(sections)
    MegaScaffold(
        modifier = modifier
            .testTag(SETTINGS_ITEM_LIST_SCREEN_TAG)
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true },
        topBar = {
            MegaTopAppBar(
                title = title,
                navigationType = AppBarNavigationType.Back(onBack),
            )
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .testTag(SETTINGS_ITEM_LIST_TAG)
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            settingsSections(sections = visibleSections, itemContent = itemContent)
        }
    }
}

/**
 * Returns [sections] with only the items that are visible, and without the sections that have no
 * visible item.
 *
 * A screen must call this function before [settingsSections], because [SettingsItem.isVisible] is
 * composable and a [LazyListScope] cannot call it. The card position of each row must come from
 * the visible items only, so that the card has no empty row and the dividers stay correct.
 *
 * @param sections Sections of the screen, in the order to show them
 */
@Composable
internal fun visibleSettingsSections(
    sections: ImmutableList<SettingsSectionUiState>,
): ImmutableList<SettingsSectionUiState> = sections.mapNotNull { section ->
    // The key keeps the state of each isVisible call with its item, because the number of calls
    // in a section can change between compositions.
    val items = section.items.filter { item -> key(item.key) { item.isVisible() } }
    if (items.isEmpty()) null else section.copy(items = items.toImmutableList())
}.toImmutableList()

/**
 * Adds each section to the list: the header of the section, if the section has one, and then the
 * rows of the section in one card.
 *
 * Each row is a separate list item, so that the list composes only the visible rows. Each row
 * gets its [SettingsCardItemPosition], so that together the rows show as one card.
 *
 * @param sections Sections to add, in the order to show them. The sections must contain only
 * visible items, see [visibleSettingsSections].
 * @param itemContent Renders one [SettingsItem] with the given modifier
 */
internal fun LazyListScope.settingsSections(
    sections: ImmutableList<SettingsSectionUiState>,
    itemContent: @Composable (item: SettingsItem, modifier: Modifier) -> Unit,
) {
    sections.forEach { section ->
        section.titleId?.let { titleId ->
            item(key = settingsSectionHeaderTag(section.section)) {
                SettingsCardHeader(
                    modifier = Modifier.testTag(settingsSectionHeaderTag(section.section)),
                    text = stringResource(titleId),
                )
            }
        }
        val count = section.items.size
        itemsIndexed(items = section.items, key = { _, item -> item.key }) { index, item ->
            SettingsCardItem(position = SettingsCardItemPosition.of(index, count)) {
                itemContent(item, Modifier.fillMaxWidth())
            }
        }
    }
}

/**
 * Test tag of the header of [section].
 */
internal fun settingsSectionHeaderTag(section: SettingsSection) =
    "$SETTINGS_SECTION_HEADER_TAG:$section"

internal const val SETTINGS_ITEM_LIST_SCREEN_TAG = "settings_item_list_screen"
internal const val SETTINGS_ITEM_LIST_TAG = "$SETTINGS_ITEM_LIST_SCREEN_TAG:list"
internal const val SETTINGS_SECTION_HEADER_TAG = "settings_section_header"

@CombinedThemePreviews
@Composable
private fun SettingsItemListScreenPreview() {
    AndroidThemeForPreviews {
        SettingsItemListScreen(
            title = "Security",
            sections = previewSecuritySections,
            onBack = {},
            itemContent = previewItemContent,
        )
    }
}
