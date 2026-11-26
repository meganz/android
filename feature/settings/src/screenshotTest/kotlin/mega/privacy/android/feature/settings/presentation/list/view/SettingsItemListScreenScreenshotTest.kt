package mega.privacy.android.feature.settings.presentation.list.view

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.toImmutableList
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.settings.presentation.home.view.previewItemContent
import mega.privacy.android.feature.settings.presentation.home.view.previewSecuritySections
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.shared.resources.R as sharedR

class SettingsItemListScreenScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SettingsItemListScreenWithSecurityItems() {
        AndroidThemeForPreviews {
            SettingsItemListScreen(
                title = stringResource(sharedR.string.settings_section_security),
                sections = previewSecuritySections,
                onBack = {},
                itemContent = previewItemContent,
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SettingsItemListScreenWithHiddenSecurityItem() {
        val sections = previewSecuritySections.map { section ->
            section.copy(
                items = section.items.map { item ->
                    if (item.key == "Two-factor authentication") HiddenSettingsItem(item) else item
                }.toImmutableList()
            )
        }.toImmutableList()
        AndroidThemeForPreviews {
            SettingsItemListScreen(
                title = stringResource(sharedR.string.settings_section_security),
                sections = sections,
                onBack = {},
                itemContent = previewItemContent,
            )
        }
    }

    private class HiddenSettingsItem(private val item: SettingsItem) : SettingsItem {
        override val key = item.key
        override val preferredOrdinal = item.preferredOrdinal
        override val section = item.section

        @Composable
        override fun isVisible() = false

        @Composable
        override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) =
            item.Content(navigationHandler, modifier)
    }
}
