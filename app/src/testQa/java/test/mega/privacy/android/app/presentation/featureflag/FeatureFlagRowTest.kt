package mega.privacy.android.app.presentation.featureflag

import androidx.compose.ui.test.assertIsToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onChild
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.presentation.featureflag.FeatureFlagRow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FeatureFlagRowTest {

    @get:Rule
    var composeRule = createComposeRule()

    @Test
    fun `test if ui element is toggleable`() {
        composeRule.setContent {
            FeatureFlagRow(name = "name",
                description = "description",
                isEnabled = false,
                onCheckedChange = { _, _ -> })
        }
        composeRule.onRoot().onChild().assertIsToggleable()
    }

    @Test
    fun `test that reset calls onReset and does not toggle the flag when the value is set locally`() {
        var resetCount = 0
        var toggleCount = 0
        composeRule.setContent {
            FeatureFlagRow(
                name = "name",
                description = "description",
                isEnabled = false,
                onCheckedChange = { _, _ -> toggleCount++ },
                onReset = { resetCount++ },
            )
        }

        composeRule.onNodeWithTag(TEST_TAG_FEATURE_FLAG_ROW_RESET).performClick()

        assertThat(resetCount).isEqualTo(1)
        assertThat(toggleCount).isEqualTo(0)
    }

    @Test
    fun `test that reset is not shown when onReset is null`() {
        composeRule.setContent {
            FeatureFlagRow(
                name = "name",
                description = "description",
                isEnabled = false,
                onCheckedChange = { _, _ -> },
            )
        }

        composeRule.onNodeWithTag(TEST_TAG_FEATURE_FLAG_ROW_RESET).assertDoesNotExist()
    }
}