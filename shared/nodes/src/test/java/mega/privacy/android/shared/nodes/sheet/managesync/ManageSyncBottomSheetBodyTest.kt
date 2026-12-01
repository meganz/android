package mega.privacy.android.shared.nodes.sheet.managesync

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class ManageSyncBottomSheetBodyTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val onExclusionsClicked = mock<() -> Unit>()
    private val onSyncSettingsClicked = mock<() -> Unit>()

    @Test
    fun `test that both options are shown when exclusions are enabled`() {
        setContent(isExclusionsEnabled = true)

        composeTestRule.onNodeWithTag(TEST_TAG_MANAGE_SYNC_EXCLUSIONS).assertIsDisplayed()
        composeTestRule.onNodeWithTag(TEST_TAG_MANAGE_SYNC_SETTINGS).assertIsDisplayed()
    }

    @Test
    fun `test that only the sync settings option is shown when exclusions are disabled`() {
        setContent(isExclusionsEnabled = false)

        composeTestRule.onNodeWithTag(TEST_TAG_MANAGE_SYNC_EXCLUSIONS).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TEST_TAG_MANAGE_SYNC_SETTINGS).assertIsDisplayed()
    }

    @Test
    fun `test that clicking Exclusions invokes onExclusionsClicked`() {
        setContent(isExclusionsEnabled = true)

        composeTestRule.onNodeWithTag(TEST_TAG_MANAGE_SYNC_EXCLUSIONS).performClick()

        verify(onExclusionsClicked).invoke()
    }

    @Test
    fun `test that clicking Sync settings invokes onSyncSettingsClicked`() {
        setContent(isExclusionsEnabled = true)

        composeTestRule.onNodeWithTag(TEST_TAG_MANAGE_SYNC_SETTINGS).performClick()

        verify(onSyncSettingsClicked).invoke()
    }

    private fun setContent(isExclusionsEnabled: Boolean) {
        composeTestRule.setContent {
            ManageSyncBottomSheetBody(
                isExclusionsEnabled = isExclusionsEnabled,
                onExclusionsClicked = onExclusionsClicked,
                onSyncSettingsClicked = onSyncSettingsClicked,
            )
        }
    }
}
