package mega.privacy.android.shared.nodes.sheet.managesync

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemeScreenshotPreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.tokens.theme.DSTokens

/**
 * The sheet that "Manage" on the root of a sync opens.
 */
class ManageSyncScreenshotTest {

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun ManageSyncSheetWithExclusions() {
        AndroidThemeForPreviews {
            Column(modifier = Modifier.background(DSTokens.colors.background.pageBackground)) {
                ManageSyncBottomSheetBody(
                    isExclusionsEnabled = true,
                    onExclusionsClicked = {},
                    onSyncSettingsClicked = {},
                )
            }
        }
    }

    /**
     * Without the exclusions flag, the sheet offers only the sync settings.
     */
    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun ManageSyncSheetWithoutExclusions() {
        AndroidThemeForPreviews {
            Column(modifier = Modifier.background(DSTokens.colors.background.pageBackground)) {
                ManageSyncBottomSheetBody(
                    isExclusionsEnabled = false,
                    onExclusionsClicked = {},
                    onSyncSettingsClicked = {},
                )
            }
        }
    }
}
