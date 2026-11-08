package mega.privacy.android.feature.settings.presentation.list.view

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import mega.android.core.ui.components.MegaScaffold
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.settings.presentation.home.view.previewItemContent
import mega.privacy.android.feature.settings.presentation.home.view.previewSecurityItems
import mega.privacy.android.navigation.contract.settings.SettingsItem

/**
 * Settings screen that shows a title and a list of [SettingsItem] rows, for example the Security
 * settings screen.
 *
 * The screen does not render the rows itself, because each [SettingsItem] owns its row and its
 * navigation. The screen gives each item to [itemContent] in the order of [items]. See
 * [SettingsItem.Content] for the reason that an item receives a NavigationHandler.
 *
 * @param title Title of the top app bar
 * @param items Items of the screen, in the order to show them
 * @param onBack Closes the screen
 * @param itemContent Renders one [SettingsItem] with the given modifier
 * @param modifier Modifier of the screen
 */
@Composable
fun SettingsItemListScreen(
    title: String,
    items: ImmutableList<SettingsItem>,
    onBack: () -> Unit,
    itemContent: @Composable (item: SettingsItem, modifier: Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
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
            items(items = items, key = { it.key }) { item ->
                itemContent(item, Modifier.fillMaxWidth())
            }
        }
    }
}

internal const val SETTINGS_ITEM_LIST_SCREEN_TAG = "settings_item_list_screen"
internal const val SETTINGS_ITEM_LIST_TAG = "$SETTINGS_ITEM_LIST_SCREEN_TAG:list"

@CombinedThemePreviews
@Composable
private fun SettingsItemListScreenPreview() {
    AndroidThemeForPreviews {
        SettingsItemListScreen(
            title = "Security",
            items = previewSecurityItems.toImmutableList(),
            onBack = {},
            itemContent = previewItemContent,
        )
    }
}
