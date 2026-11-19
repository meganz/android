package mega.privacy.android.feature.sync.ui.progress.item

import androidx.activity.ComponentActivity
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidThemeForPreviews
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w891dp-h411dp-land")
internal class SyncItemProgressMoreSheetTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun `test that the sheet fills the window width when the window is wider than the default sheet width`() {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                SyncItemProgressMoreSheet(
                    onClearCompletedClick = {},
                    onSyncSettingsClick = {},
                    onDismiss = {},
                )
            }
        }

        val bounds = composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_CLEAR_COMPLETED_TAG)
            .getBoundsInRoot()

        assertThat(bounds.right - bounds.left).isGreaterThan(SHEET_DEFAULT_MAX_WIDTH)
    }
}

// The width limit that core-ui's sheet applies when no width modifier is given.
private val SHEET_DEFAULT_MAX_WIDTH = 600.dp
