package mega.privacy.android.feature.settings.presentation.list.view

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
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.toImmutableList
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.SecuritySettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class SettingsItemListScreenTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onBack = mock<() -> Unit>()
    private val navigationHandler = mock<NavigationHandler>()

    private fun initComposeRuleContent(
        title: String = "Title",
        items: List<SettingsItem> = emptyList(),
    ) {
        composeRule.setContent {
            SettingsItemListScreen(
                title = title,
                items = items.toImmutableList(),
                onBack = onBack,
                itemContent = { item, modifier -> item.Content(navigationHandler, modifier) },
            )
        }
    }

    @Test
    fun `test that the screen and the title are displayed`() {
        initComposeRuleContent(title = "Security")

        composeRule.onNodeWithTag(SETTINGS_ITEM_LIST_SCREEN_TAG).assertIsDisplayed()
        composeRule.onNodeWithText("Security").assertIsDisplayed()
    }

    @Test
    fun `test that every item is rendered in the given order`() {
        val items = listOf(
            TaggedSettingsItem("first"),
            TaggedSettingsItem("second"),
            TaggedSettingsItem("third"),
        )
        initComposeRuleContent(items = items)

        val tops = items.map {
            composeRule.onNodeWithTag(itemTag(it.key)).assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot.top
        }

        assertThat(tops).isInStrictOrder()
    }

    @Test
    fun `test that onBack is invoked when the navigation icon is clicked`() {
        initComposeRuleContent()

        composeRule.onNodeWithContentDescription(
            label = "Navigation Icon",
            substring = true,
            ignoreCase = true,
            useUnmergedTree = true,
        ).performClick()

        verify(onBack).invoke()
    }

    private class TaggedSettingsItem(override val key: String) : SettingsItem {
        override val preferredOrdinal = 0
        override val section = SecuritySettingsSection.SignIn

        @Composable
        override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
            Box(modifier = modifier.height(56.dp).testTag(itemTag(key)))
        }
    }

    companion object {
        private fun itemTag(key: String) = "fake_item:$key"
    }
}
