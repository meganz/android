package mega.privacy.android.feature.settings.presentation.home.view

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.collections.immutable.toImmutableList
import mega.privacy.android.feature.settings.presentation.home.model.LogoutStep
import mega.privacy.android.feature.settings.presentation.home.model.SettingsHomeUiState
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class SettingsHomeScreenTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onLogoutClick = mock<() -> Unit>()
    private val onLogoutEventConsumed = mock<() -> Unit>()
    private val onNavigateToTestPassword = mock<() -> Unit>()
    private val onNavigateToLogoutConfirmation = mock<() -> Unit>()
    private val onNavigateBack = mock<() -> Unit>()
    private val navigationHandler = mock<NavigationHandler>()

    private fun getString(resId: Int): String = composeRule.activity.getString(resId)

    private fun initComposeRuleContent(
        myAccountItem: SettingsItem? = null,
        featureItems: List<SettingsItem> = emptyList(),
        moreItems: List<SettingsItem> = emptyList(),
        logoutEvent: StateEventWithContent<LogoutStep> = consumed(),
    ) {
        composeRule.setContent {
            SettingsHomeScreen(
                uiState = SettingsHomeUiState(
                    myAccountItem = myAccountItem,
                    featureItems = featureItems.toImmutableList(),
                    moreItems = moreItems.toImmutableList(),
                    logoutEvent = logoutEvent,
                ),
                itemContent = { item, modifier -> item.Content(navigationHandler, modifier) },
                onLogoutClick = onLogoutClick,
                onLogoutEventConsumed = onLogoutEventConsumed,
                onNavigateToTestPassword = onNavigateToTestPassword,
                onNavigateToLogoutConfirmation = onNavigateToLogoutConfirmation,
                onNavigateBack = onNavigateBack,
            )
        }
    }

    @Test
    fun `test that the screen and the top bar title are displayed`() {
        initComposeRuleContent()

        composeRule.onNodeWithTag(SETTINGS_HOME_SCREEN_TAG).assertIsDisplayed()
        composeRule.onNodeWithText(getString(sharedR.string.general_settings)).assertIsDisplayed()
    }

    @Test
    fun `test that onNavigateBack is invoked when the navigation icon is clicked`() {
        initComposeRuleContent()

        composeRule.onNodeWithContentDescription(
            label = "Navigation Icon",
            substring = true,
            ignoreCase = true,
            useUnmergedTree = true,
        ).performClick()

        verify(onNavigateBack).invoke()
    }

    @Test
    fun `test that every feature item is rendered in the given order`() {
        val items = listOf(TaggedSettingsItem("first"), TaggedSettingsItem("second"))
        initComposeRuleContent(featureItems = items)

        val firstTop = composeRule.onNodeWithTag(itemTag("first")).assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot.top
        val secondTop = composeRule.onNodeWithTag(itemTag("second")).assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot.top

        assertThat(firstTop).isLessThan(secondTop)
    }

    @Test
    fun `test that the my account section is displayed when the my account item is present`() {
        initComposeRuleContent(myAccountItem = TaggedSettingsItem("my_account"))

        composeRule.onNodeWithTag(SETTINGS_HOME_MY_ACCOUNT_HEADER_TAG).assertIsDisplayed()
        composeRule.onNodeWithText(getString(sharedR.string.section_my_account))
            .assertIsDisplayed()
        composeRule.onNodeWithTag(itemTag("my_account")).assertIsDisplayed()
    }

    @Test
    fun `test that the my account section is not displayed when the my account item is absent`() {
        initComposeRuleContent(myAccountItem = null)

        composeRule.onNodeWithTag(SETTINGS_HOME_MY_ACCOUNT_HEADER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the features header is displayed above the feature items when feature items are present`() {
        initComposeRuleContent(featureItems = listOf(TaggedSettingsItem("first")))

        val headerTop = composeRule.onNodeWithTag(SETTINGS_HOME_FEATURES_HEADER_TAG)
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot.top
        composeRule.onNodeWithText(getString(sharedR.string.settings_section_features))
            .assertIsDisplayed()
        val itemTop = composeRule.onNodeWithTag(itemTag("first"))
            .fetchSemanticsNode().boundsInRoot.top

        assertThat(headerTop).isLessThan(itemTop)
    }

    @Test
    fun `test that the features header is not displayed when feature items are absent`() {
        initComposeRuleContent(featureItems = emptyList())

        composeRule.onNodeWithTag(SETTINGS_HOME_FEATURES_HEADER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the more header is displayed below the feature items and above the more items when more items are present`() {
        initComposeRuleContent(
            featureItems = listOf(TaggedSettingsItem("feature")),
            moreItems = listOf(TaggedSettingsItem("about")),
        )

        val featureTop = composeRule.onNodeWithTag(itemTag("feature"))
            .fetchSemanticsNode().boundsInRoot.top
        val headerTop = composeRule.onNodeWithTag(SETTINGS_HOME_MORE_HEADER_TAG)
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot.top
        composeRule.onNodeWithText(getString(sharedR.string.settings_section_more))
            .assertIsDisplayed()
        val moreItemTop = composeRule.onNodeWithTag(itemTag("about")).assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot.top

        assertThat(listOf(featureTop, headerTop, moreItemTop)).isInStrictOrder()
    }

    @Test
    fun `test that the more header is not displayed when more items are absent`() {
        initComposeRuleContent(moreItems = emptyList())

        composeRule.onNodeWithTag(SETTINGS_HOME_MORE_HEADER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that onLogoutClick is invoked when the log out button is clicked`() {
        initComposeRuleContent()

        composeRule.onNodeWithTag(SETTINGS_HOME_LIST_TAG)
            .performScrollToNode(hasTestTag(SETTINGS_HOME_LOGOUT_BUTTON_TAG))
        composeRule.onNodeWithTag(SETTINGS_HOME_LOGOUT_BUTTON_TAG).performClick()

        verify(onLogoutClick).invoke()
    }

    @Test
    fun `test that onNavigateToTestPassword is invoked when the logout event is TestPassword`() {
        initComposeRuleContent(logoutEvent = triggered(LogoutStep.TestPassword))
        composeRule.waitForIdle()

        verify(onNavigateToTestPassword).invoke()
        verify(onNavigateToLogoutConfirmation, never()).invoke()
        verify(onLogoutEventConsumed).invoke()
    }

    @Test
    fun `test that onNavigateToLogoutConfirmation is invoked when the logout event is ConfirmLogout`() {
        initComposeRuleContent(logoutEvent = triggered(LogoutStep.ConfirmLogout))
        composeRule.waitForIdle()

        verify(onNavigateToLogoutConfirmation).invoke()
        verify(onNavigateToTestPassword, never()).invoke()
        verify(onLogoutEventConsumed).invoke()
    }

    private class TaggedSettingsItem(override val key: String) : SettingsItem {
        override val preferredOrdinal = 0

        @Composable
        override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
            Box(modifier = modifier.height(56.dp).testTag(itemTag(key)))
        }
    }

    companion object {
        private fun itemTag(key: String) = "fake_item:$key"
    }
}
