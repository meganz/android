package mega.privacy.android.feature.clouddrive.presentation.clouddrive.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Goldens for the Cloud Drive empty layout, which is what a folder shows while offline. The
 * offline state drops the "Add items" action, because an upload cannot run without a connection.
 */
class CloudDriveEmptyViewScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CloudDriveEmptyViewWithAddItems() {
        AndroidThemeForPreviews {
            CloudDriveEmptyView(
                isRootCloudDrive = true,
                showAddItems = true,
                onAddItemsClicked = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CloudDriveEmptyViewWithImportFromAnotherCloud() {
        AndroidThemeForPreviews {
            CloudDriveEmptyView(
                isRootCloudDrive = true,
                showAddItems = true,
                onAddItemsClicked = {},
                onImportFromAnotherCloudClicked = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CloudDriveEmptyViewOffline() {
        AndroidThemeForPreviews {
            CloudDriveEmptyView(
                isRootCloudDrive = true,
                showAddItems = false,
                onAddItemsClicked = {},
            )
        }
    }
}
