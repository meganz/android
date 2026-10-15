package mega.privacy.android.feature.photos.presentation.albums.importlink

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AlbumImportBottomBarTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val analyticsRule = AnalyticsTestRule()

    @Test
    fun `test that save to MEGA button is displayed when logged in`() {
        setContent(isLogin = true)

        composeTestRule.onNodeWithText(sharedR.string.node_option_save_to_mega).assertIsDisplayed()
    }

    @Test
    fun `test that save to MEGA button is not displayed when logged out`() {
        setContent(isLogin = false)

        composeTestRule.onNodeWithText(sharedR.string.node_option_save_to_mega).assertDoesNotExist()
    }

    @Test
    fun `test that clicking save to MEGA invokes onImport`() {
        var isImportInvoked = false
        setContent(isLogin = true, onImport = { isImportInvoked = true })

        composeTestRule.onNodeWithText(sharedR.string.node_option_save_to_mega).performClick()

        assertThat(isImportInvoked).isTrue()
    }

    private fun setContent(
        isLogin: Boolean,
        onImport: () -> Unit = {},
    ) {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                AlbumImportBottomBar(
                    isLogin = isLogin,
                    onImport = onImport,
                    onSaveToDevice = {},
                )
            }
        }
    }
}
