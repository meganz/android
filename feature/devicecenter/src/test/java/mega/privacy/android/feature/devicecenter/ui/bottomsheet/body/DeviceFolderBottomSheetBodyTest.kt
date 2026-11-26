package mega.privacy.android.feature.devicecenter.ui.bottomsheet.body

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.feature.devicecenter.ui.bottomsheet.tiles.BOTTOM_SHEET_TILE_INFO
import mega.privacy.android.feature.devicecenter.ui.bottomsheet.tiles.BOTTOM_SHEET_TILE_REMOVE_CONNECTION
import mega.privacy.android.feature.devicecenter.ui.model.BackupDeviceFolderUINode
import mega.privacy.android.feature.devicecenter.ui.model.icon.FolderIconType
import mega.privacy.android.feature.devicecenter.ui.model.status.DeviceCenterUINodeStatus
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Test class for [DeviceFolderBottomSheetBody]
 */
@RunWith(AndroidJUnit4::class)
internal class DeviceFolderBottomSheetBodyTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `test that the remove connection tile is displayed when the folder is of another device`() {
        setContent(isOwnDeviceFolder = false)
        composeTestRule.onNodeWithTag(BOTTOM_SHEET_TILE_INFO).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BOTTOM_SHEET_TILE_REMOVE_CONNECTION).assertIsDisplayed()
    }

    @Test
    fun `test that the remove connection tile is not displayed when the folder is of this device`() {
        setContent(isOwnDeviceFolder = true)
        composeTestRule.onNodeWithTag(BOTTOM_SHEET_TILE_INFO).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BOTTOM_SHEET_TILE_REMOVE_CONNECTION).assertDoesNotExist()
    }

    private fun setContent(isOwnDeviceFolder: Boolean) {
        composeTestRule.setContent {
            DeviceFolderBottomSheetBody(
                folder = BackupDeviceFolderUINode(
                    id = "1",
                    name = "Backup Folder",
                    icon = FolderIconType.Backup,
                    status = DeviceCenterUINodeStatus.UpToDate,
                    rootHandle = 123456L,
                ),
                isOwnDeviceFolder = isOwnDeviceFolder,
                onInfoClicked = {},
                onRemoveConnectionClicked = {},
            )
        }
    }
}
