package mega.privacy.android.feature.settings.presentation.list.view

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.settings.presentation.home.view.previewItemContent
import mega.privacy.android.feature.settings.presentation.home.view.previewSecuritySections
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
}
