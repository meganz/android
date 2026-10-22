package mega.privacy.android.core.nodecomponents.menu.menuaction

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
class AvailableOfflineMenuActionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()

    private val underTest = AvailableOfflineMenuAction(getFeatureFlagValueUseCase)

    @Test
    fun `test that getDescription returns copy to offline when OfflineModePhase1 is enabled`() {
        setContent(isOfflineModePhase1Enabled = true)

        composeTestRule.onNodeWithText(sharedR.string.node_menu_action_copy_to_offline)
            .assertIsDisplayed()
    }

    @Test
    fun `test that getDescription returns make available offline when OfflineModePhase1 is disabled`() {
        setContent(isOfflineModePhase1Enabled = false)

        composeTestRule.onNodeWithText(sharedR.string.node_menu_action_make_available_offline)
            .assertIsDisplayed()
    }

    @Test
    fun `test that getDescription returns make available offline when the flag check fails`() {
        getFeatureFlagValueUseCase.stub {
            onBlocking { invoke(ApiFeatures.OfflineModePhase1) }.thenThrow(RuntimeException())
        }
        composeTestRule.setContent { Text(underTest.getDescription()) }

        composeTestRule.onNodeWithText(sharedR.string.node_menu_action_make_available_offline)
            .assertIsDisplayed()
    }

    private fun setContent(isOfflineModePhase1Enabled: Boolean) {
        getFeatureFlagValueUseCase.stub {
            onBlocking { invoke(ApiFeatures.OfflineModePhase1) }
                .thenReturn(isOfflineModePhase1Enabled)
        }
        composeTestRule.setContent { Text(underTest.getDescription()) }
    }
}
