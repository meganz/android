package mega.privacy.android.core.sharedcomponents.selection

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SelectionHandleTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `test that selection handle has the visual size`() {
        composeTestRule.setContent {
            SelectionHandle(
                isStart = true,
                color = Color.Blue,
                modifier = Modifier.testTag(HANDLE_TAG),
            )
        }

        composeTestRule.onNodeWithTag(HANDLE_TAG)
            .assertWidthIsEqualTo(22.dp)
            .assertHeightIsEqualTo(22.dp)
    }

    private companion object {
        const val HANDLE_TAG = "selection_handle"
    }
}
