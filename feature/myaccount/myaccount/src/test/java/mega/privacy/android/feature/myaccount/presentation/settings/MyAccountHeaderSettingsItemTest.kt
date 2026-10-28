package mega.privacy.android.feature.myaccount.presentation.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.feature.myaccount.presentation.settings.model.MyAccountSettingsItemUiState
import mega.privacy.android.feature.myaccount.presentation.settings.view.MY_ACCOUNT_SETTINGS_ITEM_AVATAR_TAG
import mega.privacy.android.feature.myaccount.presentation.settings.view.MY_ACCOUNT_SETTINGS_ITEM_LOADING_TAG
import mega.privacy.android.feature.myaccount.presentation.settings.view.MY_ACCOUNT_SETTINGS_ITEM_TAG
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.MyAccountNavKey
import mega.privacy.android.shared.account.presentation.model.TextAvatarContent
import mega.privacy.mobile.analytics.event.MyAccountSettingsItemSelectedEvent
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class MyAccountHeaderSettingsItemTest {

    private val composeRule = createComposeRule()

    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeRule)

    private val navigationHandler = mock<NavigationHandler>()

    private val data = MyAccountSettingsItemUiState.Data(
        name = "John Doe",
        email = "john.doe@mega.nz",
        avatarContent = TextAvatarContent(
            avatarText = "J",
            backgroundColor = 0,
            showBorder = false,
            textSize = 18.sp,
        ),
    )

    @Test
    fun `test that the name, email and avatar are shown when the state is Data`() {
        setContent(data)

        composeRule.onNodeWithText("John Doe").assertIsDisplayed()
        composeRule.onNodeWithText("john.doe@mega.nz").assertIsDisplayed()
        composeRule.onNodeWithTag(MY_ACCOUNT_SETTINGS_ITEM_AVATAR_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the loading row is shown when the state is Loading`() {
        setContent(MyAccountSettingsItemUiState.Loading)

        composeRule.onNodeWithTag(MY_ACCOUNT_SETTINGS_ITEM_LOADING_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(MY_ACCOUNT_SETTINGS_ITEM_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that a click navigates to the My account screen`() {
        setContent(data)

        composeRule.onNodeWithTag(MY_ACCOUNT_SETTINGS_ITEM_TAG).performClick()

        verify(navigationHandler).navigate(MyAccountNavKey())
    }

    @Test
    fun `test that a click tracks the item selected event`() {
        setContent(data)

        composeRule.onNodeWithTag(MY_ACCOUNT_SETTINGS_ITEM_TAG).performClick()

        assertThat(analyticsRule.events).containsExactly(MyAccountSettingsItemSelectedEvent)
    }

    @Test
    fun `test that a click on the loading row does not navigate`() {
        setContent(MyAccountSettingsItemUiState.Loading)

        composeRule.onNodeWithTag(MY_ACCOUNT_SETTINGS_ITEM_LOADING_TAG).performClick()

        verify(navigationHandler, never()).navigate(any<NavKey>(), anyOrNull())
    }

    private fun setContent(uiState: MyAccountSettingsItemUiState) {
        composeRule.setContent {
            AndroidThemeForPreviews {
                MyAccountHeaderSettingsItemContent(
                    uiState = uiState,
                    navigationHandler = navigationHandler,
                )
            }
        }
    }
}
